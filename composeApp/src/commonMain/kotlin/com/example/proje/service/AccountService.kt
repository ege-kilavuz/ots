package com.example.proje.service

import kotlinx.datetime.Clock

import com.example.proje.util.*

import androidx.compose.runtime.mutableStateOf
import com.example.proje.data.HomeworkStore
import com.example.proje.platform.AppPaths
import com.example.proje.platform.HttpNetworkException
import com.example.proje.platform.HttpTimeoutException
import com.example.proje.platform.OtsFile
import com.example.proje.platform.OtsHttpClient
import com.example.proje.platform.otsIoDispatcher
import com.example.proje.util.stringOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.datetime.Instant

/**
 * Hesap (e-posta + şifre) ve bulut yedekleme servisi.
 *
 * Firebase Authentication REST API (Identity Toolkit) ile hesap açar / giriş yapar ve
 * oturumu [SyncService]'e aktarır (eşleşme grubu da aynı hesap kimliğiyle çalışır).
 * Kişisel ödevler, silme kayıtları ve grup bilgisi Firestore'daki `users/{uid}`
 * belgesinde (`backupJson`) yedeklenir; böylece uygulama silinip yeniden kurulsa ya
 * da başka bir cihazda (telefon ↔ bilgisayar) aynı hesapla giriş yapılsa veriler
 * geri gelir.
 */
class AccountService private constructor() {
    companion object {
        val instance: AccountService by lazy { AccountService() }

        private const val USER_AGENT = "OTS-AccountSync"
        private const val ACCOUNT_FILE = "account.json"
        private const val POLL_INTERVAL_MS = 30_000L
        private const val DEBOUNCE_MS = 1_200L
        private const val JSON_MEDIA = "application/json; charset=utf-8"
    }

    private val client = OtsHttpClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val versionState = mutableStateOf(0)
    val version: Int get() = versionState.value
    private fun bump() {
        versionState.value++
    }

    private var store: HomeworkStore? = null
    private var sync: SyncService? = null
    private var loaded = false

    private var accountUid: String? = null
    private var email: String? = null
    private var localTombstones: Map<String, String> = emptyMap()

    private var syncing = false
    private var pendingBackup = false
    private var pollJob: Job? = null
    private var debounceJob: Job? = null

    private var lastSyncAt: Instant? = null
    private var lastError: String? = null

    // ----------------------------------------------------------------- Getter'lar

    val isSignedIn: Boolean get() = !accountUid.isNullOrEmpty() && !email.isNullOrBlank()
    val emailValue: String? get() = email
    val isSyncing: Boolean get() = syncing
    val lastSyncAtValue: Instant? get() = lastSyncAt
    val lastErrorValue: String? get() = lastError

    private val infoFile: OtsFile get() = OtsFile(AppPaths.root, ACCOUNT_FILE)

    // --------------------------------------------------------- Bağlama / yükleme

    /** Store ve eşleşme servisine bağlanır; yerel değişiklikler otomatik yedeklenir. */
    fun attach(store: HomeworkStore, sync: SyncService) {
        this.store = store
        this.sync = sync
        store.onHomeworkDeleted = { hw ->
            if (!hw.isGroupHomework) recordDeleted(hw.id)
        }
        store.addOnLocalMutation { requestBackup() }
    }

