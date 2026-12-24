package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.platform.copyToClipboard
import com.example.proje.platform.decodeQrFromImage
import com.example.proje.platform.isAndroidPlatform
import com.example.proje.platform.rememberPhotoPicker
import com.example.proje.platform.rememberQrScannerLauncher
import com.example.proje.platform.shareText
import com.example.proje.service.AccountService
import com.example.proje.service.SyncException
import com.example.proje.service.SyncService
import com.example.proje.util.groupInviteText
import com.example.proje.util.parseGroupCodeFromQr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SyncPage() {
    val sync = SyncService.instance
    val account = AccountService.instance
    sync.version
    account.version
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }

    var name by remember(sync.displayNameValue) { mutableStateOf(sync.displayNameValue) }
    var project by remember(sync.projectIdValue) { mutableStateOf(sync.projectIdValue) }
    var apiKey by remember(sync.apiKeyValue) { mutableStateOf(sync.apiKeyValue) }
    var code by remember { mutableStateOf("") }

    var confirmLeave by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    fun toast(message: String, error: Boolean = false) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun run(action: suspend () -> Unit, success: String? = null) {
        if (busy) return
        focusManager.clearFocus()
        busy = true
        scope.launch {
            try {
                action()
                if (success != null) toast(success)
            } catch (e: SyncException) {
                toast(e.message ?: "Bir hata oluştu. Lütfen tekrar dene.", error = true)
            } catch (e: Exception) {
                println("ÖTS: Eşleşme işlemi hatası: $e")
                toast("Bir hata oluştu. Lütfen tekrar dene.", error = true)
            } finally {
                busy = false
            }
        }
    }

    fun validName(): String {
        val n = name.trim()
        if (n.isEmpty()) throw SyncException("Arkadaşların seni tanısın diye önce adını yaz.")
        return n
    }

    fun connect() = run({
        val n = validName()
        val p = project.trim()
        val k = apiKey.trim()
        if (p.isEmpty() || k.isEmpty()) {
            throw SyncException("Proje kimliği ve API anahtarı alanlarını doldurmalısın.")
        }
        sync.setDisplayName(n)
        sync.configure(p, k)
        sync.verifyConnection()
    }, "Bağlantı başarılı! Artık eşleşme oluşturabilir veya koda katılabilirsin.")

    fun createGroup() = run({
        sync.setDisplayName(validName())
        sync.createGroup()
    }, "Eşleşme oluşturuldu! Kodu arkadaşına ver, o da koda katılsın.")

    fun joinGroup(overrideCode: String? = null) = run({
        val n = validName()
        val c = (overrideCode ?: code).trim()
        if (c.isEmpty()) throw SyncException("Arkadaşının verdiği eşleşme kodunu yaz.")
        sync.setDisplayName(n)
        sync.joinGroup(c)
    }, "Eşleşmeye katıldın! Ortak ödevler birkaç saniye içinde görünecek.")

    fun handleQrRaw(raw: String?) {
        when {
            raw == null -> Unit // Kullanıcı taramayı iptal etti.
            raw.isEmpty() -> toast("Seçilen resimde okunabilir bir QR kod bulunamadı.", error = true)
            else -> {
                val parsed = parseGroupCodeFromQr(raw)
                if (parsed == null) {
                    toast("QR kodunda geçerli bir eşleşme kodu yok. Kod 6 karakter olmalı (örn. K7M2QX).", error = true)
                } else {
                    code = parsed
                    joinGroup(parsed)
                }
            }
        }
    }

    val qrScanner = rememberQrScannerLauncher { raw -> handleQrRaw(raw) }

    val qrImagePicker = rememberPhotoPicker { path ->
        if (path != null) {
            scope.launch {
                val raw = withContext(Dispatchers.Default) {
                    try {
                        decodeQrFromImage(path)
                    } catch (_: Exception) {
                        null
                    }
                }
                handleQrRaw(raw ?: "")
            }
        }
    }

    fun shareGroupCode() {
        val c = sync.currentGroupCode ?: return
        val ok = shareText(groupInviteText(c), "ÖTS Eşleşme Daveti")
        toast(if (ok) "Paylaşım penceresi açıldı." else "Paylaşım açılamadı.", error = !ok)
    }

    fun saveName() = run({
        sync.setDisplayName(validName())
        sync.syncNow()
        sync.lastErrorValue?.let { throw SyncException(it) }
    }, "Adın güncellendi.")

    fun syncNowAndToast() = run({
        sync.syncNow()
        sync.lastErrorValue?.let { throw SyncException(it) }
    }, "Eşleşme güncellendi.")

    fun signInAccount(email: String, password: String) = run({
        account.signIn(email, password)
    }, "Giriş yapıldı. Ödevlerin ve eşleşmen bulutla eşitleniyor.")

    fun signUpAccount(email: String, password: String) = run({
        account.signUp(email, password)
    }, "Hesap oluşturuldu. Ödevlerin ve eşleşmen bulutla yedekleniyor.")

    fun syncBackupNow() = run({
        account.syncNow()
        account.lastErrorValue?.let { throw SyncException(it) }
    }, "Hesap yedeklendi.")

    fun signOutAccount() = run({
        account.signOut()
    }, "Hesaptan çıkıldı. Yerel ödevlerin cihazında kaldı.")

    fun requestSignOut() {
        if (sync.inGroup) confirmSignOut = true else signOutAccount()
    }

    if (confirmLeave) {
        ConfirmDialog(
            title = "Eşleşmeden ayrıl?",
            message = "Bu gruptaki ortak ödevler bu cihazdan silinir. Arkadaşlarının ödevleri ve grubun kodu etkilenmez.",
            confirmLabel = "Ayrıl",
            confirmColor = scheme.error,
            onDismiss = { confirmLeave = false },
            onConfirm = {
                confirmLeave = false
                run({
                    sync.leaveGroup()
                    code = ""
                }, "Eşleşmeden ayrıldın.")
            },
        )
    }

    if (confirmSignOut) {
        ConfirmDialog(
            title = "Hesaptan çıkılsın mı?",
            message = "Hesaptan çıkarken eşleşme grubundan da ayrılırsın ve bu gruptaki ortak ödevler bu cihazdan silinir. " +
                "Arkadaşlarının ödevleri ve grubun kodu etkilenmez. Kişisel ödevlerin cihazında kalır; farklı bir hesapla giriş yaparsan " +
                "buluttaki yedekler hesaba göre değişir.",
            confirmLabel = "Çıkış yap",
            confirmColor = scheme.error,
            onDismiss = { confirmSignOut = false },
            onConfirm = {
                confirmSignOut = false
                signOutAccount()
            },
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Firebase ayarlarını sıfırla?",
            message = "Proje kimliği ve API anahtarı bu cihazdan silinir. Eşleşme kodların geçerliliğini korur; " +
                "aynı bilgileri tekrar girerek yeniden bağlanabilirsin.",
            confirmLabel = "Sıfırla",
            confirmColor = null,
            onDismiss = { confirmReset = false },
            onConfirm = {
                confirmReset = false
                run({
                    sync.resetConfig()
                    project = sync.projectIdValue
                    apiKey = sync.apiKeyValue
                })
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.fillMaxSize()) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 150.dp),
            ) {
                if (!sync.isConfigured) {
                    SetupSection(
                        name = name,
                        onNameChange = { name = it },
                        project = project,
                        onProjectChange = { project = it },
                        apiKey = apiKey,
                        onApiKeyChange = { apiKey = it },
                        busy = busy,
                        onConnect = { connect() },
                    )
                } else {
                    AccountSection(
                        account = account,
                        busy = busy,
                        onSignIn = { e, p -> signInAccount(e, p) },
                        onSignUp = { e, p -> signUpAccount(e, p) },
                        onSyncNow = { syncBackupNow() },
                        onSignOut = { requestSignOut() },
                    )
                    Spacer(Modifier.height(14.dp))
                    if (!account.isSignedIn) {
                        SyncCardBox {
                            Column {
                                SyncSectionHeader(Icons.Outlined.Lock, "Eşleşme için hesap gerekli")
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Bir eşleşme grubuna katılmak ya da yeni grup oluşturmak için yukarıdan hesap oluştur ya da giriş yap. " +
                                        "Böylece ödevlerin ve eşleşmen telefon ile bilgisayar arasında da seninle birlikte gelir; " +
                                        "uygulamayı silip yeniden yüklesen bile kaybolmaz.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 18.2.sp,
                                        color = scheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    } else if (!sync.inGroup) {
                        GroupChooser(
                            name = name,
                            onNameChange = { name = it },
                            code = code,
                            onCodeChange = { raw ->
                                code = raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
                                    .take(SyncService.codeLength)
                            },
                            busy = busy,
                            onSaveName = {
                                run({ sync.setDisplayName(validName()) }, "Adın kaydedildi.")
                            },
                            onCreate = { createGroup() },
                            onJoin = { joinGroup() },
                            onReset = { confirmReset = true },
                            showReset = !sync.hasBuiltInConfig,
                            scannerAvailable = qrScanner.isAvailable,
                            scanLabel = qrScanner.label,
                            scanHint = qrScanner.hint,
                            onScanQr = { qrScanner.start() },
                            showGalleryScan = isAndroidPlatform(),
                            onScanQrImage = { qrImagePicker.pickFromGallery() },
                        )
                    } else {
                        GroupView(
                            sync = sync,
                            name = name,
                            onNameChange = { name = it },
                            busy = busy,
                            onSaveName = { saveName() },
                            onSyncNow = { syncNowAndToast() },
                            onLeave = { confirmLeave = true },
                            onCopy = {
                                val c = sync.currentGroupCode
                                if (c != null) {
                                    copyToClipboard(c)
                                    toast("Eşleşme kodu kopyalandı: $c")
                                }
                            },
                            onShare = { shareGroupCode() },
                        )
                    }
                }
            }
        }
    }
}
