import 'dart:io';

import 'package:image_picker/image_picker.dart';
import 'package:material_ui/material_ui.dart';

import '../app_constants.dart';
import '../data/homework_store.dart';
import '../models/homework.dart';
import '../services/sync_service.dart';
import '../utils/dates.dart';

/// Ödev ekleme / düzenleme formu.
///
/// [existing] verilirse mevcut ödev düzenlenir, verilmezse yeni ödev eklenir.
/// [groupMode] true ise (Eşleşme Ödevi Ekle) yeni ödev eşleşme ödevi olarak
/// başlar; yine de formdan "Kişisel" seçilerek değiştirilebilir.
class HomeworkFormPage extends StatefulWidget {
  const HomeworkFormPage({super.key, this.existing, this.initialDate, this.groupMode = false});

  final Homework? existing;
  final DateTime? initialDate;
  final bool groupMode;

  @override
  State<HomeworkFormPage> createState() => _HomeworkFormPageState();
}

class _QuestionDraft {
  _QuestionDraft({required this.id, String question = '', String answer = ''})
      : questionCtrl = TextEditingController(text: question),
        answerCtrl = TextEditingController(text: answer);

  final String id;
  final TextEditingController questionCtrl;
  final TextEditingController answerCtrl;

  void dispose() {
    questionCtrl.dispose();
    answerCtrl.dispose();
  }
}

class _HomeworkFormPageState extends State<HomeworkFormPage> {
  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();

  late final TextEditingController _titleCtrl;
  late final TextEditingController _subjectCtrl;
  late final TextEditingController _noteCtrl;
  late DateTime _dueDate;

  final List<_QuestionDraft> _questions = <_QuestionDraft>[];

  /// Teslim tarihinden önce gönderilecek hatırlatıcılar.
  final List<Reminder> _reminders = <Reminder>[];

  String? _existingPhotoName;
  bool _removePhoto = false;
  String? _newPhotoPath;
  bool _saving = false;

  /// Yeni ödev eşleşme ödevi olarak mı kaydedilecek?
  bool _isGroup = false;

  bool get _isEditing => widget.existing != null;

  @override
  void initState() {
    super.initState();
    final existing = widget.existing;
    _titleCtrl = TextEditingController(text: existing?.title ?? '');
    _subjectCtrl = TextEditingController(text: existing?.subject ?? '');
    _noteCtrl = TextEditingController(text: existing?.note ?? '');
    _dueDate = dateOnly(existing?.dueDate ?? widget.initialDate ?? today());
    _existingPhotoName = existing?.photoName;
    for (final q in existing?.questions ?? const <QuestionItem>[]) {
      _questions.add(_QuestionDraft(id: q.id, question: q.question, answer: q.answer));
    }
    _reminders.addAll(existing?.reminders ?? defaultReminders());
    _sortReminders();

    final sync = SyncService.instance;
    if (existing != null) {
      _isGroup = existing.isGroupHomework;
    } else {
      _isGroup = widget.groupMode && sync.inGroup;
    }
  }

  /// Erken hatırlatmalar üstte olacak şekilde sıralar.
  void _sortReminders() {
    _reminders.sort((a, b) {
      final byDays = b.daysBefore.compareTo(a.daysBefore);
      if (byDays != 0) return byDays;
      final byHour = a.hour.compareTo(b.hour);
      return byHour != 0 ? byHour : a.minute.compareTo(b.minute);
    });
  }

  bool _isDuplicateReminder(Reminder candidate, {int? ignoreIndex}) {
    for (var i = 0; i < _reminders.length; i++) {
      if (i == ignoreIndex) continue;
      final r = _reminders[i];
      if (r.daysBefore == candidate.daysBefore &&
          r.hour == candidate.hour &&
          r.minute == candidate.minute) {
        return true;
      }
    }
    return false;
  }

  // ------------------------------------------------------------ Hatırlatıcı

