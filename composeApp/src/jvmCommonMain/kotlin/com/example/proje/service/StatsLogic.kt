package com.example.proje.service

import com.example.proje.model.Homework
import com.example.proje.model.Priority
import java.time.LocalDate
import java.time.ZoneId

/** Tek bir günün istatistiği. */
data class DayStat(
    val date: LocalDate,
    val completed: Int,
    val due: Int,
)

/** Ders bazında ödev dağılımı. */
data class SubjectStat(
    val subject: String,
    val total: Int,
    val done: Int,
)

/** Ana ekran/istatistik özeti. */
data class StatsSummary(
    val total: Int,
    val pending: Int,
    val overdue: Int,
    val completed: Int,
    val weekCompleted: Int,
    val weekDue: Int,
    val monthCompleted: Int,
    val streakDays: Int,
    val last7Days: List<DayStat>,
    val bySubject: List<SubjectStat>,
    val busiestUpcoming: Pair<LocalDate, Int>?,
)

/** Akıllı çalışma planındaki bir gün. */
data class StudyPlanDay(
    val date: LocalDate,
    val items: List<StudyPlanItem>,
)

data class StudyPlanItem(
    val homeworkId: String,
    val title: String,
    val subject: String,
    val priority: Priority,
    val dueDate: LocalDate,
)

/** Tamamlanma tarihi: completedAt varsa onun günü, yoksa teslim tarihi. */
fun completionDate(hw: Homework): LocalDate =
    hw.completedAt?.atZone(ZoneId.systemDefault())?.toLocalDate() ?: hw.dueDate

/** Ödev listesinden istatistikleri hesaplar. */
fun computeStats(items: List<Homework>, baseDate: LocalDate): StatsSummary {
    val pendingItems = items.filter { !it.isDone }
    val doneItems = items.filter { it.isDone }
    val overdue = pendingItems.count { it.dueDate.isBefore(baseDate) }

    val completionDates = doneItems.map { completionDate(it) }.toSet()
    val dueDates = items.map { it.dueDate }

    fun completedOn(day: LocalDate): Int = doneItems.count { completionDate(it) == day }
    fun dueOn(day: LocalDate): Int = dueDates.count { it == day }

    val last7 = (6 downTo 0).map { offset ->
        val day = baseDate.minusDays(offset.toLong())
        DayStat(date = day, completed = completedOn(day), due = dueOn(day))
    }

    val weekStart = baseDate.minusDays(6)
    val weekCompleted = doneItems.count {
        val d = completionDate(it)
        !d.isBefore(weekStart) && !d.isAfter(baseDate)
    }
    val weekDue = items.count { !it.dueDate.isBefore(weekStart) && !it.dueDate.isAfter(baseDate.plusDays(7)) }
    val monthStart = baseDate.withDayOfMonth(1)
    val monthCompleted = doneItems.count {
        val d = completionDate(it)
        !d.isBefore(monthStart) && !d.isAfter(baseDate)
    }

    // Seri: bugün (veya henüz tamamlanmadıysa dünden geriye) üst üste ödev tamamlanan gün sayısı.
    var streak = 0
    var cursor = if (completionDates.contains(baseDate)) baseDate else baseDate.minusDays(1)
    while (completionDates.contains(cursor)) {
        streak++
        cursor = cursor.minusDays(1)
    }

    val bySubject = items
        .groupBy { it.subject.trim().ifEmpty { "Genel" } }
        .map { (subject, list) -> SubjectStat(subject, list.size, list.count { it.isDone }) }
        .sortedWith(compareByDescending<SubjectStat> { it.total }.thenBy { it.subject })
        .take(8)

    // Önümüzdeki 7 gün içinde en yoğun gün.
    val upcoming = (0..7).map { offset ->
        val day = baseDate.plusDays(offset.toLong())
        day to pendingItems.count { it.dueDate == day }
    }.filter { it.second > 0 }.maxByOrNull { it.second }

    return StatsSummary(
        total = items.size,
        pending = pendingItems.size,
        overdue = overdue,
        completed = doneItems.size,
        weekCompleted = weekCompleted,
        weekDue = weekDue,
        monthCompleted = monthCompleted,
        streakDays = streak,
        last7Days = last7,
        bySubject = bySubject,
        busiestUpcoming = upcoming,
    )
}

/**
 * Bekleyen ödevleri öncelik ve teslim tarihine göre günlere böler.
 * Her güne en fazla [maxPerDay] çalışma oturumu koyar; teslim tarihi yakın olanlar önce gelir.
 */
fun buildStudyPlan(
    items: List<Homework>,
    baseDate: LocalDate,
    days: Int = 7,
    maxPerDay: Int = 2,
): List<StudyPlanDay> {
    val pending = items.filter { !it.isDone }
    val buckets = LinkedHashMap<LocalDate, MutableList<StudyPlanItem>>()
    for (offset in 0 until days) {
        buckets[baseDate.plusDays(offset.toLong())] = ArrayList()
    }
    val sorted = pending.sortedWith(
        compareBy<Homework> { it.dueDate }.thenByDescending { it.priority.ordinal },
    )
    for (hw in sorted) {
        val lastDay = minOf(hw.dueDate, baseDate.plusDays((days - 1).toLong()))
        if (lastDay.isBefore(baseDate)) {
            // Gecikmiş ödevler bugüne eklenir.
            buckets.getValue(baseDate).add(
                StudyPlanItem(hw.id, hw.title, hw.subject, hw.priority, hw.dueDate),
            )
            continue
        }
        var target: LocalDate? = null
        var cursor = baseDate
        while (!cursor.isAfter(lastDay)) {
            if ((buckets[cursor]?.size ?: 0) < maxPerDay) {
                target = cursor
                break
            }
            cursor = cursor.plusDays(1)
        }
        if (target == null) {
            // Tüm günler doluysa teslim gününe (ya da bugüne) ekle.
            target = if (lastDay.isBefore(baseDate)) baseDate else lastDay
        }
        buckets.getOrPut(target) { ArrayList() }.add(
            StudyPlanItem(hw.id, hw.title, hw.subject, hw.priority, hw.dueDate),
        )
    }
    return buckets.map { (date, list) -> StudyPlanDay(date, list) }
}
