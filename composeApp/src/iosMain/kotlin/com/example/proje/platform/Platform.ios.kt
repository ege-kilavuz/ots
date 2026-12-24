package com.example.proje.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import platform.CoreImage.CIDetector
import platform.CoreImage.CIDetectorAccuracy
import platform.CoreImage.CIDetectorAccuracyHigh
import platform.CoreImage.CIDetectorTypeQRCode
import platform.CoreImage.CIQRCodeFeature
import platform.CoreImage.CIImage
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerModeImport
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceTypeCamera
import platform.UIKit.UIImagePickerControllerSourceTypePhotoLibrary
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIPasteboard
import platform.UIKit.UIWindow
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy

/**
 * iOS uygulaması için platform katmanı: okio/Skia görseller, UIKit pano/paylaşım,
 * CoreImage QR okuma, Vision OCR ve Ktor Darwin HTTP istemcisi.
 */

@OptIn(ExperimentalForeignApi::class)
actual class OtsHttpClient actual constructor() {
    private val client = HttpClient(Darwin) {
        install(HttpTimeout) {
            connectTimeoutMillis = 20_000
            requestTimeoutMillis = 30_000
            socketTimeoutMillis = 30_000
        }
    }

    actual fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray?,
        contentType: String?,
    ): HttpResult {
        try {
            val upper = method.uppercase()
            val response: HttpResponse = runBlocking {
                client.request(url) {
                    this.method = HttpMethod.parse(upper)
                    for ((k, v) in headers) header(k, v)
                    if (contentType != null && headers.keys.none { it.equals("Content-Type", ignoreCase = true) }) {
                        header(HttpHeaders.ContentType, contentType)
                    }
                    if (body != null && upper != "GET" && upper != "HEAD") {
                        setBody(body)
                    }
                }
            }
            val bytes: ByteArray = runBlocking { response.body<ByteArray>() }
            val headerMap = LinkedHashMap<String, String>()
            for ((k, values) in response.headers.entries()) {
                headerMap[k] = values.joinToString(",")
            }
            return HttpResult(response.status.value, headerMap, bytes)
        } catch (e: HttpRequestTimeoutException) {
            throw HttpTimeoutException(e.message ?: "timeout")
        } catch (e: ConnectTimeoutException) {
            throw HttpTimeoutException(e.message ?: "timeout")
        } catch (e: SocketTimeoutException) {
            throw HttpTimeoutException(e.message ?: "timeout")
        } catch (e: Exception) {
            throw HttpNetworkException(e.message ?: "io")
        }
    }
}

actual fun platformDefaultDataRootPath(): String {
    val paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
    val docs = (paths.firstOrNull() as? String) ?: NSTemporaryDirectory()
    return if (docs.endsWith("/")) "${docs}ots_data" else "$docs/ots_data"
}

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomInt(bound: Int): Int {
    if (bound <= 1) return 0
    val bytes = ByteArray(4)
    val status = bytes.usePinned { pinned ->
        SecRandomCopyBytes(kSecRandomDefault, bytes.size.convert(), pinned.addressOf(0))
    }
    if (status != 0) {
        return kotlin.random.Random.nextInt(bound)
    }
    val value = ((bytes[0].toInt() and 0xFF) shl 24) or
        ((bytes[1].toInt() and 0xFF) shl 16) or
        ((bytes[2].toInt() and 0xFF) shl 8) or
        (bytes[3].toInt() and 0xFF)
    return (value and 0x7fffffff) % bound
}

actual fun isAndroidPlatform(): Boolean = false

actual fun installApkUpdate(file: OtsFile): String? =
    "iOS sürümünde APK kurulamaz. Güncelleme App Store üzerinden yapılır."

actual fun openExternalUrl(url: String): Boolean {
    val nsUrl = NSURL.URLWithString(url) ?: return false
    return try {
        UIApplication.sharedApplication.openURL(
            nsUrl,
            options = emptyMap<Any?, Any>(),
            completionHandler = null,
        )
        true
    } catch (_: Exception) {
        false
    }
}

