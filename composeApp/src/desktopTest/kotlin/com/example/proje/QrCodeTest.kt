package com.example.proje

import com.example.proje.util.buildGroupQrPayload
import com.example.proje.util.generateQrMatrix
import com.example.proje.util.groupInviteText
import com.example.proje.util.kGroupQrPrefix
import com.example.proje.util.parseGroupCodeFromQr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrCodeTest {
    @Test
    fun payloadContainsCodeAndRoundTripsThroughParser() {
        val payload = buildGroupQrPayload("k7m2qx")
        assertEquals(kGroupQrPrefix + "K7M2QX", payload)
        assertEquals("K7M2QX", parseGroupCodeFromQr(payload))
    }

    @Test
    fun parserAcceptsPlainCodesLinksAndRejectsInvalidInput() {
        assertEquals("K7M2QX", parseGroupCodeFromQr("K7M2QX"))
        assertEquals("K7M2QX", parseGroupCodeFromQr(" k7m2qx "))
        assertEquals("K7M2QX", parseGroupCodeFromQr("k7m 2qx"))
        assertEquals("K7M2QX", parseGroupCodeFromQr("k7m-2qx"))
        assertEquals("K7M2QX", parseGroupCodeFromQr("ots://join/K7M2QX"))
        assertEquals("K7M2QX", parseGroupCodeFromQr("https://ots.example/join/K7M2QX"))
        assertEquals("K7M2QX", parseGroupCodeFromQr("https://ots.example/katil?code=K7M2QX"))
        assertEquals("K7M2QX", parseGroupCodeFromQr("https://ots.example/katil?kod=k7m2qx&x=1"))

        assertNull(parseGroupCodeFromQr(""))
        assertNull(parseGroupCodeFromQr("   "))
        assertNull(parseGroupCodeFromQr("K7M2Q"))
        assertNull(parseGroupCodeFromQr("K7M2QXX"))
        assertNull(parseGroupCodeFromQr("K7M0QX")) // 0 QR kodlarında kullanılmaz
        assertNull(parseGroupCodeFromQr("K7M1QX")) // 1 kullanılmaz
        assertNull(parseGroupCodeFromQr("https://example.com/"))
        assertNull(parseGroupCodeFromQr("merhaba dünya"))
    }

    @Test
    fun qrMatrixIsGeneratedDeterministically() {
        val payload = buildGroupQrPayload("K7M2QX")
        val first = generateQrMatrix(payload)
        val second = generateQrMatrix(payload)
        assertNotNull(first)
        assertNotNull(second)
        assertTrue(first.size >= 21)
        assertEquals(first.size, second.size)
        var dark = 0
        for (y in 0 until first.size) {
            for (x in 0 until first.size) {
                val d = first.isDark(x, y)
                assertEquals(d, second.isDark(x, y))
                if (d) dark++
            }
        }
        assertTrue(dark > first.size * first.size / 5, "QR matrisi beklenenden az koyu modül içeriyor")
        // Sol üstteki 7x7 bulucu desenin köşeleri koyu, iç çerçevesi açık olmalı.
        assertTrue(first.isDark(0, 0))
        assertTrue(first.isDark(6, 0))
        assertTrue(first.isDark(0, 6))
        assertTrue(first.isDark(6, 6))
        assertTrue(!first.isDark(1, 1))
        assertTrue(!first.isDark(5, 5))

        assertNull(generateQrMatrix("   "))
    }

    @Test
    fun inviteTextIncludesCodeAndInstructions() {
        val text = groupInviteText(" k7m2qx ")
        assertTrue(text.contains("K7M2QX"))
        assertTrue(text.contains("QR"))
    }
}
