package com.example.proje.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

actual fun loadImageBitmap(file: File): ImageBitmap? = try {
    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
} catch (_: Exception) {
    null
}

actual fun copyToClipboard(text: String) {
    try {
        val ctx = PlatformContext.app
        val manager = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Eşleşme kodu", text))
    } catch (e: Exception) {
        println("ÖTS: Panoya kopyalanamadı: $e")
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

private fun copyUriToCache(context: Context, uri: Uri, dirName: String): String? {
    return try {
        val dir = File(context.cacheDir, dirName).apply { mkdirs() }
        var ext = ".jpg"
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0) ?: ""
                    val dot = name.lastIndexOf('.')
                    if (dot >= 0) {
                        val candidate = name.substring(dot).lowercase()
                        if (candidate.length <= 6) ext = candidate
                    }
                }
            }
        } catch (_: Exception) {
        }
        val target = File(dir, "pick_${System.currentTimeMillis()}$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target.absolutePath
    } catch (e: Exception) {
        println("ÖTS: Fotoğraf kopyalanamadı: $e")
        null
    }
}

@Composable
actual fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) {
            onPicked(null)
        } else {
            scope.launch {
                val path = withContext(Dispatchers.IO) { copyUriToCache(context, uri, "picked") }
                onPicked(path)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) onPicked(file.absolutePath) else onPicked(null)
    }

    return remember(galleryLauncher, cameraLauncher) {
        object : PhotoPickerLauncher {
            override fun pickFromGallery() {
                try {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                } catch (e: Exception) {
                    println("ÖTS: Galeri açılamadı: $e")
                    onPicked(null)
                }
            }

            override fun takePhoto() {
                try {
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(dir, "cap_${System.currentTimeMillis()}.jpg")
                    pendingCameraFile = file
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                    cameraLauncher.launch(uri)
                } catch (e: Exception) {
                    println("ÖTS: Kamera açılamadı: $e")
                    onPicked(null)
                }
            }

            override val canTakePhoto: Boolean = true
        }
    }
}
