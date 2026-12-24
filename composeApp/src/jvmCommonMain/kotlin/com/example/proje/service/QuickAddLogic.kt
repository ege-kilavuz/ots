package com.example.proje.service

import com.example.proje.kMaarifSubjects
import com.example.proje.util.kMonthNames
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** "Fizik 25 sayfa yarın 19:00" gibi kısa metinlerden ödev bilgisi çıkarır. */
data class QuickAddResult(
    val title: String,
    val subject: String,
    val dueDate: LocalDate,
    val hour: Int?,
    val minute: Int?,
    val hasExplicitDate: Boolean,
)

private fun trLowerChar(c: Char): Char = when (c) {
    'İ', 'I' -> 'i'
    'ı' -> 'i'
    'Ş' -> 'ş'
    'Ğ' -> 'ğ'
    'Ü' -> 'ü'
    'Ö' -> 'ö'
    'Ç' -> 'ç'
    else -> c.lowercaseChar()
}

/** Karakter sayısını bozmadan Türkçe küçük harfe çevirir; böylece eşleşme aralıkları orijinal metinle aynı kalır. */
internal fun turkishLowerSameLength(value: String): String =
    buildString(value.length) { for (ch in value) append(trLowerChar(ch)) }

private fun normalizeForMatch(value: String): String =
    turkishLowerSameLength(value).replace(Regex("\\s+"), " ").trim()

private val monthNameToNumber: Map<String, Int> = buildMap {
    kMonthNames.forEachIndexed { index, name ->
        put(normalizeForMatch(name), index + 1)
    }
    put("eylul", 9)
    put("kasim", 11)
    put("aralik", 12)
}

private val weekdayToNumber: Map<String, Int> = mapOf(
    "pazartesi" to 1,
    "salı" to 2,
    "sali" to 2,
    "çarşamba" to 3,
    "carsamba" to 3,
    "perşembe" to 4,
    "persembe" to 4,
    "cuma" to 5,
    "cumartesi" to 6,
    "pazar" to 7,
)

private class TextEditor(private val original: String) {
    private val chars = original.toCharArray()

    fun normalized(): String = turkishLowerSameLength(chars.concatToString())

    fun remove(start: Int, end: Int) {
        for (i in start until end) {
            if (i in chars.indices) chars[i] = ' '
        }
    }

    fun remaining(): String = chars.concatToString().replace(Regex("\\s+"), " ").trim()

    fun slice(start: Int, end: Int): String = original.substring(start, end)
}

/**
 * Kısa yazılmış ödev metnini ayrıştırır.
 * Tarih/saat ifadelerini metinden çıkarır, bilinen ders adlarını arar.
 * Metin boşsa null döner.
 */
