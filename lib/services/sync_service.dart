import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'dart:math';

import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import 'package:path_provider/path_provider.dart';

import '../data/homework_store.dart';
import '../models/homework.dart';
import 'sync_merge.dart';

/// Kullanıcıya gösterilebilecek, anlaşılır eşleşme hatası.
class SyncException implements Exception {
  SyncException(this.message);

  final String message;

  @override
  String toString() => message;
}

/// Sunucudan gelen ham HTTP hatası (iç kullanım).
class _HttpFailure implements Exception {
  _HttpFailure(this.status, this.message);

  final int status;
  final String? message;

  String get friendly {
    final m = message ?? '';
    final lower = m.toLowerCase();
    if (status == 408 || m == 'TIMEOUT') {
      return 'Sunucuya ulaşılamadı (zaman aşımı). İnternet bağlantını kontrol edip tekrar dene.';
    }
    if (status == 0 || m == 'NO_INTERNET') {
      return 'İnternet bağlantısı kurulamadı. Bağlantını kontrol edip tekrar dene.';
    }
    if (m.contains('API_KEY_INVALID') || lower.contains('api key not valid') || lower.contains('api-key')) {
      return 'API anahtarı geçersiz. Firebase ayarlarındaki "apiKey" değerini kontrol et.';
    }
    if (m.contains('OPERATION_NOT_ALLOWED') ||
        m.contains('ADMIN_ONLY_OPERATION') ||
        lower.contains('signups not allowed') ||
        lower.contains('anonymous')) {
      return 'Firebase projesinde "Anonymous" (anonim) oturum açma kapalı. '
          'Firebase Konsolu → Authentication → Sign-in method → Anonymous → Enable yap.';
    }
    if (m.contains('CONFIGURATION_NOT_FOUND') ||
        lower.contains('firestore api has not been used') ||
        lower.contains('database (default) does not exist') ||
        lower.contains('does not exist for project')) {
      return 'Firestore veritabanı bulunamadı. Firebase Konsolu → Firestore Database → '
          'Create database adımlarını tamamlamalısın.';
    }
    if (m.contains('PERMISSION_DENIED') || status == 403) {
      return 'İzin reddedildi. Firestore kurallarının "allow read, write: if request.auth != null;" '
          'olduğundan ve Anonymous oturum açmanın açık olduğundan emin ol.';
    }
    if (m.contains('UNAUTHENTICATED') || status == 401) {
      return 'Oturum doğrulanamadı. Lütfen tekrar dene.';
    }
    if (m.contains('NOT_FOUND') || status == 404) {
      return 'Sunucuda bulunamadı. Eşleşme kodu yanlış olabilir ya da grup silinmiş.';
    }
    return 'Sunucu hatası ($status). İnternetini ve Firebase ayarlarını kontrol et.';
  }
}

class _GroupDoc {
  _GroupDoc({
    required this.members,
    required this.names,
    required this.itemsJson,
    required this.updateTime,
  });

  final List<String> members;
  final Map<String, String> names;
  final String itemsJson;
  final String updateTime;

  List<Map<String, dynamic>> get items {
    if (itemsJson.trim().isEmpty) return const [];
    try {
      final decoded = jsonDecode(itemsJson);
      if (decoded is List) {
        return decoded.whereType<Map>().map((m) => Map<String, dynamic>.from(m)).toList();
      }
    } catch (_) {
      // Bozuk içerik yok sayılır.
    }
    return const [];
  }
}

/// Eşleşme (ortak ödev) servisi.
///
/// Firebase Authentication (anonim) + Cloud Firestore REST API kullanır.
/// Ekstra native eklenti gerektirmediği için hem Android'de hem Windows'ta
/// aynı şekilde çalışır. Her grup `groups/{kod}` belgesinde tutulur:
///   * members : [uid, ...]
///   * names   : {uid: "Ad"}
///   * itemsJson : JSON metni olarak ödev listesi + silme kayıtları
class SyncService extends ChangeNotifier {
  SyncService._internal();

  static final SyncService instance = SyncService._internal();

  static const String _codeAlphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  static const int codeLength = 6;
  static const int maxMembers = 10;
  static const Duration pollInterval = Duration(seconds: 15);