  Future<void> _addReminder() async {
    final result = await showDialog<Reminder>(
      context: context,
      builder: (_) => const _ReminderDialog(),
    );
    if (result == null || !mounted) return;
    if (_isDuplicateReminder(result)) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Bu hatırlatıcı zaten listede var.')),
      );
      return;
    }
    setState(() {
      _reminders.add(result);
      _sortReminders();
    });
  }

  Future<void> _editReminder(int index) async {
    final result = await showDialog<Reminder>(
      context: context,
      builder: (_) => _ReminderDialog(initial: _reminders[index]),
    );
    if (result == null || !mounted) return;
    if (_isDuplicateReminder(result, ignoreIndex: index)) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Bu hatırlatıcı zaten listede var.')),
      );
      return;
    }
    setState(() {
      _reminders[index] = result;
      _sortReminders();
    });
  }

  void _removeReminder(int index) {
    setState(() => _reminders.removeAt(index));
  }

  @override
  void dispose() {
    _titleCtrl.dispose();
    _subjectCtrl.dispose();
    _noteCtrl.dispose();
    for (final q in _questions) {
      q.dispose();
    }
    super.dispose();
  }

  // ------------------------------------------------------------------ Tarih

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _dueDate,
      firstDate: DateTime(2020),
      lastDate: DateTime(2100),
    );
    if (picked != null && mounted) {
      setState(() => _dueDate = dateOnly(picked));
    }
  }

  // --------------------------------------------------------------- Fotoğraf

  Future<void> _pickImage(ImageSource source) async {
    try {
      final picker = ImagePicker();
      final file = await picker.pickImage(source: source, maxWidth: 1600, imageQuality: 85);
      if (file == null) return;
      if (!mounted) return;
      setState(() {
        _newPhotoPath = file.path;
        _removePhoto = false;
      });
    } catch (e) {
      debugPrint('ÖTS: Fotoğraf seçilemedi: $e');
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Fotoğraf seçilemedi. Lütfen tekrar dene.')),
      );
    }
  }

  void _removeCurrentPhoto() {
    setState(() {
      if (_newPhotoPath != null) {
        _newPhotoPath = null;
      } else {
        _removePhoto = true;
      }
    });
  }

  // --------------------------------------------------------------- Sorular

  void _addQuestion() {
    setState(() {
      _questions.add(_QuestionDraft(id: newId()));
    });
  }

  void _removeQuestion(int index) {
    final removed = _questions.removeAt(index);
    setState(() {});
    WidgetsBinding.instance.addPostFrameCallback((_) => removed.dispose());
  }

  // ----------------------------------------------------------------- Kaydet

  Future<void> _save() async {
    if (_saving) return;
    final valid = _formKey.currentState?.validate() ?? false;
    if (!valid) return;

    FocusScope.of(context).unfocus();
    setState(() => _saving = true);

    final store = HomeworkStore.instance;
    final title = _titleCtrl.text.trim();
    final subject = _subjectCtrl.text.trim().isEmpty ? 'Genel' : _subjectCtrl.text.trim();
    final note = _noteCtrl.text.trim();

    final questions = <QuestionItem>[];
    for (final draft in _questions) {
      final q = draft.questionCtrl.text.trim();
      final a = draft.answerCtrl.text.trim();
      if (q.isEmpty) continue; // Boş bırakılan soru satırları yok sayılır.
      questions.add(QuestionItem(id: draft.id, question: q, answer: a));
    }

    final sync = SyncService.instance;
    final now = DateTime.now().toUtc();

    try {
      if (_isEditing) {
        final hw = widget.existing!;
        hw.title = title;
        hw.subject = subject;
        hw.dueDate = _dueDate;
        hw.note = note;
        hw.questions = questions;
        hw.reminders = List<Reminder>.of(_reminders);
        hw.updatedAt = now;
        await store.updateHomework(
          hw,
          newPhotoSourcePath: _newPhotoPath,
          removePhoto: _removePhoto,
        );
      } else {
        final makeGroup = _isGroup && sync.inGroup && sync.groupCode != null;
        final hw = Homework(
          id: newId(),
          title: title,
          subject: subject,
          dueDate: _dueDate,
          note: note,
          questions: questions,
          reminders: List<Reminder>.of(_reminders),
          groupCode: makeGroup ? sync.groupCode : null,
          addedBy: makeGroup ? sync.displayName.trim() : '',
          createdAt: now,
          updatedAt: now,
        );
        await store.addHomework(hw, photoSourcePath: _newPhotoPath);
      }
    } catch (e) {
      debugPrint('ÖTS: Ödev kaydedilemedi: $e');
      if (mounted) {
        setState(() => _saving = false);
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Ödev kaydedilirken bir hata oluştu.')),
        );
      }
      return;
    }

    if (!mounted) return;
    Navigator.of(context).pop(true);
  }

  // ------------------------------------------------------------------ Build

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: Text(_isEditing ? 'Ödevi Düzenle' : 'Yeni Ödev'),
        actions: [
          Padding(
            padding: const EdgeInsets.only(right: 12),
            child: FilledButton.icon(
              onPressed: _saving ? null : _save,
              icon: const Icon(Icons.check, size: 18),
              label: Text(_saving ? 'Kaydediliyor...' : 'Kaydet'),
            ),
          ),
        ],
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 760),
          child: Form(
            key: _formKey,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 48),
              children: [
                _buildTypeSelector(context, scheme),
                const SizedBox(height: 16),
                TextFormField(
                  controller: _titleCtrl,
                  autofocus: !_isEditing,
                  textInputAction: TextInputAction.next,
                  textCapitalization: TextCapitalization.sentences,
                  decoration: const InputDecoration(
                    labelText: 'Ödev başlığı',
                    hintText: 'Örn: Matematik çalışma kitabı sayfa 45-48',
                    prefixIcon: Icon(Icons.title),
                    border: OutlineInputBorder(),
                  ),
                  validator: (value) {
                    if (value == null || value.trim().isEmpty) {
                      return 'Ödev başlığı boş olamaz';
                    }
                    return null;
                  },
                ),
                const SizedBox(height: 16),
                TextFormField(
                  controller: _subjectCtrl,
                  textInputAction: TextInputAction.next,
                  textCapitalization: TextCapitalization.sentences,
                  onChanged: (_) => setState(() {}),
                  decoration: const InputDecoration(
                    labelText: 'Ders',
                    hintText: 'Örn: Matematik (veya aşağıdan seç)',
                    prefixIcon: Icon(Icons.menu_book_outlined),
                    border: OutlineInputBorder(),
                  ),
                ),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    for (final subject in kSuggestedSubjects)
                      ChoiceChip(
                        label: Text(subject, style: const TextStyle(fontSize: 12)),
                        selected: _subjectCtrl.text.trim() == subject,
                        onSelected: (selected) {
                          setState(() {
                            _subjectCtrl.text = selected ? subject : '';
                            _subjectCtrl.selection =
                                TextSelection.collapsed(offset: _subjectCtrl.text.length);
                          });
                        },
                      ),
                  ],
                ),
                const SizedBox(height: 16),
                InkWell(
                  borderRadius: BorderRadius.circular(4),
                  onTap: _pickDate,
                  child: InputDecorator(
                    decoration: const InputDecoration(
                      labelText: 'Teslim tarihi',
                      prefixIcon: Icon(Icons.event_outlined),
                      suffixIcon: Icon(Icons.edit_calendar_outlined),
                      border: OutlineInputBorder(),
                    ),
                    child: Text(
                      '${formatLongDate(_dueDate)}  •  ${relativeDueLabel(_dueDate)}',
                      style: const TextStyle(fontSize: 15),
                    ),
                  ),
                ),
                const SizedBox(height: 22),
                _buildRemindersSection(context, scheme),
                const SizedBox(height: 22),
                TextFormField(
                  controller: _noteCtrl,
                  minLines: 2,
                  maxLines: 6,
                  textCapitalization: TextCapitalization.sentences,
                  decoration: const InputDecoration(
                    labelText: 'Notlar (isteğe bağlı)',
                    hintText: 'Öğretmenin verdiği detaylar, sayfa numaraları, hatırlatmalar...',
                    prefixIcon: Icon(Icons.notes_outlined),
                    alignLabelWithHint: true,
                    border: OutlineInputBorder(),
                  ),
                ),
                const SizedBox(height: 22),
                _buildPhotoArea(context),
                const SizedBox(height: 22),
                _buildQuestionsSection(context, scheme),
                const SizedBox(height: 24),
                FilledButton.icon(
                  onPressed: _saving ? null : _save,
                  style: FilledButton.styleFrom(
                    padding: const EdgeInsets.symmetric(vertical: 16),
                    textStyle: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
                  ),
                  icon: const Icon(Icons.save_outlined),
                  label: Text(_isEditing ? 'Değişiklikleri Kaydet' : 'Ödevi Kaydet'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildTypeSelector(BuildContext context, ColorScheme scheme) {
    final sync = SyncService.instance;

    // Düzenleme sırasında ödev türü değiştirilemez; mevcut tür bilgisi gösterilir.
    if (_isEditing) {
      final group = _isGroup;
      final bg = group
          ? scheme.tertiaryContainer.withValues(alpha: 0.6)
          : scheme.surfaceContainerHighest.withValues(alpha: 0.6);
      final fg = group ? scheme.onTertiaryContainer : scheme.onSurfaceVariant;
      return Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
        decoration: BoxDecoration(color: bg, borderRadius: BorderRadius.circular(14)),
        child: Row(
          children: [
            Icon(group ? Icons.group_outlined : Icons.person_outline, size: 20, color: fg),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                group
                    ? 'Eşleşme ödevi • Kod: ${widget.existing!.groupCode}'
                    : 'Kişisel ödev • Sadece bu cihazda görünür',
                style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: fg),
              ),
            ),
          ],
        ),
      );
    }

    final canGroup = sync.inGroup;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Text('Ödev türü', style: TextStyle(fontSize: 14, fontWeight: FontWeight.w700)),
        const SizedBox(height: 8),
        Row(
          children: [
            Expanded(
              child: _TypeTile(
                icon: Icons.person_outline_rounded,
                title: 'Kişisel',
                subtitle: 'Sadece bende',
                selected: !_isGroup,
                onTap: () => setState(() => _isGroup = false),
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: _TypeTile(
                icon: Icons.group_outlined,
                title: 'Eşleşme',
                subtitle: canGroup ? 'Arkadaşlarımla ortak' : 'Önce eşleşme kur',
                selected: _isGroup,
                enabled: canGroup,
                onTap: () {
                  if (!canGroup) {
                    ScaffoldMessenger.of(context).showSnackBar(
                      const SnackBar(
                        content: Text('Eşleşme ödevi için önce Eşleşme sekmesinden grup oluştur ya da koda katıl.'),
                      ),
                    );
                    return;
                  }
                  setState(() => _isGroup = true);
                },
              ),
            ),
          ],
        ),
        const SizedBox(height: 8),
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Icon(
              _isGroup ? Icons.people_alt_outlined : Icons.lock_outline,
              size: 16,
              color: scheme.onSurfaceVariant,
            ),
            const SizedBox(width: 6),
            Expanded(
              child: Text(
                _isGroup
                    ? 'Bu ödev, ${sync.groupCode} kodlu eşleşmedeki arkadaşlarına da eklenecek. '
                        'Onlar da ödevi düzenleyebilir veya silebilir.'
                    : 'Bu ödev sadece bu cihazda kalır; arkadaşların göremez.',
                style: TextStyle(fontSize: 12.5, height: 1.35, color: scheme.onSurfaceVariant),
              ),
            ),
          ],
        ),
      ],
    );
  }

  Widget _buildRemindersSection(BuildContext context, ColorScheme scheme) {
    // Bugün veya geçmiş bir tarih seçiliyse bazı hatırlatmalar geçmişte kalabilir.
    final pastDue = !_dueDate.isAfter(today());
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const _SectionTitle(icon: Icons.notifications_active_outlined, text: 'Hatırlatıcılar'),
        const SizedBox(height: 4),
        Text(
          'Teslim tarihinden istediğin gün ve saatte bildirim alabilirsin. '
          'Hatırlatıcıları düzenlemek için üzerine dokun, silmek için çarpıya bas.',
          style: TextStyle(fontSize: 13, color: scheme.onSurfaceVariant),
        ),
        const SizedBox(height: 10),
        if (_reminders.isEmpty)
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHighest.withValues(alpha: 0.5),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Text(
              'Hatırlatıcı yok. Bu ödev için bildirim gönderilmez.',
              style: TextStyle(color: scheme.onSurfaceVariant),
            ),
          )
        else
          for (var i = 0; i < _reminders.length; i++)
            Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: Material(
                color: scheme.surface,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(14),
                  side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                ),
                clipBehavior: Clip.antiAlias,
                child: InkWell(
                  onTap: () => _editReminder(i),
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(12, 4, 4, 4),
                    child: Row(
                      children: [
                        Icon(Icons.alarm_outlined, size: 20, color: scheme.primary),
                        const SizedBox(width: 10),
                        Expanded(
                          child: Text(
                            _reminders[i].fullLabel,
                            style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600),
                          ),
                        ),
                        IconButton(
                          tooltip: 'Hatırlatıcıyı sil',
                          onPressed: () => _removeReminder(i),
                          icon: Icon(Icons.close, color: scheme.error),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
        const SizedBox(height: 2),
        OutlinedButton.icon(
          onPressed: _addReminder,
          icon: const Icon(Icons.add_alarm),
          label: Text(_reminders.isEmpty ? 'Hatırlatıcı Ekle' : 'Bir hatırlatıcı daha ekle'),
        ),
        if (pastDue && _reminders.isNotEmpty) ...[
          const SizedBox(height: 6),
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(Icons.info_outline, size: 16, color: scheme.onSurfaceVariant),
              const SizedBox(width: 6),
              Expanded(
                child: Text(
                  'Seçtiğin teslim tarihi bugün veya geçmişte. Zamanı gelmiş geçmiş '
                  'hatırlatmalar için bildirim gönderilmez.',
                  style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant),
                ),
              ),
            ],
          ),
        ],
      ],
    );
  }

  Widget _buildPhotoArea(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final store = HomeworkStore.instance;

    File? file;
    if (_newPhotoPath != null) {
      file = File(_newPhotoPath!);
    } else if (_existingPhotoName != null && !_removePhoto) {
      file = store.photoFile(_existingPhotoName);
    }

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const _SectionTitle(icon: Icons.photo_camera_outlined, text: 'Fotoğraf (isteğe bağlı)'),
        const SizedBox(height: 8),
        if (file != null) ...[
          ClipRRect(
            borderRadius: BorderRadius.circular(16),
            child: Stack(
              children: [
                Image.file(
                  file,
                  height: 190,
                  width: double.infinity,
                  fit: BoxFit.cover,
                  errorBuilder: (context, error, stackTrace) => Container(
                    height: 120,
                    color: scheme.surfaceContainerHighest,
                    child: Center(
                      child: Text(
                        'Fotoğraf bulunamadı',
                        style: TextStyle(color: scheme.onSurfaceVariant),
                      ),
                    ),
                  ),
                ),
                Positioned(
                  top: 8,
                  right: 8,
                  child: Material(
                    color: Colors.black54,
                    shape: const CircleBorder(),
                    child: IconButton(
                      tooltip: 'Fotoğrafı kaldır',
                      onPressed: _removeCurrentPhoto,
                      icon: const Icon(Icons.close, color: Colors.white),
                    ),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 10),
        ],
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            OutlinedButton.icon(
              onPressed: () => _pickImage(ImageSource.gallery),
              icon: const Icon(Icons.photo_library_outlined),
              label: Text(file == null ? 'Galeriden fotoğraf seç' : 'Fotoğrafı değiştir'),
            ),
            if (!Platform.isWindows)
              OutlinedButton.icon(
                onPressed: () => _pickImage(ImageSource.camera),
                icon: const Icon(Icons.photo_camera_outlined),
                label: const Text('Kamera ile çek'),
              ),
          ],
        ),
      ],
    );
  }

  Widget _buildQuestionsSection(BuildContext context, ColorScheme scheme) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const _SectionTitle(icon: Icons.quiz_outlined, text: 'Sorular ve Cevaplar (isteğe bağlı)'),
        const SizedBox(height: 4),
        Text(
          'Ödeve ait soruları ve cevaplarını buraya ekleyebilirsin. İstersen boş bırakabilirsin.',
          style: TextStyle(fontSize: 13, color: scheme.onSurfaceVariant),
        ),
        const SizedBox(height: 10),
        for (var i = 0; i < _questions.length; i++) ...[
          Card(
            elevation: 0,
            margin: EdgeInsets.zero,
            color: scheme.surface,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(16),
              side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
            ),
            child: Padding(
              padding: const EdgeInsets.all(12),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      CircleAvatar(
                        radius: 12,
                        backgroundColor: scheme.primaryContainer,
                        child: Text(
                          '${i + 1}',
                          style: TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w700,
                            color: scheme.onPrimaryContainer,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Text('Soru ${i + 1}', style: const TextStyle(fontWeight: FontWeight.w700)),
                      const Spacer(),
                      IconButton(
                        tooltip: 'Soruyu sil',
                        onPressed: () => _removeQuestion(i),
                        icon: Icon(Icons.delete_outline, color: scheme.error),
                      ),
                    ],
                  ),
                  const SizedBox(height: 6),
                  TextField(
                    controller: _questions[i].questionCtrl,
                    minLines: 1,
                    maxLines: 3,
                    textInputAction: TextInputAction.next,
                    textCapitalization: TextCapitalization.sentences,
                    decoration: const InputDecoration(
                      labelText: 'Soru',
                      hintText: 'Örn: 12. soru: 3x + 5 = 20 ise x kaçtır?',
                      border: OutlineInputBorder(),
                    ),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _questions[i].answerCtrl,
                    minLines: 1,
                    maxLines: 4,
                    textCapitalization: TextCapitalization.sentences,
                    decoration: const InputDecoration(
                      labelText: 'Cevap',
                      hintText: 'Doğru cevabı buraya yaz',
                      border: OutlineInputBorder(),
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 10),
        ],
        OutlinedButton.icon(
          onPressed: _addQuestion,
          icon: const Icon(Icons.add),
          label: Text(_questions.isEmpty ? 'Soru Ekle' : 'Bir soru daha ekle'),
        ),
      ],
    );
  }
}

