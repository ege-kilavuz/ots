import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:proje/main.dart';
import 'package:proje/models/homework.dart';
import 'package:proje/utils/dates.dart';

void main() {
  group('Tarih yardımcıları', () {
    test('dateKey ve parseDateKey gidiş-dönüş', () {
      final date = DateTime(2026, 12, 18);
      expect(dateKey(date), '2026-12-18');
      expect(parseDateKey('2026-12-18'), date);
    });

    test('relativeDueLabel bugün / yarın / geçmiş / tamamlandı', () {
      final now = DateTime.now();
      expect(relativeDueLabel(now, isDone: true), 'Tamamlandı');
      expect(relativeDueLabel(now), 'Bugün teslim');
      expect(relativeDueLabel(now.add(const Duration(days: 1))), 'Yarın teslim');
      expect(relativeDueLabel(now.add(const Duration(days: 7))), '1 hafta kaldı');
      expect(relativeDueLabel(now.subtract(const Duration(days: 1))), '1 gün gecikti');
      expect(relativeDueLabel(now.subtract(const Duration(days: 3))), '3 gün gecikti');
    });
  });

  group('Homework modeli', () {
    test('JSON gidiş-dönüş bilgileri korur', () {
      final hw = Homework(
        id: 'abc',
        title: 'Matematik sayfa 45',
        subject: 'Matematik',
        dueDate: DateTime(2026, 12, 25),
        note: '12-15 arası sorular',
        photoName: 'img_1.jpg',
        questions: [QuestionItem(id: 'q1', question: '3x + 5 = 20 ise x?', answer: '5')],
        reminders: const [
          Reminder(daysBefore: 3, hour: 18, minute: 30),
          Reminder(daysBefore: 0, hour: 8, minute: 0),
        ],
      );

      final copy = Homework.fromJson(hw.toJson());

      expect(copy.id, 'abc');
      expect(copy.title, 'Matematik sayfa 45');
      expect(copy.subject, 'Matematik');
      expect(copy.dueDate, DateTime(2026, 12, 25));
      expect(copy.note, '12-15 arası sorular');
      expect(copy.photoName, 'img_1.jpg');
      expect(copy.questions.length, 1);
      expect(copy.questions.first.question, '3x + 5 = 20 ise x?');
      expect(copy.questions.first.answer, '5');
      expect(copy.reminders.length, 2);
      expect(copy.reminders.first.daysBefore, 3);
      expect(copy.reminders.first.hour, 18);
      expect(copy.reminders.first.minute, 30);
      expect(copy.reminders.first.fullLabel, '3 gün önce, 18:30');
      expect(copy.reminders.last.fullLabel, 'Teslim günü, 08:00');
      expect(copy.isDone, isFalse);
    });

    test('eski/eksik JSON alanlarıyla da açılabilir', () {
      final hw = Homework.fromJson({'id': 'x', 'title': 'Türkçe', 'dueDate': '2026-12-20'});
      expect(hw.subject, 'Genel');
      expect(hw.questions, isEmpty);
      expect(hw.dueDate, DateTime(2026, 12, 20));
      // Hatırlatıcı alanı olmayan eski kayıtlara varsayılanlar eklenir.
      expect(hw.reminders.length, 2);
      expect(hw.reminders.first.fullLabel, '1 gün önce, 19:00');
      expect(hw.reminders.last.fullLabel, 'Teslim günü, 09:00');
    });

    test('Reminder etiketleri Türkçe biçimlenir', () {
      expect(const Reminder(daysBefore: 0, hour: 9, minute: 5).fullLabel, 'Teslim günü, 09:05');
      expect(const Reminder(daysBefore: 1, hour: 19, minute: 0).fullLabel, '1 gün önce, 19:00');
      expect(const Reminder(daysBefore: 2, hour: 20, minute: 15).fullLabel, '2 gün önce, 20:15');
      expect(const Reminder(daysBefore: 7, hour: 21, minute: 0).fullLabel, '1 hafta önce, 21:00');
    });
  });

  testWidgets('ÖTS uygulaması açılır ve temel başlıkları gösterir', (tester) async {
    await tester.pumpWidget(const OtsApp());
    await tester.pumpAndSettle();

    expect(find.text('ÖTS'), findsOneWidget);
    expect(find.text('Takvim'), findsOneWidget);
    expect(find.text('Ödevler'), findsOneWidget);
    expect(find.text('Ödev Ekle'), findsAtLeastNWidgets(1));
  });

  testWidgets('Ödev ekleme akışı: form doldurulur, listede ve detayda görünür', (tester) async {
    await tester.pumpWidget(const OtsApp());
    await tester.pumpAndSettle();

    // "Ödev Ekle" butonuna bas ve formu aç.
    await tester.tap(find.widgetWithText(FloatingActionButton, 'Ödev Ekle'));
    await tester.pumpAndSettle();
    expect(find.text('Yeni Ödev'), findsOneWidget);

    // Başlık ve ders gir.
    await tester.enterText(
      find.widgetWithText(TextFormField, 'Ödev başlığı'),
      'Fen Bilimleri deney raporu',
    );
    await tester.tap(find.widgetWithText(ChoiceChip, 'Fen Bilimleri'));
    await tester.pump();

    // Yeni bir hatırlatıcı ekle: "3 gün önce" (varsayılan saat 19:00).
    final formScrollable = find.byType(Scrollable).first;
    await tester.scrollUntilVisible(
      find.text('Bir hatırlatıcı daha ekle'),
      200,
      scrollable: formScrollable,
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Bir hatırlatıcı daha ekle'));
    await tester.pumpAndSettle();
    expect(find.text('Hatırlatıcı Ekle'), findsOneWidget);
    await tester.tap(find.widgetWithText(ChoiceChip, '3 gün önce'));
    await tester.pump();
    expect(find.text('3 gün önce, 19:00 bildirimi gönderilecek'), findsOneWidget);
    await tester.tap(find.widgetWithText(FilledButton, 'Ekle'));
    await tester.pumpAndSettle();
    expect(find.text('3 gün önce, 19:00'), findsOneWidget);

    // Kaydet (AppBar'daki buton her zaman görünür).
    await tester.tap(find.widgetWithText(FilledButton, 'Kaydet'));
    await tester.pumpAndSettle();

    // Takvim sayfasında bugünün ödevleri arasında görünmeli (listeyi kaydırarak bak).
    final scrollable = find.byType(Scrollable).first;
    await tester.scrollUntilVisible(
      find.text('Fen Bilimleri deney raporu'),
      250,
      scrollable: scrollable,
    );
    await tester.pumpAndSettle();
    expect(find.text('Fen Bilimleri deney raporu'), findsOneWidget);

    // Detaya git.
    await tester.tap(find.text('Fen Bilimleri deney raporu'));
    await tester.pumpAndSettle();
    expect(find.text('Ödev Detayı'), findsOneWidget);
    expect(find.text('Fen Bilimleri'), findsAtLeastNWidgets(1));

    // Hatırlatıcılar detayda görünmeli: 3 özel + 2 varsayılan.
    final detailScrollable = find.byType(Scrollable).first;
    await tester.scrollUntilVisible(
      find.text('3 gün önce, 19:00'),
      200,
      scrollable: detailScrollable,
    );
    expect(find.text('3 gün önce, 19:00'), findsOneWidget);
    expect(find.text('1 gün önce, 19:00'), findsOneWidget);
    expect(find.text('Teslim günü, 09:00'), findsOneWidget);

    // Tamamlandı butonu sayfanın altında.
    await tester.scrollUntilVisible(
      find.text('Tamamlandı olarak işaretle'),
      200,
      scrollable: detailScrollable,
    );
    expect(find.text('Tamamlandı olarak işaretle'), findsOneWidget);
  });
}
