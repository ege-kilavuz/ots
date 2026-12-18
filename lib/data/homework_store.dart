import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:path_provider/path_provider.dart';

import '../models/homework.dart';
import '../services/notification_service.dart';
import '../utils/dates.dart';

/// Ödevlerin cihazdaki tek kaynağı.
///
/// Veriler uygulamanın belge klasöründeki `ots_data/homeworks.json`
/// dosyasında, fotoğraflar `ots_data/photos/` klasöründe tutulur.
class HomeworkStore extends ChangeNotifier {
  HomeworkStore._internal();

  static final HomeworkStore instance = HomeworkStore._internal();

  final List<Homework> _items = <Homework>[];
  Directory? _rootDir;
  bool _isLoaded = false;

  bool get isLoaded => _isLoaded;

  /// Yerel bir değişiklik olduğunda (ekleme, düzenleme, silme, tamamlama)
  /// çağrılır. Eşleşme servisi bu sayede değişiklikleri sunucuya gönderir.
  void Function()? onLocalMutation;

  /// Silinen ödev eşleşme ödeviyse çağrılır; servis bunu silme kaydı
  /// (tombstone) olarak işaretleyip arkadaşların cihazından da siler.
  void Function(Homework homework)? onGroupHomeworkDeleted;

  /// Tüm ödevler (değiştirilemez liste).
  List<Homework> get all => List.unmodifiable(_items);

  File? get _dataFile {
    final root = _rootDir;
    if (root == null) return null;
    return File('${root.path}${Platform.pathSeparator}homeworks.json');
  }

  Directory? get _photosDir {
    final root = _rootDir;
    if (root == null) return null;
    return Directory('${root.path}${Platform.pathSeparator}photos');
  }

  Future<void> load() async {
    if (_isLoaded) return;
    try {
      final docs = await getApplicationDocumentsDirectory();
      final root = Directory('${docs.path}${Platform.pathSeparator}ots_data');
      await root.create(recursive: true);
      _rootDir = root;
      await _photosDir!.create(recursive: true);

      final file = _dataFile!;
      if (await file.exists()) {
        final raw = await file.readAsString();
        if (raw.trim().isNotEmpty) {
          final decoded = jsonDecode(raw);
          if (decoded is Map<String, dynamic> && decoded['homeworks'] is List) {
            _items
              ..clear()
              ..addAll((decoded['homeworks'] as List)
                  .whereType<Map<String, dynamic>>()
                  .map(Homework.fromJson));
          }
        }
      }
    } catch (e) {
      debugPrint('ÖTS: Veriler yüklenemedi: $e');
    }
    _isLoaded = true;
    notifyListeners();
  }

  Future<void> _persist() async {
    final file = _dataFile;
    if (file == null) return;
    try {
      final data = <String, dynamic>{
        'version': 1,
        'homeworks': _items.map((h) => h.toJson()).toList(),
      };
      await file.writeAsString(jsonEncode(data), flush: true);
    } catch (e) {
      debugPrint('ÖTS: Veriler kaydedilemedi: $e');
    }
  }

  Future<String?> _importPhoto(String sourcePath) async {
    final dir = _photosDir;
    if (dir == null) return null;
    try {
      var ext = '.jpg';
      final dot = sourcePath.lastIndexOf('.');
      if (dot >= 0) {
        final candidate = sourcePath.substring(dot).toLowerCase();
        if (candidate.length <= 6) ext = candidate;
      }
      final name = 'img_${newId()}$ext';
      await File(sourcePath).copy('${dir.path}${Platform.pathSeparator}$name');
      return name;
    } catch (e) {
      debugPrint('ÖTS: Fotoğraf kopyalanamadı: $e');
      return null;
    }
  }

  Future<void> _deletePhotoFile(String? name) async {
    if (name == null) return;
    final dir = _photosDir;
    if (dir == null) return;
    try {
      final file = File('${dir.path}${Platform.pathSeparator}$name');
      if (await file.exists()) await file.delete();
    } catch (e) {
      debugPrint('ÖTS: Fotoğraf silinemedi: $e');
    }
  }

  /// Fotoğraf adına karşılık gelen dosyayı döndürür (yoksa null).
  File? photoFile(String? name) {
    final dir = _photosDir;
    if (dir == null || name == null || name.isEmpty) return null;
    return File('${dir.path}${Platform.pathSeparator}$name');
  }

  void _notifyAndSync() {
    notifyListeners();
    unawaited(NotificationService.instance.rescheduleAll(_items));
    onLocalMutation?.call();
  }

  // ---------------------------------------------------------------- Sorgular

  /// Belirli bir gündeki ödevler. Yapılmamışlar üstte, sonra oluşturulma sırası.
  List<Homework> forDay(DateTime day) {
    final key = dateKey(day);
    final list = _items.where((h) => dateKey(h.dueDate) == key).toList();
    list.sort((a, b) {
      if (a.isDone != b.isDone) return a.isDone ? 1 : -1;
      return a.createdAt.compareTo(b.createdAt);
    });
    return list;
  }

  /// Henüz tamamlanmamış tüm ödevler, teslim tarihine göre (en yakın önce).
  List<Homework> get pending {
    final list = _items.where((h) => !h.isDone).toList()
      ..sort((a, b) => a.dueDate.compareTo(b.dueDate));
    return list;
  }