fun parseQuickAdd(input: String, baseDate: LocalDate): QuickAddResult? {
    val raw = input.trim()
    if (raw.isEmpty()) return null
    val editor = TextEditor(raw)
    var dueDate: LocalDate? = null
    var hasExplicitDate = false
    var hour: Int? = null
    var minute: Int? = null

    // 1) Saat: "19:00", "saat 19", "saat 9.30"
    val timeColon = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b")
    timeColon.find(editor.normalized())?.let { m ->
        hour = m.groupValues[1].toIntOrNull()
        minute = m.groupValues[2].toIntOrNull()
        editor.remove(m.range.first, m.range.last + 1)
    }
    if (hour == null) {
        val timeSaat = Regex("\\bsaat\\s*([01]?\\d|2[0-3])(?:[:.]([0-5]?\\d))?\\b")
        timeSaat.find(editor.normalized())?.let { m ->
            hour = m.groupValues[1].toIntOrNull()
            minute = m.groupValues[2].toIntOrNull() ?: 0
            editor.remove(m.range.first, m.range.last + 1)
        }
    }

    // 2) ISO tarih: 2026-12-25
    if (dueDate == null) {
        val iso = Regex("\\b(\\d{4})-(\\d{1,2})-(\\d{1,2})\\b")
        iso.find(editor.normalized())?.let { m ->
            val y = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val d = m.groupValues[3].toIntOrNull()
            if (y != null && mo != null && d != null) {
                try {
                    dueDate = LocalDate.of(y, mo, d)
                    hasExplicitDate = true
                    editor.remove(m.range.first, m.range.last + 1)
                } catch (_: Exception) {
                }
            }
        }
    }

    // 3) "25 Aralık" / "25 aralık 2026"
    if (dueDate == null) {
        val named = Regex("\\b(\\d{1,2})\\s+([a-zçğıöşü]+)(?:\\s+(\\d{4}))?\\b")
        for (m in named.findAll(editor.normalized())) {
            val day = m.groupValues[1].toIntOrNull() ?: continue
            val month = monthNameToNumber[m.groupValues[2]] ?: continue
            val year = m.groupValues[3].toIntOrNull() ?: baseDate.year
            try {
                dueDate = LocalDate.of(year, month, day)
                hasExplicitDate = true
                editor.remove(m.range.first, m.range.last + 1)
                break
            } catch (_: Exception) {
            }
        }
    }

    // 4) "25.12" / "25/12/2026"
    if (dueDate == null) {
        val numeric = Regex("\\b(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?\\b")
        numeric.find(editor.normalized())?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            var year = m.groupValues[3].toIntOrNull() ?: baseDate.year
            if (year < 100) year += 2000
            if (day != null && month != null) {
                try {
                    dueDate = LocalDate.of(year, month, day)
                    hasExplicitDate = true
                    editor.remove(m.range.first, m.range.last + 1)
                } catch (_: Exception) {
                }
            }
        }
    }

    // 5) Göreli günler: "3 gün sonra", "2 hafta sonra", bugün, yarın, öbür gün
    if (dueDate == null) {
        val relativeAmount = Regex("\\b(\\d{1,3})\\s+(gün|gun|hafta)\\s+sonra\\b")
        relativeAmount.find(editor.normalized())?.let { m ->
            val amount = m.groupValues[1].toIntOrNull()
            if (amount != null && amount in 1..365) {
                val days = if (m.groupValues[2] == "hafta") amount * 7L else amount.toLong()
                dueDate = baseDate.plusDays(days)
                hasExplicitDate = true
                editor.remove(m.range.first, m.range.last + 1)
            }
        }
    }
    if (dueDate == null) {
        val relative = listOf(
            Regex("\\böbür\\s+gün\\b") to 2L,
            Regex("\\b(?:öbür|obur)\\s+gun\\b") to 2L,
            Regex("\\byarın\\b") to 1L,
            Regex("\\byarin\\b") to 1L,
            Regex("\\bbugün\\b") to 0L,
            Regex("\\bbugun\\b") to 0L,
        )
        for ((pattern, offset) in relative) {
            val m = pattern.find(editor.normalized())
            if (m != null) {
                dueDate = baseDate.plusDays(offset)
                hasExplicitDate = true
                editor.remove(m.range.first, m.range.last + 1)
                break
            }
        }
    }

    // 6) Hafta günü: "cuma", "pazartesi"
    if (dueDate == null) {
        val weekdayRegex = Regex("\\b(pazartesi|salı|sali|çarşamba|carsamba|perşembe|persembe|cuma|cumartesi|pazar)\\b")
        weekdayRegex.find(editor.normalized())?.let { m ->
            val target = weekdayToNumber[m.groupValues[1]]
            if (target != null) {
                val current = baseDate.dayOfWeek.value
                var diff = target - current
                if (diff < 0) diff += 7
                dueDate = baseDate.plusDays(diff.toLong())
                hasExplicitDate = true
                editor.remove(m.range.first, m.range.last + 1)
            }
        }
    }

    // 7) Ders adı: bilinen dersler arasında en uzun eşleşme
    val remaining = editor.remaining()
    val remainingLower = turkishLowerSameLength(remaining)
    var subject = "Genel"
    var bestLength = 0
    var bestStart = -1
    var bestEnd = -1
    for (candidate in kMaarifSubjects) {
        val candNorm = normalizeForMatch(candidate)
        if (candNorm.isEmpty() || candNorm.length <= bestLength) continue
        // Aynı uzunlukta küçük harfe çevrilmiş metinde arıyoruz ki bulunan aralık
        // orijinal `remaining` metnindeki aralıkla birebir aynı olsun.
        val index = remainingLower.indexOf(candNorm)
        if (index < 0) continue
        val before = remainingLower.getOrNull(index - 1)
        val after = remainingLower.getOrNull(index + candNorm.length)
        if (before != null && before.isLetter()) continue
        if (after != null && after.isLetter()) continue
        subject = candidate
        bestLength = candNorm.length
        bestStart = index
        bestEnd = index + candNorm.length
    }

    fun cleanTitle(text: String): String = text
        .trim { it.isWhitespace() || it in ",.;:-–—()[]" }
        .replace(Regex("\\s+"), " ")
        .trim()

    // Ders adı başlıktan ayrılır: "Fizik deney raporu" → ders "Fizik", başlık "deney raporu".
    val titleSource = if (subject != "Genel" && bestStart >= 0 && bestEnd <= remaining.length) {
        remaining.removeRange(bestStart, bestEnd)
    } else {
        remaining
    }
    val cleanedTitle = cleanTitle(titleSource)
    val title = when {
        cleanedTitle.isNotEmpty() -> cleanedTitle
        subject != "Genel" -> "$subject ödevi"
        else -> "Ödev"
    }

    return QuickAddResult(
        title = title,
        subject = subject,
        dueDate = dueDate ?: baseDate,
        hour = hour,
        minute = minute,
        hasExplicitDate = hasExplicitDate,
    )
}
