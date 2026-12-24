package com.example.proje.service

import com.example.proje.util.*

import com.example.proje.model.LessonSlot
import com.example.proje.model.kMaxLessonPeriod
import com.example.proje.util.kDayNames
import kotlinx.datetime.LocalDate

/** Ders programında ders adı en fazla bu kadar karakter olabilir. */
const val kMaxLessonSubjectLength = 60

/** Derslik / sınıf alanı en fazla bu kadar karakter olabilir. */
const val kMaxLessonRoomLength = 40

/** Türkçe harf duyarlı olmayan küçük harfe çevirir (İ/I/ı → i). */
internal fun foldTurkish(value: String): String = buildString(value.length) {
    for (ch in value) {
        append(
            when (ch) {
                'İ', 'I', 'ı' -> 'i'
                'Ş' -> 'ş'
                'Ğ' -> 'ğ'
                'Ü' -> 'ü'
                'Ö' -> 'ö'
                'Ç' -> 'ç'
                else -> ch.lowercaseChar()
            },
        )
    }
}

/** Karşılaştırma için ders adını sadeleştirir: boşlukları tekleştirir, Türkçe küçük harfe çevirir. */
fun normalizeLessonSubject(raw: String): String =
    foldTurkish(raw.trim().replace(Regex("\\s+"), " "))

/** Ders adının programda aranacak anahtarı. */
fun lessonSubjectKey(raw: String): String = normalizeLessonSubject(raw)

/**
 * Aynı gün ve aynı saatte başka bir ders var mı? Varsa çakışan kaydı döndürür.
 * [ignoreId] düzenlenen kaydın kimliğidir (kendi kendisiyle çakışmasın).
 */
fun lessonSlotConflict(slots: List<LessonSlot>, candidate: LessonSlot, ignoreId: String? = null): LessonSlot? =
    slots.firstOrNull {
        it.id != ignoreId && it.id != candidate.id && it.dayOfWeek == candidate.dayOfWeek && it.period == candidate.period
    }

/**
 * Kaydı doğrular; geçerliyse null, değilse kullanıcıya gösterilecek hata mesajı döndürür.
 * [ignoreId] düzenlenen kaydın mevcut kimliğidir.
 */
fun validateLessonSlot(slots: List<LessonSlot>, candidate: LessonSlot, ignoreId: String? = null): String? {
    val subject = candidate.subject.trim().replace(Regex("\\s+"), " ")
    if (subject.isEmpty()) return "Ders adı boş olamaz."
    if (subject.length > kMaxLessonSubjectLength) {
        return "Ders adı en fazla $kMaxLessonSubjectLength karakter olabilir."
    }
    if (candidate.room.trim().length > kMaxLessonRoomLength) {
        return "Derslik adı en fazla $kMaxLessonRoomLength karakter olabilir."
    }
    if (candidate.dayOfWeek !in 1..7) return "Geçerli bir gün seç."
    if (candidate.period !in 1..kMaxLessonPeriod) return "Ders saati 1 ile $kMaxLessonPeriod arasında olmalı."
    val conflict = lessonSlotConflict(slots, candidate.copy(subject = subject), ignoreId)
    if (conflict != null) {
        val day = kDayNames.getOrElse(candidate.dayOfWeek - 1) { "O gün" }
        return "$day ${candidate.period}. derste zaten ${conflict.subject} var. Önce o dersi düzenle ya da sil."
    }
    return null
}

/** Bir günün dersleri, ders saatine göre sıralı. [dayOfWeek] 1 = Pazartesi ... 7 = Pazar. */
fun slotsForDay(slots: List<LessonSlot>, dayOfWeek: Int): List<LessonSlot> =
    slots.filter { it.dayOfWeek == dayOfWeek }.sortedWith(compareBy<LessonSlot> { it.period }.thenBy { lessonSubjectKey(it.subject) })

/** Programı okunacak sıraya (gün, saat, ders adı) göre sıralar. */
fun sortLessonSlots(slots: List<LessonSlot>): List<LessonSlot> = slots.sortedWith(
    compareBy<LessonSlot> { it.dayOfWeek }
        .thenBy { it.period }
        .thenBy { lessonSubjectKey(it.subject) }
        .thenBy { it.room },
)

/** Belirtilen dersteki ders kayıtları (gün ve saate göre sıralı). */
fun slotsForSubject(slots: List<LessonSlot>, subject: String): List<LessonSlot> {
    val key = lessonSubjectKey(subject)
    if (key.isEmpty()) return emptyList()
    return sortLessonSlots(slots.filter { lessonSubjectKey(it.subject) == key })
}

