package com.example.proje.platform

import kotlinx.browser.window
import kotlinx.datetime.Clock
import org.w3c.dom.Storage
import com.example.proje.util.base64Decode
import com.example.proje.util.base64Encode

/**
 * Web (PWA) dosya sistemi arka ucu: dosyalar tarayıcının localStorage'ında
 * base64 olarak saklanır. Küçük JSON/ayar dosyaları ve fotoğraflar için
 * yeterlidir; tarayıcı kotası dolduğunda yazma hatası çağırana iletilir.
 */
private val storage: Storage
    get() = window.localStorage

private fun normalize(path: String): String {
    val replaced = path.replace('\\', '/').trimEnd('/')
    return if (replaced.isEmpty()) "/" else replaced
}

private fun fileKey(path: String) = "ots.f:$path"
private fun timeKey(path: String) = "ots.m:$path"
private fun dirKey(path: String) = "ots.d:$path"

private fun allKeys(): List<String> {
    val out = ArrayList<String>(storage.length)
    for (i in 0 until storage.length) {
        storage.key(i)?.let { out.add(it) }
    }
    return out
}

internal actual fun otsFsExists(path: String): Boolean {
    val norm = normalize(path)
    return storage.getItem(fileKey(norm)) != null || storage.getItem(dirKey(norm)) != null
}

internal actual fun otsFsMkdirs(path: String) {
    var norm = normalize(path)
    val parts = norm.split('/').filter { it.isNotEmpty() }
    var current = if (norm.startsWith("/")) "/" else ""
    if (current.isEmpty()) current = ""
    for (part in parts) {
        current = if (current.isEmpty() || current == "/") "$current$part" else "$current/$part"
        val dirPath = if (current.startsWith("/")) current else "/$current"
        storage.setItem(dirKey(dirPath), "1")
    }
    // Kök dizin de var sayılsın.
    if (norm.startsWith("/") && norm.count { it == '/' } > 1) {
        // Üst dizinler yukarıdaki döngüde zaten eklendi.
    }
}

internal actual fun otsFsDelete(path: String) {
    val norm = normalize(path)
    val keys = allKeys()
    val prefixes = listOf(
        fileKey(norm),
        timeKey(norm),
        dirKey(norm),
        "ots.f:$norm/",
        "ots.m:$norm/",
        "ots.d:$norm/",
    )
    for (key in keys) {
        if (key == prefixes[0] || key == prefixes[1] || key == prefixes[2] ||
            key.startsWith(prefixes[3]) || key.startsWith(prefixes[4]) || key.startsWith(prefixes[5])
        ) {
            storage.removeItem(key)
        }
    }
}

internal actual fun otsFsLength(path: String): Long {
    val content = storage.getItem(fileKey(normalize(path))) ?: return 0L
    return base64Decode(content).size.toLong()
}

internal actual fun otsFsLastModified(path: String): Long =
    storage.getItem(timeKey(normalize(path)))?.toLongOrNull() ?: 0L

internal actual fun otsFsRead(path: String): ByteArray {
    val norm = normalize(path)
    val content = storage.getItem(fileKey(norm))
        ?: throw IllegalStateException("Dosya bulunamadı: $path")
    return base64Decode(content)
}

internal actual fun otsFsWrite(path: String, bytes: ByteArray) {
    val norm = normalize(path)
    val slash = norm.lastIndexOf('/')
    if (slash > 0) {
        otsFsMkdirs(norm.substring(0, slash))
    }
    storage.setItem(fileKey(norm), base64Encode(bytes))
    storage.setItem(timeKey(norm), Clock.System.now().toEpochMilliseconds().toString())
}

internal actual fun otsFsCopy(from: String, to: String) {
    val bytes = otsFsRead(from)
    otsFsWrite(to, bytes)
}

internal actual fun otsFsMove(from: String, to: String) {
    otsFsCopy(from, to)
    otsFsDelete(from)
}