    /** Kayıtlı hesap bilgisini yükler (tokenlar `sync.json` içinde tutulur). */
    fun load() {
        if (loaded) return
        loaded = true
        try {
            val file = infoFile
            if (file.exists()) {
                val raw = file.readText()
                if (raw.isNotBlank()) {
                    val data = Json.parseToJsonElement(raw) as? JsonObject
                    if (data != null) {
                        val savedEmail = data.stringOrNull("email")?.trim().orEmpty()
                        val savedUid = data.stringOrNull("uid")?.trim().orEmpty()
                        localTombstones = readTombstones(data["tombstones"])
                        if (savedEmail.isNotEmpty() && savedUid.isNotEmpty() && sync?.uidValue == savedUid) {
                            email = savedEmail
                            accountUid = savedUid
                        } else if (savedEmail.isNotEmpty() || savedUid.isNotEmpty()) {
                            // Oturum artık bu hesapla eşleşmiyor (ör. sync.json sıfırlanmış).
                            email = null
                            accountUid = null
                            save()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            println("ÖTS: Hesap bilgileri yüklenemedi: $e")
        }
        bump()
    }

    private fun readTombstones(value: JsonElement?): Map<String, String> {
        val obj = value as? JsonObject ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        for ((k, v) in obj) {
            val primitive = v as? JsonPrimitive ?: continue
            if (primitive.isString) result[k] = primitive.content
        }
        return result
    }

    private fun save() {
        try {
            AppPaths.root.mkdirs()
            val data = buildJsonObject {
                put("email", email.orEmpty())
                put("uid", accountUid.orEmpty())
                put(
                    "tombstones",
                    buildJsonObject { localTombstones.forEach { (k, v) -> put(k, v) } },
                )
            }
            infoFile.writeText(data.toString())
        } catch (e: Exception) {
            println("ÖTS: Hesap bilgileri kaydedilemedi: $e")
        }
    }

    /** Uygulama açılışında çağrılır: hesap açıksa periyodik yedeklemeyi başlatır. */
    fun start() {
        if (!isSignedIn) return
        startPolling()
        scope.launch { performBackupSync(restoreGroup = true) }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                if (isSignedIn) performBackupSync(restoreGroup = false)
            }
        }
    }

    /** Yerel bir değişiklik sonrası kısa bir gecikmeyle bulut yedeğini günceller. */
    fun requestBackup(immediate: Boolean = false) {
        if (!isSignedIn) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            if (!immediate) delay(DEBOUNCE_MS)
            performBackupSync(restoreGroup = false)
        }
    }

    /** Kullanıcının "Şimdi yedekle" düğmesi için anlık yedekleme. */
    suspend fun syncNow() {
        performBackupSync(restoreGroup = false)
    }

    private fun recordDeleted(id: String) {
        localTombstones = localTombstones + (id to isoMillisNow())
        save()
        requestBackup()
    }

    private fun isoMillisNow(): String = com.example.proje.util.isoMillis(Clock.System.now())

    // ----------------------------------------------------------- Giriş / kayıt

    /** E-posta ve şifreyle mevcut hesaba giriş yapar. */
    suspend fun signIn(rawEmail: String, rawPassword: String) {
        authenticate(rawEmail, rawPassword, signUp = false)
    }

    /** Yeni bir hesap oluşturur ve otomatik giriş yapar. */
    suspend fun signUp(rawEmail: String, rawPassword: String) {
        authenticate(rawEmail, rawPassword, signUp = true)
    }

    private suspend fun authenticate(rawEmail: String, rawPassword: String, signUp: Boolean) {
        val emailInput = rawEmail.trim()
        validateAccountCredentials(emailInput, rawPassword)?.let { throw SyncException(it) }
        val syncService = sync ?: throw SyncException("Hesap servisi hazır değil.")
        if (signUp) {
            // Kayıt olurken ad da yoksa e-postanın baş kısmını öner (sonradan değiştirilebilir).
            // İsim eşleşme grubunda arkadaşlara görünür; kullanıcı Eşleşme sekmesinden düzenler.
        }
        val endpoint = if (signUp) "accounts:signUp" else "accounts:signInWithPassword"
        val response = authRequest(
            apiKey = syncService.apiKeyValue,
            endpoint = endpoint,
            body = buildJsonObject {
                put("email", emailInput)
                put("password", rawPassword)
                put("returnSecureToken", true)
            },
        )
        val newUid = response.stringOrNull("localId")?.trim().orEmpty()
        val newIdToken = response.stringOrNull("idToken") ?: ""
        val newRefreshToken = response.stringOrNull("refreshToken") ?: ""
        val expiresIn = response.stringOrNull("expiresIn")?.toLongOrNull() ?: 3600L
        if (newUid.isEmpty() || newIdToken.isEmpty() || newRefreshToken.isEmpty()) {
            throw SyncException("Hesap oturumu açılamadı. Lütfen tekrar dene.")
        }

        val previousUid = accountUid
        if (previousUid != null && previousUid != newUid) {
            // Farklı bir hesaba giriş yapıldı: önceki hesabın silme kayıtları yeni hesaba taşınmasın.
            localTombstones = emptyMap()
        }
        pollJob?.cancel()
        pollJob = null
        debounceJob?.cancel()
        debounceJob = null
        accountUid = newUid
        email = response.stringOrNull("email")?.takeIf { it.isNotBlank() } ?: emailInput
        lastError = null
        lastSyncAt = null
        save()
        bump()

        try {
            syncService.adoptAccountSession(
                newUid = newUid,
                newIdToken = newIdToken,
                newRefreshToken = newRefreshToken,
                newExpiry = Clock.System.now().plusSeconds(expiresIn),
            )
        } catch (e: Exception) {
            println("ÖTS: Hesap oturumu eşleşmeye aktarılamadı: $e")
        }
        bump()

        // Buluttaki yedekle birleştir; kişisel ödevleri ve grubu geri yükle.
        performBackupSync(restoreGroup = true)
        startPolling()
        bump()
    }

    /**
     * Hesaptan çıkar; cihazdaki kişisel ödevler silinmez. Eşleşme grubundayken
     * gruptan ayrılır (grup artık hesap gerektirir), oturum anonime döner.
     */
    suspend fun signOut() {
        pollJob?.cancel()
        pollJob = null
        debounceJob?.cancel()
        debounceJob = null
        try {
            if (!syncing) performBackupSync(restoreGroup = false)
        } catch (e: Exception) {
            println("ÖTS: Çıkış öncesi yedekleme başarısız: $e")
        }
        try {
            if (sync?.inGroup == true) {
                sync?.leaveGroup()
            }
            // Grupta kalınmış ya da kalınmamış olsun: hesap tokenları cihazdan temizlenir,
            // oturum anonime döner (grup içindeysen zaten yukarıda ayrıldın).
            sync?.detachAccountSession()
        } catch (e: Exception) {
            println("ÖTS: Hesap oturumu kapatılırken hata: $e")
        }
        accountUid = null
        email = null
        lastError = null
        lastSyncAt = null
        save()
        bump()
    }

    private suspend fun authRequest(apiKey: String, endpoint: String, body: JsonObject): JsonObject =
        withContext(otsIoDispatcher()) {
            val url = "https://identitytoolkit.googleapis.com/v1/$endpoint?key=$apiKey"
            val response = try {
                client.execute(
                    method = "POST",
                    url = url,
                    headers = mapOf(
                        "Content-Type" to JSON_MEDIA,
                        "User-Agent" to USER_AGENT,
                    ),
                    body = body.toString().encodeToByteArray(),
                    contentType = JSON_MEDIA,
                )
            } catch (_: HttpTimeoutException) {
                throw SyncException(friendlyAuthError("NO_INTERNET", endpoint == "accounts:signUp"))
            } catch (_: HttpNetworkException) {
                throw SyncException(friendlyAuthError("NO_INTERNET", endpoint == "accounts:signUp"))
            } catch (_: Exception) {
                throw SyncException(friendlyAuthError("UNKNOWN", endpoint == "accounts:signUp"))
            }
            val raw = response.bodyText
            val decoded: JsonObject? = try {
                if (raw.isNotBlank()) Json.parseToJsonElement(raw) as? JsonObject else null
            } catch (_: Exception) {
                null
            }
            if (response.code !in 200..299) {
                val message = ((decoded?.get("error") as? JsonObject)?.stringOrNull("message")) ?: "HTTP ${response.code}"
                throw SyncException(friendlyAuthError(message, endpoint == "accounts:signUp"))
            }
            decoded ?: throw SyncException("Sunucudan geçersiz yanıt alındı.")
        }

    // ------------------------------------------------------------- Bulut yedekleme

    private suspend fun performBackupSync(restoreGroup: Boolean) {
        if (syncing) {
            pendingBackup = true
            return
        }
        val uid = accountUid ?: return
        val syncService = sync ?: return
        val storeRef = store ?: return
        if (!isSignedIn) return
        if (syncService.uidValue != uid) {
            handleSessionLost()
            return
        }
        syncing = true
        bump()
        try {
            var doc = syncService.getDocumentAuthed("users/$uid")
            if (syncService.uidValue != uid) {
                handleSessionLost()
                return
            }
            val fields = doc?.let { syncService.documentFields(it) }
            val remoteBackupRaw = fields?.let { syncService.readStringField(it["backupJson"]) }.orEmpty()
            val remoteName = fields?.let { syncService.readStringField(it["displayName"]) }.orEmpty().trim()
            val remoteGroupRaw = fields?.let { syncService.readStringField(it["groupCode"]) }.orEmpty()
            val remoteGroup = normalizeGroupCode(remoteGroupRaw)
            val remoteSubjects = fields?.let { syncService.readStringArrayField(it["customSubjects"]) } ?: emptyList()
            val remoteEmail = fields?.let { syncService.readStringField(it["email"]) }.orEmpty()

            val remoteItems = decodeAccountBackup(remoteBackupRaw)
            val localItems = storeRef.all.filter { !it.isGroupHomework }.map { it.toJson() }
            val result = mergeGroupItems(localItems, remoteItems, localTombstones)
            if (result.toAdd.isNotEmpty() || result.toUpdate.isNotEmpty() || result.toDeleteIds.isNotEmpty()) {
                storeRef.applyAccountMerge(result.toAdd, result.toUpdate, result.toDeleteIds)
            }
            if (result.tombstones != localTombstones) {
                localTombstones = result.tombstones
                save()
            }

            // Ad yoksa buluttaki adı kullan.
            if (syncService.displayNameValue.trim().isEmpty() && remoteName.isNotEmpty()) {
                syncService.setDisplayName(remoteName)
            }

            if (restoreGroup) {
                restoreGroupFromCloud(remoteGroup)
            }

            val displayNameNow = syncService.displayNameValue.trim()
            val groupNow = syncService.currentGroupCode.orEmpty()
            val subjectsNow = syncService.groupSubjects
            val backupJson = encodeAccountBackup(result.toPush)
            val updatedAt = isoMillisNow()
            val outgoing = linkedMapOf<String, JsonElement>(
                "backupJson" to syncService.stringField(backupJson),
                "displayName" to syncService.stringField(displayNameNow),
                "groupCode" to syncService.stringField(groupNow),
                "customSubjects" to syncService.stringArrayField(subjectsNow),
                "email" to syncService.stringField(email.orEmpty()),
                "updatedAt" to syncService.stringField(updatedAt),
            )
            val needsPush = doc == null ||
                result.pushNeeded ||
                remoteBackupRaw != backupJson ||
                remoteName != displayNameNow ||
                remoteGroup != groupNow ||
                remoteSubjects != subjectsNow ||
                remoteEmail != email.orEmpty()
            if (needsPush) {
                syncService.patchDocumentAuthed("users/$uid", outgoing)
            }
            // Fotoğraflar da hesabınla eşitlenir; hata yedeklemeyi bozmaz.
            syncService.syncPersonalPhotos(uid, storeRef)
            lastSyncAt = Clock.System.now()
            lastError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: SyncException) {
            lastError = mapBackupError(e.message)
        } catch (e: Exception) {
            println("ÖTS: Hesap yedeklemesi hatası: $e")
            lastError = "Hesap yedeklemesi sırasında beklenmeyen bir hata oluştu. Lütfen tekrar dene."
        } finally {
            syncing = false
            bump()
            if (pendingBackup) {
                pendingBackup = false
                scope.launch { performBackupSync(restoreGroup = false) }
            }
        }
    }

    private fun mapBackupError(message: String?): String {
        val msg = message.orEmpty()
        return when {
            msg.contains("İzin reddedildi") || msg.contains("PERMISSION_DENIED") ->
                "Hesap verileri sunucuya kaydedilemedi. Firestore güvenlik kurallarına \"users\" koleksiyonu eklenmemiş olabilir (README'deki güncel kuralları Firebase Konsolu'ndan yayınla)."
            msg.contains("Anonymous") ->
                "Firebase projesinde Anonymous oturum açma kapalı görünüyor. Firebase Konsolu → Authentication → Sign-in method → Anonymous → Enable yap."
            msg.isBlank() -> "Hesap yedeklemesi yapılamadı. Lütfen tekrar dene."
            else -> msg
        }
    }

    private fun normalizeGroupCode(raw: String): String {
        val code = SyncService.normalizeCode(raw.trim())
        return if (code.length == SyncService.codeLength) code else ""
    }

    private suspend fun restoreGroupFromCloud(remoteGroup: String) {
        val syncService = sync ?: return
        val localGroup = syncService.currentGroupCode.orEmpty()
        if (remoteGroup.isEmpty() || remoteGroup == localGroup) return
        if (localGroup.isNotEmpty()) {
            // Hesapta kayıtlı başka bir grup varsa bu cihazdaki eski gruptan ayrıl.
            try {
                syncService.leaveGroup()
            } catch (e: Exception) {
                println("ÖTS: Eski eşleşme grubundan ayrılırken hata: $e")
            }
        }
        try {
            syncService.joinGroup(remoteGroup)
        } catch (e: SyncException) {
            lastError = e.message
        } catch (e: Exception) {
            println("ÖTS: Buluttaki eşleşme grubuna katılırken hata: $e")
        }
    }

    private fun handleSessionLost() {
        if (accountUid == null && email == null) return
        pollJob?.cancel()
        pollJob = null
        debounceJob?.cancel()
        debounceJob = null
        accountUid = null
        email = null
        lastSyncAt = null
        lastError = "Hesap oturumu sona erdi. Lütfen Eşleşme sekmesinden tekrar giriş yap."
        save()
        bump()
    }
}
