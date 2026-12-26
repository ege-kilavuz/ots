package com.example.proje.util

import kotlinx.datetime.Clock

import com.example.proje.model.Homework
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private fun icsDate(day: LocalDate): String =
    "${day.year.toString().padStart(4, '0')}${day.monthNumber.toString().padStart(2, '0')}${day.dayOfMonth.toString().padStart(2, '0')}"

private fun icsStamp(instant: Instant): String {
    val dt = instant.toLocalDateTime(TimeZone.UTC)
    return buildString {
        append(dt.year.toString().padStart(4, '0'))
        append(dt.monthNumber.toString().padStart(2, '0'))
        append(dt.dayOfMonth.toString().padStart(2, '0'))
        append('T')
        append(dt.hour.toString().padStart(2, '0'))
        append(dt.minute.toString().padStart(2, '0'))
        append(dt.second.toString().padStart(2, '0'))
        append('Z')
    }
}

/** ICS metin alanlarını güvenli hale getirir (satır sonu, virgül, noktalı virgül, ters eğik çizgi). */
private fun icsEscape(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\r\n", "\\n")
    .replace("\n", "\\n")
    .replace("\r", "\\n")
    .replace(",", "\\,")
    .replace(";", "\\;")

/** ICS satırlarını 75 baytlık sınırlara göre katlar (basit katlama). */
private fun foldIcsLine(line: String): String {
    if (line.length <= 73) return line
    val parts = ArrayList<String>()
    var index = 0
    while (index < line.length) {
        val chunkSize = if (index == 0) 73 else 72
        val end = minOf(index + chunkSize, line.length)
        parts.add(line.substring(index, end))
        index = end
    }
    return parts.joinToString("\r\n ")
}

/** Tek bir ödev için takvim etkinliği üretir. */
fun buildHomeworkIcs(hw: Homework, now: Instant = Clock.System.now()): String {
    val lines = ArrayList<String>()
    lines.add("BEGIN:VCALENDAR")
    lines.add("VERSION:2.0")
    lines.add("PRODID:-//OTS Odev Takip Sistemi//TR")
    lines.add("CALSCALE:GREGORIAN")
    lines.add("BEGIN:VEVENT")
    lines.add("UID:${hw.id}@ots")
    lines.add("DTSTAMP:${icsStamp(now)}")
    lines.add("DTSTART;VALUE=DATE:${icsDate(hw.dueDate)}")
    lines.add("DTEND;VALUE=DATE:${icsDate(hw.dueDate.plusDays(1))}")
    lines.add("SUMMARY:${icsEscape(hw.title.ifBlank { "Ödev" })}")
    val description = buildString {
        append("Ders: ${hw.subject.ifBlank { "Genel" }}")
        if (hw.note.isNotBlank()) append("\nNot: ${hw.note}")
        if (hw.subtasks.isNotEmpty()) {
            append("\nAlt görevler:")
            for (s in hw.subtasks) append("\n${if (s.done) "[x]" else "[ ]"} ${s.text}")
        }
    }
    lines.add("DESCRIPTION:${icsEscape(description)}")
    lines.add("BEGIN:VALARM")
    lines.add("ACTION:DISPLAY")
    lines.add("DESCRIPTION:${icsEscape(hw.title)}")
    lines.add("TRIGGER:-PT2H")
    lines.add("END:VALARM")
    lines.add("END:VEVENT")
    lines.add("END:VCALENDAR")
    return lines.joinToString("\r\n") { foldIcsLine(it) } + "\r\n"
}

/** Birden fazla ödevi tek bir takvim dosyasında birleştirir. */
fun buildCalendarIcs(homeworks: List<Homework>, now: Instant = Clock.System.now()): String {
    val lines = ArrayList<String>()
    lines.add("BEGIN:VCALENDAR")
    lines.add("VERSION:2.0")
    lines.add("PRODID:-//OTS Odev Takip Sistemi//TR")
    lines.add("CALSCALE:GREGORIAN")
    lines.add("X-WR-CALNAME:ÖTS Ödevler")
    for (hw in homeworks) {
        lines.add("BEGIN:VEVENT")
        lines.add("UID:${hw.id}@ots")
        lines.add("DTSTAMP:${icsStamp(now)}")
        lines.add("DTSTART;VALUE=DATE:${icsDate(hw.dueDate)}")
        lines.add("DTEND;VALUE=DATE:${icsDate(hw.dueDate.plusDays(1))}")
        lines.add("SUMMARY:${icsEscape(hw.title.ifBlank { "Ödev" })}")
        val description = buildString {
            append("Ders: ${hw.subject.ifBlank { "Genel" }}")
            if (hw.note.isNotBlank()) append("\nNot: ${hw.note}")
            if (hw.subtasks.isNotEmpty()) {
                append("\nAlt görevler:")
                for (s in hw.subtasks) append("\n${if (s.done) "[x]" else "[ ]"} ${s.text}")
            }
        }
        lines.add("DESCRIPTION:${icsEscape(description)}")
        lines.add("BEGIN:VALARM")
        lines.add("ACTION:DISPLAY")
        lines.add("DESCRIPTION:${icsEscape(hw.title)}")
        lines.add("TRIGGER:-PT2H")
        lines.add("END:VALARM")
        lines.add("END:VEVENT")
    }
    lines.add("END:VCALENDAR")
    return lines.joinToString("\r\n") { foldIcsLine(it) } + "\r\n"
}

/** Tek bir ödevi paylaşmak için okunaklı metin üretir. */
fun buildHomeworkShareText(hw: Homework): String = buildString {
    appendLine("📚 ${hw.title}")
    appendLine("Ders: ${hw.subject.ifBlank { "Genel" }}")
    appendLine("Teslim: ${formatLongDate(hw.dueDate)} (${relativeDueLabel(hw.dueDate, hw.isDone)})")
    if (hw.priority.key != "medium") appendLine("Öncelik: ${hw.priority.label}")
    if (hw.subtasks.isNotEmpty()) {
        appendLine("Alt görevler:")
        for (s in hw.subtasks) appendLine("  ${if (s.done) "☑" else "☐"} ${s.text}")
    }
    if (hw.note.isNotBlank()) appendLine("Not: ${hw.note.trim()}")
    append("— ÖTS (Ödev Takip Sistemi)")
}

/** HTML özel karakterlerini kaçırır. */
private fun htmlEscape(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")

/**
 * Yazdırılabilir / PDF olarak kaydedilebilir haftalık ödev listesi (HTML).
 * Tarayıcıda açılıp "Yazdır → PDF olarak kaydet" ile kullanılabilir.
 */
fun buildWeeklyPrintableHtml(homeworks: List<Homework>, baseDate: LocalDate): String {
    val pending = homeworks.filter { !it.isDone }.sortedWith(
        compareBy<Homework> { it.dueDate }.thenByDescending { it.priority.ordinal },
    )
    val endDate = baseDate.plusDays(7)
    return buildString {
        appendLine("<!DOCTYPE html>")
        appendLine("<html lang=\"tr\"><head><meta charset=\"utf-8\">")
        appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        appendLine("<title>ÖTS – Haftalık Ödev Listesi</title>")
        appendLine("<style>")
        appendLine("body{font-family:system-ui,-apple-system,'Segoe UI',Arial,sans-serif;margin:24px;color:#1b1b21;}")
        appendLine("h1{font-size:22px;margin:0 0 4px;color:#5A5892;}")
        appendLine(".meta{color:#666;font-size:13px;margin-bottom:18px;}")
        appendLine(".day{margin:18px 0 8px;font-size:15px;font-weight:700;border-bottom:2px solid #E2DFFF;padding-bottom:4px;}")
        appendLine(".item{display:flex;gap:10px;align-items:flex-start;padding:8px 0;border-bottom:1px solid #eee;}")
        appendLine(".box{width:16px;height:16px;border:2px solid #5A5892;border-radius:4px;flex:none;margin-top:2px;}")
        appendLine(".title{font-weight:600;font-size:14px;}")
        appendLine(".detail{color:#555;font-size:12px;margin-top:2px;}")
        appendLine(".badge{display:inline-block;padding:1px 7px;border-radius:999px;font-size:11px;font-weight:700;background:#FFE0D1;color:#B4460B;margin-left:6px;}")
        appendLine(".empty{color:#666;font-size:14px;}")
        appendLine("@media print{body{margin:12mm;} .item{break-inside:avoid;}}")
        appendLine("</style></head><body>")
        appendLine("<h1>ÖTS – Haftalık Ödev Listesi</h1>")
        appendLine(
            "<div class=\"meta\">${htmlEscape(formatLongDate(baseDate))} – ${htmlEscape(formatLongDate(endDate))} " +
                "• Bekleyen ödev: ${pending.size}</div>",
        )
        if (pending.isEmpty()) {
            appendLine("<p class=\"empty\">Bekleyen ödev yok. 🎉</p>")
        } else {
            val grouped = pending.groupBy { it.dueDate }.toList().sortedBy { it.first }
            for ((day, list) in grouped) {
                appendLine("<div class=\"day\">${htmlEscape(formatLongDate(day))}</div>")
                for (hw in list) {
                    appendLine("<div class=\"item\"><div class=\"box\"></div><div>")
                    val badge = if (hw.priority == com.example.proje.model.Priority.HIGH) {
                        "<span class=\"badge\">Öncelikli</span>"
                    } else if (hw.priority == com.example.proje.model.Priority.LOW) {
                        "<span class=\"badge\" style=\"background:#EEE;color:#555\">Düşük</span>"
                    } else {
                        ""
                    }
                    appendLine("<div class=\"title\">${htmlEscape(hw.title)}$badge</div>")
                    val details = buildString {
                        append(hw.subject.ifBlank { "Genel" })
                        if (hw.subtasks.isNotEmpty()) {
                            append(" • Alt görevler: ")
                            append(hw.subtasks.joinToString(", ") { "${if (it.done) "☑" else "☐"} ${it.text}" })
                        }
                        if (hw.note.isNotBlank()) append(" • Not: ${hw.note.trim()}")
                    }
                    appendLine("<div class=\"detail\">${htmlEscape(details)}</div>")
                    appendLine("</div></div>")
                }
            }
        }
        appendLine("<p class=\"meta\" style=\"margin-top:24px\">ÖTS – Ödev Takip Sistemi</p>")
        appendLine("</body></html>")
    }
}

/** Önümüzdeki günlerin ödev listesini paylaşılabilir metin olarak üretir. */
fun buildWeeklyListText(homeworks: List<Homework>, baseDate: LocalDate): String {
    val pending = homeworks.filter { !it.isDone }.sortedWith(
        compareBy<Homework> { it.dueDate }.thenByDescending { it.priority.ordinal },
    )
    return buildString {
        appendLine("📅 ÖTS – Ödev Listesi (${formatShortDate(baseDate)})")
        if (pending.isEmpty()) {
            appendLine("Bekleyen ödev yok. 🎉")
        } else {
            val grouped = pending.groupBy { it.dueDate }
            for ((day, list) in grouped) {
                appendLine()
                appendLine("${formatLongDate(day)}:")
                for (hw in list) {
                    val subject = hw.subject.ifBlank { "Genel" }
                    val priority = if (hw.priority.key == "high") " (öncelikli)" else ""
                    appendLine("  ☐ [$subject] ${hw.title}$priority")
                }
            }
        }
        append("— ÖTS (Ödev Takip Sistemi)")
    }
}
