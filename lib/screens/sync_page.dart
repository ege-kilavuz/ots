import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../services/sync_service.dart';

/// Eşleşme sekmesi: arkadaşlarla ortak ödev grubu kurma / gruba katılma,
/// grup kodunu paylaşma ve senkronizasyon durumunu gösterme.
class SyncPage extends StatefulWidget {
  const SyncPage({super.key});

  @override
  State<SyncPage> createState() => _SyncPageState();
}

class _SyncPageState extends State<SyncPage> {
  final SyncService _sync = SyncService.instance;

  final TextEditingController _nameCtrl = TextEditingController();
  final TextEditingController _projectCtrl = TextEditingController();
  final TextEditingController _apiKeyCtrl = TextEditingController();
  final TextEditingController _codeCtrl = TextEditingController();

  bool _busy = false;
  bool _loadedFromService = false;

  @override
  void initState() {
    super.initState();
    _sync.addListener(_onServiceChanged);
    _fillControllers();
  }

  void _fillControllers() {
    if (_loadedFromService) return;
    _loadedFromService = true;
    _nameCtrl.text = _sync.displayName;
    _projectCtrl.text = _sync.projectId;
    _apiKeyCtrl.text = _sync.apiKey;
  }

  void _onServiceChanged() {
    // Servis ayarları dışarıdan değişirse (ör. sıfırlama) alanları güncelle.
    if (!_sync.isConfigured) {
      _projectCtrl.text = _sync.projectId;
      _apiKeyCtrl.text = _sync.apiKey;
    }
  }

  @override
  void dispose() {
    _sync.removeListener(_onServiceChanged);
    _nameCtrl.dispose();
    _projectCtrl.dispose();
    _apiKeyCtrl.dispose();
    _codeCtrl.dispose();
    super.dispose();
  }

  // --------------------------------------------------------------- Yardımcı

