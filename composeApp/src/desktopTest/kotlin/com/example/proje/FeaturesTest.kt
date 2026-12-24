package com.example.proje

import com.example.proje.util.*

import com.example.proje.data.AccentPalette
import com.example.proje.model.Homework
import com.example.proje.model.HomeworkComment
import com.example.proje.model.Priority
import com.example.proje.model.Subtask
import com.example.proje.service.buildStatsInsights
import com.example.proje.service.buildStudyPlan
import com.example.proje.service.computeStats
import com.example.proje.service.parseQuickAdd
import com.example.proje.ui.greetingText
import com.example.proje.util.buildCalendarIcs
import com.example.proje.util.buildHomeworkIcs
import com.example.proje.util.buildHomeworkShareText
import com.example.proje.util.buildWeeklyListText
import com.example.proje.util.buildWeeklyPrintableHtml
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeaturesTest {
    private val base = LocalDate.of(2026, 12, 22) // Salı

    @Test
    fun quickAddParsesRelativeDateSubjectAndTime() {
        val result = parseQuickAdd("Matematik 25 sayfa yarın 19:30", base)
        assertNotNull(result)
        assertEquals("Matematik", result.subject)
        assertEquals(LocalDate.of(2026, 12, 23), result.dueDate)
        assertEquals(19, result.hour)
        assertEquals(30, result.minute)
        assertEquals("25 sayfa", result.title)
        assertTrue(result.title.contains("25 sayfa"))
        assertTrue(result.hasExplicitDate)
    }

    @Test
    fun quickAddParsesIsoNamedAndNumericDates() {
        val iso = parseQuickAdd("Fizik deney raporu 2027-01-05 saat 09.15", base)
        assertNotNull(iso)
        assertEquals("Fizik", iso.subject)
        assertEquals(LocalDate.of(2027, 1, 5), iso.dueDate)
        assertEquals(9, iso.hour)
        assertEquals(15, iso.minute)
        assertEquals("deney raporu", iso.title)

        val named = parseQuickAdd("Türkçe kompozisyon 25 Aralık", base)
        assertNotNull(named)
        assertEquals("Türkçe", named.subject)
        assertEquals(LocalDate.of(2026, 12, 25), named.dueDate)
        assertEquals("kompozisyon", named.title)

        val numeric = parseQuickAdd("Kimya özet 3.1", base)
        assertNotNull(numeric)
        assertEquals("Kimya", numeric.subject)
        assertEquals(LocalDate.of(2026, 1, 3), numeric.dueDate)
        assertEquals("özet", numeric.title)
    }

    @Test
    fun quickAddParsesWeekdayAndEmptyInput() {
        val cuma = parseQuickAdd("İngilizce kelime çalışması cuma", base)
        assertNotNull(cuma)
        assertEquals("İngilizce", cuma.subject)
        assertEquals(LocalDate.of(2026, 12, 25), cuma.dueDate)
        assertEquals("kelime çalışması", cuma.title)
        assertNull(parseQuickAdd("   ", base))

        val onlySubject = parseQuickAdd("Matematik", base)
        assertNotNull(onlySubject)
        assertEquals("Matematik", onlySubject.subject)
        assertEquals("Matematik ödevi", onlySubject.title)

        // Karşılama ekranındaki öneri: "Tarih özet çıkar 3 gün sonra"
        val soon = parseQuickAdd("Tarih özet çıkar 3 gün sonra", base)
        assertNotNull(soon)
        assertEquals("Tarih", soon.subject)
        assertEquals(base.plusDays(3), soon.dueDate)
        assertEquals("özet çıkar", soon.title)
        assertTrue(soon.hasExplicitDate)

        val weeks = parseQuickAdd("Fizik proje 2 hafta sonra", base)
        assertNotNull(weeks)
        assertEquals("Fizik", weeks.subject)
        assertEquals(base.plusDays(14), weeks.dueDate)
        assertEquals("proje", weeks.title)
    }

    @Test
    fun homeworkNewFieldsRoundTrip() {
        val hw = Homework(
            id = "h2",
            title = "Proje ödevi",
            subject = "Bilişim",
            dueDate = base,
            priority = Priority.HIGH,
            subtasks = listOf(Subtask("s1", "Araştırma", true), Subtask("s2", "Sunum", false)),
            claimedBy = "Ali",
            completedBy = listOf("Ayşe"),
            comments = listOf(HomeworkComment("c1", "Ali", "Ben yaparım", Instant.parse("2026-12-22T10:00:00Z"))),
        )
        val copy = Homework.fromJson(hw.toJson())
        assertEquals(Priority.HIGH, copy.priority)
        assertEquals(2, copy.subtasks.size)
        assertEquals(1, copy.doneSubtaskCount)
        assertEquals(0.5f, copy.subtaskProgress)
        assertEquals("Ali", copy.claimedBy)
        assertEquals(listOf("Ayşe"), copy.completedBy)
        assertEquals("Ben yaparım", copy.comments.single().text)

        val sync = hw.toSyncJson()
        val remote = Homework(
            id = "h2",
            title = "Güncel proje",
            subject = "Bilişim",
            dueDate = base,
            priority = Priority.LOW,
            subtasks = listOf(Subtask("s1", "Araştırma", true)),
            claimedBy = "Veli",
            completedBy = listOf("Ali"),
            comments = listOf(HomeworkComment("c2", "Veli", "Tamam", Instant.parse("2026-12-22T11:00:00Z"))),
            updatedAt = Instant.parse("2026-12-22T11:00:00Z"),
        ).toSyncJson()
        assertNotNull(sync["comments"])
        hw.applySyncJson(remote)
        assertEquals("Güncel proje", hw.title)
        assertEquals(Priority.LOW, hw.priority)
        assertEquals("Veli", hw.claimedBy)
        assertEquals("Tamam", hw.comments.single().text)
        assertFalse(hw.isDone)
    }

    @Test
    fun oldJsonWithoutNewFieldsUsesDefaults() {
        val hw = Homework.fromJson(
            buildJsonObject {
                put("id", "old")
                put("title", "Eski")
                put("dueDate", "2026-12-20")
            },
        )
        assertEquals(Priority.MEDIUM, hw.priority)
        assertTrue(hw.subtasks.isEmpty())
        assertTrue(hw.comments.isEmpty())
        assertEquals("", hw.claimedBy)
    }

    @Test
    fun statsComputeCountsAndStreak() {
        val items = listOf(
            Homework("1", "Bugün done", "Matematik", base, isDone = true, completedAt = base.atTime(10, 0).atZone(kotlinx.datetime.TimeZone.currentSystemDefault())),
            Homework("2", "Dün done", "Fizik", base.minusDays(1), isDone = true, completedAt = base.minusDays(1).atTime(10, 0).atZone(kotlinx.datetime.TimeZone.currentSystemDefault())),
            Homework("3", "Bugün pending", "Matematik", base, priority = Priority.HIGH),
            Homework("4", "Overdue", "Kimya", base.minusDays(2)),
            Homework("5", "Yakında", "Fizik", base.plusDays(3), subtasks = listOf(Subtask("s", "adım"))),
        )
        val stats = computeStats(items, base)
        assertEquals(5, stats.total)
        assertEquals(3, stats.pending)
        assertEquals(1, stats.overdue)
        assertEquals(2, stats.completed)
        assertEquals(2, stats.streakDays)
        assertEquals(2, stats.weekCompleted)
        assertEquals(7, stats.last7Days.size)
        assertEquals(base, stats.last7Days.last().date)
        assertEquals(1, stats.last7Days.last().completed)
        val math = stats.bySubject.first { it.subject == "Matematik" }
        assertEquals(2, math.total)
        assertEquals(1, math.done)
        assertEquals(base to 1, stats.busiestUpcoming)
    }

    @Test
    fun studyPlanDistributesPendingByDueDateAndPriority() {
        val items = listOf(
            Homework("a", "Yakın", "Matematik", base, priority = Priority.LOW),
            Homework("b", "Acil", "Fizik", base, priority = Priority.HIGH),
            Homework("c", "Sonra", "Kimya", base.plusDays(5)),
            Homework("d", "Bitti", "Biyoloji", base, isDone = true),
            Homework("e", "Gecikmiş", "Tarih", base.minusDays(1)),
        )
        val plan = buildStudyPlan(items, base)
        assertEquals(7, plan.size)
        val allIds = plan.flatMap { it.items }.map { it.homeworkId }
        assertFalse(allIds.contains("d"))
        assertTrue(allIds.contains("e"))
        assertEquals("e", plan.first().items.first().homeworkId)
        assertEquals(base.plusDays(1), plan.first { day -> day.items.any { it.homeworkId == "c" } }.date)
        // Günlük en fazla 2 oturum kuralı (gecikmişler bugüne eklendiği için bugün 3 olabilir).
        for (day in plan.drop(1)) {
            assertTrue(day.items.size <= 2, "Gün başına en fazla 2 ödev olmalı")
        }
    }

    @Test
    fun icsAndShareTextOutputs() {
        val hw = Homework(
            id = "ics1",
            title = "Matematik, sayfa 45; test",
            subject = "Matematik",
            dueDate = base,
            note = "Detay\nikinci satır",
            subtasks = listOf(Subtask("s1", "Test çöz", true)),
        )
        val ics = buildHomeworkIcs(hw, Instant.parse("2026-12-22T08:00:00Z"))
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261222"))
        assertTrue(ics.contains("DTEND;VALUE=DATE:20261223"))
        assertTrue(ics.contains("Matematik\\, sayfa 45\\; test"))
        assertTrue(ics.contains("BEGIN:VALARM"))
        assertTrue(ics.endsWith("\r\n"))

        val calendar = buildCalendarIcs(listOf(hw, hw.copyWithTitle("Fizik")))
        assertEquals(2, Regex("BEGIN:VEVENT").findAll(calendar).count())

        val share = buildHomeworkShareText(hw)
        assertTrue(share.contains("Matematik, sayfa 45; test"))
        assertTrue(share.contains("☑ Test çöz"))

        val html = buildWeeklyPrintableHtml(listOf(hw), base)
        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue(html.contains("Matematik, sayfa 45; test"))
        assertTrue(html.contains("ÖTS – Haftalık Ödev Listesi"))

        val weekly = buildWeeklyListText(
            listOf(hw, Homework("p", "Fizik ödevi", "Fizik", base.plusDays(1), priority = Priority.HIGH)),
            base,
        )
        assertTrue(weekly.contains("[Fizik] Fizik ödevi (öncelikli)"))
        assertTrue(weekly.contains("Matematik, sayfa 45; test"))
    }

    @Test
    fun accentPaletteKeysAreUniqueAndUnknownFallsBackToViolet() {
        assertEquals(AccentPalette.entries.size, AccentPalette.entries.map { it.key }.distinct().size)
        assertEquals(AccentPalette.OCEAN, AccentPalette.fromKey("ocean"))
        assertEquals(AccentPalette.entries.size, AccentPalette.entries.map { it.label }.distinct().size)
        assertEquals(AccentPalette.VIOLET, AccentPalette.fromKey("bilinmeyen"))
        assertEquals(AccentPalette.VIOLET, AccentPalette.fromKey(null))
    }

    @Test
    fun greetingChangesByTimeOfDayAndUsesDisplayName() {
        assertEquals("Günaydın 👋", greetingText(8, ""))
        assertEquals("İyi günler, Ege 👋", greetingText(14, "Ege"))
        assertEquals("İyi akşamlar, Ali 👋", greetingText(21, "Ali"))
    }

    @Test
    fun statsInsightsPickTopSubjectBestDayAndOverdueReminder() {
        val zone = kotlinx.datetime.TimeZone.currentSystemDefault()
        val items = listOf(
            Homework("1", "Bugün done", "Matematik", base, isDone = true, completedAt = base.atTime(10, 0).atZone(zone)),
            Homework("2", "Dün done", "Fizik", base.minusDays(1), isDone = true, completedAt = base.minusDays(1).atTime(10, 0).atZone(zone)),
            Homework("3", "Bugün pending", "Matematik", base, priority = Priority.HIGH),
            Homework("4", "Gecikmiş", "Kimya", base.minusDays(2)),
        )
        val insights = buildStatsInsights(computeStats(items, base), base)
        assertEquals(3, insights.size)
        assertEquals("En çok bekleyen ders", insights[0].title)
        assertTrue(insights[0].detail.contains("Matematik"))
        assertEquals("Bu hafta en verimli günün", insights[1].title)
        assertTrue(insights[1].detail.contains("Bugün"))
        assertEquals("Gecikmişleri öne al", insights[2].title)
        assertTrue(insights[2].detail.contains("1 gecikmiş ödev"))
    }

    @Test
    fun statsInsightsCelebrateDailyTempoAndReturnEmptyWithoutData() {
        assertTrue(buildStatsInsights(computeStats(emptyList(), base), base).isEmpty())

        val zone = kotlinx.datetime.TimeZone.currentSystemDefault()
        val items = listOf(
            Homework("1", "Bugün done", "Matematik", base, isDone = true, completedAt = base.atTime(10, 0).atZone(zone)),
            Homework("2", "Dün done", "Matematik", base.minusDays(1), isDone = true, completedAt = base.minusDays(1).atTime(10, 0).atZone(zone)),
        )
        val insights = buildStatsInsights(computeStats(items, base), base)
        val tempo = insights.firstOrNull { it.title == "Bugünkü tempo" }
        assertNotNull(tempo)
        assertTrue(tempo.detail.contains("2 günlük seri"))
    }
}

private fun Homework.copyWithTitle(title: String): Homework = Homework(
    id = id,
    title = title,
    subject = subject,
    dueDate = dueDate,
)
