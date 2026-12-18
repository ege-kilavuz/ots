import 'dart:io';

import 'package:material_ui/material_ui.dart';

import '../data/homework_store.dart';
import '../models/homework.dart';
import '../utils/dates.dart';
import '../widgets/homework_card.dart';
import 'homework_form_page.dart';

/// Ödev detayı: bilgiler, fotoğraf, sorular-cevaplar ve tamamlandı işareti.
class HomeworkDetailPage extends StatelessWidget {
  const HomeworkDetailPage({super.key, required this.homeworkId});

  final String homeworkId;

  @override
  Widget build(BuildContext context) {
    final store = HomeworkStore.instance;
    return ListenableBuilder(
      listenable: store,
      builder: (context, _) {
        Homework? found;
        for (final hw in store.all) {
          if (hw.id == homeworkId) {
            found = hw;
            break;
          }
        }
        final homework = found;
        if (homework == null) {
          return Scaffold(
            appBar: AppBar(title: const Text('Ödev')),
            body: const Center(child: Text('Bu ödev artık mevcut değil.')),
          );
        }
        return _DetailBody(homework: homework, store: store);
      },
    );
  }
}

class _DetailBody extends StatelessWidget {
  const _DetailBody({required this.homework, required this.store});

  final Homework homework;
  final HomeworkStore store;

  Future<void> _openEdit(BuildContext context) async {
    await Navigator.of(context).push<bool>(
      MaterialPageRoute<bool>(builder: (_) => HomeworkFormPage(existing: homework)),
    );
  }