/**
 * [subject] dersinin [from] tarihinden itibaren bir sonraki ders günü.
 *
 * [inclusive] false ise (varsayılan) yalnızca [from]'dan **sonraki** günlere bakılır;
 * böylece bugün o ders olsa bile teslim tarihi bir sonraki derse verilir.
 * [inclusive] true ise [from] gününün kendisi de değerlendirilir (ileri bir gün seçildiğinde).
 * Progamda o ders yoksa null döner.
 */
fun nextLessonDate(
    slots: List<LessonSlot>,
    subject: String,
    from: LocalDate,
    inclusive: Boolean = false,
): LocalDate? {
    val key = lessonSubjectKey(subject)
    if (key.isEmpty()) return null
    val days = slots.filter { lessonSubjectKey(it.subject) == key }.map { it.dayOfWeek }.toSet()
    if (days.isEmpty()) return null
    val start = if (inclusive) 0 else 1
    for (offset in start..start + 6) {
        val candidate = from.plusDays(offset.toLong())
        if (candidate.dayOfWeek.value in days) return candidate
    }
    return null
}

/**
 * Ödev formunda teslim tarihi için önerilen gün.
 *
 * [preferredDate] takvimden belirli bir gün seçilerek açıldıysa o gündür; bu durumda
 * o gün ders günüyse kendisi, değilse sonraki ders günü seçilir. Tercih yoksa
 * bugünden sonraki ilk ders günü kullanılır. Ders programda yoksa null.
 */
fun autoDueDateForSubject(
    slots: List<LessonSlot>,
    subject: String,
    today: LocalDate,
    preferredDate: LocalDate? = null,
): LocalDate? {
    val base = preferredDate ?: today
    val inclusive = preferredDate != null && preferredDate != today
    return nextLessonDate(slots, subject, base, inclusive)
}

/** Dersin programdaki gün adları, sırayla ve tekrarsız (örn. "Pazartesi, Çarşamba"). */
fun lessonDaysLabel(slots: List<LessonSlot>, subject: String): String {
    val days = slotsForSubject(slots, subject).map { it.dayOfWeek }.distinct().sorted()
    if (days.isEmpty()) return ""
    return days.joinToString(", ") { kDayNames.getOrElse(it - 1) { "" } }
}

/**
 * [subject] dersinin [from] tarihinden sonraki **haftanın** (ertesi Pazartesi'den
 * başlayarak) ilk ders günü. O hafta o ders yoksa null döner.
 */
fun firstLessonDateOfNextWeek(
    slots: List<LessonSlot>,
    subject: String,
    from: LocalDate,
): LocalDate? {
    val key = lessonSubjectKey(subject)
    if (key.isEmpty()) return null
    val days = slots.filter { lessonSubjectKey(it.subject) == key }.map { it.dayOfWeek }.toSet()
    if (days.isEmpty()) return null
    val nextMonday = from.minusDays((from.dayOfWeek.value - 1).toLong()).plusDays(7)
    for (offset in 0..6) {
        val candidate = nextMonday.plusDays(offset.toLong())
        if (candidate.dayOfWeek.value in days) return candidate
    }
    return null
}

/** Ödev formundaki teslim tarihi hızlı seçeneğinin türü. */
enum class LessonDueSuggestionKind { TODAY, NEXT_LESSON, NEXT_WEEK }

/**
 * Ödev formunda "Teslim tarihi" altında gösterilen hızlı tarih seçeneği.
 * [label] kullanıcıya gösterilecek kısa başlıktır ("Bugün", "Sonraki ders", "Haftaya").
 */
data class LessonDueSuggestion(
    val kind: LessonDueSuggestionKind,
    val label: String,
    val date: LocalDate,
)

/**
 * [subject] dersinin programdaki günlerine göre teslim tarihi için hızlı seçenekler.
 *
 * - Bugün o ders varsa "Bugün" (bugünün tarihi),
 * - Bugünden **sonraki** ilk ders günü "Sonraki ders" (örn. Pazartesi ve Perşembe
 *   Matematik varsa Pazartesi günü Perşembe'yi önerir),
 * - Gelecek haftanın ilk ders günü "Haftaya".
 *
 * Aynı tarih iki seçeneğe düşerse (ör. Pazar günü sonraki ders zaten gelecek
 * Pazartesi olur) tek seçenek "Sonraki ders (Haftaya)" olarak gösterilir.
 * Ders programda yoksa boş liste döner.
 */