  HomeworkStore? _store;
  Directory? _rootDir;
  Timer? _pollTimer;
  Timer? _debounce;
  bool _syncing = false;
  bool _pendingSync = false;

  // ---- Firebase yapılandırması
  String _projectId = '';
  String _apiKey = '';

  // ---- Kullanıcı profili
  String _displayName = '';

  // ---- Anonim oturum
  String? _uid;
  String? _idToken;
  String? _refreshToken;
  DateTime? _tokenExpiry;

  // ---- Grup durumu
  String? _groupCode;
  Map<String, String> _members = <String, String>{};
  Map<String, String> _tombstones = <String, String>{};
  DateTime? _lastSyncAt;
  String? _lastError;

  // ------------------------------------------------------------ Getter'lar

  bool get isConfigured => _projectId.isNotEmpty && _apiKey.isNotEmpty;
  bool get inGroup => _groupCode != null && _groupCode!.isNotEmpty;
  String? get groupCode => _groupCode;
  String get projectId => _projectId;
  String get apiKey => _apiKey;
  String get displayName => _displayName;
  String? get uid => _uid;
  bool get isSyncing => _syncing;
  DateTime? get lastSyncAt => _lastSyncAt;
  String? get lastError => _lastError;
  Map<String, String> get members => Map.unmodifiable(_members);
  int get memberCount => inGroup ? (_members.isEmpty ? 1 : _members.length) : 0;

  /// Gruptaki diğer kişilerin adları.
  List<String> get otherMemberNames =>
      _members.entries.where((e) => e.key != _uid).map((e) => e.value).toList();

  /// Gruptaki herkesin adları (önce kendisi).
  List<String> get memberNames {
    final others = otherMemberNames;
    return [_effectiveName, ...others];
  }

  String get _effectiveName {
    final name = _displayName.trim();
    return name.isEmpty ? 'Öğrenci' : name;
  }

  File? get _stateFile {
    final root = _rootDir;
    if (root == null) return null;
    return File('${root.path}${Platform.pathSeparator}sync.json');
  }

  // ------------------------------------------------------- Yükleme / kayıt

  Future<void> load() async {
    try {
      final docs = await getApplicationDocumentsDirectory();
      final root = Directory('${docs.path}${Platform.pathSeparator}ots_data');
      await root.create(recursive: true);
      _rootDir = root;
      final file = _stateFile;
      if (file != null && await file.exists()) {
        final raw = await file.readAsString();
        if (raw.trim().isNotEmpty) {
          final data = jsonDecode(raw);
          if (data is Map<String, dynamic>) _fromJson(data);
        }
      }
    } catch (e) {
      debugPrint('ÖTS: Eşleşme ayarları yüklenemedi: $e');
    }
    notifyListeners();
  }

  void _fromJson(Map<String, dynamic> data) {
    _projectId = (data['projectId'] as String?) ?? '';
    _apiKey = (data['apiKey'] as String?) ?? '';
    _displayName = (data['displayName'] as String?) ?? '';
    _uid = data['uid'] as String?;
    _idToken = data['idToken'] as String?;
    _refreshToken = data['refreshToken'] as String?;
    _tokenExpiry = DateTime.tryParse((data['tokenExpiry'] as String?) ?? '');
    _groupCode = data['groupCode'] as String?;
    _members = _stringMap(data['members']);
    _tombstones = _stringMap(data['tombstones']);
    _lastSyncAt = DateTime.tryParse((data['lastSyncAt'] as String?) ?? '');
  }

  static Map<String, String> _stringMap(dynamic value) {
    if (value is Map) {
      return value.map((k, v) => MapEntry(k.toString(), v?.toString() ?? ''));
    }
    return <String, String>{};
  }

  Map<String, dynamic> _toJson() => {
        'projectId': _projectId,
        'apiKey': _apiKey,
        'displayName': _displayName,
        'uid': _uid,
        'idToken': _idToken,
        'refreshToken': _refreshToken,
        'tokenExpiry': _tokenExpiry?.toUtc().toIso8601String(),
        'groupCode': _groupCode,
        'members': _members,
        'tombstones': _tombstones,
        'lastSyncAt': _lastSyncAt?.toUtc().toIso8601String(),
      };

