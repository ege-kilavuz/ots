import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:flutter_timezone/flutter_timezone.dart';
import 'package:timezone/data/latest_all.dart' as tzdata;
import 'package:timezone/timezone.dart' as tz;

import '../app_constants.dart';
import '../models/homework.dart';
import '../utils/dates.dart';

/// Ödev teslim tarihi yaklaşınca yerel bildirim gönderen servis.
///
/// Her yapılmamış ödevin kendi `reminders` listesi planlanır. Yeni ödevlerde
/// varsayılan olarak "1 gün önce 19:00" ve "teslim günü 09:00" bulunur;
/// kullanıcı bunları değiştirebilir, silebilir veya yeni hatırlatıcı ekleyebilir.
class NotificationService {
  NotificationService._internal();

  static final NotificationService instance = NotificationService._internal();

  final FlutterLocalNotificationsPlugin _plugin = FlutterLocalNotificationsPlugin();
  bool _initialized = false;

  static const AndroidNotificationDetails _androidDetails = AndroidNotificationDetails(
    'ots_homework_reminders',
    'Ödev Hatırlatıcıları',
    channelDescription: 'Ödev teslim tarihi yaklaşınca gönderilen hatırlatmalar',
    importance: Importance.high,
    priority: Priority.high,
  );

  static const NotificationDetails _details = NotificationDetails(
    android: _androidDetails,
    windows: WindowsNotificationDetails(),
  );

  Future<void> init() async {
    if (_initialized) return;
    try {
      tzdata.initializeTimeZones();
      try {
        final info = await FlutterTimezone.getLocalTimezone();
        tz.setLocalLocation(tz.getLocation(info.identifier));
      } catch (_) {
        tz.setLocalLocation(tz.getLocation('Europe/Istanbul'));
      }

      const settings = InitializationSettings(
        android: AndroidInitializationSettings('@mipmap/ic_launcher'),
        windows: WindowsInitializationSettings(
          appName: kAppName,
          appUserModelId: 'com.example.ots.tracker',
          guid: 'c1f0e5a2-7b3d-4f6e-9a8b-2d4c6e8f0a1b',
        ),
      );

      await _plugin.initialize(settings: settings);
      _initialized = true;
      await requestPermission();
    } catch (e) {
      debugPrint('ÖTS: Bildirimler başlatılamadı: $e');
    }
  }

  /// Android 13+ için bildirim izni ister.
  Future<void> requestPermission() async {
    try {
      if (Platform.isAndroid) {
        await _plugin
            .resolvePlatformSpecificImplementation<AndroidFlutterLocalNotificationsPlugin>()
            ?.requestNotificationsPermission();
      }
    } catch (e) {
      debugPrint('ÖTS: Bildirim izni istenemedi: $e');
    }
  }

  /// Tüm planlanmış bildirimleri iptal edip güncel ödevlere göre yeniden planlar.
  Future<void> rescheduleAll(List<Homework> homeworks) async {
    if (!_initialized) return;
    try {
      await _plugin.cancelAll();
    } catch (e) {
      debugPrint('ÖTS: Bildirimler temizlenemedi: $e');
    }

    final now = DateTime.now();
    for (final hw in homeworks) {
      if (hw.isDone) continue;

      final due = dateOnly(hw.dueDate);
      final baseId = hw.id.hashCode & 0x7fffffff;
      final body = _bodyFor(hw);

      // Ödevin kendi hatırlatıcı listesini planla.
      for (var i = 0; i < hw.reminders.length; i++) {
        final reminder = hw.reminders[i];
        final when = DateTime(
          due.year,
          due.month,
          due.day - reminder.daysBefore,
          reminder.hour,
          reminder.minute,
        );
        if (!when.isAfter(now)) continue; // Geçmiş zamanlar atlanır.

        final title = switch (reminder.daysBefore) {
          0 => '$kAppName • Bugün teslim: ${hw.title}',
          1 => '$kAppName • Yarın teslim: ${hw.title}',
          _ => '$kAppName • ${reminder.daysBefore} gün kaldı: ${hw.title}',
        };
        await _schedule(
          id: Object.hash(baseId, i) & 0x7fffffff,
          when: when,
          title: title,
          body: body,
        );
      }
    }
  }

  String _bodyFor(Homework hw) {
    final note = hw.note.trim().replaceAll(RegExp(r'\s+'), ' ');
    final suffix = note.isEmpty ? '' : ' • $note';
    final text = '${hw.subject} dersi$suffix';
    return text.length > 120 ? '${text.substring(0, 117)}...' : text;
  }

  Future<void> _schedule({
    required int id,
    required DateTime when,
    required String title,
    required String body,
  }) async {
    try {
      final scheduled = tz.TZDateTime.from(when, tz.local);
      if (!scheduled.isAfter(DateTime.now())) return;
      await _plugin.zonedSchedule(
        id: id,
        title: title,
        body: body,
        scheduledDate: scheduled,
        notificationDetails: _details,
        androidScheduleMode: AndroidScheduleMode.inexactAllowWhileIdle,
        payload: 'homework',
      );
    } catch (e) {
      debugPrint('ÖTS: Bildirim planlanamadı: $e');
    }
  }
}
