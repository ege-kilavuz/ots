package com.example.proje.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Tarih yardımcıları: Türkçe biçimlendirme ve gün karşılaştırmaları. */

val kMonthNames: List<String> = listOf(
    "Ocak",
    "Şubat",
    "Mart",
    "Nisan",
    "Mayıs",
    "Haziran",
    "Temmuz",
    "Ağustos",
    "Eylül",
    "Ekim",
    "Kasım",
    "Aralık",
)

/** Pazartesi = 0 ... Pazar = 6 (LocalDate.dayOfWeek.value - 1). */
val kDayNames: List<String> = listOf(
    "Pazartesi",
    "Salı",
    "Çarşamba",
    "Perşembe",
    "Cuma",
    "Cumartesi",
    "Pazar",
)

/** Kısa gün adları (takvim başlığı için). */
val kShortDayNames: List<String> = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

private val kIsoMillisFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

/** Bugünün tarihi. */
fun today(): LocalDate = LocalDate.now()

/** Saat bilgisini atıp sadece günü döndürür. */
fun dateOnly(d: LocalDate): LocalDate = d

/** Tarihi 'yyyy-MM-dd' biçiminde anahtar metne çevirir. */
fun dateKey(d: LocalDate): String =
    "${d.year.toString().padStart(4, '0')}-${d.monthValue.toString().padStart(2, '0')}-${d.dayOfMonth.toString().padStart(2, '0')}"

/** 'yyyy-MM-dd' metnini tarihe çevirir. Hatalıysa bugünü döndürür. */
fun parseDateKey(value: String): LocalDate {
    val parts = value.split('-')
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null) {
            try {
                return LocalDate.of(y, m, d)
            } catch (_: Exception) {
                // Geçersiz tarih: bugüne düşer.
            }
        }
    }
    return today()
}

/** Bugünden hedef güne kaç gün kaldığını döndürür (geçmişse negatif). */
fun daysFromToday(date: LocalDate): Int = ChronoUnit.DAYS.between(today(), date).toInt()

/** Örn: "18 Aralık 2026, Cuma" */
fun formatLongDate(d: LocalDate): String =
    "${d.dayOfMonth} ${kMonthNames[d.monthValue - 1]} ${d.year}, ${kDayNames[d.dayOfWeek.value - 1]}"

/** Örn: "18 Aralık 2026" */
fun formatShortDate(d: LocalDate): String =
    "${d.dayOfMonth} ${kMonthNames[d.monthValue - 1]} ${d.year}"

/** Örn: "Aralık 2026" */
fun formatMonthYear(d: LocalDate): String = "${kMonthNames[d.monthValue - 1]} ${d.year}"

/** Teslim tarihine göre kullanıcıya gösterilecek kısa etiket. */
fun relativeDueLabel(due: LocalDate, isDone: Boolean = false): String {
    if (isDone) return "Tamamlandı"
    val diff = daysFromToday(due)
    if (diff == 0) return "Bugün teslim"
    if (diff == 1) return "Yarın teslim"
    if (diff > 1) {
        if (diff == 7) return "1 hafta kaldı"
        if (diff == 14) return "2 hafta kaldı"
        if (diff % 7 == 0) return "${diff / 7} hafta kaldı"
        return "$diff gün kaldı"
    }
    val late = -diff
    if (late == 1) return "1 gün gecikti"
    return "$late gün gecikti"
}

/** ISO-8601 metnini Instant'a çevirir; hatalıysa null. */
fun parseInstantOrNull(value: String?): Instant? {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return try {
        Instant.parse(raw)
    } catch (_: Exception) {
        try {
            OffsetDateTime.parse(raw).toInstant()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant()
            } catch (_: Exception) {
                try {
                    LocalDate.parse(raw).atStartOfDay(ZoneId.systemDefault()).toInstant()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}

/** Dart toIso8601String() gibi milisaniyeli UTC metin. */
fun isoMillis(instant: Instant): String = kIsoMillisFormatter.format(instant)
