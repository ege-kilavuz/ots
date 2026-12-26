package com.example.proje.service

import com.example.proje.util.*

import androidx.compose.runtime.mutableStateOf
import com.example.proje.kAppVersionCode
import com.example.proje.kAppVersionName
import com.example.proje.platform.AppPaths
import com.example.proje.platform.HttpNetworkException
import com.example.proje.platform.HttpTimeoutException
import com.example.proje.platform.OtsFile
import com.example.proje.platform.OtsHttpClient
import com.example.proje.platform.installApkUpdate
import com.example.proje.platform.openExternalUrl
import com.example.proje.platform.otsIoDispatcher
import com.example.proje.platform.supportsApkInstall
import com.example.proje.util.stringOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class UpdateException(message: String) : Exception(message) {
    override fun toString(): String = message ?: ""
}

/**
 * Uygulama içi güncelleme denetleyicisi.
 *
 * Seçilen GitHub deposunun (`UpdateSource`) en son kararlı sürümünü GitHub Releases API'sinden
 * denetler, daha yeni bir sürüm varsa APK'yı indirir ve Android'de kurulum ekranını açar.
 * Kaynak seçimi `update.json` dosyasında saklanır.
 */
class UpdateService private constructor() {
    companion object {
        val instance: UpdateService by lazy { UpdateService() }
        private const val USER_AGENT = "OTS-UpdateChecker"
        private const val UPDATE_INFO_FILE = "update.json"
        private const val API_BASE = "https://api.github.com/repos"
    }

    private val client = OtsHttpClient()

    private val versionState = mutableStateOf(0)
    val version: Int get() = versionState.value
    private fun bump() {
        versionState.value++
    }

    private var source: UpdateSource = UpdateSource.UPSTREAM
    private var checkGeneration = 0

    var isChecking: Boolean = false
        private set
    var isDownloading: Boolean = false
        private set
    var error: String? = null
        private set
    var release: ReleaseInfo? = null
        private set
    var upToDate: Boolean = false
        private set
    var downloadProgress: Float = 0f
        private set
    var downloadedFile: OtsFile? = null
        private set
    var statusMessage: String? = null
        private set
    var installMessage: String? = null
        private set

    val currentVersionName: String get() = kAppVersionName
    val currentVersionCode: Int get() = kAppVersionCode
    val selectedSource: UpdateSource get() = source
    val updateAvailable: Boolean get() = release != null && !upToDate
    val apkAsset: ReleaseAsset? get() = pickApkAsset(release?.assets.orEmpty())
    val androidInstallAvailable: Boolean get() = supportsApkInstall
    private val infoFile: OtsFile get() = OtsFile(AppPaths.root, UPDATE_INFO_FILE)

    /** Kayıtlı güncelleme kaynağını yükler. */
    fun load() {
        var loadedSource = UpdateSource.UPSTREAM
        try {
            val file = infoFile
            if (file.exists()) {
                val raw = file.readText()
                val data = if (raw.isNotBlank()) {
                    Json.parseToJsonElement(raw) as? JsonObject
                } else {
                    null
                }
                loadedSource = UpdateSource.fromKey(data?.stringOrNull("source"))
            }
        } catch (e: Exception) {
            println("ÖTS: Güncelleme ayarları yüklenemedi: $e")
        }
        source = loadedSource
        checkGeneration++
        resetCheckState()
        bump()
    }

    private fun save() {
        try {
            AppPaths.root.mkdirs()
            val data = buildJsonObject { put("source", source.name) }
            infoFile.writeText(data.toString())
        } catch (e: Exception) {
            println("ÖTS: Güncelleme ayarları kaydedilemedi: $e")
        }
    }

    private fun resetCheckState() {
        isChecking = false
        isDownloading = false
        error = null
        release = null
        upToDate = false
        downloadProgress = 0f
        downloadedFile = null
        statusMessage = null
        installMessage = null
    }

