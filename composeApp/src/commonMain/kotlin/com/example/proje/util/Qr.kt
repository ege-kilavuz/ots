package com.example.proje.util

import qrcode.raw.ErrorCorrectionLevel
import qrcode.raw.QRCodeProcessor

/** Eşleşme daveti QR kodlarının taşıdığı adres öneki. */
const val kGroupQrPrefix = "ots://eslesme/"

/** QR kodunun modül matrisi (`true` = koyu modül). Matris sessiz bölge (quiet zone) içermez. */
class QrMatrix(val size: Int, private val modules: BooleanArray) {
    fun isDark(x: Int, y: Int): Boolean = modules[y * size + x]
}

/** Eşleşme kodu için QR içeriğini üretir (örn. `ots://eslesme/K7M2QX`). */
fun buildGroupQrPayload(code: String): String =
    kGroupQrPrefix + code.trim().uppercase()

/** Arkadaşla paylaşılacak davet metni. */
fun groupInviteText(code: String): String {
    val clean = code.trim().uppercase()
    return "ÖTS'de eşleşme grubuma katıl! Eşleşme kodu: $clean " +
        "(Eşleşme sekmesi → \"QR ile katıl\" ile QR'i okut ya da kodu yaz)."
}

/**
 * Verilen metni QR matrisine çevirir. Metin boşsa ya da kodlanamazsa null döner.
 * Matris, QR standardına uygun en küçük boyutta üretilir (M hata düzeltme seviyesi).
 */
fun generateQrMatrix(text: String): QrMatrix? {
    val content = text.trim()
    if (content.isEmpty()) return null
    return try {
        val raw = QRCodeProcessor(content, ErrorCorrectionLevel.MEDIUM).encode()
        val size = raw.size
        if (size <= 0) return null
        val modules = BooleanArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                modules[y * size + x] = raw[y][x].dark
            }
        }
        QrMatrix(size, modules)
    } catch (e: Exception) {
        println("ÖTS: QR kodu üretilemedi: $e")
        null
    }
}

private val kGroupCodePattern = Regex("^[A-Z2-9]{6}$")

private fun toGroupCode(raw: String): String? {
    val compact = raw.trim()
        .uppercase()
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

    val lower = text.lowercase()
    if (lower.startsWith(kGroupQrPrefix)) {
        return toGroupCode(text.substring(kGroupQrPrefix.length))
    }

    // Bağlantı biçimi: sorgu parametresindeki "code" ya da son yol parçası.
    if (text.contains("://")) {
        try {
            val withoutScheme = text.substringAfter("://")
            val hashless = withoutScheme.substringBefore('#')
            val queryStart = hashless.indexOf('?')
            val query = if (queryStart >= 0) hashless.substring(queryStart + 1) else ""
            val pathPart = if (queryStart >= 0) hashless.substring(0, queryStart) else hashless
            for (part in query.split('&')) {
                val key = part.substringBefore('=', "").lowercase()
                if (key == "code" || key == "kod" || key == "eslesme") {
                    toGroupCode(part.substringAfter('=', ""))?.let { return it }
                }
            }
            val path = pathPart.substringAfter('/', "").trimEnd('/')
            val last = path.substringAfterLast('/')
            toGroupCode(last)?.let { return it }
        } catch (_: Exception) {
            // Bağlantı olarak çözümlenemedi; aşağıdaki düz metin denemesi yapılır.
        }
    }

    return toGroupCode(text)
}