  Future<void> _save() async {
    final file = _stateFile;
    if (file == null) return;
    try {
      await file.writeAsString(jsonEncode(_toJson()), flush: true);
    } catch (e) {
      debugPrint('ÖTS: Eşleşme ayarları kaydedilemedi: $e');
    }
  }

  void _saveQuietly() {
    unawaited(_save());
  }

  // ---------------------------------------------------------- Bağlantılar

  /// Ödev deposunu bağlar; yerel değişiklikler otomatik olarak sunucuya itilir.
  void attachStore(HomeworkStore store) {
    _store = store;
    store.onLocalMutation = requestSync;
    store.onGroupHomeworkDeleted = recordDeleted;
  }

  /// Uygulama açılışında çağrılır: gruptaysak periyodik senkronizasyonu başlatır.
  void start() {
    if (inGroup) {
      _startPolling();
      unawaited(syncNow());
    }
  }

  void _startPolling() {
    _pollTimer?.cancel();
    _pollTimer = Timer.periodic(pollInterval, (_) {
      if (inGroup) unawaited(syncNow());
    });
  }

  // ---------------------------------------------------------- Ayarlar

  /// Firebase proje kimliği ve Web API anahtarını kaydeder.
  Future<void> configure({required String projectId, required String apiKey}) async {
    final p = projectId.trim();
    final k = apiKey.trim();
    if (p.isEmpty || k.isEmpty) {
      throw SyncException('Proje kimliği ve API anahtarı boş olamaz.');
    }
    final changed = p != _projectId || k != _apiKey;
    _projectId = p;
    _apiKey = k;
    if (changed) {
      _uid = null;
      _idToken = null;
      _refreshToken = null;
      _tokenExpiry = null;
      _lastError = null;
    }
    await _save();
    notifyListeners();
  }

  /// Firebase ayarlarını siler (sadece grupta değilken kullanılabilir).
  Future<void> resetConfig() async {
    if (inGroup) {
      throw SyncException('Önce eşleşmeden ayrılmalısın.');
    }
    _projectId = '';
    _apiKey = '';
    _uid = null;
    _idToken = null;
    _refreshToken = null;
    _tokenExpiry = null;
    _lastError = null;
    await _save();
    notifyListeners();
  }

  /// Firebase bilgilerinin doğru olduğunu ve anonim oturum açılabildiğini
  /// kontrol eder. Hata varsa anlaşılır bir [SyncException] fırlatır.
  Future<void> verifyConnection() async {
    if (!isConfigured) {
      throw SyncException('Eşleşme için önce Firebase ayarlarını gir.');
    }
    try {
      await _authed<void>((_) async {});
    } on _HttpFailure catch (e) {
      throw SyncException(e.friendly);
    }
  }

  /// Arkadaşlara görünecek adı kaydeder.
  Future<void> setDisplayName(String name) async {
    _displayName = name.trim();
    await _save();
    notifyListeners();
  }

  // ---------------------------------------------------------- Grup işlemleri

  String _generateCode() {
    final rand = Random.secure();
    return List.generate(codeLength, (_) => _codeAlphabet[rand.nextInt(_codeAlphabet.length)]).join();
  }

  /// Koddaki boşluk/işaretleri temizler ve büyük harfe çevirir.
  static String normalizeCode(String raw) =>
      raw.toUpperCase().replaceAll(RegExp(r'[^A-Z0-9]'), '');

  /// Yeni bir eşleşme grubu oluşturur ve 6 haneli kodu döndürür.
  Future<String> createGroup() async {
    if (!isConfigured) {
      throw SyncException('Eşleşme için önce Firebase ayarlarını gir.');
    }
    Future<String> run() => _authed((headers) async {
          for (var attempt = 0; attempt < 8; attempt++) {
            final code = _generateCode();
            final uri = Uri.parse('$_baseUrl/groups/$code?currentDocument.exists=false');
            try {
              await _firestore(headers, 'PATCH', uri,
                  body: {
                    'fields': _groupFields(
                      members: [_uid!],
                      names: {_uid!: _effectiveName},
                      itemsJson: '[]',
                    ),
                  });
              return code;
            } on _HttpFailure catch (e) {
              final m = e.message ?? '';
              if (e.status == 409 || m.contains('ALREADY_EXISTS') || m.toUpperCase().contains('ALREADY_EXISTS')) {
                continue; // Kod tesadüfen kullanılıyor, yeni kod dene.
              }
              rethrow;
            }
          }
          throw SyncException('Uygun bir eşleşme kodu bulunamadı. Lütfen tekrar dene.');
        });

    try {
      final code = await run();
      _groupCode = code;
      _members = {_uid!: _effectiveName};
      _tombstones = <String, String>{};
      _lastError = null;
      await _save();
      _startPolling();
      notifyListeners();
      return code;
    } on _HttpFailure catch (e) {
      throw SyncException(e.friendly);
    }
  }

