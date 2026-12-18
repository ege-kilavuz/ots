/// Eşleşme grubundaki ödev listelerini birleştiren saf (ağ/cihaz bağımsız)
/// fonksiyonlar. Böylece senkronizasyon mantığı ayrıca test edilebilir.
///
/// Öğe biçimi: `Homework.toSyncJson()` çıktısı (`id`, `title`, ..., `updatedAt`).
/// Silinen öğeler sunucuda `{id, deleted: true, updatedAt}` olarak tutulur
/// (tombstone / mezar taşı kaydı) ki diğer cihazlar da ödevi silsin.
library;

import 'dart:convert';

/// Birleştirme sonucu.
class SyncMergeResult {
  const SyncMergeResult({
    required this.toAdd,
    required this.toUpdate,
    required this.toDeleteIds,
    required this.toPush,
    required this.tombstones,
    required this.pushNeeded,
  });

  /// Cihazda olmayan, eklenecek canlı öğeler.
  final List<Map<String, dynamic>> toAdd;

  /// Sunucudaki sürümü cihazdakinden daha yeni olan öğeler.
  final List<Map<String, dynamic>> toUpdate;

  /// Arkadaşın sildiği, cihazdan kaldırılacak öğelerin kimlikleri.
  final List<String> toDeleteIds;

  /// Sunucuya yazılacak birleşik liste (canlı öğeler + silme kayıtları).
  final List<Map<String, dynamic>> toPush;

  /// Güncellenmiş yerel silme kayıtları (id -> ISO zaman).
  final Map<String, String> tombstones;

  /// Sunucudaki liste ile birleşik liste farklı mı (yazma gerekli mi)?
  final bool pushNeeded;
}

const int kMaxTombstones = 200;

DateTime _ts(dynamic value) {
  if (value is String) {
    final parsed = DateTime.tryParse(value);
    if (parsed != null) return parsed.toUtc();
  }
  return DateTime.fromMillisecondsSinceEpoch(0, isUtc: true);
}

int _byId(Map<String, dynamic> a, Map<String, dynamic> b) =>
    ((a['id'] as String?) ?? '').compareTo((b['id'] as String?) ?? '');

/// Anahtarları sıralayarak iki JSON yapısını karşılaştırmak için kararlı
/// (deterministik) bir metin üretir.
String canonicalJson(Object? value) {
  if (value is Map) {
    final keys = value.keys.map((k) => k.toString()).toList()..sort();
    return '{${keys.map((k) => '${jsonEncode(k)}:${canonicalJson(value[k])}').join(',')}}';
  }
  if (value is List) {
    return '[${value.map(canonicalJson).join(',')}]';
  }
  return jsonEncode(value);
}