    /** Kullanıcının seçtiği güncelleme kaynağını kaydeder ve önceki sonuçları temizler. */
    fun setSource(newSource: UpdateSource) {
        if (newSource == source) return
        source = newSource
        checkGeneration++
        resetCheckState()
        save()
        bump()
    }

    /** Seçili depodaki en son kararlı sürümü denetler. */
    suspend fun check() {
        if (isChecking || isDownloading) return
        val src = source
        val generation = ++checkGeneration
        isChecking = true
        error = null
        installMessage = null
        statusMessage = "Güncellemeler denetleniyor..."
        downloadProgress = 0f
        downloadedFile = null
        bump()
        try {
            val info = fetchReleaseInfo(src)
            if (generation != checkGeneration) return
            release = info
            upToDate = !isNewerVersion(info.tag, currentVersionName)
            statusMessage = if (upToDate) {
                "En güncel sürümü kullanıyorsun."
            } else {
                "Yeni sürüm bulundu: ${info.versionLabel}"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UpdateException) {
            if (generation == checkGeneration) {
                release = null
                upToDate = false
                error = e.message ?: "Güncellemeler denetlenemedi."
                statusMessage = null
            }
        } catch (e: Exception) {
            if (generation == checkGeneration) {
                release = null
                upToDate = false
                error = "Güncellemeler denetlenirken beklenmeyen bir hata oluştu."
                statusMessage = null
                println("ÖTS: Güncelleme denetimi hatası: $e")
            }
        } finally {
            if (generation == checkGeneration) {
                isChecking = false
                bump()
            }
        }
    }

    private suspend fun fetchReleaseInfo(src: UpdateSource): ReleaseInfo = withContext(otsIoDispatcher()) {
        val response = try {
            client.execute(
                method = "GET",
                url = "$API_BASE/${src.repo}/releases/latest",
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "X-GitHub-Api-Version" to "2022-11-28",
                    "User-Agent" to USER_AGENT,
                ),
                body = null,
            )
        } catch (_: HttpTimeoutException) {
            throw UpdateException("İnternet bağlantısı kurulamadı. Bağlantını kontrol edip tekrar dene.")
        } catch (_: HttpNetworkException) {
            throw UpdateException("İnternet bağlantısı kurulamadı. Bağlantını kontrol edip tekrar dene.")
        } catch (_: Exception) {
            throw UpdateException("Güncelleme sunucusuna ulaşılamadı.")
        }
        val code = response.code
        val remaining = response.header("x-ratelimit-remaining")
        val raw = response.bodyText
        when {
            code == 404 -> throw UpdateException("${src.repo} deposunda henüz yayınlanmış bir sürüm yok.")
            code == 403 || code == 429 -> {
                val rateLimited = remaining == "0"
                throw UpdateException(
                    if (rateLimited) {
                        "GitHub istek sınırına ulaşıldı. Bir süre sonra tekrar dene."
                    } else {
                        "GitHub erişimi reddedildi (HTTP $code)."
                    },
                )
            }
            code !in 200..299 -> throw UpdateException("Sürüm bilgisi alınamadı (HTTP $code).")
        }
        val json = try {
            Json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: throw UpdateException("Sürüm bilgisi okunamadı.")
        parseRelease(json) ?: throw UpdateException("Sürüm bilgisi eksik ya da geçersiz.")
    }

    /**
     * Yeni sürümün APK'sını indirir. Android'de indirme bitince kurulum ekranını açar;
     * masaüstünde yalnızca dosyayı indirir (kurulum için sürüm sayfası kullanılır).
     */
    suspend fun downloadUpdate() {
        if (isDownloading || isChecking) return
        val info = release ?: return
        if (upToDate) return
        val asset = pickApkAsset(info.assets)
        if (asset == null) {
            error = "Bu sürümde indirilebilecek bir APK dosyası yok. Sürüm sayfasını açabilirsin."
            statusMessage = null
            bump()
            return
        }
        val src = source
        val generation = checkGeneration
        isDownloading = true
        error = null
        installMessage = null
        downloadProgress = 0f
        downloadedFile = null
        statusMessage = "İndirme hazırlanıyor..."
        bump()
        var target: OtsFile? = null
        try {
            val dir = AppPaths.updatesDir
            val file = OtsFile(dir, safeAssetFileName(asset.name))
            target = file
            withContext(otsIoDispatcher()) {
                dir.mkdirs()
                if (file.exists()) file.delete()
                downloadToFile(asset, file, totalSizeHint = asset.size, src = src, generation = generation)
            }
            if (generation != checkGeneration || source != src) return
            downloadedFile = file
            downloadProgress = 1f
            statusMessage = "İndirildi: ${file.name}"
            bump()
            if (supportsApkInstall) installDownloaded()
        } catch (e: CancellationException) {
            target?.delete()
            throw e
        } catch (e: Exception) {
            target?.delete()
            if (generation == checkGeneration) {
                error = (e as? UpdateException)?.message ?: "Güncelleme indirilirken hata oluştu."
                if (e !is UpdateException) println("ÖTS: Güncelleme indirme hatası: $e")
                statusMessage = null
                downloadProgress = 0f
            }
        } finally {
            if (generation == checkGeneration) {
                isDownloading = false
                bump()
            }
        }
    }

    private suspend fun downloadToFile(
        asset: ReleaseAsset,
        file: OtsFile,
        totalSizeHint: Long,
        src: UpdateSource,
        generation: Int,
    ) {
        val result = try {
            client.execute(
                method = "GET",
                url = asset.downloadUrl,
                headers = mapOf(
                    "User-Agent" to USER_AGENT,
                    "Accept" to "application/octet-stream",
                ),
                body = null,
            )
        } catch (_: Exception) {
            throw UpdateException("Güncelleme indirilemedi. İnternet bağlantını kontrol et.")
        }
        val code = result.code
        if (code !in 200..299) {
            throw UpdateException("Güncelleme indirilemedi (HTTP $code).")
        }
        val bytes = result.body
        if (bytes.isEmpty()) throw UpdateException("Güncelleme içeriği boş.")
        if (generation != checkGeneration || source != src) {
            throw UpdateException("Güncelleme kaynağı değişti, indirme iptal edildi.")
        }
        val total = result.body.size.toLong().takeIf { it > 0 }
            ?: totalSizeHint.takeIf { it > 0 }
            ?: -1L
        var downloaded = 0L
        var lastReported = -1
        file.writeBytes(bytes)
        downloaded = bytes.size.toLong()
        val progress = if (total > 0) {
            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        } else {
            -1f
        }
        val percent = if (progress >= 0f) (progress * 100).toInt() else -1
        if (percent != lastReported) {
            lastReported = percent
            withContext(Dispatchers.Main.immediate) {
                downloadProgress = progress
                bump()
            }
        }
    }

    /** İndirilen APK için sistem kurulum ekranını açar. */
    fun installDownloaded() {
        val file = downloadedFile
        if (file == null || !file.exists()) {
            downloadedFile = null
            error = "İndirilen güncelleme dosyası bulunamadı. Yeniden indirmeyi dene."
            bump()
            return
        }
        val message = installApkUpdate(file)
        if (message == null) {
            error = null
            installMessage = "Kurulum ekranı açıldı. Güncellemeyi tamamlamak için adımları izle."
        } else {
            installMessage = null
            error = message
        }
        bump()
    }

    /** Sürüm sayfasını tarayıcıda açar. */
    fun openReleasePage() {
        val url = release?.htmlUrl?.takeIf { it.isNotBlank() } ?: return
        if (!openExternalUrl(url)) {
            error = "Sürüm sayfası açılamadı: $url"
            bump()
        }
    }
}