/// Formun üstündeki "Kişisel / Eşleşme" seçim kutusu.
class _TypeTile extends StatelessWidget {
  const _TypeTile({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.selected,
    required this.onTap,
    this.enabled = true,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final bool selected;
  final VoidCallback onTap;
  final bool enabled;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final fg = enabled ? scheme.onSurface : scheme.onSurface.withValues(alpha: 0.45);
    final accent = selected && enabled ? scheme.primary : scheme.outlineVariant;
    return Material(
      color: selected && enabled
          ? scheme.primaryContainer.withValues(alpha: 0.55)
          : scheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(14),
        side: BorderSide(color: accent, width: selected && enabled ? 1.6 : 1),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 10),
          child: Row(
            children: [
              Icon(icon, size: 22, color: selected && enabled ? scheme.primary : scheme.onSurfaceVariant),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: TextStyle(fontSize: 14, fontWeight: FontWeight.w700, color: fg),
                    ),
                    Text(
                      subtitle,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 11.5, color: scheme.onSurfaceVariant),
                    ),
                  ],
                ),
              ),
              if (selected && enabled)
                Icon(Icons.check_circle_rounded, size: 18, color: scheme.primary),
            ],
          ),
        ),
      ),
    );
  }
}

/// Hatırlatıcı ekleme / düzenleme penceresi.
///
/// Kullanıcı teslimden kaç gün önce (0 = teslim günü) ve saat kaçta
/// hatırlatılacağını seçer. [initial] verilirse mevcut hatırlatıcı düzenlenir.
class _ReminderDialog extends StatefulWidget {
  const _ReminderDialog({this.initial});

