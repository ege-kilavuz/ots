package com.example.proje.service

import com.example.proje.data.AppSettings
import com.example.proje.kAppName
import com.example.proje.model.Homework
import com.example.proje.platform.AppEnvironment
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Ödev teslim tarihi yaklaşınca yerel bildirim gönderen servis.
 *
 * Her yapılmamış ödevin kendi `reminders` listesi planlanır. Yeni ödevlerde
 * varsayılan olarak "1 gün önce 19:00" ve "teslim günü 09:00" bulunur.
 */
class NotificationService private constructor() {
    companion object {
        val instance: NotificationService by lazy { NotificationService() }
    }

    private var initialized = false
    private val scheduler get() = AppEnvironment.notificationScheduler

    fun init() {
        if (initialized) return
        try {
            scheduler.init()
            initialized = true
        } catch (e: Exception) {
            println("ÖTS: Bildirimler başlatılamadı: $e")
        }
    }

    /** Tüm planlanmış bildirimleri iptal edip güncel ödevlere göre yeniden planlar. */
    fun rescheduleAll(homeworks: List<Homework>) {
        if (!initialized) return
        try {
            scheduler.cancelAll()
        } catch (e: Exception) {
            println("ÖTS: Bildirimler temizlenemedi: $e")
        }

        val now = ZonedDateTime.now()
        val zone = ZoneId.systemDefault()
        for (hw in homeworks) {
            if (hw.isDone) continue
            val due = hw.dueDate
            val baseId = hw.id.hashCode() and 0x7fffffff
            val body = bodyFor(hw)

            hw.reminders.forEachIndexed { i, reminder ->
                val whenTime = due.minusDays(reminder.daysBefore.toLong())
                    .atTime(reminder.hour, reminder.minute)
                    .atZone(zone)
                if (!whenTime.isAfter(now)) return@forEachIndexed

                val title = when (reminder.daysBefore) {
                    0 -> "$kAppName • Bugün teslim: ${hw.title}"
                    1 -> "$kAppName • Yarın teslim: ${hw.title}"
                    else -> "$kAppName • ${reminder.daysBefore} gün kaldı: ${hw.title}"
                }
                val id = (baseId * 31 + i) and 0x7fffffff
                try {
                    if (whenTime.toInstant().toEpochMilli() > System.currentTimeMillis()) {
                        scheduler.schedule(id, whenTime.toInstant().toEpochMilli(), title, body)
                    }
                } catch (e: Exception) {
                    println("ÖTS: Bildirim planlanamadı: $e")
                }
            }
        }
    }

    /** Günlük sabah özeti ayarına göre platform zamanlayıcısını günceller. */
    fun rescheduleDailySummary() {
        if (!initialized) return
        try {
            val settings = AppSettings.instance
            scheduler.scheduleDailySummary(
                enabled = settings.dailySummaryEnabled,
                hour = settings.dailySummaryHour,
                minute = settings.dailySummaryMinute,
            )
        } catch (e: Exception) {
            println("ÖTS: Günlük özet planlanamadı: $e")
        }
    }

    fun bodyFor(hw: Homework): String {
        val note = hw.note.trim().replace(Regex("\\s+"), " ")
        val suffix = if (note.isEmpty()) "" else " • $note"
        val text = "${hw.subject} dersi$suffix"
        return if (text.length > 120) "${text.substring(0, 117)}..." else text
    }
}
