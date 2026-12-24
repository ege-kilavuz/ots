package com.example.proje.model

import com.example.proje.util.intOrNull
import com.example.proje.util.kDayNames
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Haftalık ders programında bir dersin en fazla kaçıncı saat olabileceği. */
const val kMaxLessonPeriod = 12

/**
 * Haftalık ders programındaki tek bir ders kaydı.
 *
 * [dayOfWeek] 1 = Pazartesi ... 7 = Pazar (java.time.DayOfWeek.value ile aynı),
 * [period] 1..[kMaxLessonPeriod] arası ders saati.
 */
data class LessonSlot(
    val id: String = newId(),
    val dayOfWeek: Int,
    val period: Int,
    val subject: String,
    val room: String = "",
) {
    /** "Pazartesi" gibi gün adı; geçersizse boş metin. */
    val dayName: String get() = kDayNames.getOrElse(dayOfWeek - 1) { "" }

    /** "3. ders" gibi saat etiketi. */
    val periodLabel: String get() = "$period. ders"

    fun toJson(): JsonObject = buildJsonObject {
        put("id", id)
        put("day", dayOfWeek)
        put("period", period)
        put("subject", subject)
        put("room", room)
    }

    companion object {
        /** Eksik ya da geçersiz alanlı kayıtları atlayarak JSON'dan okur; geçersizse null. */
        fun fromJson(json: JsonObject): LessonSlot? {
            val day = json.intOrNull("day") ?: return null
            val period = json.intOrNull("period") ?: return null
            val subject = json.stringOrNull("subject")?.trim().orEmpty()
            if (day !in 1..7 || period !in 1..kMaxLessonPeriod || subject.isEmpty()) return null
            return LessonSlot(
                id = json.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: newId(),
                dayOfWeek = day,
                period = period,
                subject = subject.replace(Regex("\\s+"), " "),
                room = json.stringOrNull("room")?.trim().orEmpty(),
            )
        }
    }
}