  final Reminder? initial;

  @override
  State<_ReminderDialog> createState() => _ReminderDialogState();
}

class _ReminderDialogState extends State<_ReminderDialog> {
  static const List<int> _quickDays = <int>[0, 1, 2, 3, 7];

  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();
  late final TextEditingController _daysCtrl;
  late TimeOfDay _time;

  bool get _isEditing => widget.initial != null;

  @override
  void initState() {
    super.initState();
    final initial = widget.initial;
    _daysCtrl = TextEditingController(text: '${initial?.daysBefore ?? 1}');
    _time = TimeOfDay(hour: initial?.hour ?? 19, minute: initial?.minute ?? 0);
  }

  @override
  void dispose() {
    _daysCtrl.dispose();
    super.dispose();
  }

  int get _days {
    final value = int.tryParse(_daysCtrl.text.trim());
    if (value == null || value < 0 || value > 60) return 0;
    return value;
  }

  Reminder get _preview => Reminder(daysBefore: _days, hour: _time.hour, minute: _time.minute);

  Future<void> _pickTime() async {
    final picked = await showTimePicker(context: context, initialTime: _time);
    if (picked != null && mounted) {
      setState(() => _time = picked);
    }
  }

  void _submit() {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    Navigator.of(context).pop(_preview);
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return AlertDialog(
      title: Text(_isEditing ? 'Hatırlatıcıyı Düzenle' : 'Hatırlatıcı Ekle'),
      content: SizedBox(
        width: 420,
        child: SingleChildScrollView(
          child: Form(
            key: _formKey,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text('Teslim tarihinden kaç gün önce?', style: TextStyle(fontWeight: FontWeight.w600)),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    for (final d in _quickDays)
                      ChoiceChip(
                        label: Text(
                          d == 0 ? 'Teslim günü' : (d == 7 ? '1 hafta önce' : '$d gün önce'),
                          style: const TextStyle(fontSize: 12),
                        ),
                        selected: _days == d,
                        onSelected: (_) {
                          setState(() {
                            _daysCtrl.text = '$d';
                            _daysCtrl.selection = TextSelection.collapsed(offset: _daysCtrl.text.length);
                          });
                        },
                      ),
                  ],
                ),
                const SizedBox(height: 10),
                TextFormField(
                  controller: _daysCtrl,
                  keyboardType: TextInputType.number,
                  onChanged: (_) => setState(() {}),
                  decoration: const InputDecoration(
                    labelText: 'Gün sayısı (0 = teslim günü)',
                    helperText: '0 ile 60 arasında bir sayı yazabilirsin',
                    border: OutlineInputBorder(),
                  ),
                  validator: (value) {
                    final parsed = int.tryParse((value ?? '').trim());
                    if (parsed == null || parsed < 0 || parsed > 60) {
                      return '0 ile 60 arasında bir sayı gir';
                    }
                    return null;
                  },
                ),
                const SizedBox(height: 14),
                const Text('Saat kaçta?', style: TextStyle(fontWeight: FontWeight.w600)),
                const SizedBox(height: 8),
                OutlinedButton.icon(
                  onPressed: _pickTime,
                  icon: const Icon(Icons.schedule),
                  label: Text(
                    'Saat: ${_time.hour.toString().padLeft(2, '0')}:${_time.minute.toString().padLeft(2, '0')}  •  Değiştir',
                  ),
                ),
                const SizedBox(height: 14),
                Container(
                  width: double.infinity,
                  padding: const EdgeInsets.all(10),
                  decoration: BoxDecoration(
                    color: scheme.primaryContainer.withValues(alpha: 0.5),
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: Row(
                    children: [
                      Icon(Icons.notifications_outlined, size: 18, color: scheme.primary),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          '${_preview.fullLabel} bildirimi gönderilecek',
                          style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('Vazgeç'),
        ),
        FilledButton(
          onPressed: _submit,
          child: Text(_isEditing ? 'Kaydet' : 'Ekle'),
        ),
      ],
    );
  }
}

class _SectionTitle extends StatelessWidget {
  const _SectionTitle({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Row(
      children: [
        Icon(icon, size: 20, color: scheme.primary),
        const SizedBox(width: 6),
        Text(text, style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700)),
      ],
    );
  }
}