  /// Var olan bir eşleşmeye kod ile katılır.
  Future<void> joinGroup(String rawCode) async {
    if (!isConfigured) {
      throw SyncException('Eşleşme için önce Firebase ayarlarını gir.');
    }
    final code = normalizeCode(rawCode);
    if (code.length != codeLength) {
      throw SyncException('Eşleşme kodu $codeLength karakter olmalı. Örn: K7M2QX');
    }

    try {
      await _authed((headers) async {
        for (var attempt = 0; attempt < 4; attempt++) {
          final doc = await _fetchGroup(headers, code);
          if (doc == null) {
            throw SyncException('Bu kodla bir eşleşme bulunamadı. Kodu arkadaşından tekrar iste.');
          }
          final uid = _uid!;
          final members = List<String>.of(doc.members);
          final names = Map<String, String>.of(doc.names);
          if (!members.contains(uid)) {
            if (members.length >= maxMembers) {
              throw SyncException('Bu eşleşme dolu (en fazla $maxMembers kişi katılabilir).');
            }
            members.add(uid);
          }
          names[uid] = _effectiveName;
          try {
            await _patchGroup(headers, code, doc.updateTime, members: members, names: names);
            _members = names;
            return;
          } on _HttpFailure catch (e) {
            if (_isPreconditionFailed(e) && attempt < 3) continue;
            rethrow;
          }
        }
        throw SyncException('Eşleşmeye katılırken çakışma oldu. Lütfen tekrar dene.');
      });
    } on _HttpFailure catch (e) {
      throw SyncException(e.friendly);
    }

    _groupCode = code;
    _tombstones = <String, String>{};
    _lastError = null;
    await _save();
    _startPolling();
    notifyListeners();
    await syncNow();
  }

  /// Eşleşmeden ayrılır ve o gruba ait ödevleri cihazdan kaldırır.
  Future<void> leaveGroup() async {
    final code = _groupCode;
    if (code == null) return;
    _pollTimer?.cancel();
    _pollTimer = null;
    _debounce?.cancel();
    _debounce = null;

    if (isConfigured) {
      try {
        await _authed((headers) async {
          final doc = await _fetchGroup(headers, code);
          if (doc == null) return;
          final members = doc.members.where((m) => m != _uid).toList();
          final names = Map<String, String>.of(doc.names)..remove(_uid);
          if (members.isEmpty) {
            await _deleteGroup(headers, code);
          } else {
            await _patchGroup(headers, code, doc.updateTime, members: members, names: names);
          }
        });
      } catch (e) {
        // Sunucuya ulaşılamasa bile yerelde ayrılma tamamlanır.
        debugPrint('ÖTS: Gruptan ayrılırken sunucu güncellenemedi: $e');
      }
    }

    _groupCode = null;
    _members = <String, String>{};
    _tombstones = <String, String>{};
    _lastError = null;
    await _save();
    final store = _store;
    if (store != null) await store.removeGroupHomeworks(code);
    notifyListeners();
  }

  // ------------------------------------------------------ Değişiklik yayını