  Future<void> _confirmDelete(BuildContext context) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Ödevi sil?'),
        content: Text(
          homework.isGroupHomework
              ? '"${homework.title}" bir eşleşme ödevi. Silersen arkadaşlarının cihazından da kaldırılır. Bu işlem geri alınamaz.'
              : '"${homework.title}" ödevi ve içindeki tüm sorular kalıcı olarak silinecek. Bu işlem geri alınamaz.',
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
            child: const Text('Sil'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    await store.deleteHomework(homework.id);
    if (context.mounted) Navigator.of(context).pop();
  }

  void _showFullImage(BuildContext context, File file) {
    showDialog<void>(
      context: context,
      builder: (dialogContext) => Dialog(
        backgroundColor: Colors.black,
        insetPadding: const EdgeInsets.all(16),
        child: Stack(
          children: [
            SizedBox(
              width: double.infinity,
              height: 520,
              child: InteractiveViewer(child: Image.file(file, fit: BoxFit.contain)),
            ),
            Positioned(
              top: 4,
              right: 4,
              child: IconButton(
                tooltip: 'Kapat',
                onPressed: () => Navigator.of(dialogContext).pop(),
                icon: const Icon(Icons.close, color: Colors.white),
              ),
            ),
          ],
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final status = homework.status;
    final accent = statusColor(status, scheme);
    final photo = store.photoFile(homework.photoName);
    final hasPhoto = homework.photoName != null && photo != null;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Ödev Detayı'),
        actions: [
          IconButton(
            tooltip: 'Düzenle',
            onPressed: () => _openEdit(context),
            icon: const Icon(Icons.edit_outlined),
          ),
          IconButton(
            tooltip: 'Sil',
            onPressed: () => _confirmDelete(context),
            icon: const Icon(Icons.delete_outline),
          ),
          const SizedBox(width: 4),
        ],
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 760),
          child: ListView(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 48),
            children: [
              Text(
                homework.title,
                style: TextStyle(
                  fontSize: 24,
                  fontWeight: FontWeight.w800,
                  height: 1.2,
                  decoration: homework.isDone ? TextDecoration.lineThrough : null,
                  color: homework.isDone ? scheme.onSurfaceVariant : scheme.onSurface,
                ),
              ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  _StatusPill(
                    label: relativeDueLabel(homework.dueDate, isDone: homework.isDone),
                    color: accent,
                  ),
                  _InfoPill(
                    icon: Icons.menu_book_outlined,
                    label: homework.subject.isEmpty ? 'Genel' : homework.subject,
                  ),
                  if (homework.isGroupHomework)
                    _InfoPill(
                      icon: Icons.group_outlined,
                      label: homework.addedBy.trim().isEmpty
                          ? 'Eşleşme ödevi'
                          : 'Eşleşme • ${homework.addedBy.trim()} ekledi',
                    ),
                ],
              ),
              const SizedBox(height: 16),
              Card(
                elevation: 0,
                margin: EdgeInsets.zero,
                color: scheme.surface,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(16),
                  side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                ),
                child: ListTile(
                  leading: Icon(Icons.event_outlined, color: accent),
                  title: Text(
                    formatLongDate(homework.dueDate),
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                  subtitle: Text(
                    homework.isDone ? 'Bu ödev tamamlandı olarak işaretlendi' : 'Teslim tarihi',
                  ),
                ),
              ),
              const SizedBox(height: 20),
              Text('Hatırlatıcılar', style: _sectionStyle(context)),
              const SizedBox(height: 8),
              if (homework.reminders.isEmpty)
                Card(
                  elevation: 0,
                  margin: EdgeInsets.zero,
                  color: scheme.surface,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                  ),
                  child: Padding(
                    padding: const EdgeInsets.all(14),
                    child: Text(
                      'Bu ödev için hatırlatıcı eklenmemiş. Düzenle butonuyla ekleyebilirsin.',
                      style: TextStyle(color: scheme.onSurfaceVariant),
                    ),
                  ),
                )
              else
                Card(
                  elevation: 0,
                  margin: EdgeInsets.zero,
                  color: scheme.surface,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                  ),
                  child: Column(
                    children: [
                      for (var i = 0; i < homework.reminders.length; i++) ...[
                        if (i > 0) Divider(height: 1, indent: 52, color: scheme.outlineVariant.withValues(alpha: 0.6)),
                        ListTile(
                          dense: true,
                          leading: Icon(Icons.notifications_active_outlined, color: scheme.primary),
                          title: Text(
                            homework.reminders[i].fullLabel,
                            style: const TextStyle(fontWeight: FontWeight.w600),
                          ),
                          subtitle: Text(
                            homework.isDone
                                ? 'Ödev tamamlandığı için bildirim gönderilmez'
                                : 'Teslim tarihine göre hatırlatılır',
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              if (hasPhoto) ...[
                const SizedBox(height: 16),
                Text('Fotoğraf', style: _sectionStyle(context)),
                const SizedBox(height: 8),
                Card(
                  elevation: 0,
                  margin: EdgeInsets.zero,
                  clipBehavior: Clip.antiAlias,
                  color: scheme.surface,
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
                  child: InkWell(
                    onTap: () => _showFullImage(context, photo),
                    child: Image.file(
                      photo,
                      height: 220,
                      width: double.infinity,
                      fit: BoxFit.cover,
                      errorBuilder: (context, error, stackTrace) => Container(
                        height: 110,
                        color: scheme.surfaceContainerHighest,
                        child: Center(
                          child: Text(
                            'Fotoğraf dosyası bulunamadı',
                            style: TextStyle(color: scheme.onSurfaceVariant),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ],
              if (homework.note.trim().isNotEmpty) ...[
                const SizedBox(height: 20),
                Text('Notlar', style: _sectionStyle(context)),
                const SizedBox(height: 8),
                Card(
                  elevation: 0,
                  margin: EdgeInsets.zero,
                  color: scheme.surface,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                  ),
                  child: Padding(
                    padding: const EdgeInsets.all(14),
                    child: Text(
                      homework.note,
                      style: const TextStyle(fontSize: 15, height: 1.45),
                    ),
                  ),
                ),
              ],
              const SizedBox(height: 22),
              Row(
                children: [
                  Icon(Icons.quiz_outlined, size: 20, color: scheme.primary),
                  const SizedBox(width: 6),
                  Text('Sorular ve Cevaplar', style: _sectionStyle(context)),
                  if (homework.questions.isNotEmpty) ...[
                    const SizedBox(width: 8),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 1),
                      decoration: BoxDecoration(
                        color: scheme.primary.withValues(alpha: 0.12),
                        borderRadius: BorderRadius.circular(999),
                      ),
                      child: Text(
                        '${homework.questions.length}',
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w700,
                          color: scheme.primary,
                        ),
                      ),
                    ),
                  ],
                ],
              ),
              const SizedBox(height: 8),
              if (homework.questions.isEmpty)
                Card(
                  elevation: 0,
                  margin: EdgeInsets.zero,
                  color: scheme.surface,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                  ),
                  child: Padding(
                    padding: const EdgeInsets.all(14),
                    child: Text(
                      'Bu ödeve henüz soru-cevap eklenmemiş. Düzenle butonuyla ekleyebilirsin.',
                      style: TextStyle(color: scheme.onSurfaceVariant),
                    ),
                  ),
                )
              else
                for (var i = 0; i < homework.questions.length; i++)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 10),
                    child: _QuestionCard(index: i, item: homework.questions[i]),
                  ),
              const SizedBox(height: 18),
              FilledButton.tonalIcon(
                onPressed: () => store.toggleDone(homework.id),
                style: FilledButton.styleFrom(
                  padding: const EdgeInsets.symmetric(vertical: 14),
                  textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
                ),
                icon: Icon(
                  homework.isDone ? Icons.undo_rounded : Icons.check_circle_outline_rounded,
                ),
                label: Text(
                  homework.isDone
                      ? 'Tamamlanmadı olarak işaretle'
                      : 'Tamamlandı olarak işaretle',
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  TextStyle _sectionStyle(BuildContext context) =>
      const TextStyle(fontSize: 16, fontWeight: FontWeight.w700);
}

class _StatusPill extends StatelessWidget {
  const _StatusPill({required this.label, required this.color});

  final String label;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        label,
        style: TextStyle(fontSize: 13, fontWeight: FontWeight.w700, color: color),
      ),
    );
  }
}

class _InfoPill extends StatelessWidget {
  const _InfoPill({required this.icon, required this.label});

  final IconData icon;
  final String label;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      decoration: BoxDecoration(
        color: scheme.secondaryContainer,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 15, color: scheme.onSecondaryContainer),
          const SizedBox(width: 5),
          Text(
            label,
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w600,
              color: scheme.onSecondaryContainer,
            ),
          ),
        ],
      ),
    );
  }
}

class _QuestionCard extends StatelessWidget {
  const _QuestionCard({required this.index, required this.item});

