package com.example.proje.platform

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.proje.MainActivity
import com.example.proje.R
import org.json.JSONObject

/** Uygulama genelinde erişim için Application context'i. */
object PlatformContext {
    lateinit var app: Context
        private set

    fun init(context: Context) {
        app = context.applicationContext
    }
}

/** Android'de AlarmManager + NotificationManager ile hatırlatıcı bildirimleri. */
object AndroidNotificationScheduler : NotificationScheduler {
    private const val PREFS = "ots_pending_notifications"
    private const val CHANNEL_ID = "ots_reminders"
    private const val CHANNEL_NAME = "Ödev Hatırlatıcıları"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun alarmManager(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Ödev teslim tarihi yaklaştığında gönderilen hatırlatıcılar"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun pendingIntent(
        ctx: Context,
        id: Int,
        title: String?,
        body: String?,
    ): PendingIntent {
        val intent = Intent(ctx, NotificationReceiver::class.java).apply {
            action = "com.example.proje.NOTIFICATION_$id"
            putExtra("id", id)
            if (title != null) putExtra("title", title)
            if (body != null) putExtra("body", body)
        }
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, id, intent, flags)
    }

    override fun init() {
        val ctx = PlatformContext.app
        createChannel(ctx)
        reschedulePersisted(ctx)
    }

    override fun cancelAll() {
        val ctx = PlatformContext.app
        val am = alarmManager(ctx)
        val p = prefs(ctx)
        for (key in p.all.keys) {
            val id = key.toIntOrNull() ?: continue
            am.cancel(pendingIntent(ctx, id, null, null))
        }
        p.edit().clear().apply()
    }

    override fun schedule(id: Int, triggerAtMillis: Long, title: String, body: String) {
        val ctx = PlatformContext.app
        createChannel(ctx)
        val record = JSONObject()
            .put("trigger", triggerAtMillis)
            .put("title", title)
            .put("body", body)
        prefs(ctx).edit().putString(id.toString(), record.toString()).apply()
        try {
            alarmManager(ctx).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent(ctx, id, title, body),
            )
        } catch (e: Exception) {
            println("ÖTS: Alarm kurulamadı: $e")
        }
    }

    /** Cihaz yeniden başladıktan sonra saklı bildirimleri AlarmManager'a geri yazar. */
    fun reschedulePersisted(ctx: Context) {
        createChannel(ctx)
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        for ((key, value) in p.all) {
            val id = key.toIntOrNull() ?: continue
            val raw = value as? String ?: continue
            try {
                val obj = JSONObject(raw)
                val trigger = obj.optLong("trigger", 0L)
                val title = obj.optString("title", "")
                val body = obj.optString("body", "")
                if (trigger <= now) {
                    p.edit().remove(key).apply()
                    continue
                }
                alarmManager(ctx).setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger,
                    pendingIntent(ctx, id, title, body),
                )
            } catch (_: Exception) {
            }
        }
    }

    /** Bildirim gösterildikten sonra kaydı temizler. */
    fun removeRecord(ctx: Context, id: Int) {
        prefs(ctx).edit().remove(id.toString()).apply()
    }
}

/** Planlanan hatırlatıcı zamanı gelince bildirimi gösterir. */
class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val title = intent.getStringExtra("title") ?: "ÖTS"
        val body = intent.getStringExtra("body") ?: ""
        AndroidNotificationScheduler.removeRecord(context, id)

        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            AndroidNotificationScheduler.init()
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
            val contentIntent = if (launch != null) {
                PendingIntent.getActivity(context, id, launch, flags)
            } else {
                null
            }

            val builder = NotificationCompat.Builder(context, "ots_reminders")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
            if (contentIntent != null) builder.setContentIntent(contentIntent)

            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (e: Exception) {
            println("ÖTS: Bildirim gösterilemedi: $e")
        }
    }
}

/** Cihaz yeniden başlatıldığında hatırlatıcıları yeniden kurar. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            try {
                if (!PlatformContext.isInitialized()) PlatformContext.init(context)
                AndroidNotificationScheduler.reschedulePersisted(context)
            } catch (e: Exception) {
                println("ÖTS: Hatırlatıcılar geri yüklenemedi: $e")
            }
        }
    }
}

private fun PlatformContext.isInitialized(): Boolean = try {
    app
    true
} catch (_: Exception) {
    false
}
