package com.example.proje.util

private const val kBase64Table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

/** Ham baytları standart (URL güvenli olmayan) Base64 metnine çevirir. */
fun base64Encode(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    val out = StringBuilder((bytes.size + 2) / 3 * 4)
    var i = 0
    while (i < bytes.size) {
        val b0 = bytes[i].toInt() and 0xFF
        val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
        val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
        val triple = (b0 shl 16) or (b1 shl 8) or b2
        out.append(kBase64Table[(triple ushr 18) and 0x3F])
        out.append(kBase64Table[(triple ushr 12) and 0x3F])
        out.append(if (i + 1 < bytes.size) kBase64Table[(triple ushr 6) and 0x3F] else '=')
        out.append(if (i + 2 < bytes.size) kBase64Table[triple and 0x3F] else '=')
        i += 3
    }
    return out.toString()
}

/** Standart Base64 metnini ham baytlara çevirir; geçersiz karakterleri atlar. */
fun base64Decode(text: String): ByteArray {
    if (text.isEmpty()) return ByteArray(0)
    val values = IntArray(128) { -1 }
    for (i in kBase64Table.indices) values[kBase64Table[i].code] = i
    val out = ArrayList<Byte>(text.length * 3 / 4)
    var buffer = 0
    var bits = 0
    for (ch in text) {
        if (ch == '=') break
        val code = ch.code
        if (code >= 128) continue
        val value = values[code]
        if (value < 0) continue
        buffer = (buffer shl 6) or value
        bits += 6
        if (bits >= 8) {
            bits -= 8
            out.add(((buffer ushr bits) and 0xFF).toByte())
        }
    }
    return out.toByteArray()
}