  void _toast(String message, {bool error = false}) {
    final scheme = Theme.of(context).colorScheme;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(message),
          backgroundColor: error ? scheme.error : null,
          duration: Duration(seconds: error ? 5 : 3),
        ),
      );
  }

  Future<void> _run(Future<void> Function() action, {String? success}) async {
    if (_busy) return;
    FocusScope.of(context).unfocus();
    setState(() => _busy = true);
    try {
      await action();
      if (success != null && mounted) _toast(success);
    } on SyncException catch (e) {
      if (mounted) _toast(e.message, error: true);
    } catch (e) {
      debugPrint('ÖTS: Eşleşme işlemi hatası: $e');
      if (mounted) _toast('Bir hata oluştu. Lütfen tekrar dene.', error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  String _validName() {
    final name = _nameCtrl.text.trim();
    if (name.isEmpty) {
      throw SyncException('Arkadaşların seni tanısın diye önce adını yaz.');
    }
    return name;
  }

  Future<void> _connect() async {
    await _run(() async {
      final name = _validName();
      final project = _projectCtrl.text.trim();
      final key = _apiKeyCtrl.text.trim();
      if (project.isEmpty || key.isEmpty) {
        throw SyncException('Proje kimliği ve API anahtarı alanlarını doldurmalısın.');
      }
      await _sync.setDisplayName(name);
      await _sync.configure(projectId: project, apiKey: key);
      await _sync.verifyConnection();
    }, success: 'Bağlantı başarılı! Artık eşleşme oluşturabilir veya koda katılabilirsin.');
  }

  Future<void> _createGroup() async {
    await _run(() async {
      await _sync.setDisplayName(_validName());
      await _sync.createGroup();
    }, success: 'Eşleşme oluşturuldu! Kodu arkadaşına ver, o da koda katılsın.');
  }

  Future<void> _joinGroup() async {
    await _run(() async {
      final name = _validName();
      final code = _codeCtrl.text.trim();
      if (code.isEmpty) {
        throw SyncException('Arkadaşının verdiği eşleşme kodunu yaz.');
      }
      await _sync.setDisplayName(name);
      await _sync.joinGroup(code);
    }, success: 'Eşleşmeye katıldın! Ortak ödevler birkaç saniye içinde görünecek.');
  }

  Future<void> _saveName() async {
    await _run(() async {
      await _sync.setDisplayName(_validName());
      await _sync.syncNow();
      final error = _sync.lastError;
      if (error != null) throw SyncException(error);
    }, success: 'Adın güncellendi.');
  }

  Future<void> _syncNow() async {
    await _run(() async {
      await _sync.syncNow();
      final error = _sync.lastError;
      if (error != null) throw SyncException(error);
    }, success: 'Eşleşme güncellendi.');
  }

  Future<void> _leaveGroup() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Eşleşmeden ayrıl?'),
        content: const Text(
          'Bu gruptaki ortak ödevler bu cihazdan silinir. Arkadaşlarının ödevleri ve grubun kodu etkilenmez.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Vazgeç'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(
              backgroundColor: Theme.of(dialogContext).colorScheme.error,
              foregroundColor: Theme.of(dialogContext).colorScheme.onError,
            ),
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Ayrıl'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    await _run(() => _sync.leaveGroup(), success: 'Eşleşmeden ayrıldın.');
    _codeCtrl.clear();
  }

  Future<void> _resetConfig() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Firebase ayarlarını sıfırla?'),
        content: const Text(
          'Proje kimliği ve API anahtarı bu cihazdan silinir. Eşleşme kodların geçerliliğini korur; '
          'aynı bilgileri tekrar girerek yeniden bağlanabilirsin.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Vazgeç'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Sıfırla'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    await _run(() => _sync.resetConfig());
    if (mounted) setState(() {});
  }

  Future<void> _copyCode() async {
    final code = _sync.groupCode;
    if (code == null) return;
    await Clipboard.setData(ClipboardData(text: code));
    if (mounted) _toast('Eşleşme kodu kopyalandı: $code');
  }

  // ------------------------------------------------------------------ Build

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: _sync,
      builder: (context, _) {
        _fillControllers();
        return Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 760),
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 120),
              children: [
                if (!_sync.isConfigured)
                  ..._buildSetupSection(context)
                else if (!_sync.inGroup)
                  ..._buildGroupChooser(context)
                else
                  ..._buildGroupView(context),
              ],
            ),
          ),
        );
      },
    );
  }

  // ------------------------------------------------- 1) Firebase kurulumu

  List<Widget> _buildSetupSection(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return [
      _HeroCard(
        icon: Icons.groups_rounded,
        title: 'Arkadaşlarınla ortak ödev',
        message: 'Eşleştiğin arkadaşlarınla aynı ödevleri takviminde gör. '
            'Bir kişi "Eşleşme Ödevi Ekle" dediğinde ödev gruptaki herkesin telefonuna düşer.',
      ),
      const SizedBox(height: 16),
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _SectionHeader(icon: Icons.person_outline, text: 'Adın'),
            const SizedBox(height: 8),
            TextField(
              controller: _nameCtrl,
              textCapitalization: TextCapitalization.words,
              decoration: const InputDecoration(
                hintText: 'Örn: Ahmet',
                helperText: 'Arkadaşların hangi ödevi kimin eklediğini bu isimle görür.',
                border: OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: 18),
            const _SectionHeader(icon: Icons.cloud_outlined, text: '1. Firebase bağlantısı'),
            const SizedBox(height: 6),
            Text(
              'Eşleşme ödevleri ücretsiz bir Firebase (Google) projesi üzerinden aktarılır. '
              'Aşağıdaki iki bilgiyi bir kez girip kaydediyorsun; sonrasında uygulama kendisi bağlanıyor.',
              style: TextStyle(fontSize: 13, height: 1.4, color: scheme.onSurfaceVariant),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _projectCtrl,
              autocorrect: false,
              decoration: const InputDecoration(
                labelText: 'Project ID (Proje kimliği)',
                hintText: 'Örn: ots-odev-1a2b3',
                prefixIcon: Icon(Icons.badge_outlined),
                border: OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _apiKeyCtrl,
              autocorrect: false,
              decoration: const InputDecoration(
                labelText: 'Web API Key (API anahtarı)',
                hintText: 'AIza... ile başlar',
                prefixIcon: Icon(Icons.key_outlined),
                border: OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: 14),
            SizedBox(
              width: double.infinity,
              child: FilledButton.icon(
                onPressed: _busy ? null : _connect,
                icon: _busy
                    ? const SizedBox(
                        width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Icon(Icons.link_rounded),
                label: Text(_busy ? 'Bağlanıyor...' : 'Kaydet ve Bağlan'),
              ),
            ),
          ],
        ),
      ),
      const SizedBox(height: 12),
      _buildHelpCard(context),
    ];
  }

  Widget _buildHelpCard(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return _CardBox(
      padding: EdgeInsets.zero,
      child: Theme(
        data: Theme.of(context).copyWith(dividerColor: Colors.transparent),
        child: ExpansionTile(
          leading: Icon(Icons.help_outline_rounded, color: scheme.primary),
          title: const Text(
            'Firebase bilgilerini nasıl alırım?',
            style: TextStyle(fontWeight: FontWeight.w700),
          ),
          subtitle: const Text('Adım adım kurulum (yaklaşık 5 dakika)'),
          childrenPadding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
          expandedCrossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _StepText(
              number: 1,
              text: 'Bilgisayarında veya telefonunda console.firebase.google.com adresini aç, '
                  'Google hesabınla giriş yap.',
            ),
            const _StepText(
              number: 2,
              text: 'Create a project (Proje oluştur) → Proje adı: "ÖTS-Odev" → Analytics\'i kapat → Create.',
            ),
            const _StepText(
              number: 3,
              text: 'Sol menüden Build → Authentication → Get started → Sign-in method → '
                  '"Anonymous" seçeneğini seç → Enable (Etkinleştir) → Save.',
            ),
            const _StepText(
              number: 4,
              text: 'Sol menüden Build → Firestore Database → Create database → '
                  'konum olarak eur3 (europe-west) → "Start in test mode" → Create.',
            ),
            const _StepText(
              number: 5,
              text: 'Firestore\'da Rules sekmesine gel, mevcut kuralları silip aşağıdakini yapıştır ve Publish\'e bas:',
            ),
            Container(
              width: double.infinity,
              margin: const EdgeInsets.only(left: 32, bottom: 12),
              padding: const EdgeInsets.all(10),
              decoration: BoxDecoration(
                color: scheme.surfaceContainerHighest.withValues(alpha: 0.7),
                borderRadius: BorderRadius.circular(10),
              ),
              child: SelectableText(
                "rules_version = '2';\n"
                'service cloud.firestore {\n'
                '  match /databases/{database}/documents {\n'
                '    match /groups/{code} {\n'
                '      allow read, write: if request.auth != null;\n'
                '    }\n'
                '  }\n'
                '}',
                style: const TextStyle(fontFamily: 'monospace', fontSize: 12, height: 1.35),
              ),
            ),
            const _StepText(
              number: 6,
              text: 'Sol üstteki ⚙ (Project settings) → General → aşağıda "Your apps" → '
                  'Web simgesine (</>) bas → takma ad: "ÖTS" → Register app.',
            ),
            const _StepText(
              number: 7,
              text: 'Açılan kodda "apiKey: ..." ve "projectId: ..." değerlerini kopyala; '
                  'yukarıdaki iki alana yapıştır. Ücretsiz Spark planı yeterlidir, kredi kartı gerekmez.',
            ),
          ],
        ),
      ),
    );
  }

  // ------------------------------------------------- 2) Grup oluştur / katıl

  List<Widget> _buildGroupChooser(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return [
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _SectionHeader(icon: Icons.person_outline, text: 'Adın'),
            const SizedBox(height: 8),
            Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _nameCtrl,
                    textCapitalization: TextCapitalization.words,
                    decoration: const InputDecoration(
                      hintText: 'Arkadaşların seni bu isimle görür',
                      border: OutlineInputBorder(),
                      isDense: true,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                TextButton(
                  onPressed: _busy
                      ? null
                      : () => _run(() async {
                            await _sync.setDisplayName(_validName());
                          }, success: 'Adın kaydedildi.'),
                  child: const Text('Kaydet'),
                ),
              ],
            ),
          ],
        ),
      ),
      const SizedBox(height: 14),
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            _SectionHeader(icon: Icons.add_circle_outline, text: 'Yeni eşleşme oluştur'),
            const SizedBox(height: 6),
            Text(
              'Sana özel 6 karakterlik bir kod üretilir. Kod arkadaşına söyle, o da "Koda katıl" ile aynı gruba girsin. '
              'Grup koduyla sınıf arkadaşların da katılabilir (en fazla ${SyncService.maxMembers} kişi).',
              style: TextStyle(fontSize: 13, height: 1.4, color: scheme.onSurfaceVariant),
            ),
            const SizedBox(height: 12),
            FilledButton.icon(
              onPressed: _busy ? null : _createGroup,
              icon: const Icon(Icons.group_add_rounded),
              label: const Text('Eşleşme Oluştur'),
            ),
          ],
        ),
      ),
      const SizedBox(height: 14),
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _SectionHeader(icon: Icons.login_rounded, text: 'Koda katıl'),
            const SizedBox(height: 6),
            Text(
              'Arkadaşın sana 6 karakterlik eşleşme kodunu verdi mi? Buraya yaz ve gruba katıl.',
              style: TextStyle(fontSize: 13, height: 1.4, color: scheme.onSurfaceVariant),
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _codeCtrl,
                    textCapitalization: TextCapitalization.characters,
                    maxLength: SyncService.codeLength,
                    onChanged: (value) {
                      final upper = value.toUpperCase();
                      if (upper != value) {
                        _codeCtrl.value = TextEditingValue(
                          text: upper,
                          selection: TextSelection.collapsed(offset: upper.length),
                        );
                      }
                    },
                    style: const TextStyle(
                      fontSize: 20,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 4,
                    ),
                    decoration: const InputDecoration(
                      labelText: 'Eşleşme kodu',
                      hintText: 'K7M2QX',
                      counterText: '',
                      border: OutlineInputBorder(),
                    ),
                  ),
                ),
                const SizedBox(width: 10),
                FilledButton.tonalIcon(
                  onPressed: _busy ? null : _joinGroup,
                  icon: const Icon(Icons.login_rounded),
                  label: const Text('Katıl'),
                ),
              ],
            ),
          ],
        ),
      ),
      const SizedBox(height: 8),
      Row(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          TextButton.icon(
            onPressed: _busy ? null : _resetConfig,
            icon: const Icon(Icons.settings_backup_restore, size: 18),
            label: const Text('Firebase ayarlarını değiştir'),
          ),
        ],
      ),
    ];
  }

  // ------------------------------------------------------- 3) Grupta durumu

  List<Widget> _buildGroupView(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final code = _sync.groupCode ?? '';
    final names = _sync.memberNames;
    final others = _sync.otherMemberNames;
    final last = _sync.lastSyncAt;

    return [
      // Kod kartı
      Container(
        width: double.infinity,
        padding: const EdgeInsets.all(20),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(22),
          gradient: LinearGradient(
            colors: [scheme.primary, scheme.tertiary],
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
          ),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(Icons.groups_rounded, color: scheme.onPrimary, size: 22),
                const SizedBox(width: 8),
                Text(
                  'Eşleşme kodun',
                  style: TextStyle(
                    color: scheme.onPrimary.withValues(alpha: 0.9),
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 8),
            Row(
              children: [
                Expanded(
                  child: SelectableText(
                    code,
                    style: TextStyle(
                      color: scheme.onPrimary,
                      fontSize: 38,
                      fontWeight: FontWeight.w900,
                      letterSpacing: 6,
                    ),
                  ),
                ),
                IconButton.filledTonal(
                  tooltip: 'Kodu kopyala',
                  onPressed: _copyCode,
                  icon: const Icon(Icons.copy_rounded),
                ),
              ],
            ),
            const SizedBox(height: 4),
            Text(
              'Arkadaşın Eşleşme sekmesinde "Koda katıl" bölümüne bu kodu yazsın. '
              'Katıldığında ikiniz de "Eşleşme Ödevi Ekle" ile ortak ödev ekleyebilirsiniz.',
              style: TextStyle(
                color: scheme.onPrimary.withValues(alpha: 0.92),
                fontSize: 13,
                height: 1.4,
              ),
            ),
          ],
        ),
      ),
      const SizedBox(height: 16),

      // Üyeler
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            _SectionHeader(
              icon: Icons.people_outline_rounded,
              text: 'Gruptakiler (${_sync.memberCount})',
            ),
            const SizedBox(height: 10),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (var i = 0; i < names.length; i++)
                  Chip(
                    avatar: Icon(
                      i == 0 ? Icons.star_rounded : Icons.person_rounded,
                      size: 18,
                      color: i == 0 ? scheme.primary : scheme.onSurfaceVariant,
                    ),
                    label: Text(i == 0 ? '${_sync.displayName.trim().isEmpty ? 'Öğrenci' : _sync.displayName.trim()} (sen)' : names[i]),
                    backgroundColor: i == 0
                        ? scheme.primaryContainer.withValues(alpha: 0.6)
                        : scheme.surfaceContainerHighest.withValues(alpha: 0.6),
                  ),
              ],
            ),
            if (others.isEmpty) ...[
              const SizedBox(height: 10),
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Icon(Icons.info_outline, size: 16, color: scheme.onSurfaceVariant),
                  const SizedBox(width: 6),
                  Expanded(
                    child: Text(
                      'Henüz kimse katılmadı. Yukarıdaki kodu arkadaşınla paylaş; koda katıldığında burada görünecek.',
                      style: TextStyle(fontSize: 12.5, color: scheme.onSurfaceVariant, height: 1.35),
                    ),
                  ),
                ],
              ),
            ],
          ],
        ),
      ),
      const SizedBox(height: 14),

      // Adını değiştir
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const _SectionHeader(icon: Icons.person_outline, text: 'Görünen adın'),
            const SizedBox(height: 8),
            Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _nameCtrl,
                    textCapitalization: TextCapitalization.words,
                    decoration: const InputDecoration(
                      hintText: 'Örn: Ahmet',
                      border: OutlineInputBorder(),
                      isDense: true,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                TextButton(
                  onPressed: _busy ? null : _saveName,
                  child: const Text('Güncelle'),
                ),
              ],
            ),
          ],
        ),
      ),
      const SizedBox(height: 14),

      // Senkronizasyon durumu
      _CardBox(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                if (_sync.isSyncing)
                  const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                else
                  Icon(Icons.cloud_done_outlined, size: 20, color: scheme.primary),
                const SizedBox(width: 8),
                const Expanded(
                  child: Text('Senkronizasyon', style: TextStyle(fontWeight: FontWeight.w700)),
                ),
                if (last != null)
                  Text(
                    'Son: ${_formatSyncTime(last)}',
                    style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant),
                  ),
              ],
            ),
            const SizedBox(height: 8),
            if (_sync.lastError != null) ...[
              Container(
                width: double.infinity,
                padding: const EdgeInsets.all(10),
                decoration: BoxDecoration(
                  color: scheme.errorContainer,
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Icon(Icons.error_outline, size: 18, color: scheme.onErrorContainer),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        _sync.lastError!,
                        style: TextStyle(fontSize: 13, color: scheme.onErrorContainer, height: 1.35),
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 10),
            ],
            Text(
              'Ortak ödevler her 15 saniyede bir ve her değişiklikte otomatik olarak eşitlenir. '
              'İnternet yokken eklediğin ödevler, bağlantı gelince arkadaşına iletilir.',
              style: TextStyle(fontSize: 13, color: scheme.onSurfaceVariant, height: 1.4),
            ),
            const SizedBox(height: 12),
            SizedBox(
              width: double.infinity,
              child: FilledButton.tonalIcon(
                onPressed: _busy || _sync.isSyncing ? null : _syncNow,
                icon: const Icon(Icons.sync_rounded),
                label: Text(_sync.isSyncing ? 'Senkronize ediliyor...' : 'Şimdi Senkronize Et'),
              ),
            ),
          ],
        ),
      ),
      const SizedBox(height: 14),

      // Bilgi notu
      _CardBox(
        color: scheme.secondaryContainer.withValues(alpha: 0.45),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(Icons.lightbulb_outline_rounded, size: 19, color: scheme.primary),
                const SizedBox(width: 8),
                const Text('Nasıl çalışır?', style: TextStyle(fontWeight: FontWeight.w700)),
              ],
            ),
            const SizedBox(height: 8),
            const _Bullet(text: 'Eşleşme ödevleri gruptaki herkeste görünür; biri ekleyince, düzenleyince ya da silince diğerlerinde de güncellenir.'),
            const _Bullet(text: '"Ödev Ekle" ile eklediğin kişisel ödevler sadece sende kalır. Formda istersen "Eşleşme ödevi" türünü seçebilirsin.'),
            const _Bullet(text: '"Tamamlandı" işareti ve fotoğraf herkeste ayrı kalır; fotoğraflar arkadaşlarına gönderilmez.'),
            const _Bullet(text: 'Fotoğraf yerine soru-cevapları ve notları da ortak ödeve ekleyebilirsin; bunlar paylaşılır.'),
          ],
        ),
      ),
      const SizedBox(height: 16),
      Center(
        child: OutlinedButton.icon(
          onPressed: _busy ? null : _leaveGroup,
          style: OutlinedButton.styleFrom(foregroundColor: scheme.error),
          icon: const Icon(Icons.logout_rounded),
          label: const Text('Eşleşmeden ayrıl'),
        ),
      ),
    ];
  }

  String _formatSyncTime(DateTime time) {
    final local = time.toLocal();
    final now = DateTime.now();
    final hm = '${local.hour.toString().padLeft(2, '0')}:${local.minute.toString().padLeft(2, '0')}';
    if (local.year == now.year && local.month == now.month && local.day == now.day) {
      return 'bugün $hm';
    }
    return '${local.day.toString().padLeft(2, '0')}.${local.month.toString().padLeft(2, '0')} $hm';
  }
}