  /// Tamamlanmış ödevler, en yeni teslim tarihi üstte.
  List<Homework> get completed {
    final list = _items.where((h) => h.isDone).toList()
      ..sort((a, b) => b.dueDate.compareTo(a.dueDate));
    return list;
  }

  /// Teslim tarihi geçmiş ve tamamlanmamış ödevler.
  List<Homework> get overdue =>
      pending.where((h) => daysFromToday(h.dueDate) < 0).toList();

  /// Belirli bir güne ait ödevlerden yapılmış ve yapılmamış sayısı.
  ({int pending, int done}) countsForDay(DateTime day) {
    final key = dateKey(day);
    var pendingCount = 0;
    var doneCount = 0;
    for (final h in _items) {
      if (dateKey(h.dueDate) != key) continue;
      if (h.isDone) {
        doneCount++;
      } else {
        pendingCount++;
      }
    }
    return (pending: pendingCount, done: doneCount);
  }

  // ------------------------------------------------------------------ CRUD

  Future<void> addHomework(Homework homework, {String? photoSourcePath}) async {
    if (photoSourcePath != null) {
      final name = await _importPhoto(photoSourcePath);
      homework.photoName = name;
    }
    _items.add(homework);
    _notifyAndSync();
    await _persist();
  }

  Future<void> updateHomework(
    Homework homework, {
    String? newPhotoSourcePath,
    bool removePhoto = false,
  }) async {
    final index = _items.indexWhere((h) => h.id == homework.id);
    if (index < 0) return;
    final oldPhoto = _items[index].photoName;

    if (newPhotoSourcePath != null) {
      final name = await _importPhoto(newPhotoSourcePath);
      if (name != null) {
        homework.photoName = name;
        await _deletePhotoFile(oldPhoto);
      } else {
        homework.photoName = removePhoto ? null : oldPhoto;
      }
    } else if (removePhoto) {
      homework.photoName = null;
      await _deletePhotoFile(oldPhoto);
    } else {
      homework.photoName = oldPhoto;
    }

    _items[index] = homework;
    _notifyAndSync();
    await _persist();
  }

  Future<void> deleteHomework(String id) async {
    final index = _items.indexWhere((h) => h.id == id);
    if (index < 0) return;
    final removed = _items.removeAt(index);
    await _deletePhotoFile(removed.photoName);
    if (removed.isGroupHomework) {
      onGroupHomeworkDeleted?.call(removed);
    }
    _notifyAndSync();
    await _persist();
  }

  /// Eşleşme grubundan ayrılırken o gruba ait ödevleri cihazdan kaldırır.
  Future<void> removeGroupHomeworks(String groupCode) async {
    final removed = _items.where((h) => h.groupCode == groupCode).toList();
    if (removed.isEmpty) return;
    for (final hw in removed) {
      _items.remove(hw);
      await _deletePhotoFile(hw.photoName);
    }
    notifyListeners();
    unawaited(NotificationService.instance.rescheduleAll(_items));
    await _persist();
  }

  /// Eşleşme senkronizasyonundan gelen birleştirme sonucunu uygular.
  ///
  /// [add]: cihazda olmayan, eklenecek ödevler (senkron biçimi).
  /// [update]: sunucuda daha yeni sürümü olan ödevler.
  /// [deleteIds]: silinmiş (arkadaşın sildiği) ödevlerin kimlikleri.
  Future<void> applySyncMerge({
    required String groupCode,
    required List<Map<String, dynamic>> add,
    required List<Map<String, dynamic>> update,
    required List<String> deleteIds,
  }) async {
    var changed = false;

    for (final id in deleteIds) {
      final index = _items.indexWhere((h) => h.id == id);
      if (index >= 0) {
        final removed = _items.removeAt(index);
        await _deletePhotoFile(removed.photoName);
        changed = true;
      }
    }

    final updateById = <String, Map<String, dynamic>>{};
    for (final item in update) {
      final id = item['id'];
      if (id is String && id.isNotEmpty) updateById[id] = item;
    }
    if (updateById.isNotEmpty) {
      for (final hw in _items) {
        final remote = updateById[hw.id];
        if (remote == null) continue;
        if (remote['updatedAt'] is! String) continue;
        final remoteTime = DateTime.tryParse(remote['updatedAt'] as String);
        if (remoteTime != null && remoteTime.isAfter(hw.updatedAt)) {
          hw.applySyncJson(remote);
          changed = true;
        }
      }
    }

    for (final item in add) {
      final id = item['id'];
      if (id is! String || id.isEmpty) continue;
      if (_items.any((h) => h.id == id)) continue;
      final hw = Homework.fromJson(<String, dynamic>{
        ...item,
        'groupCode': groupCode,
        'isDone': false,
      });
      _items.add(hw);
      changed = true;
    }

    if (!changed) return;
    notifyListeners();
    unawaited(NotificationService.instance.rescheduleAll(_items));
    await _persist();
  }

  /// Kimliğe göre ödev bulur (yoksa null).
  Homework? findById(String id) {
    for (final hw in _items) {
      if (hw.id == id) return hw;
    }
    return null;
  }

  /// Belirli bir eşleşme grubuna ait ödevler.
  List<Homework> groupHomeworks(String groupCode) =>
      _items.where((h) => h.groupCode == groupCode).toList();

  Future<void> toggleDone(String id) async {
    final index = _items.indexWhere((h) => h.id == id);
    if (index < 0) return;
    _items[index].isDone = !_items[index].isDone;
    _notifyAndSync();
    await _persist();
  }
}