  final int index;
  final QuestionItem item;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      elevation: 0,
      margin: EdgeInsets.zero,
      clipBehavior: Clip.antiAlias,
      color: scheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
      ),
      child: Theme(
        data: Theme.of(context).copyWith(dividerColor: Colors.transparent),
        child: ExpansionTile(
          tilePadding: const EdgeInsets.symmetric(horizontal: 14),
          childrenPadding: const EdgeInsets.fromLTRB(14, 0, 14, 14),
          leading: CircleAvatar(
            radius: 14,
            backgroundColor: scheme.primaryContainer,
            child: Text(
              '${index + 1}',
              style: TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w700,
                color: scheme.onPrimaryContainer,
              ),
            ),
          ),
          title: Text(
            item.question.isEmpty ? 'Soru ${index + 1}' : item.question,
            style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 15),
          ),
          subtitle: Text(
            'Cevabı görmek için dokun',
            style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant),
          ),
          children: [
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: scheme.surfaceContainerHighest.withValues(alpha: 0.7),
                borderRadius: BorderRadius.circular(12),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'CEVAP',
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w800,
                      letterSpacing: 0.6,
                      color: scheme.primary,
                    ),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    item.answer.isEmpty ? 'Cevap girilmedi.' : item.answer,
                    style: const TextStyle(fontSize: 15, height: 1.4),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
