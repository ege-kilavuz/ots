package com.example.proje

import com.example.proje.util.*

import com.example.proje.data.ScheduleStore
import com.example.proje.model.LessonSlot
import com.example.proje.model.kMaxLessonPeriod
import com.example.proje.platform.AppPaths
import com.example.proje.service.LessonDueSuggestionKind
import com.example.proje.service.autoDueDateForSubject
import com.example.proje.service.groupLessonSlots
import com.example.proje.service.lessonDaysLabel
import com.example.proje.service.lessonDueSuggestions
import com.example.proje.service.mergeGroupItems
import com.example.proje.service.nextLessonDate
import com.example.proje.service.normalizeLessonSubject
import com.example.proje.service.parseQuickAdd
import com.example.proje.service.resolveQuickAddDueDate
import com.example.proje.service.sameLessonDayNextWeek
import com.example.proje.service.slotsForDay
import com.example.proje.service.slotsForSubject
import com.example.proje.service.validateLessonSlot
import com.example.proje.util.isoMillis
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.file.Files
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        AppPaths.setRoot(dir.absolutePath)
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

    @Test
    fun addManyAddsBlockPeriodsAtomicallyAndAllowsSameSubjectAtMultiplePeriods() {
        val dir = Files.createTempDirectory("ots-schedule-block").toFile()
        AppPaths.setRoot(dir.absolutePath)
        ScheduleStore.instance.resetForTests()
        ScheduleStore.instance.load()

        // Aynı ders Pazartesi 1., 2. ve 3. saatte tek seferde eklenir (blok ders).
        val block = listOf(
            LessonSlot("p1", dayOfWeek = 1, period = 1, subject = "Matematik", room = "A-101"),
            LessonSlot("p2", dayOfWeek = 1, period = 2, subject = "Matematik", room = "A-101"),
            LessonSlot("p3", dayOfWeek = 1, period = 3, subject = "Matematik", room = "A-101"),
        )
        assertNull(ScheduleStore.instance.addMany(block))
        assertEquals(listOf(1, 2, 3), ScheduleStore.instance.forDay(1).map { it.period })
        assertTrue(ScheduleStore.instance.all.all { it.updatedAt > Instant.fromEpochMilliseconds(0) })

        // Aynı ders başka bir güne de eklenebilir.
        assertNull(ScheduleStore.instance.add(LessonSlot("p4", dayOfWeek = 3, period = 1, subject = "Matematik")))
        assertEquals("Pazartesi, Çarşamba", lessonDaysLabel(ScheduleStore.instance.all, "Matematik"))
        // Aynı gün içinde birden fazla saatte olsa da sonraki ders günü Çarşamba'dır.
        assertEquals(wednesday, ScheduleStore.instance.suggestedDueDate("Matematik", monday))

        // Bir tanesi bile çakışırsa hiçbiri eklenmez.
        val conflicting = listOf(
            LessonSlot("q1", dayOfWeek = 1, period = 4, subject = "Fizik"),
            LessonSlot("q2", dayOfWeek = 1, period = 5, subject = "Kimya"),
            LessonSlot("q3", dayOfWeek = 1, period = 2, subject = "Biyoloji"), // 2. saat Matematik dolu
        )
        val error = ScheduleStore.instance.addMany(conflicting)
        assertNotNull(error)
        assertTrue(error.contains("Matematik"))
        assertEquals(4, ScheduleStore.instance.all.size)
        assertTrue(ScheduleStore.instance.forDay(1).none { it.subject == "Fizik" || it.subject == "Kimya" })

        // Saat dolu olsa bile aynı dersin farklı saati eklenebilir.
        assertNull(ScheduleStore.instance.add(LessonSlot("p5", dayOfWeek = 1, period = 5, subject = "Matematik")))
        assertEquals(5, ScheduleStore.instance.all.size)
    }

    @Test
    fun groupScheduleMergePicksNewestAndHonoursTombstones() {
        val base = Instant.parse("2026-12-24T09:00:00Z")
        // Yerel kayıtlar: "a" yerelde daha yeni, "b" sunucuda daha yeni, "d" yerelde var ama sunucuda silinmiş.
        val localItems = listOf(
            LessonSlot("a", dayOfWeek = 1, period = 1, subject = "Matematik", room = "Yeni", updatedAt = base.plusSeconds(120)).toJson(),
            LessonSlot("b", dayOfWeek = 2, period = 2, subject = "Fizik", updatedAt = base).toJson(),
            LessonSlot("d", dayOfWeek = 4, period = 1, subject = "Tarih", updatedAt = base).toJson(),
        )
        // Sunucu kayıtları: "a" eski, "b" yeni, "c" yeni ders, "d" silme kaydı.
        val remoteItems = listOf(
            LessonSlot("a", dayOfWeek = 1, period = 1, subject = "Matematik", room = "Eski", updatedAt = base).toJson(),
            LessonSlot("b", dayOfWeek = 2, period = 2, subject = "Fizik", updatedAt = base.plusSeconds(60)).toJson(),
            LessonSlot("c", dayOfWeek = 5, period = 3, subject = "Kimya", updatedAt = base).toJson(),
            buildJsonObject {
                put("id", "d")
                put("deleted", true)
                put("updatedAt", isoMillis(base.plusSeconds(30)))
            },
        )
        val result = mergeGroupItems(localItems = localItems, remoteItems = remoteItems, localTombstones = emptyMap())

        // a yerelde daha yeni: güncellenmemeli, sunucuya yerel sürüm yazılmalı.
        assertTrue(result.toUpdate.none { it.stringOrNull("id") == "a" })
        // b sunucuda daha yeni: güncellenmeli.
        assertEquals(listOf("b"), result.toUpdate.map { it.stringOrNull("id") })
        // c sadece sunucuda: eklenmeli.
        assertEquals(listOf("c"), result.toAdd.map { it.stringOrNull("id") })
        // d silinmeli ve silme kaydı tutulmalı.
        assertEquals(listOf("d"), result.toDeleteIds)
        assertTrue(result.tombstones.containsKey("d"))
        // Sunucu listesi birleşik listeyle aynı değil, yazma gerekli.
        assertTrue(result.pushNeeded)
        // Sunucuya yazılacak listede a'nın yerel ("Yeni") sürümü ve b'nin yeni sürümü bulunur.
        val pushedA = result.toPush.first { it.stringOrNull("id") == "a" }
        assertEquals("Yeni", pushedA.stringOrNull("room"))
        assertTrue(result.toPush.any { it.stringOrNull("id") == "d" && it.stringOrNull("deleted") == null && it["deleted"].toString() == "true" })
    }

    @Test
    fun scheduleStoreAppliesGroupSyncAndPersistsTombstones() {
        val dir = Files.createTempDirectory("ots-schedule-sync").toFile()
        AppPaths.setRoot(dir.absolutePath)
        ScheduleStore.instance.resetForTests()
        ScheduleStore.instance.load()

        val t0 = Instant.parse("2026-12-24T09:00:00Z")
        ScheduleStore.instance.addMany(
            listOf(
                LessonSlot("a", dayOfWeek = 1, period = 1, subject = "Matematik"),
                LessonSlot("b", dayOfWeek = 2, period = 2, subject = "Fizik"),
            ),
        )
        ScheduleStore.instance.remove("b")
        assertTrue(ScheduleStore.instance.syncTombstones.containsKey("b"))

        // Sunucudan: a güncellenir, c eklenir, b zaten silinmiş kalır (silme kaydı sunucuda da olur).
        ScheduleStore.instance.applySyncMerge(
            add = listOf(LessonSlot("c", dayOfWeek = 5, period = 3, subject = "Kimya", updatedAt = t0).toJson()),
            update = listOf(LessonSlot("a", dayOfWeek = 1, period = 1, subject = "Geometri", room = "B-2", updatedAt = t0.plusSeconds(60)).toJson()),
            deleteIds = emptyList(),
            tombstones = ScheduleStore.instance.syncTombstones,
        )
        val all = ScheduleStore.instance.all
        assertEquals(setOf("a", "c"), all.map { it.id }.toSet())
        val a = all.first { it.id == "a" }
        assertEquals("Geometri", a.subject)
        assertEquals("B-2", a.room)
        assertEquals(t0.plusSeconds(60), a.updatedAt)

        // Sunucuda başka bir cihaz "c"yi silmiş: yerelde de kaldırılır ve silme kaydı eklenir.
        ScheduleStore.instance.applySyncMerge(
            add = emptyList(),
            update = emptyList(),
            deleteIds = listOf("c"),
            tombstones = mapOf("b" to "2026-12-24T09:00:00.000Z", "c" to "2026-12-24T09:05:00.000Z"),
        )
        assertEquals(listOf("a"), ScheduleStore.instance.all.map { it.id })
        assertEquals(setOf("b", "c"), ScheduleStore.instance.syncTombstones.keys)

        // Kalıcılık: silme kayıtları ve güncel ders yeniden yüklemede korunur.
        ScheduleStore.instance.resetForTests()
        ScheduleStore.instance.load()
        assertEquals(listOf("a"), ScheduleStore.instance.all.map { it.id })
        assertEquals("Geometri", ScheduleStore.instance.all.single().subject)
        assertEquals(setOf("b", "c"), ScheduleStore.instance.syncTombstones.keys)
    }

    @Test
    fun dueDateSuggestionsFollowLessonDays() {
        val mathMonThu = listOf(
            LessonSlot("m1", dayOfWeek = 1, period = 1, subject = "Matematik"),
            LessonSlot("m2", dayOfWeek = 4, period = 1, subject = "Matematik"),
        )
        // Pazartesi (Matematik günü): Bugün, Sonraki ders (Perşembe), Haftaya (gelecek Perşembe).
        val onMonday = lessonDueSuggestions(mathMonThu, "Matematik", monday)
        assertEquals(
            listOf(
                LessonDueSuggestionKind.TODAY,
                LessonDueSuggestionKind.NEXT_LESSON,
                LessonDueSuggestionKind.NEXT_WEEK,
            ),
            onMonday.map { it.kind },
        )
        assertEquals(listOf(monday, thursday, thursday.plusDays(7)), onMonday.map { it.date })
        assertEquals("Bugün", onMonday[0].label)
        assertEquals("Sonraki ders", onMonday[1].label)
        assertEquals("Haftaya", onMonday[2].label)

        // Çarşamba: bugün ders yok; Sonraki ders Perşembe, Haftaya gelecek Perşembe.
        val onWednesday = lessonDueSuggestions(mathMonThu, "MATEMATİK", wednesday)
        assertEquals(
            listOf(LessonDueSuggestionKind.NEXT_LESSON, LessonDueSuggestionKind.NEXT_WEEK),
            onWednesday.map { it.kind },
        )
        assertEquals(thursday, onWednesday[0].date)
        assertEquals(thursday.plusDays(7), onWednesday[1].date)

        // Cuma: sonraki ders Pazartesi, Haftaya bir hafta sonraki Pazartesi.
        val friday = monday.plusDays(4)
        val onFriday = lessonDueSuggestions(mathMonThu, "Matematik", friday)
        assertEquals(
            listOf(LessonDueSuggestionKind.NEXT_LESSON, LessonDueSuggestionKind.NEXT_WEEK),
            onFriday.map { it.kind },
        )
        assertEquals(monday.plusDays(7), onFriday[0].date)
        assertEquals(monday.plusDays(14), onFriday[1].date)

        // Pazar: sonraki ders Pazartesi; Haftaya onun bir hafta sonrası.
        val sunday = monday.plusDays(6)
        val onSunday = lessonDueSuggestions(mathMonThu, "Matematik", sunday)
        assertEquals(2, onSunday.size)
        assertEquals(monday.plusDays(7), onSunday[0].date)
        assertEquals(monday.plusDays(14), onSunday[1].date)

        // Tek günlü ders: sonraki dersle haftaya seçeneği aynı günün bir hafta arayla hâli.
        val onlyFriday = listOf(LessonSlot("f", dayOfWeek = 5, period = 1, subject = "Kimya"))
        val fridayChems = lessonDueSuggestions(onlyFriday, "Kimya", tuesday)
        assertEquals(listOf(friday, friday.plusDays(7)), fridayChems.map { it.date })

        // Programda olmayan ders ya da boş ders adı: öneri yok.
        assertTrue(lessonDueSuggestions(mathMonThu, "Kimya", monday).isEmpty())
        assertTrue(lessonDueSuggestions(mathMonThu, "", monday).isEmpty())

        // Yardımcı fonksiyon: sonraki dersin haftaya karşılığı.
        assertEquals(thursday.plusDays(7), sameLessonDayNextWeek(mathMonThu, "Matematik", monday))
        assertEquals(monday.plusDays(14), sameLessonDayNextWeek(mathMonThu, "Matematik", friday))
        assertNull(sameLessonDayNextWeek(mathMonThu, "Kimya", monday))
    }

    @Test
    fun groupLessonSlotsMergesConsecutiveSameSubject() {
        val daySlots = listOf(
            LessonSlot("a", dayOfWeek = 1, period = 1, subject = "Matematik", room = "A-101"),
            LessonSlot("b", dayOfWeek = 1, period = 2, subject = "Matematik", room = "A-101"),
            LessonSlot("c", dayOfWeek = 1, period = 3, subject = "Matematik", room = "A-101"),
            LessonSlot("d", dayOfWeek = 1, period = 4, subject = "Fizik", room = "Lab"),
            LessonSlot("e", dayOfWeek = 1, period = 5, subject = "Matematik", room = "A-101"),
            LessonSlot("f", dayOfWeek = 1, period = 7, subject = "matematik", room = "A-101"),
        )
        val blocks = groupLessonSlots(daySlots)
        assertEquals(4, blocks.size)

        // 1-3. saatler aynı ders: "1-3. ders" bloğu.
        val first = blocks[0]
        assertEquals("Matematik", first.subject)
        assertEquals("A-101", first.room)
        assertEquals(1, first.startPeriod)
        assertEquals(3, first.endPeriod)
        assertEquals(3, first.periodCount)
        assertTrue(first.isRange)
        assertEquals("1-3", first.periodSpan)
        assertEquals("1-3. ders", first.periodLessonLabel)
        assertEquals("1-3. Matematik", first.summaryLabel)

        // Tek saat: aralık değil.
        val physics = blocks[1]
        assertEquals("Fizik", physics.subject)
        assertFalse(physics.isRange)
        assertEquals("4. ders", physics.periodLessonLabel)
        assertEquals("4. Fizik", physics.summaryLabel)

        // Aynı ders ama ardışık olmayan saatler ayrı bloklarda kalır.
        assertEquals("5. ders", blocks[2].periodLessonLabel)
        assertEquals("7. ders", blocks[3].periodLessonLabel)
        assertEquals("matematik", blocks[3].subject)

        // Farklı derslikteki ardışık aynı ders ayrı blok olur.
        val differentRooms = listOf(
            LessonSlot("r1", dayOfWeek = 2, period = 1, subject = "Kimya", room = "Lab 1"),
            LessonSlot("r2", dayOfWeek = 2, period = 2, subject = "Kimya", room = "Lab 2"),
        )
        assertEquals(2, groupLessonSlots(differentRooms).size)

        assertTrue(groupLessonSlots(emptyList()).isEmpty())
    }
}
