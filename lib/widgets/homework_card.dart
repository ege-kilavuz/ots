import 'package:material_ui/material_ui.dart';

import '../data/homework_store.dart';
import '../models/homework.dart';
import '../utils/dates.dart';

/// Duruma göre renk döndürür (gecikmiş = kırmızı, bugün = turuncu,
/// yaklaşan = ana renk, tamamlanan = yeşil).
Color statusColor(HomeworkStatus status, ColorScheme scheme) {
  switch (status) {
    case HomeworkStatus.done:
      return const Color(0xFF16A34A);
    case HomeworkStatus.overdue:
      return scheme.error;
    case HomeworkStatus.today:
      return const Color(0xFFEA580C);
    case HomeworkStatus.upcoming:
      return scheme.primary;
  }
}

/// Listelerde kullanılan ödev kartı.
class HomeworkCard extends StatelessWidget {
  const HomeworkCard({
    super.key,
    required this.homework,
    required this.onTap,
    this.onToggleDone,
  });

  final Homework homework;
  final VoidCallback onTap;
  final VoidCallback? onToggleDone;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final status = homework.status;
    final accent = statusColor(status, scheme);
    final photo = HomeworkStore.instance.photoFile(homework.photoName);
    final hasPhoto = homework.photoName != null && photo != null;

    return Card(
      elevation: 0,
      margin: EdgeInsets.zero,
      clipBehavior: Clip.antiAlias,
      color: scheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
      ),
      child: InkWell(
        onTap: onTap,
        child: IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(width: 5, color: accent),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(12, 10, 8, 10),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Expanded(
                            child: Text(
                              homework.title,
                              maxLines: 2,
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(
                                fontSize: 16,
                                fontWeight: FontWeight.w600,
                                decoration: homework.isDone ? TextDecoration.lineThrough : null,
                                color: homework.isDone ? scheme.onSurfaceVariant : scheme.onSurface,
                              ),
                            ),
                          ),
                          if (hasPhoto) ...[
                            const SizedBox(width: 8),
                            ClipRRect(
                              borderRadius: BorderRadius.circular(8),
                              child: Image.file(
                                photo,
                                width: 42,
                                height: 42,
                                fit: BoxFit.cover,
                                errorBuilder: (context, error, stackTrace) => Container(
                                  width: 42,
                                  height: 42,
                                  color: scheme.surfaceContainerHighest,
                                  child: Icon(Icons.image_not_supported_outlined,
                                      size: 18, color: scheme.onSurfaceVariant),
                                ),
                              ),
                            ),
                          ],
                        ],
                      ),
                      const SizedBox(height: 6),
                      Wrap(
                        spacing: 6,
                        runSpacing: 4,
                        crossAxisAlignment: WrapCrossAlignment.center,
                        children: [
                          _Pill(
                            text: homework.subject.isEmpty ? 'Genel' : homework.subject,
                            background: scheme.secondaryContainer,
                            foreground: scheme.onSecondaryContainer,
                          ),
                          _Pill(
                            text: relativeDueLabel(homework.dueDate, isDone: homework.isDone),
                            background: accent.withValues(alpha: 0.12),
                            foreground: accent,
                          ),
                          if (homework.isGroupHomework)
                            Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(Icons.group_outlined,
                                    size: 14, color: scheme.onTertiaryContainer),
                                const SizedBox(width: 3),
                                _Pill(
                                  text: homework.addedBy.trim().isEmpty
                                      ? 'Eşleşme'
                                      : 'Eşleşme • ${homework.addedBy.trim()}',
                                  background: scheme.tertiaryContainer,
                                  foreground: scheme.onTertiaryContainer,
                                ),
                              ],
                            ),
                          if (homework.questions.isNotEmpty)
                            Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(Icons.quiz_outlined, size: 14, color: scheme.onSurfaceVariant),
                                const SizedBox(width: 3),
                                Text(
                                  '${homework.questions.length} soru',
                                  style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant),
                                ),
                              ],
                            ),
                          if (homework.reminders.isNotEmpty && !homework.isDone)
                            Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(Icons.notifications_active_outlined,
                                    size: 14, color: scheme.onSurfaceVariant),
                                const SizedBox(width: 3),
                                Text(
                                  '${homework.reminders.length} hatırlatıcı',
                                  style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant),
                                ),
                              ],
                            ),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
              if (onToggleDone != null)
                Padding(
                  padding: const EdgeInsets.only(right: 4),
                  child: IconButton(
                    tooltip: homework.isDone ? 'Tamamlanmadı olarak işaretle' : 'Tamamlandı olarak işaretle',
                    onPressed: onToggleDone,
                    icon: Icon(
                      homework.isDone ? Icons.check_circle : Icons.radio_button_unchecked,
                      color: homework.isDone ? const Color(0xFF16A34A) : scheme.outline,
                    ),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Pill extends StatelessWidget {
  const _Pill({required this.text, required this.background, required this.foreground});

  final String text;
  final Color background;
  final Color foreground;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: background,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        text,
        style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: foreground),
      ),
    );
  }
}