/// Yerel ve sunucudaki eşleşme ödevlerini iki yönlü birleştirir.
///
/// Kurallar:
///  * Her öğe için `updatedAt` değeri daha yeni olan sürüm kazanır.
///  * Silme işlemi de bir zaman damgası taşır; öğe silindikten sonra
///    düzenlenmişse düzenleme kazanır ve öğe geri gelir.
///  * Tamamlanma durumu (`isDone`) ve fotoğraf senkronize edilmez; bu yüzden
///    burada yok sayılır, cihazda kalır.
SyncMergeResult mergeGroupItems({
  required List<Map<String, dynamic>> localItems,
  required List<Map<String, dynamic>> remoteItems,
  required Map<String, String> localTombstones,
}) {
  // 1) Girdileri normalize et.
  final local = <String, Map<String, dynamic>>{};
  for (final raw in localItems) {
    final id = raw['id'];
    if (id is String && id.isNotEmpty) {
      local[id] = Map<String, dynamic>.from(raw);
    }
  }

  final remoteLive = <String, Map<String, dynamic>>{};
  final remoteTomb = <String, DateTime>{};
  final normalisedRemote = <Map<String, dynamic>>[];
  for (final raw in remoteItems) {
    final id = raw['id'];
    if (id is! String || id.isEmpty) continue;
    if (raw['deleted'] == true) {
      final t = _ts(raw['updatedAt']);
      final existing = remoteTomb[id];
      if (existing == null || t.isAfter(existing)) remoteTomb[id] = t;
    } else {
      final live = Map<String, dynamic>.from(raw)..remove('deleted');
      final existing = remoteLive[id];
      if (existing == null || _ts(live['updatedAt']).isAfter(_ts(existing['updatedAt']))) {
        remoteLive[id] = live;
      }
    }
  }
  for (final live in remoteLive.values) {
    normalisedRemote.add(live);
  }
  for (final e in remoteTomb.entries) {
    normalisedRemote.add({
      'id': e.key,
      'deleted': true,
      'updatedAt': e.value.toUtc().toIso8601String(),
    });
  }
  normalisedRemote.sort(_byId);

  // 2) Silme kayıtlarını birleştir (en yeni silme zamanı kazanır).
  final tomb = <String, DateTime>{};
  for (final e in localTombstones.entries) {
    final parsed = DateTime.tryParse(e.value);
    if (parsed != null) tomb[e.key] = parsed.toUtc();
  }
  for (final e in remoteTomb.entries) {
    final existing = tomb[e.key];
    if (existing == null || e.value.isAfter(existing)) tomb[e.key] = e.value;
  }

  // 3) Yerel silme kaydı sunucudaki canlı sürümden yeni mi?
  //    Sunucudaki sürüm daha yeniyse silme kaydını iptal et (öğe geri gelir).
  for (final id in remoteLive.keys.toList()) {
    final t = tomb[id];
    if (t == null) continue;
    if (t.isBefore(_ts(remoteLive[id]!['updatedAt']))) {
      tomb.remove(id);
    }
  }

  // 4) Sunucudaki silme kayıtlarına karşı yerel öğeleri kontrol et.
  final toDelete = <String>{};
  for (final id in local.keys.toList()) {
    final t = tomb[id];
    if (t == null) continue;
    final localTime = _ts(local[id]!['updatedAt']);
    if (localTime.isAfter(t)) {
      // Silindikten sonra yerelde düzenlenmiş: yerel sürüm kazanır.
      tomb.remove(id);
    } else {
      toDelete.add(id);
      local.remove(id);
    }
  }

  // 5) Canlı öğeleri birleştir.
  final merged = <String, Map<String, dynamic>>{};
  final toAdd = <Map<String, dynamic>>[];
  final toUpdate = <Map<String, dynamic>>[];
  final ids = <String>{...local.keys, ...remoteLive.keys};
  for (final id in ids) {
    if (tomb.containsKey(id)) continue; // Silinmiş: listeye girmez.
    final l = local[id];
    final r = remoteLive[id];
    if (l != null && r != null) {
      if (_ts(r['updatedAt']).isAfter(_ts(l['updatedAt']))) {
        merged[id] = r;
        toUpdate.add(r);
      } else {
        merged[id] = l;
      }
    } else if (l != null) {
      merged[id] = l;
    } else if (r != null) {
      merged[id] = r;
      toAdd.add(r);
    }
  }

  // 6) Eski silme kayıtlarını temizle (en fazla kMaxTombstones adet tut).
  if (tomb.length > kMaxTombstones) {
    final entries = tomb.entries.toList()..sort((a, b) => b.value.compareTo(a.value));
    tomb
      ..clear()
      ..addEntries(entries.take(kMaxTombstones));
  }

  // 7) Sunucuya yazılacak listeyi oluştur.
  final toPush = <Map<String, dynamic>>[
    ...merged.values,
    for (final e in tomb.entries)
      {
        'id': e.key,
        'deleted': true,
        'updatedAt': e.value.toUtc().toIso8601String(),
      },
  ]..sort(_byId);

  final pushNeeded = canonicalJson(toPush) != canonicalJson(normalisedRemote);

  toAdd.sort(_byId);
  toUpdate.sort(_byId);

  return SyncMergeResult(
    toAdd: toAdd,
    toUpdate: toUpdate,
    toDeleteIds: toDelete.toList()..sort(),
    toPush: toPush,
    tombstones: {for (final e in tomb.entries) e.key: e.value.toUtc().toIso8601String()},
    pushNeeded: pushNeeded,
  );
}
