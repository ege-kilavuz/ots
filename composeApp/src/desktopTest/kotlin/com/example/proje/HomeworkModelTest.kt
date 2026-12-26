package com.example.proje

import com.example.proje.util.*

import com.example.proje.model.Homework
import com.example.proje.model.QuestionItem
import com.example.proje.model.Reminder
import com.example.proje.util.isoMillis
import com.example.proje.util.parseDateKey
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeworkModelTest {
    @Test
    fun jsonRoundTrip() {
        val hw = Homework(
            id = "abc",
            title = "Matematik sayfa 45",
            subject = "Matematik",
            dueDate = LocalDate.of(2026, 12, 25),
            note = "12-15 arası sorular",
            photoName = "img_1.jpg",
            questions = listOf(QuestionItem("q1", "3x + 5 = 20 ise x?", "5")),
            reminders = listOf(
                Reminder(3, 18, 30),
                Reminder(0, 8, 0),
            ),
        )
        val copy = Homework.fromJson(hw.toJson())
        assertEquals("abc", copy.id)
        assertEquals("Matematik sayfa 45", copy.title)
        assertEquals("Matematik", copy.subject)
        assertEquals(LocalDate.of(2026, 12, 25), copy.dueDate)
        assertEquals("12-15 arası sorular", copy.note)
        assertEquals("img_1.jpg", copy.photoName)
        assertEquals(1, copy.questions.size)
        assertEquals("3x + 5 = 20 ise x?", copy.questions.first().question)
        assertEquals("5", copy.questions.first().answer)
        assertEquals(2, copy.reminders.size)
        assertEquals("3 gün önce, 18:30", copy.reminders.first().fullLabel)
        assertEquals("Teslim günü, 08:00", copy.reminders.last().fullLabel)
        assertFalse(copy.isDone)
    }

    @Test
    fun oldJsonGetsDefaults() {
        val hw = Homework.fromJson(
            buildJsonObject {
                put("id", "x")
                put("title", "Türkçe")
                put("dueDate", "2026-12-20")
            },
        )
        assertEquals("Genel", hw.subject)
        assertTrue(hw.questions.isEmpty())
        assertEquals(LocalDate.of(2026, 12, 20), hw.dueDate)
        assertEquals(2, hw.reminders.size)
        assertEquals("1 gün önce, 19:00", hw.reminders.first().fullLabel)
        assertEquals("Teslim günü, 09:00", hw.reminders.last().fullLabel)
    }

    @Test
    fun reminderLabels() {
        assertEquals("Teslim günü, 09:05", Reminder(0, 9, 5).fullLabel)
        assertEquals("1 gün önce, 19:00", Reminder(1, 19, 0).fullLabel)
        assertEquals("2 gün önce, 20:15", Reminder(2, 20, 15).fullLabel)
        assertEquals("1 hafta önce, 21:00", Reminder(7, 21, 0).fullLabel)
    }

    @Test
    fun toSyncJsonExcludesLocalOnlyFields() {
        val hw = Homework(
            id = "h1",
            title = "Fen ödevi",
            subject = "Fen Bilimleri",
            dueDate = LocalDate.of(2026, 12, 25),
            note = "Deney raporu",
            photoName = "img.jpg",
            groupCode = "K7M2QX",
            addedBy = "Ayşe",
            isDone = true,
            updatedAt = Instant.parse("2026-12-18T10:30:00Z"),
        )
        val json = hw.toSyncJson()
        assertNull(json["isDone"])
        assertEquals("img.jpg", (json["photoName"] as JsonPrimitive).content)
        assertNull(json["groupCode"])
        assertEquals("Fen ödevi", (json["title"] as JsonPrimitive).content)
        assertEquals("2026-12-25", (json["dueDate"] as JsonPrimitive).content)
        assertEquals("Ayşe", (json["addedBy"] as JsonPrimitive).content)
        assertEquals("2026-12-18T10:30:00.000Z", (json["updatedAt"] as JsonPrimitive).content)
    }

    @Test
    fun applySyncJsonAdoptsRemotePhotoAndKeepsCompletion() {
        val hw = Homework(
            id = "h1",
            title = "Eski başlık",
            subject = "Matematik",
            dueDate = parseDateKey("2026-12-20"),
            photoName = "benim_foto.jpg",
            groupCode = "K7M2QX",
            isDone = true,
            updatedAt = Instant.parse("2026-12-18T09:00:00Z"),
        )
        val remote = Homework(
            id = "h1",
            title = "Yeni başlık",
            subject = "Matematik",
            dueDate = parseDateKey("2026-12-22"),
            note = "Güncel not",
            photoName = "uzak_foto.jpg",
            addedBy = "Ali",
            updatedAt = Instant.parse("2026-12-18T11:00:00Z"),
        ).toSyncJson()
        hw.applySyncJson(remote)
        assertEquals("Yeni başlık", hw.title)
        assertEquals(parseDateKey("2026-12-22"), hw.dueDate)
        assertEquals("Güncel not", hw.note)
        assertEquals("Ali", hw.addedBy)
        assertEquals(isoMillis(Instant.parse("2026-12-18T11:00:00Z")), isoMillis(hw.updatedAt))
        assertTrue(hw.isDone)
        assertEquals("uzak_foto.jpg", hw.photoName)
        assertEquals("K7M2QX", hw.groupCode)
    }

    @Test
    fun applySyncJsonKeepsLocalPhotoWhenRemoteOmitsKey() {
        val hw = Homework(
            id = "h1",
            title = "Eski başlık",
            subject = "Matematik",
            dueDate = parseDateKey("2026-12-20"),
            photoName = "benim_foto.jpg",
            groupCode = "K7M2QX",
        )
        val remote = JsonObject(
            Homework(
                id = "h1",
                title = "Yeni başlık",
                subject = "Matematik",
                dueDate = parseDateKey("2026-12-22"),
                updatedAt = Instant.parse("2026-12-18T11:00:00Z"),
            ).toSyncJson() - "photoName",
        )
        hw.applySyncJson(remote)
        assertEquals("Yeni başlık", hw.title)
        assertEquals("benim_foto.jpg", hw.photoName)
    }

    @Test
    fun base64RoundTrip() {
        val bytes = byteArrayOf(0, 1, 2, 3, 127, -128, -1, 42, 77)
        val encoded = com.example.proje.util.base64Encode(bytes)
        assertEquals("AAECA3+A/ypN", encoded)
        assertTrue(bytes.contentEquals(com.example.proje.util.base64Decode(encoded)))
        assertEquals("", com.example.proje.util.base64Encode(ByteArray(0)))
        assertTrue(com.example.proje.util.base64Decode("").isEmpty())
    }
}
