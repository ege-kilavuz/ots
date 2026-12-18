import 'dart:math';

import '../utils/dates.dart';

/// Benzersiz kimlik üretir (zaman + rastgele sayı).
String newId() {
  final rand = Random();
  final time = DateTime.now().microsecondsSinceEpoch.toRadixString(36);
  final rnd = rand.nextInt(1 << 30).toRadixString(36);
  return '$time$rnd';
}

/// Ödeve bağlı tek bir soru ve cevabı.
class QuestionItem {
  QuestionItem({required this.id, required this.question, required this.answer});

  final String id;
  final String question;
  final String answer;

  Map<String, dynamic> toJson() => {
        'id': id,
        'question': question,
        'answer': answer,
      };

  factory QuestionItem.fromJson(Map<String, dynamic> json) => QuestionItem(
        id: (json['id'] as String?) ?? newId(),
        question: (json['question'] as String?) ?? '',
        answer: (json['answer'] as String?) ?? '',
      );
}

/// Teslim tarihinden [daysBefore] gün önce, [hour]:[minute] saatinde
/// gönderilecek bir hatırlatıcı.
class Reminder {
  const Reminder({required this.daysBefore, required this.hour, required this.minute});

  /// Teslimden kaç gün önce hatırlatılacak (0 = teslim günü).
  final int daysBefore;
  final int hour;
  final int minute;

  Map<String, dynamic> toJson() => {
        'daysBefore': daysBefore,
        'hour': hour,
        'minute': minute,
      };

  factory Reminder.fromJson(Map<String, dynamic> json) => Reminder(
        daysBefore: (json['daysBefore'] as num?)?.toInt() ?? 0,
        hour: (json['hour'] as num?)?.toInt() ?? 9,
        minute: (json['minute'] as num?)?.toInt() ?? 0,
      );

  /// Örn: "09:00"
  String get timeText => '${hour.toString().padLeft(2, '0')}:${minute.toString().padLeft(2, '0')}';

  /// Örn: "Teslim günü", "1 gün önce", "1 hafta önce"
  String get label {
    if (daysBefore <= 0) return 'Teslim günü';
    if (daysBefore == 1) return '1 gün önce';
    if (daysBefore == 7) return '1 hafta önce';
    return '$daysBefore gün önce';
  }

  /// Örn: "1 gün önce, 19:00"
  String get fullLabel => '$label, $timeText';
}

/// Yeni ödevlere otomatik eklenen varsayılan hatırlatıcılar.
List<Reminder> defaultReminders() => const [
      Reminder(daysBefore: 1, hour: 19, minute: 0),
      Reminder(daysBefore: 0, hour: 9, minute: 0),
    ];

/// Ödevin teslim durumu.
enum HomeworkStatus { overdue, today, upcoming, done }

/// Tek bir ödev kaydı.
class Homework {
  Homework({
    required this.id,
    required this.title,
    required this.subject,
    required this.dueDate,
    this.note = '',
    this.photoName,
    List<QuestionItem>? questions,
    List<Reminder>? reminders,
    this.isDone = false,
    this.groupCode,
    this.addedBy = '',
    DateTime? createdAt,
    DateTime? updatedAt,
  })  : questions = questions ?? <QuestionItem>[],
        reminders = reminders ?? defaultReminders(),
        createdAt = createdAt ?? DateTime.now(),
        updatedAt = updatedAt ?? createdAt ?? DateTime.now();

  final String id;
  String title;
  String subject;

  /// Teslim tarihi (saat bilgisi olmadan, gün bazında).
  DateTime dueDate;
  String note;

  /// Uygulama klasöründeki fotoğraf dosyasının adı (yoksa null).
  String? photoName;
  List<QuestionItem> questions;

  /// Bu ödev için planlanacak hatırlatıcılar (boş liste = hatırlatma yok).
  List<Reminder> reminders;
  bool isDone;

  /// Eşleşme grubunun kodu. `null` ise ödev kişiseldir (sadece bu cihazda).
  String? groupCode;

  /// Eşleşme ödevini ekleyen kişinin adı (kişisel ödevlerde boş).
  String addedBy;

  /// Son değişiklik zamanı. Eşleşme senkronizasyonunda hangi tarafın daha
  /// yeni olduğunu anlamak için kullanılır.
  DateTime updatedAt;

  final DateTime createdAt;

  bool get isGroupHomework => groupCode != null && groupCode!.isNotEmpty;

  HomeworkStatus get status {
    if (isDone) return HomeworkStatus.done;
    final diff = daysFromToday(dueDate);
    if (diff < 0) return HomeworkStatus.overdue;
    if (diff == 0) return HomeworkStatus.today;
    return HomeworkStatus.upcoming;
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'subject': subject,
        'dueDate': dateKey(dueDate),
        'note': note,
        'photoName': photoName,
        'questions': questions.map((q) => q.toJson()).toList(),
        'reminders': reminders.map((r) => r.toJson()).toList(),
        'isDone': isDone,
        'groupCode': groupCode,
        'addedBy': addedBy,
        'updatedAt': updatedAt.toUtc().toIso8601String(),
        'createdAt': createdAt.toIso8601String(),
      };

  /// Eşleşme grubuna gönderilen biçim. Tamamlanma durumu (`isDone`) ve
  /// fotoğraf herkeste ayrı kalsın diye bu biçime dahil edilmez.
  Map<String, dynamic> toSyncJson() => {
        'id': id,
        'title': title,
        'subject': subject,
        'dueDate': dateKey(dueDate),
        'note': note,
        'questions': questions.map((q) => q.toJson()).toList(),
        'reminders': reminders.map((r) => r.toJson()).toList(),
        'addedBy': addedBy,
        'updatedAt': updatedAt.toUtc().toIso8601String(),
      };

  /// Sunucudan gelen daha yeni bir sürümü bu ödeve uygular.
  /// Yerel `isDone`, fotoğraf ve grup bilgisi korunur.
  void applySyncJson(Map<String, dynamic> json) {
    final remote = Homework.fromJson(json);
    title = remote.title;
    subject = remote.subject;
    dueDate = remote.dueDate;
    note = remote.note;
    questions = remote.questions;
    reminders = remote.reminders;
    addedBy = remote.addedBy;
    updatedAt = remote.updatedAt;
  }

  factory Homework.fromJson(Map<String, dynamic> json) => Homework(
        id: (json['id'] as String?) ?? newId(),
        title: (json['title'] as String?) ?? '',
        subject: (json['subject'] as String?) ?? 'Genel',
        dueDate: parseDateKey((json['dueDate'] as String?) ?? dateKey(DateTime.now())),
        note: (json['note'] as String?) ?? '',
        photoName: json['photoName'] as String?,
        questions: ((json['questions'] as List?) ?? const <dynamic>[])
            .whereType<Map<String, dynamic>>()
            .map(QuestionItem.fromJson)
            .toList(),
        reminders: json['reminders'] is List
            ? (json['reminders'] as List)
                .whereType<Map<String, dynamic>>()
                .map(Reminder.fromJson)
                .toList()
            : defaultReminders(),
        isDone: (json['isDone'] as bool?) ?? false,
        groupCode: json['groupCode'] as String?,
        addedBy: (json['addedBy'] as String?) ?? '',
        createdAt: DateTime.tryParse((json['createdAt'] as String?) ?? '') ?? DateTime.now(),
        updatedAt: DateTime.tryParse((json['updatedAt'] as String?) ?? ''),
      );
}