actual fun copyToClipboard(text: String) {
    try {
        UIPasteboard.generalPasteboard.string = text
    } catch (e: Exception) {
        println("ÖTS: Panoya kopyalanamadı: $e")
    }
}

actual fun shareText(text: String, subject: String): Boolean {
    return try {
        val root = topViewController() ?: return false
        val controller = UIActivityViewController(listOf(text), null)
        controller.popoverPresentationController?.sourceView = root.view
        root.presentViewController(controller, animated = true, completion = null)
        true
    } catch (e: Exception) {
        println("ÖTS: Paylaşım açılamadı: $e")
        false
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS'ta sistem geri tuşu yok; ekranlardaki geri okları kullanılır.
}

actual fun loadImageBitmap(file: OtsFile): ImageBitmap? = try {
    org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
} catch (_: Exception) {
    null
}

private fun topViewController(): UIViewController? {
    val app = UIApplication.sharedApplication
    val window = app.windows.firstOrNull { (it as? UIWindow)?.isKeyWindow == true } as? UIWindow
        ?: app.windows.firstOrNull() as? UIWindow
    var controller = window?.rootViewController
    while (controller?.presentedViewController != null) {
        controller = controller.presentedViewController
    }
    return controller
}

private fun saveImageToTemp(image: UIImage): String? {
    val data = UIImageJPEGRepresentation(image, 0.9) ?: return null
    val path = NSTemporaryDirectory() + "ots_pick_${NSDate().timeIntervalSince1970.toLong()}.jpg"
    val ok = data.writeToFile(path, atomically = true)
    return if (ok) path else null
}

private class ImagePickerDelegate(
    var latestOnPicked: (String?) -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        val path = image?.let { saveImageToTemp(it) }
        picker.dismissViewControllerAnimated(true, completion = null)
        latestOnPicked(path)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        latestOnPicked(null)
    }
}

@Composable
actual fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPickerLauncher {
    val latestOnPicked by rememberUpdatedState(onPicked)
    return remember {
        val delegate = ImagePickerDelegate { path -> latestOnPicked(path) }
        object : PhotoPickerLauncher {
            private fun open(sourceType: Long, onFailure: () -> Unit) {
                try {
                    delegate.latestOnPicked = { path -> latestOnPicked(path) }
                    val controller = UIImagePickerController()
                    controller.delegate = delegate
                    controller.sourceType = sourceType
                    val root = topViewController()
                    if (root != null) {
                        root.presentViewController(controller, animated = true, completion = null)
                    } else {
                        onFailure()
                    }
                } catch (e: Exception) {
                    println("ÖTS: Fotoğraf seçilemedi: $e")
                    onFailure()
                }
            }

            override fun pickFromGallery() {
                open(UIImagePickerControllerSourceTypePhotoLibrary) { latestOnPicked(null) }
            }

            override fun takePhoto() {
                if (!canTakePhoto) {
                    latestOnPicked(null)
                    return
                }
                open(UIImagePickerControllerSourceTypeCamera) { latestOnPicked(null) }
            }

            override val canTakePhoto: Boolean =
                UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceTypeCamera)
        }
    }
}

private class DocumentPickerDelegate(
    var onPicked: (String?) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
        val path = url?.path
        val text = if (path != null) {
            try {
                NSData.dataWithContentsOfFile(path)?.toByteArray()?.decodeToString()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        onPicked(text)
        controller.dismissViewControllerAnimated(true, completion = null)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onPicked(null)
        controller.dismissViewControllerAnimated(true, completion = null)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData.create(bytes = null, length = 0.convert())
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.convert())
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size <= 0) return ByteArray(0)
    val out = ByteArray(size)
    out.usePinned { pinned ->
        memcpy(pinned.addressOf(0), bytes, length)
    }
    return out
}

