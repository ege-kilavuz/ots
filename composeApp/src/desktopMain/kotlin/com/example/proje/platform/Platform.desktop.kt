package com.example.proje.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

actual fun isAndroidPlatform(): Boolean = false

actual fun installApkUpdate(file: File): String? =
    "Masaüstü sürümünde APK doğrudan kurulamaz. Sürüm sayfasını açıp masaüstü paketini indirebilirsin."

actual fun openExternalUrl(url: String): Boolean = try {
    val desktop = Desktop.getDesktop()
    if (Desktop.isDesktopSupported() && desktop.isSupported(Desktop.Action.BROWSE)) {
        desktop.browse(URI(url))
        true
    } else {
        false
    }
} catch (e: Exception) {
    println("ÖTS: Bağlantı açılamadı: $e")
    false
}

actual fun loadImageBitmap(file: File): ImageBitmap? = try {
    org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
} catch (_: Exception) {
    null
}

actual fun copyToClipboard(text: String) {
    try {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    } catch (e: Exception) {
        println("ÖTS: Panoya kopyalanamadı: $e")
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Masaüstünde sistem geri tuşu yok; ekranlardaki geri okları kullanılır.
}

@Composable
actual fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPickerLauncher {
    return remember {
        object : PhotoPickerLauncher {
            override fun pickFromGallery() {
                try {
                    val chooser = JFileChooser()
                    chooser.dialogTitle = "Fotoğraf seç"
                    chooser.fileFilter = FileNameExtensionFilter(
                        "Resimler (jpg, png, webp)",
                        "jpg",
                        "jpeg",
                        "png",
                        "webp",
                    )
                    val result = chooser.showOpenDialog(null)
                    if (result == JFileChooser.APPROVE_OPTION && chooser.selectedFile != null) {
                        onPicked(chooser.selectedFile.absolutePath)
                    } else {
                        onPicked(null)
                    }
                } catch (e: Exception) {
                    println("ÖTS: Fotoğraf seçilemedi: $e")
                    onPicked(null)
                }
            }

            override fun takePhoto() {}

            override val canTakePhoto: Boolean = false
        }
    }
}