// ------------------------------------------------------------- Küçük parçalar

class _HeroCard extends StatelessWidget {
  const _HeroCard({required this.icon, required this.title, required this.message});

  final IconData icon;
  final String title;
  final String message;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(22),
        gradient: LinearGradient(
          colors: [scheme.primary, scheme.tertiary],
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
        ),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, color: scheme.onPrimary, size: 30),
          const SizedBox(height: 10),
          Text(
            title,
            style: TextStyle(
              color: scheme.onPrimary,
              fontSize: 20,
              fontWeight: FontWeight.w800,
            ),
          ),
          const SizedBox(height: 6),
          Text(
            message,
            style: TextStyle(
              color: scheme.onPrimary.withValues(alpha: 0.92),
              fontSize: 13.5,
              height: 1.4,
            ),
          ),
        ],
      ),
    );
  }
}

class _CardBox extends StatelessWidget {
  const _CardBox({required this.child, this.padding = const EdgeInsets.all(16), this.color});

  final Widget child;
  final EdgeInsetsGeometry padding;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      elevation: 0,
      margin: EdgeInsets.zero,
      color: color ?? scheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(18),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
      ),
      child: Padding(padding: padding, child: child),
    );
  }
}

class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Row(
      children: [
        Icon(icon, size: 19, color: scheme.primary),
        const SizedBox(width: 6),
        Expanded(
          child: Text(text, style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700)),
        ),
      ],
    );
  }
}

class _StepText extends StatelessWidget {
  const _StepText({required this.number, required this.text});

  final int number;
  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          CircleAvatar(
            radius: 11,
            backgroundColor: scheme.primaryContainer,
            child: Text(
              '$number',
              style: TextStyle(
                fontSize: 11,
                fontWeight: FontWeight.w800,
                color: scheme.onPrimaryContainer,
              ),
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Text(text, style: const TextStyle(fontSize: 13, height: 1.4)),
          ),
        ],
      ),
    );
  }
}

class _Bullet extends StatelessWidget {
  const _Bullet({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 6),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.only(top: 6),
            child: Container(
              width: 5,
              height: 5,
              decoration: BoxDecoration(color: scheme.primary, shape: BoxShape.circle),
            ),
          ),
          const SizedBox(width: 8),
          Expanded(
            child: Text(text, style: const TextStyle(fontSize: 13, height: 1.4)),
          ),
        ],
      ),
    );
  }
}
