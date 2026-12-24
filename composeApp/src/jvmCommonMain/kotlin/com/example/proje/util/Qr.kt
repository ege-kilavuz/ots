package com.example.proje.util

import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import java.net.URI
import java.util.Locale

/** Eşleşme daveti QR kodlarının taşıdığı adres öneki. */
const val kGroupQrPrefix = "ots://eslesme/"

/** QR kodunun modül matrisi (`true` = koyu modül). Matris sessiz bölge (quiet zone) içermez. */
class QrMatrix(val size: Int, private val modules: BooleanArray) {
    fun isDark(x: Int, y: Int): Boolean = modules[y * size + x]
}

/** Eşleşme kodu için QR içeriğini üretir (örn. `ots://eslesme/K7M2QX`). */
fun buildGroupQrPayload(code: String): String =
    kGroupQrPrefix + code.trim().uppercase(Locale.ROOT)

/** Arkadaşla paylaşılacak davet metni. */
fun groupInviteText(code: String): String {
    val clean = code.trim().uppercase(Locale.ROOT)
    return "ÖTS'de eşleşme grubuma katıl! Eşleşme kodu: $clean " +
        "(Eşleşme sekmesi → \"QR ile katıl\" ile QR'ı okut ya da kodu yaz)."
}

/**
 * Verilen metni QR matrisine çevirir. Metin boşsa ya da kodlanamazsa null döner.
 * Matris, QR standardına uygun en küçük boyutta üretilir (M hata düzeltme seviyesi).
 */
fun generateQrMatrix(text: String): QrMatrix? {
    val content = text.trim()
    if (content.isEmpty()) return null
    return try {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
        )
        val qr = Encoder.encode(content, ErrorCorrectionLevel.M, hints)
        val matrix = qr.matrix ?: return null
        val width = matrix.width
        val height = matrix.height
        if (width <= 0 || width != height) return null
        val modules = BooleanArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                modules[y * width + x] = matrix.get(x, y).toInt() != 0
            }
        }
        QrMatrix(width, modules)
    } catch (e: Exception) {
        println("ÖTS: QR kodu üretilemedi: $e")
        null
    }
}

private val kGroupCodePattern = Regex("^[A-Z2-9]{6}$")

private fun toGroupCode(raw: String): String? {
    val compact = raw.trim()
        .uppercase(Locale.ROOT)
        .replace(Regex("[\\s-]"), "")
    return if (kGroupCodePattern.matches(compact)) compact else null
}

/**
 * QR içeriğinden (ya da elle yapıştırılan bağlantıdan) 6 karakterli eşleşme kodunu çıkarır.
 *
 * Kabul edilen biçimler:
 *  * `ots://eslesme/K7M2QX` (uygulamanın ürettiği QR)
 *  * `ots://join/K7M2QX` ya da `...?code=K7M2QX` gibi bağlantılar
 *  * Doğrudan 6 karakterli kod (`K7M2QX`, küçük harf ya da boşluklu yazılmış olabilir)
 *
 * Geçersizse null döner.
 */
fun parseGroupCodeFromQr(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null

    val lower = text.lowercase(Locale.ROOT)
    if (lower.startsWith(kGroupQrPrefix)) {
        return toGroupCode(text.substring(kGroupQrPrefix.length))
    }

    // Bağlantı biçimi: sorgu parametresindeki "code" ya da son yol parçası.
    if (text.contains("://")) {
        try {
            val uri = URI(text)
            val query = uri.rawQuery.orEmpty()
            for (part in query.split('&')) {
                val key = part.substringBefore('=', "").lowercase(Locale.ROOT)
                if (key == "code" || key == "kod" || key == "eslesme") {
                    toGroupCode(part.substringAfter('=', ""))?.let { return it }
                }
            }
            val path = uri.path.orEmpty().trimEnd('/')
            val last = path.substringAfterLast('/')
            toGroupCode(last)?.let { return it }
        } catch (_: Exception) {
            // Bağlantı olarak çözümlenemedi; aşağıdaki düz metin denemesi yapılır.
        }
    }

    return toGroupCode(text)
}
