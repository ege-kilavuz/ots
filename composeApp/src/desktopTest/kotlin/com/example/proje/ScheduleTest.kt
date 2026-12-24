package com.example.proje

import com.example.proje.data.ScheduleStore
import com.example.proje.model.LessonSlot
import com.example.proje.model.kMaxLessonPeriod
import com.example.proje.platform.AppPaths
import com.example.proje.service.autoDueDateForSubject
import com.example.proje.service.lessonDaysLabel
import com.example.proje.service.nextLessonDate
import com.example.proje.service.normalizeLessonSubject
import com.example.proje.service.parseQuickAdd
import com.example.proje.service.resolveQuickAddDueDate
import com.example.proje.service.slotsForDay
import com.example.proje.service.slotsForSubject
import com.example.proje.service.validateLessonSlot
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleTest {
    private val monday = LocalDate.of(2026, 12, 21) // Pazartesi
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)
    private val thursday = monday.plusDays(3)

    private val slots = listOf(
        LessonSlot("m1", dayOfWeek = 1, period = 1, subject = "Matematik", room = "A-101"),
        LessonSlot("m2", dayOfWeek = 3, period = 3, subject = "Matematik"),
        LessonSlot("f1", dayOfWeek = 2, period = 2, subject = "Fizik"),
        LessonSlot("t1", dayOfWeek = 5, period = 5, subject = "Türkçe", room = "B-2"),
    )

    @Test
    fun normalizationAndSubjectMatchingIgnoreTurkishCase() {
        assertEquals("matematik", normalizeLessonSubject("  MATEMATİK "))
        assertEquals("türkçe", normalizeLessonSubject("TÜRKÇE"))
        assertEquals("fen bilimleri", normalizeLessonSubject("Fen   Bilimleri"))

        val math = slotsForSubject(slots, "MATEMATİK")
        assertEquals(listOf("m1", "m2"), math.map { it.id })
        assertEquals(listOf("f1"), slotsForSubject(slots, "fizik").map { it.id })
        assertTrue(slotsForSubject(slots, "Kimya").isEmpty())
        assertTrue(slotsForSubject(slots, "  ").isEmpty())
        assertEquals("Pazartesi, Çarşamba", lessonDaysLabel(slots, "matematik"))
        assertEquals("", lessonDaysLabel(slots, "Kimya"))
    }

    @Test
    fun slotsForDaySortsByPeriod() {
        val day1 = slotsForDay(
            slots + LessonSlot("m0", dayOfWeek = 1, period = 4, subject = "Kimya"),
            dayOfWeek = 1,
        )
        assertEquals(listOf(1, 4), day1.map { it.period })
        assertTrue(slotsForDay(slots, dayOfWeek = 7).isEmpty())
    }

    @Test
    fun conflictAndValidationRules() {
        val candidate = LessonSlot("x", dayOfWeek = 2, period = 2, subject = "Kimya")
        val conflict = validateLessonSlot(slots, candidate)
        assertNotNull(conflict)
        assertTrue(conflict.contains("Fizik"))

        // Aynı kaydı düzenlemek (kendi kimliğiyle) çakışma sayılmaz.
        assertNull(validateLessonSlot(slots, slots[2].copy(subject = "Fizik"), ignoreId = "f1"))
        assertNull(validateLessonSlot(slots, LessonSlot("y", dayOfWeek = 2, period = 2, subject = "Fizik"), ignoreId = "f1"))

        assertNotNull(validateLessonSlot(slots, LessonSlot("e", dayOfWeek = 1, period = 2, subject = "   ")))
        assertNotNull(validateLessonSlot(slots, LessonSlot("e", dayOfWeek = 0, period = 2, subject = "Kimya")))
        assertNotNull(validateLessonSlot(slots, LessonSlot("e", dayOfWeek = 1, period = kMaxLessonPeriod + 1, subject = "Kimya")))
        assertNotNull(validateLessonSlot(slots, LessonSlot("e", dayOfWeek = 6, period = 1, subject = "A".repeat(61))))
        assertNull(validateLessonSlot(slots, LessonSlot("e", dayOfWeek = 6, period = 1, subject = "Kimya", room = "Lab")))
        // Aynı ders farklı saatte olabilir.
        assertNull(validateLessonSlot(slots, LessonSlot("e", dayOfWeek = 2, period = 3, subject = "Fizik")))
    }

    @Test
    fun nextLessonDatePicksNextOccurrenceAfterToday() {
        // Pazartesi günü Matematik var ama teslim tarihi bir sonraki derse (Çarşamba) verilir.
        assertEquals(wednesday, nextLessonDate(slots, "Matematik", monday))
        assertEquals(monday, nextLessonDate(slots, "Matematik", monday, inclusive = true))
        assertEquals(wednesday, nextLessonDate(slots, "Matematik", tuesday))
        // Çarşamba günü ders var; sonraki ders bir sonraki Pazartesi.
        assertEquals(monday.plusDays(7), nextLessonDate(slots, "Matematik", wednesday))
        assertEquals(wednesday, nextLessonDate(slots, "Matematik", wednesday, inclusive = true))
        assertEquals(tuesday, nextLessonDate(slots, "Fizik", monday))
        assertEquals(monday.plusDays(4), nextLessonDate(slots, "Türkçe", monday))
        // Pazar günü Matematik yok; sonraki Pazartesi.
        assertEquals(monday.plusDays(7), nextLessonDate(slots, "Matematik", monday.plusDays(6)))
        assertNull(nextLessonDate(slots, "Kimya", monday))
        assertNull(nextLessonDate(slots, "", monday))
        assertNull(nextLessonDate(emptyList(), "Matematik", monday))
    }

    @Test
    fun autoDueDateRespectsPreferredDayFromCalendar() {
        assertEquals(wednesday, autoDueDateForSubject(slots, "Matematik", monday))
        // Takvimden bugün seçilmişse yine sonraki ders.
        assertEquals(wednesday, autoDueDateForSubject(slots, "Matematik", monday, preferredDate = monday))
        // Takvimden ileri bir Matematik günü seçilmişse o günün kendisi.
        assertEquals(wednesday, autoDueDateForSubject(slots, "Matematik", monday, preferredDate = wednesday))
        // Takvimden ileri ama ders günü olmayan bir gün seçilmişse sonraki ders günü.
        assertEquals(monday.plusDays(7), autoDueDateForSubject(slots, "Matematik", monday, preferredDate = thursday))
        assertEquals(tuesday, autoDueDateForSubject(slots, "Fizik", monday, preferredDate = monday))
        assertNull(autoDueDateForSubject(slots, "Kimya", monday))
    }

    @Test
    fun quickAddWithoutExplicitDateUsesNextLessonDay() {
        val math = parseQuickAdd("Matematik 25 sayfa", tuesday)
        assertNotNull(math)
        assertEquals("Matematik", math.subject)
        assertEquals(wednesday, resolveQuickAddDueDate(math, tuesday, slots))

        // Açık tarih verildiyse ders programı tarihi değiştirmez.
        val explicit = parseQuickAdd("Fizik deney raporu cuma", tuesday)
        assertNotNull(explicit)
        assertTrue(explicit.hasExplicitDate)
        assertEquals(monday.plusDays(4), resolveQuickAddDueDate(explicit, tuesday, slots))

        // Programda olmayan ders / Genel: bugün kalır.
        val generic = parseQuickAdd("ödev", tuesday)
        assertNotNull(generic)
        assertEquals("Genel", generic.subject)
        assertEquals(tuesday, resolveQuickAddDueDate(generic, tuesday, slots))
        val kimya = parseQuickAdd("Kimya test", tuesday)
        assertNotNull(kimya)
        assertEquals(tuesday, resolveQuickAddDueDate(kimya, tuesday, slots))

        // "3 gün sonra" açık tarih sayılır; program yine değiştirmez.
        val soon = parseQuickAdd("Matematik 3 gün sonra", tuesday)
        assertNotNull(soon)
        assertEquals(monday.plusDays(4), resolveQuickAddDueDate(soon, tuesday, slots))
    }

    @Test
    fun storePersistsLoadsAndValidatesSlots() {
        val dir = Files.createTempDirectory("ots-schedule-test").toFile()
        AppPaths.setRoot(dir)
        ScheduleStore.instance.resetForTests()
        ScheduleStore.instance.load()
        assertTrue(ScheduleStore.instance.isEmpty)

        assertNull(ScheduleStore.instance.add(LessonSlot("a", dayOfWeek = 3, period = 2, subject = "Matematik")))
        assertNull(ScheduleStore.instance.add(LessonSlot("b", dayOfWeek = 1, period = 4, subject = "Matematik", room = "A-1")))
        assertNull(ScheduleStore.instance.add(LessonSlot("c", dayOfWeek = 1, period = 1, subject = "Fizik")))
        // Çakışma ve boş ders adı reddedilir, liste değişmez.
        assertNotNull(ScheduleStore.instance.add(LessonSlot("d", dayOfWeek = 3, period = 2, subject = "Kimya")))
        assertNotNull(ScheduleStore.instance.add(LessonSlot("d", dayOfWeek = 5, period = 2, subject = "  ")))
        assertEquals(3, ScheduleStore.instance.all.size)

        // Sıralama: gün, saat.
        assertEquals(listOf("c", "b", "a"), ScheduleStore.instance.all.map { it.id })
        assertEquals(listOf("c", "b"), ScheduleStore.instance.forDay(1).map { it.id })
        assertEquals(listOf("Fizik", "Matematik"), ScheduleStore.instance.subjects())

        // Güncelleme: kendi saatiyle çakışmaz, başka kaydın saatiyle çakışır.
        assertNull(ScheduleStore.instance.update(LessonSlot("a", dayOfWeek = 3, period = 2, subject = "Matematik", room = "B-3")))
        assertEquals("B-3", ScheduleStore.instance.all.first { it.id == "a" }.room)
        assertNotNull(ScheduleStore.instance.update(LessonSlot("a", dayOfWeek = 1, period = 1, subject = "Matematik")))
        assertNotNull(ScheduleStore.instance.update(LessonSlot("yok", dayOfWeek = 6, period = 1, subject = "Kimya")))

        // Önerilen tarih depo üzerinden: Pazartesi günü (21 Aralık) Matematik → Çarşamba.
        assertEquals(wednesday, ScheduleStore.instance.suggestedDueDate("Matematik", monday))
        assertEquals(wednesday, ScheduleStore.instance.nextLessonDateFor("matematik", tuesday))

        // Silme ve kalıcılık.
        ScheduleStore.instance.remove("b")
        assertEquals(2, ScheduleStore.instance.all.size)
        ScheduleStore.instance.resetForTests()
        ScheduleStore.instance.load()
        assertEquals(setOf("a", "c"), ScheduleStore.instance.all.map { it.id }.toSet())

        // Bozuk/mükerrer kayıtlar atlanır.
        ScheduleStore.instance.remove("a")
        ScheduleStore.instance.remove("c")
        val file = java.io.File(dir, "schedule.json")
        file.writeText(
            """
            {"version":1,"slots":[
              {"id":"x","day":2,"period":1,"subject":"Kimya"},
              {"id":"y","day":2,"period":1,"subject":"Fizik"},
              {"id":"z","day":9,"period":1,"subject":"Geçersiz gün"},
              {"id":"w","day":4,"period":1,"subject":""},
              {"day":5,"period":7,"subject":"Biyoloji","room":"Lab"}
            ]}
            """.trimIndent(),
            Charsets.UTF_8,
        )
        ScheduleStore.instance.resetForTests()
        ScheduleStore.instance.load()
        assertEquals(2, ScheduleStore.instance.all.size)
        assertEquals("Kimya", ScheduleStore.instance.forDay(2).single().subject)
        assertEquals("Biyoloji", ScheduleStore.instance.forDay(5).single().subject)

        ScheduleStore.instance.clear()
        assertTrue(ScheduleStore.instance.isEmpty)
    }
}
