package com.example.proje.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File

/** Cihazın veri klasörü (Android: filesDir/ots_data, masaüstü: Belgeler/ots_data). */
object AppPaths {
    private var customRoot: File? = null

    fun setRoot(dir: File) {
        customRoot = dir
    }

    val root: File
        get() {
            customRoot?.let { return it }
            val home = System.getProperty("user.home") ?: "."
            return File(home, "Documents${File.separator}ots_data")
        }

    val photosDir: File get() = File(root, "photos")
    val dataFile: File get() = File(root, "homeworks.json")
    val syncFile: File get() = File(root, "sync.json")
    val updatesDir: File get() = File(root, "updates")
}

/** Yerel bildirim planlayıcı; Android'de AlarmManager, masaüstünde bildirim yok. */
interface NotificationScheduler {
    fun init()
    fun cancelAll()
    fun schedule(id: Int, triggerAtMillis: Long, title: String, body: String)
}

object NoopNotificationScheduler : NotificationScheduler {
    override fun init() {}
    override fun cancelAll() {}
    override fun schedule(id: Int, triggerAtMillis: Long, title: String, body: String) {}
}

object AppEnvironment {
    var notificationScheduler: NotificationScheduler = NoopNotificationScheduler
}

/** Fotoğraf seçici başlatıcı. */
interface PhotoPickerLauncher {
    fun pickFromGallery()
    fun takePhoto()
    val canTakePhoto: Boolean
}

@Composable
expect fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPickerLauncher

/** Platforma özel sistem geri tuşu yakalama. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Platforma özel dosyadan resim yükleme. */
expect fun loadImageBitmap(file: File): ImageBitmap?

/** Panoya metin kopyalar. */
expect fun copyToClipboard(text: String)

/** Platformda APK indirip kurabilir mi (Android'de true, masaüstünde false)? */
val supportsApkInstall: Boolean get() = isAndroidPlatform()

expect fun isAndroidPlatform(): Boolean

/**
 * İndirilen APK dosyasını sistem güncelleyicisiyle açar.
 * Başarılıysa null, aksi halde kullanıcıya gösterilecek hata metnini döndürür.
 */
expect fun installApkUpdate(file: File): String?

/** Harici bağlantıyı tarayıcıda açar. */
expect fun openExternalUrl(url: String): Boolean