  /// Yerel bir değişiklik olduğunda kısa bir gecikmeyle senkronizasyon ister.
  void requestSync() {
    if (!inGroup) return;
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 600), () {
      unawaited(syncNow());
    });
  }

  /// Eşleşme ödevi silindiğinde silme kaydı bırakır (diğer cihazlar da silsin).
  void recordDeleted(Homework homework) {
    final code = homework.groupCode;
    if (code == null || code != _groupCode) return;
    _tombstones[homework.id] = DateTime.now().toUtc().toIso8601String();
    _saveQuietly();
    requestSync();
  }

  // ------------------------------------------------------------ Senkronize

  /// Gruptaki tüm ödevleri iki yönlü senkronize eder. Hata olursa
  /// [lastError] alanına yazar (fırlatmaz).
  Future<void> syncNow() async {
    if (!inGroup || !isConfigured) return;
    if (_syncing) {
      _pendingSync = true;
      return;
    }
    _syncing = true;
    notifyListeners();
    try {
      await _syncOnce();
      _lastError = null;
      _lastSyncAt = DateTime.now();
    } on SyncException catch (e) {
      _lastError = e.message;
    } on _HttpFailure catch (e) {
      _lastError = e.friendly;
    } catch (e) {
      debugPrint('ÖTS: Senkronizasyon hatası: $e');
      _lastError = 'Senkronizasyon sırasında beklenmeyen bir hata oluştu. Lütfen tekrar dene.';
    } finally {
      _syncing = false;
      await _save();
      notifyListeners();
      if (_pendingSync) {
        _pendingSync = false;
        scheduleMicrotask(() => unawaited(syncNow()));
      }
    }
  }

  Future<void> _syncOnce() async {
    final store = _store;
    final code = _groupCode;
    if (store == null || code == null) return;

    for (var attempt = 0; attempt < 3; attempt++) {
      final doc = await _authed((headers) => _fetchGroup(headers, code));
      if (doc == null) {
        throw SyncException('Eşleşme sunucuda bulunamadı. Gruptan ayrılıp yeniden kod oluşturabilirsin.');
      }

      final localItems = store.groupHomeworks(code).map((h) => h.toSyncJson()).toList();
      final result = mergeGroupItems(
        localItems: localItems,
        remoteItems: doc.items,
        localTombstones: _tombstones,
      );

      if (result.toAdd.isNotEmpty || result.toUpdate.isNotEmpty || result.toDeleteIds.isNotEmpty) {
        await store.applySyncMerge(
          groupCode: code,
          add: result.toAdd,
          update: result.toUpdate,
          deleteIds: result.toDeleteIds,
        );
      }
      _tombstones = result.tombstones;

      final uid = _uid!;
      final names = Map<String, String>.of(doc.names);
      final members = List<String>.of(doc.members);
      var membershipDirty = false;
      if (!members.contains(uid)) {
        members.add(uid);
        membershipDirty = true;
      }
      if (names[uid] != _effectiveName) {
        names[uid] = _effectiveName;
        membershipDirty = true;
      }
      // Sunucuda olmayan (silinmiş) üyelerin adlarını da temizle.
      names.removeWhere((key, _) => !members.contains(key));
      _members = names;

      final itemsJson = result.pushNeeded ? jsonEncode(result.toPush) : null;
      if (itemsJson == null && !membershipDirty) return;

      try {
        await _authed((headers) => _patchGroup(
              headers,
              code,
              doc.updateTime,
              members: membershipDirty ? members : null,
              names: membershipDirty ? names : null,
              itemsJson: itemsJson,
            ));
        return;
      } on _HttpFailure catch (e) {
        if (_isPreconditionFailed(e) && attempt < 2) continue;
        rethrow;
      }
    }
    throw SyncException('Eşleşme aynı anda güncellendi. Birkaç saniye sonra tekrar dene.');
  }

  // ------------------------------------------------------- Firebase REST

  String get _baseUrl =>
      'https://firestore.googleapis.com/v1/projects/$_projectId/databases/(default)/documents';

  static bool _isPreconditionFailed(_HttpFailure e) {
    final m = (e.message ?? '').toUpperCase();
    return e.status == 409 || (e.status == 400 && m.contains('FAILED_PRECONDITION'));
  }

  Future<Map<String, String>> _authHeaders() async => {
        'Authorization': 'Bearer $_idToken',
        'Content-Type': 'application/json; charset=utf-8',
      };

  /// İstekleri geçerli bir oturumla yapar; 401 alırsa oturumu yenileyip
  /// isteği bir kez daha dener.
  Future<T> _authed<T>(Future<T> Function(Map<String, String> headers) action) async {
    await _ensureAuth();
    try {
      return await action(await _authHeaders());
    } on _HttpFailure catch (e) {
      if (e.status == 401) {
        await _ensureAuth(force: true);
        return await action(await _authHeaders());
      }
      rethrow;
    }
  }

  Future<void> _ensureAuth({bool force = false}) async {
    if (!isConfigured) {
      throw SyncException('Eşleşme için önce Firebase ayarlarını gir.');
    }
    final now = DateTime.now();
    final expiry = _tokenExpiry;
    if (!force &&
        _uid != null &&
        _idToken != null &&
        expiry != null &&
        now.isBefore(expiry.subtract(const Duration(minutes: 2)))) {
      return;
    }

    // 1) Refresh token varsa oturumu yenile.
    if (_refreshToken != null && _refreshToken!.isNotEmpty) {
      try {
        final res = await _httpJson(
          'POST',
          Uri.parse('https://securetoken.googleapis.com/v1/token?key=$_apiKey'),
          body: {'grant_type': 'refresh_token', 'refresh_token': _refreshToken},
        );
        _idToken = res['id_token'] as String?;
        _refreshToken = (res['refresh_token'] as String?) ?? _refreshToken;
        _uid = (res['user_id'] as String?) ?? _uid;
        _tokenExpiry = now.add(Duration(seconds: int.tryParse('${res['expires_in'] ?? 3600}') ?? 3600));
        if (_idToken != null && _uid != null) {
          await _save();
          return;
        }
      } catch (e) {
        debugPrint('ÖTS: Oturum yenilenemedi, yeniden anonim giriş denenecek: $e');
        _refreshToken = null;
        _idToken = null;
      }
    }

    // 2) Anonim (misafir) oturum aç.
    final res = await _httpJson(
      'POST',
      Uri.parse('https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$_apiKey'),
      body: {'returnSecureToken': true},
    );
    _idToken = res['idToken'] as String?;
    _refreshToken = res['refreshToken'] as String?;
    _uid = res['localId'] as String?;
    _tokenExpiry = now.add(Duration(seconds: int.tryParse('${res['expiresIn'] ?? 3600}') ?? 3600));
    if (_idToken == null || _uid == null) {
      throw SyncException('Firebase oturumu açılamadı. API anahtarını kontrol et.');
    }
    await _save();
  }

  Future<Map<String, dynamic>> _httpJson(
    String method,
    Uri uri, {
    Map<String, String>? headers,
    Map<String, dynamic>? body,
  }) async {
    http.Response response;
    try {
      final request = http.Request(method, uri);
      request.headers.addAll(headers ?? const {});
      if (body != null) {
        request.headers['Content-Type'] = 'application/json; charset=utf-8';
        request.body = jsonEncode(body);
      }
      final streamed = await request.send().timeout(const Duration(seconds: 20));
      response = await http.Response.fromStream(streamed);
    } on TimeoutException {
      throw _HttpFailure(408, 'TIMEOUT');
    } on SocketException {
      throw _HttpFailure(0, 'NO_INTERNET');
    } on http.ClientException {
      throw _HttpFailure(0, 'NO_INTERNET');
    } catch (e) {
      throw _HttpFailure(0, 'NO_INTERNET');
    }

    Map<String, dynamic> decoded = <String, dynamic>{};
    try {
      final raw = utf8.decode(response.bodyBytes);
      if (raw.trim().isNotEmpty) {
        final value = jsonDecode(raw);
        if (value is Map<String, dynamic>) decoded = value;
      }
    } catch (_) {
      // Gövde JSON değilse boş kabul edilir.
    }

    if (response.statusCode < 200 || response.statusCode >= 300) {
      final error = decoded['error'];
      String? message;
      if (error is Map) {
        message = error['message']?.toString();
      } else if (error is String) {
        message = error;
      }
      if (response.statusCode == 408 || message == 'TIMEOUT') {
        throw _HttpFailure(408, 'TIMEOUT');
      }
      if (response.statusCode == 0 || message == 'NO_INTERNET') {
        throw _HttpFailure(0, 'NO_INTERNET');
      }
      throw _HttpFailure(response.statusCode, message ?? 'HTTP ${response.statusCode}');
    }
    return decoded;
  }

  Future<Map<String, dynamic>> _firestore(
    Map<String, String> headers,
    String method,
    Uri uri, {
    Map<String, dynamic>? body,
  }) async {
    try {
      return await _httpJson(method, uri, headers: headers, body: body);
    } on _HttpFailure catch (e) {
      if (e.status == 408) {
        throw SyncException('Sunucuya ulaşılamadı (zaman aşımı). İnternet bağlantını kontrol et.');
      }
      if (e.status == 0) {
        throw SyncException('İnternet bağlantısı kurulamadı. Bağlantını kontrol edip tekrar dene.');
      }
      rethrow;
    }
  }

  Future<_GroupDoc?> _fetchGroup(Map<String, String> headers, String code) async {
    late Map<String, dynamic> data;
    try {
      data = await _firestore(headers, 'GET', Uri.parse('$_baseUrl/groups/$code'));
    } on SyncException {
      rethrow;
    } on _HttpFailure catch (e) {
      if (e.status == 404) return null;
      rethrow;
    }
    final fields = data['fields'];
    if (fields is! Map) return null;
    return _GroupDoc(
      members: _readStringArray(fields['members']),
      names: _readStringMap(fields['names']),
      itemsJson: _readString(fields['itemsJson']),
      updateTime: (data['updateTime'] as String?) ?? '',
    );
  }

  Future<Map<String, dynamic>> _patchGroup(
    Map<String, String> headers,
    String code,
    String updateTime, {
    List<String>? members,
    Map<String, String>? names,
    String? itemsJson,
  }) {
    final masks = <String>[];
    final fields = <String, dynamic>{};
    if (members != null) {
      masks.add('members');
      fields['members'] = _encodeStringArray(members);
    }
    if (names != null) {
      masks.add('names');
      fields['names'] = _encodeStringMap(names);
    }
    if (itemsJson != null) {
      masks.add('itemsJson');
      fields['itemsJson'] = {'stringValue': itemsJson};
    }
    final params = <String>[
      'currentDocument.updateTime=${Uri.encodeQueryComponent(updateTime)}',
      for (final m in masks) 'updateMask.fieldPaths=$m',
    ];
    final uri = Uri.parse('$_baseUrl/groups/$code?${params.join('&')}');
    return _firestore(headers, 'PATCH', uri, body: {'fields': fields});
  }

  Future<void> _deleteGroup(Map<String, String> headers, String code) async {
    await _firestore(headers, 'DELETE', Uri.parse('$_baseUrl/groups/$code'));
  }

  // ------------------------------------------------- Firestore alan dönüşümü

  static Map<String, dynamic> _groupFields({
    required List<String> members,
    required Map<String, String> names,
    required String itemsJson,
  }) =>
      {
        'members': _encodeStringArray(members),
        'names': _encodeStringMap(names),
        'itemsJson': {'stringValue': itemsJson},
      };

  static Map<String, dynamic> _encodeStringArray(List<String> values) => {
        'arrayValue': values.isEmpty
            ? <String, dynamic>{}
            : {
                'values': [
                  for (final v in values) {'stringValue': v},
                ],
              },
      };

  static Map<String, dynamic> _encodeStringMap(Map<String, String> values) => {
        'mapValue': {
          'fields': {
            for (final e in values.entries) e.key: {'stringValue': e.value},
          },
        },
      };

  static List<String> _readStringArray(dynamic field) {
    if (field is! Map) return const [];
    final array = field['arrayValue'];
    if (array is! Map) return const [];
    final values = array['values'];
    if (values is! List) return const [];
    return values
        .whereType<Map>()
        .map((v) => v['stringValue'])
        .whereType<String>()
        .toList();
  }

  static Map<String, String> _readStringMap(dynamic field) {
    if (field is! Map) return <String, String>{};
    final mapValue = field['mapValue'];
    if (mapValue is! Map) return <String, String>{};
    final fields = mapValue['fields'];
    if (fields is! Map) return <String, String>{};
    final result = <String, String>{};
    fields.forEach((key, value) {
      if (value is Map && value['stringValue'] is String) {
        result[key.toString()] = value['stringValue'] as String;
      }
    });
    return result;
  }

  static String _readString(dynamic field) {
    if (field is Map && field['stringValue'] is String) {
      return field['stringValue'] as String;
    }
    return '';
  }
}
