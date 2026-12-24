package com.example.proje.util

import kotlinx.datetime.*
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration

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

// ------------------------------------------------------------ kotlinx-datetime uyumu
// java.time'daki alışkanlıkları koruyan ince uzantılar (Mon=1 ... Sun=7).

val DayOfWeek.value: Int get() = ordinal + 1
val LocalDate.monthValue: Int get() = monthNumber
val LocalDateTime.monthValue: Int get() = monthNumber

fun LocalDate.Companion.now(): LocalDate =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

fun LocalTime.Companion.now(): LocalTime =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time

fun Instant.Companion.now(): Instant = Clock.System.now()

val Instant.Companion.EPOCH: Instant get() = Instant.fromEpochMilliseconds(0)

fun Instant.Companion.ofEpochMilli(millis: Long): Instant = Instant.fromEpochMilliseconds(millis)

fun LocalDate.Companion.of(year: Int, month: Int, day: Int): LocalDate =
    LocalDate(year, month, day)

fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)
fun LocalDate.plusDays(days: Long): LocalDate = plusDays(days.toInt())
fun LocalDate.minusDays(days: Int): LocalDate = minus(days, DateTimeUnit.DAY)
fun LocalDate.minusDays(days: Long): LocalDate = minusDays(days.toInt())
fun LocalDate.plusMonths(months: Int): LocalDate = plus(months, DateTimeUnit.MONTH)
fun LocalDate.plusMonths(months: Long): LocalDate = plusMonths(months.toInt())
fun LocalDate.minusMonths(months: Int): LocalDate = minus(months, DateTimeUnit.MONTH)
fun LocalDate.plusYears(years: Int): LocalDate = plus(years, DateTimeUnit.YEAR)

fun LocalDate.withDayOfMonth(day: Int): LocalDate = LocalDate(year, monthNumber, day)

fun LocalDate.lengthOfMonth(): Int =
    plusMonths(1).withDayOfMonth(1).minusDays(1).dayOfMonth

fun LocalDate.isBefore(other: LocalDate): Boolean = this < other
fun LocalDate.isAfter(other: LocalDate): Boolean = this > other
fun Instant.isBefore(other: Instant): Boolean = this < other
fun Instant.isAfter(other: Instant): Boolean = this > other

fun LocalDate.atTime(hour: Int, minute: Int): LocalDateTime =
    LocalDateTime(this, LocalTime(hour, minute))

fun LocalDate.atStartOfDay(zone: TimeZone): Instant = atStartOfDayIn(zone)

fun LocalDateTime.atZone(zone: TimeZone): Instant = toInstant(zone)

fun Instant.atZone(zone: TimeZone): LocalDateTime = toLocalDateTime(zone)

fun LocalDateTime.toLocalDate(): LocalDate = date

fun Instant.toEpochMilli(): Long = toEpochMilliseconds()

fun Instant.plusSeconds(seconds: Long): Instant = this + seconds.seconds
fun Instant.minusSeconds(seconds: Long): Instant = this - seconds.seconds
fun Instant.plusMillis(millis: Long): Instant = this + millis.milliseconds
fun Instant.minus(duration: Duration): Instant = this - duration

/** Yıl-ay (takvim görünümü için); java.time.YearMonth yerine ortak sürüm. */
class YearMonth(val year: Int, val month: Int) {
    fun lengthOfMonth(): Int = when (month) {
        2 -> if (isLeapYear()) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    private fun isLeapYear(): Boolean =
        (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    companion object {
        fun from(date: LocalDate): YearMonth = YearMonth(date.year, date.monthNumber)
    }
}

/** Bugünün tarihi. */
fun today(): LocalDate = LocalDate.now()

/** Saat bilgisini atıp sadece günü döndürür. */
fun dateOnly(d: LocalDate): LocalDate = d

/** Tarihi 'yyyy-MM-dd' biçiminde anahtar metne çevirir. */
fun dateKey(d: LocalDate): String =
    "${d.year.toString().padStart(4, '0')}-${d.monthNumber.toString().padStart(2, '0')}-${d.dayOfMonth.toString().padStart(2, '0')}"

/** 'yyyy-MM-dd' metnini tarihe çevirir. Hatalıysa bugünü döndürür. */
fun parseDateKey(value: String): LocalDate {
    val parts = value.split('-')
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null) {
            try {
                return LocalDate(y, m, d)
            } catch (_: Exception) {
                // Geçersiz tarih: bugüne düşer.
            }
        }
    }
    return today()
}

/** Bugünden hedef güne kaç gün kaldığını döndürür (geçmişse negatif). */
fun daysFromToday(date: LocalDate): Int = today().daysUntil(date)

/** Örn: "18 Aralık 2026, Cuma" */
fun formatLongDate(d: LocalDate): String =
    "${d.dayOfMonth} ${kMonthNames[d.monthNumber - 1]} ${d.year}, ${kDayNames[d.dayOfWeek.value - 1]}"

/** Örn: "18 Aralık 2026" */
fun formatShortDate(d: LocalDate): String =
    "${d.dayOfMonth} ${kMonthNames[d.monthNumber - 1]} ${d.year}"

/** Örn: "Aralık 2026" */
fun formatMonthYear(d: LocalDate): String = "${kMonthNames[d.monthNumber - 1]} ${d.year}"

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
            LocalDateTime.parse(raw).toInstant(TimeZone.currentSystemDefault())
        } catch (_: Exception) {
            try {
                LocalDate.parse(raw).atStartOfDayIn(TimeZone.currentSystemDefault())
            } catch (_: Exception) {
                null
            }
        }
    }
}

/** Dart toIso8601String() gibi milisaniyeli UTC metin. */
fun isoMillis(instant: Instant): String {
    val dt = instant.toLocalDateTime(TimeZone.UTC)
    return buildString {
        append(dt.year.toString().padStart(4, '0'))
        append('-')
        append(dt.monthNumber.toString().padStart(2, '0'))
        append('-')
        append(dt.dayOfMonth.toString().padStart(2, '0'))
        append('T')
        append(dt.hour.toString().padStart(2, '0'))
        append(':')
        append(dt.minute.toString().padStart(2, '0'))
        append(':')
        append(dt.second.toString().padStart(2, '0'))
        append('.')
        append((dt.nanosecond / 1_000_000).toString().padStart(3, '0'))
        append('Z')
    }
}