fun lessonDueSuggestions(
    slots: List<LessonSlot>,
    subject: String,
    today: LocalDate,
): List<LessonDueSuggestion> {
    val key = lessonSubjectKey(subject)
    if (key.isEmpty()) return emptyList()
    val days = slots.filter { lessonSubjectKey(it.subject) == key }.map { it.dayOfWeek }.toSet()
    if (days.isEmpty()) return emptyList()
    val result = ArrayList<LessonDueSuggestion>()
    if (today.dayOfWeek.value in days) {
        result.add(LessonDueSuggestion(LessonDueSuggestionKind.TODAY, "Bugün", today))
    }
    val next = nextLessonDate(slots, subject, today, inclusive = false)
    val nextWeek = firstLessonDateOfNextWeek(slots, subject, today)
    if (next != null) {
        val label = if (nextWeek != null && next == nextWeek) "Sonraki ders (Haftaya)" else "Sonraki ders"
        result.add(LessonDueSuggestion(LessonDueSuggestionKind.NEXT_LESSON, label, next))
    }
    if (nextWeek != null && nextWeek != next) {
        result.add(LessonDueSuggestion(LessonDueSuggestionKind.NEXT_WEEK, "Haftaya", nextWeek))
    }
    return result
}

/**
 * Aynı gün içinde üst üste (ardışık saatlerde) gelen aynı ders kayıtlarını tek
 * blokta birleştirir. Örn. 3., 4. ve 5. saat Matematik -> "3-5. ders" bloğu.
 * Bloklar ders saatine göre sıralıdır.
 */
data class LessonBlock(
    val subject: String,
    val room: String,
    val startPeriod: Int,
    val endPeriod: Int,
) {
    /** Bloktaki ders saati sayısı. */
    val periodCount: Int get() = endPeriod - startPeriod + 1

    /** Blok birden fazla dersi kapsıyor mu (3-5 gibi). */
    val isRange: Boolean get() = endPeriod > startPeriod

    /** "3" ya da "3-5". */
    val periodSpan: String get() = if (isRange) "$startPeriod-$endPeriod" else "$startPeriod"

    /** "3. ders" ya da "3-5. ders". */
    val periodLessonLabel: String get() = "$periodSpan. ders"

    /** "3-5. Matematik" gibi kısa özet. */
    val summaryLabel: String get() = "$periodSpan. $subject"
}

fun groupLessonSlots(slots: List<LessonSlot>): List<LessonBlock> {
    if (slots.isEmpty()) return emptyList()
    val sorted = slots.sortedWith(
        compareBy<LessonSlot> { it.period }
            .thenBy { lessonSubjectKey(it.subject) }
            .thenBy { it.room },
    )
    val blocks = ArrayList<LessonBlock>()
    var startPeriod = sorted.first().period
    var endPeriod = startPeriod
    var subject = sorted.first().subject.trim()
    var room = sorted.first().room.trim()
    var lastKey = lessonSubjectKey(subject)

    fun flush() {
        blocks.add(LessonBlock(subject = subject, room = room, startPeriod = startPeriod, endPeriod = endPeriod))
    }

    for (i in 1 until sorted.size) {
        val slot = sorted[i]
        val key = lessonSubjectKey(slot.subject)
        val slotRoom = slot.room.trim()
        if (key == lastKey && slotRoom.equals(room, ignoreCase = true) && slot.period == endPeriod + 1) {
            endPeriod = slot.period
        } else {
            flush()
            startPeriod = slot.period
            endPeriod = slot.period
            subject = slot.subject.trim()
            room = slotRoom
            lastKey = key
        }
    }
    flush()
    return blocks
}

/**
 * Hızlı eklemede metinde açık tarih yoksa teslim tarihini ders programına göre belirler:
 * ders programda varsa bugünden sonraki ilk ders günü, yoksa [QuickAddResult.dueDate] (bugün).
 */
fun resolveQuickAddDueDate(parsed: QuickAddResult, baseDate: LocalDate, slots: List<LessonSlot>): LocalDate {
    if (parsed.hasExplicitDate) return parsed.dueDate
    if (parsed.subject != "Genel") {
        nextLessonDate(slots, parsed.subject, baseDate, inclusive = false)?.let { return it }
    }
    return parsed.dueDate
}
