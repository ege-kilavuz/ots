package com.example.proje

import com.example.proje.util.*
import com.example.proje.util.dateKey
import com.example.proje.util.parseDateKey
import com.example.proje.util.relativeDueLabel
import com.example.proje.util.today
import kotlin.test.Test
import kotlin.test.assertEquals

class DatesTest {
    @Test
    fun dateKeyRoundTrip() {
        val date = today()
        assertEquals(date, parseDateKey(dateKey(date)))
    }

    @Test
    fun relativeDueLabels() {
        val now = today()
        assertEquals("Tamamlandı", relativeDueLabel(now, isDone = true))
        assertEquals("Bugün teslim", relativeDueLabel(now))
        assertEquals("Yarın teslim", relativeDueLabel(now.plusDays(1)))
        assertEquals("1 hafta kaldı", relativeDueLabel(now.plusDays(7)))
        assertEquals("1 gün gecikti", relativeDueLabel(now.minusDays(1)))
        assertEquals("3 gün gecikti", relativeDueLabel(now.minusDays(3)))
    }
}