@Composable
actual fun rememberTextExportLauncher(onResult: (Boolean, String?) -> Unit): TextExportLauncher {
    val latest by rememberUpdatedState(onResult)
    return remember {
        object : TextExportLauncher {
            override fun save(suggestedName: String, mimeType: String, content: String) {
                try {
                    val dir = NSTemporaryDirectory()
                    val path = "$dir$suggestedName"
                    val data = content.encodeToByteArray().toNSData()
                    val ok = data.writeToFile(path, atomically = true)
                    if (!ok) {
                        latest(false, null)
                        return
                    }
                    val root = topViewController()
                    if (root == null) {
                        latest(false, null)
                        return
                    }
                    val url = NSURL.fileURLWithPath(path)
                    val controller = UIActivityViewController(listOf(url), null)
                    controller.popoverPresentationController?.sourceView = root.view
                    root.presentViewController(controller, animated = true, completion = null)
                    latest(true, path)
                } catch (e: Exception) {
                    println("ÖTS: Dosya kaydedilemedi: $e")
                    latest(false, null)
                }
            }
        }
    }
}

@Composable
actual fun rememberTextImportLauncher(onPicked: (String?) -> Unit): TextImportLauncher {
    val latest by rememberUpdatedState(onPicked)
    return remember {
        val delegate = DocumentPickerDelegate { text -> latest(text) }
        object : TextImportLauncher {
            override fun pick() {
                try {
                    val root = topViewController()
                    if (root == null) {
                        latest(null)
                        return
                    }
                    delegate.onPicked = { text -> latest(text) }
                    val controller = UIDocumentPickerViewController(
                        documentTypes = listOf("public.text", "public.json"),
                        inMode = UIDocumentPickerModeImport,
                    )
                    controller.delegate = delegate
                    root.presentViewController(controller, animated = true, completion = null)
                } catch (e: Exception) {
                    println("ÖTS: Dosya seçilemedi: $e")
                    latest(null)
                }
            }
        }
    }
}

@Composable
actual fun rememberSpeechInputLauncher(onResult: (String?) -> Unit): SpeechInputLauncher {
    val latest by rememberUpdatedState(onResult)
    return remember {
        object : SpeechInputLauncher {
            override val isAvailable: Boolean = false
            override fun start() {
                latest(null)
            }
        }
    }
}

@Composable
actual fun rememberQrScannerLauncher(onResult: (String?) -> Unit): QrScannerLauncher {
    val latest by rememberUpdatedState(onResult)
    return remember {
        val delegate = ImagePickerDelegate { path -> latest(path) }
        object : QrScannerLauncher {
            override val isAvailable: Boolean = true
            override val label: String = "QR resmi seç"
            override val hint: String = "QR kod içeren bir ekran görüntüsü ya da fotoğraf seç."
            override fun start() {
                try {
                    delegate.latestOnPicked = { path ->
                        if (path == null) latest(null) else latest(decodeQrFromImage(path) ?: "")
                    }
                    val controller = UIImagePickerController()
                    controller.delegate = delegate
                    controller.sourceType = UIImagePickerControllerSourceTypePhotoLibrary
                    val root = topViewController()
                    if (root != null) {
                        root.presentViewController(controller, animated = true, completion = null)
                    } else {
                        latest(null)
                    }
                } catch (e: Exception) {
                    println("ÖTS: QR resmi seçilemedi: $e")
                    latest("")
                }
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun decodeQrFromImage(path: String): String? {
    return try {
        val url = NSURL.fileURLWithPath(path)
        val image = CIImage.imageWithContentsOfURL(url) ?: return null
        val detector = CIDetector.detectorOfType(
            type = CIDetectorTypeQRCode,
            context = null,
            options = mapOf(CIDetectorAccuracy to CIDetectorAccuracyHigh),
        ) ?: return null
        val features = detector.featuresInImage(image)
        for (feature in features) {
            if (feature is CIQRCodeFeature) {
                val message = feature.messageString
                if (message != null) return message
            }
        }
        null
    } catch (e: Exception) {
        println("ÖTS: QR resmi okunamadı: $e")
        null
    }
}

actual suspend fun recognizeTextFromImage(path: String): String? = null

actual fun refreshWidgets() {
    // iOS'ta ana ekran widget'ı yok.
}

@Composable
actual fun applySystemBarStyle(dark: Boolean) {
    // iOS'ta sistem çubuğu yönetimi yok.
}
