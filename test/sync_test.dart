import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'package:proje/data/homework_store.dart';
import 'package:proje/main.dart';
import 'package:proje/models/homework.dart';
import 'package:proje/screens/homework_detail_page.dart';
import 'package:proje/services/sync_merge.dart';

Map<String, dynamic> liveItem(String id, String title, String updatedAt, {String addedBy = 'Ali'}) => {
      'id': id,
      'title': title,
      'subject': 'Matematik',
      'dueDate': '2026-12-25',
      'note': 'Sayfa 45-48',
      'questions': <Map<String, dynamic>>[],
      'reminders': <Map<String, dynamic>>[],
      'addedBy': addedBy,
      'updatedAt': updatedAt,
    };

Map<String, dynamic> deletedItem(String id, String updatedAt) => {
      'id': id,
      'deleted': true,
      'updatedAt': updatedAt,
    };

void main() {
  group('Homework eşleşme biçimi', () {
    test('toSyncJson tamamlanma, fotoğraf ve grup kodunu içermez', () {
      final hw = Homework(
        id: 'h1',
        title: 'Fen ödevi',
        subject: 'Fen Bilimleri',
        dueDate: DateTime(2026, 12, 25),
        note: 'Deney raporu',
        photoName: 'img.jpg',
        groupCode: 'K7M2QX',
        addedBy: 'Ayşe',
        isDone: true,
        updatedAt: DateTime.utc(2026, 12, 18, 10, 30),
      );
      final json = hw.toSyncJson();
      expect(json.containsKey('isDone'), isFalse);
      expect(json.containsKey('photoName'), isFalse);
      expect(json.containsKey('groupCode'), isFalse);
      expect(json['title'], 'Fen ödevi');
      expect(json['dueDate'], '2026-12-25');
      expect(json['addedBy'], 'Ayşe');
      expect(json['updatedAt'], '2026-12-18T10:30:00.000Z');
    });

    test('applySyncJson sunucu sürümünü uygular, yerel isDone/fotoğraf/kod korunur', () {
      final hw = Homework(
        id: 'h1',
        title: 'Eski başlık',
        subject: 'Matematik',
        dueDate: DateTime(2026, 12, 20),
        photoName: 'benim_foto.jpg',
        groupCode: 'K7M2QX',
        isDone: true,
        updatedAt: DateTime.utc(2026, 12, 18, 9),
      );
      final remote = Homework(
        id: 'h1',
        title: 'Yeni başlık',
        subject: 'Matematik',
        dueDate: DateTime(2026, 12, 22),
        note: 'Güncel not',
        addedBy: 'Ali',
        updatedAt: DateTime.utc(2026, 12, 18, 11),
      ).toSyncJson();

      hw.applySyncJson(remote);

      expect(hw.title, 'Yeni başlık');
      expect(hw.dueDate, DateTime(2026, 12, 22));
      expect(hw.note, 'Güncel not');
      expect(hw.addedBy, 'Ali');
      expect(hw.updatedAt, DateTime.utc(2026, 12, 18, 11));
      expect(hw.isDone, isTrue, reason: 'Tamamlandı işareti cihazda kalmalı');
      expect(hw.photoName, 'benim_foto.jpg');
      expect(hw.groupCode, 'K7M2QX');
    });

    test('groupCode, addedBy ve updatedAt JSON gidiş-dönüşte korunur', () {
      final hw = Homework(
        id: 'g1',
        title: 'Ortak ödev',
        subject: 'Türkçe',
        dueDate: DateTime(2026, 12, 24),
        groupCode: 'K7M2QX',
        addedBy: 'Mehmet',
        updatedAt: DateTime.utc(2026, 12, 18, 12),
      );
      final copy = Homework.fromJson(hw.toJson());
      expect(copy.groupCode, 'K7M2QX');
      expect(copy.isGroupHomework, isTrue);
      expect(copy.addedBy, 'Mehmet');
      expect(copy.updatedAt, DateTime.utc(2026, 12, 18, 12));
    });
  });

  group('Eşleşme birleştirme (mergeGroupItems)', () {
    test('sunucudaki yeni ödev cihaza eklenir, yazma gerekmez', () {
      final result = mergeGroupItems(
        localItems: const [],
        remoteItems: [liveItem('a', 'Arkadaşın ödevi', '2026-12-18T10:00:00.000Z')],
        localTombstones: const {},
      );
      expect(result.toAdd.map((e) => e['id']), ['a']);
      expect(result.toUpdate, isEmpty);
      expect(result.toDeleteIds, isEmpty);
      expect(result.pushNeeded, isFalse);
    });

    test('cihazdaki yeni ödev sunucuya gönderilir', () {
      final result = mergeGroupItems(
        localItems: [liveItem('a', 'Benim ödevim', '2026-12-18T10:00:00.000Z', addedBy: 'Ben')],
        remoteItems: const [],
        localTombstones: const {},
      );
      expect(result.toAdd, isEmpty);
      expect(result.pushNeeded, isTrue);
      expect(result.toPush.single['title'], 'Benim ödevim');
      expect(result.toPush.single.containsKey('deleted'), isFalse);
    });

    test('aynı ödevde daha yeni sürüm kazanır', () {
      final older = liveItem('a', 'Eski', '2026-12-18T10:00:00.000Z');
      final newer = liveItem('a', 'Yeni', '2026-12-18T11:00:00.000Z');

      // Sunucu daha yeni -> cihaz güncellenir, geri yazmaya gerek yok.
      final remoteNewer = mergeGroupItems(
        localItems: [older],
        remoteItems: [newer],
        localTombstones: const {},
      );
      expect(remoteNewer.toUpdate.single['title'], 'Yeni');
      expect(remoteNewer.pushNeeded, isFalse);

      // Cihaz daha yeni -> sunucuya yazılır.
      final localNewer = mergeGroupItems(
        localItems: [newer],
        remoteItems: [older],
        localTombstones: const {},
      );
      expect(localNewer.toUpdate, isEmpty);
      expect(localNewer.pushNeeded, isTrue);
      expect(localNewer.toPush.single['title'], 'Yeni');
    });

    test('arkadaşın sildiği ödev cihazdan da silinir ve silme kaydı saklanır', () {
      final local = [liveItem('a', 'Silinecek', '2026-12-18T10:00:00.000Z')];
      final remote = [deletedItem('a', '2026-12-18T11:00:00.000Z')];
      final result = mergeGroupItems(
        localItems: local,
        remoteItems: remote,
        localTombstones: const {},
      );
      expect(result.toDeleteIds, ['a']);
      expect(result.toAdd, isEmpty);
      expect(result.pushNeeded, isFalse);
      expect(result.tombstones['a'], '2026-12-18T11:00:00.000Z');
    });

    test('cihazda silinen ödev sunucudaki canlı sürümü ezer (silme kaydı gönderilir)', () {
      final result = mergeGroupItems(
        localItems: const [],
        remoteItems: [liveItem('a', 'Hâlâ sunucuda', '2026-12-18T10:00:00.000Z')],
        localTombstones: const {'a': '2026-12-18T12:00:00.000Z'},
      );
      expect(result.toAdd, isEmpty, reason: 'Silinen öğe geri eklenmemeli');
      expect(result.toUpdate, isEmpty);
      expect(result.pushNeeded, isTrue);
      expect(result.toPush.any((e) => e['id'] == 'a' && e['deleted'] == true), isTrue);
    });

    test('silindikten sonra sunucuda düzenlenen ödev geri gelir', () {
      final result = mergeGroupItems(
        localItems: const [],
        remoteItems: [liveItem('a', 'Düzenlendi', '2026-12-18T13:00:00.000Z')],
        localTombstones: const {'a': '2026-12-18T12:00:00.000Z'},
      );
      expect(result.toAdd.single['title'], 'Düzenlendi');
      expect(result.tombstones.containsKey('a'), isFalse);
      expect(result.pushNeeded, isFalse);
    });

    test('silindikten sonra cihazda düzenlenen ödev silinmez, sunucuya geri yazılır', () {
      final localEdited = liveItem('a', 'Yerelde düzenlendi', '2026-12-18T13:00:00.000Z');
      final result = mergeGroupItems(
        localItems: [localEdited],
        remoteItems: [deletedItem('a', '2026-12-18T12:00:00.000Z')],
        localTombstones: const {},
      );
      expect(result.toDeleteIds, isEmpty);
      expect(result.tombstones.containsKey('a'), isFalse);
      expect(result.pushNeeded, isTrue);
      expect(result.toPush.any((e) => e['id'] == 'a' && e['deleted'] != true), isTrue);
    });

    test('iki taraf aynı durumdaysa yazma gerekmez', () {
      final items = [
        liveItem('b', 'B', '2026-12-18T10:00:00.000Z'),
        liveItem('a', 'A', '2026-12-18T10:00:00.000Z'),
      ];
      final result = mergeGroupItems(
        localItems: items,
        remoteItems: items.reversed.toList(),
        localTombstones: const {},
      );
      expect(result.toAdd, isEmpty);
      expect(result.toUpdate, isEmpty);
      expect(result.toDeleteIds, isEmpty);
      expect(result.pushNeeded, isFalse);
    });
  });

  group('Eşleşme arayüzü', () {
    testWidgets('Eşleşme sekmesi kurulum ekranını gösterir', (tester) async {
      await tester.pumpWidget(const OtsApp());
      await tester.pumpAndSettle();

      expect(find.text('Ödev Ekle'), findsOneWidget);
      expect(find.text('Eşleşme Ödevi Ekle'), findsOneWidget);

      await tester.tap(find.text('Eşleşme'));
      await tester.pumpAndSettle();

      expect(find.text('Arkadaşlarınla ortak ödev'), findsOneWidget);
      expect(find.text('Kaydet ve Bağlan'), findsOneWidget);

      // Yardım kartı sayfanın altında; önce görünür hale getir.
      await tester.scrollUntilVisible(
        find.text('Firebase bilgilerini nasıl alırım?'),
        250,
        scrollable: find.byType(Scrollable).first,
      );
      await tester.pumpAndSettle();

      // Yardım adımları açılınca Firebase adresi görünmeli.
      await tester.tap(find.text('Firebase bilgilerini nasıl alırım?'));
      await tester.pumpAndSettle();
      expect(find.textContaining('console.firebase.google.com'), findsOneWidget);
    });

    testWidgets('Grup yokken "Eşleşme Ödevi Ekle" Eşleşme sekmesine yönlendirir', (tester) async {
      await tester.pumpWidget(const OtsApp());
      await tester.pumpAndSettle();

      await tester.tap(find.widgetWithText(FloatingActionButton, 'Eşleşme Ödevi Ekle'));
      await tester.pumpAndSettle();

      expect(find.text('Kaydet ve Bağlan'), findsOneWidget);
      expect(find.textContaining('Eşleşme sekmesinden'), findsOneWidget);
    });
  });

  testWidgets('Eşleşme ödevi kartda ve detayda "Eşleşme" olarak görünür', (tester) async {
    final store = HomeworkStore.instance;
    final hw = Homework(
      id: 'test_group_item',
      title: 'Ortak matematik ödevi',
      subject: 'Matematik',
      dueDate: DateTime.now(),
      groupCode: 'K7M2QX',
      addedBy: 'Ali',
      updatedAt: DateTime.now().toUtc(),
    );
    await store.addHomework(hw);

    await tester.pumpWidget(MaterialApp(home: Scaffold(body: HomeworkDetailPage(homeworkId: hw.id))));
    await tester.pumpAndSettle();

    expect(find.text('Eşleşme • Ali ekledi'), findsOneWidget);
    expect(find.text('Ortak matematik ödevi'), findsAtLeastNWidgets(1));

    // Silme onayı eşleşme uyarısı içermeli (silmeden vazgeç).
    await tester.tap(find.byTooltip('Sil'));
    await tester.pumpAndSettle();
    expect(find.textContaining('arkadaşlarının cihazından da kaldırılır'), findsOneWidget);
    await tester.tap(find.text('Vazgeç'));
    await tester.pumpAndSettle();

    await store.deleteHomework(hw.id);
  });
}
