package com.example.proje.platform

import com.example.proje.kAppName
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/** iOS yerel bildirim planlayıcı (UNUserNotificationCenter). */
class IosNotificationScheduler : NotificationScheduler {
    override fun init() {
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(options) { _, _ -> }
    }

    override fun cancelAll() {
        UNUserNotificationCenter.currentNotificationCenter().removeAllPendingNotificationRequests()
    }

    override fun schedule(id: Int, triggerAtMillis: Long, title: String, body: String) {
        val nowMillis = NSDate().timeIntervalSince1970 * 1000.0
        val seconds = ((triggerAtMillis - nowMillis) / 1000.0).coerceAtLeast(1.0)
        val content = UNMutableNotificationContent().apply {
            this.title = title
            this.body = body
            this.sound = UNNotificationSound.defaultSound
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(seconds, repeats = false)
        val request = UNNotificationRequest.requestWithIdentifier("ots_$id", content, trigger)
        UNUserNotificationCenter.currentNotificationCenter()
            .addNotificationRequest(request, withCompletionHandler = null)
    }

    override fun scheduleDailySummary(enabled: Boolean, hour: Int, minute: Int) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removePendingNotificationRequestsWithIdentifiers(listOf(DAILY_ID))
        if (!enabled) return
        val components = NSDateComponents()
        components.hour = hour.toLong()
        components.minute = minute.toLong()
        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = true)
        val content = UNMutableNotificationContent().apply {
            this.title = kAppName
            this.body = "Bugünün ödevlerine göz atmayı unutma."
            this.sound = UNNotificationSound.defaultSound
        }
        val request = UNNotificationRequest.requestWithIdentifier(DAILY_ID, content, trigger)
        center.addNotificationRequest(request, withCompletionHandler = null)
    }

    companion object {
        private const val DAILY_ID = "ots_daily_summary"
    }
}
