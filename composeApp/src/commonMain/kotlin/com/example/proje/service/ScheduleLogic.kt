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
