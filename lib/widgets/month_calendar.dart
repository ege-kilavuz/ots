import 'package:material_ui/material_ui.dart';

import '../models/homework.dart';
import '../utils/dates.dart';

/// Ay görünümlü takvim. Her günün altında o güne ait ödevler için renkli
/// noktalar gösterir (kırmızı = gecikmiş, turuncu = bugün, mavi = yaklaşan,
/// yeşil = tamamlanmış).
class MonthCalendar extends StatelessWidget {
  const MonthCalendar({
    super.key,
    required this.displayedMonth,
    required this.selectedDay,
    required this.grouped,
    required this.onDaySelected,
    required this.onMonthChanged,
    required this.onToday,
  });

  /// Gösterilen ayın ilk günü.
  final DateTime displayedMonth;
  final DateTime selectedDay;

  /// Gün anahtarı ('yyyy-MM-dd') -> o güne ait ödevler.
  final Map<String, List<Homework>> grouped;

  final ValueChanged<DateTime> onDaySelected;
  final ValueChanged<DateTime> onMonthChanged;
  final VoidCallback onToday;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final first = DateTime(displayedMonth.year, displayedMonth.month, 1);
    final daysInMonth = DateTime(first.year, first.month + 1, 0).day;
    final leading = first.weekday - 1; // Pazartesi = 0
    final totalCells = ((leading + daysInMonth + 6) ~/ 7) * 7;
    final todayDate = today();
    final selectedKey = dateKey(selectedDay);
    final todayKey = dateKey(todayDate);

    return Card(
      elevation: 0,
      margin: EdgeInsets.zero,
      color: scheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(20),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
      ),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(8, 8, 8, 12),
        child: Column(
          children: [
            Row(
              children: [
                IconButton(
                  tooltip: 'Önceki ay',
                  onPressed: () => onMonthChanged(DateTime(first.year, first.month - 1, 1)),
                  icon: const Icon(Icons.chevron_left),
                ),
                Expanded(
                  child: Center(
                    child: Text(
                      formatMonthYear(first),
                      style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w700),
                    ),
                  ),
                ),
                TextButton(onPressed: onToday, child: const Text('Bugün')),
                IconButton(
                  tooltip: 'Sonraki ay',
                  onPressed: () => onMonthChanged(DateTime(first.year, first.month + 1, 1)),
                  icon: const Icon(Icons.chevron_right),
                ),
              ],
            ),
            const SizedBox(height: 2),
            Row(
              children: [
                for (final name in kShortDayNames)
                  Expanded(
                    child: Center(
                      child: Text(
                        name,
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w600,
                          color: scheme.onSurfaceVariant,
                        ),
                      ),
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 6),
            GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              itemCount: totalCells,
              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 7,
                childAspectRatio: 1.15,
                mainAxisSpacing: 2,
                crossAxisSpacing: 2,
              ),
              itemBuilder: (context, index) {
                final dayNumber = index - leading + 1;
                if (dayNumber < 1 || dayNumber > daysInMonth) {
                  return const SizedBox.shrink();
                }
                final date = DateTime(first.year, first.month, dayNumber);
                final key = dateKey(date);
                final items = grouped[key] ?? const <Homework>[];
                final isSelected = key == selectedKey;
                final isToday = key == todayKey;

                return InkWell(
                  borderRadius: BorderRadius.circular(12),
                  onTap: () => onDaySelected(date),
                  child: Container(
                    decoration: BoxDecoration(
                      color: isSelected ? scheme.primary : null,
                      borderRadius: BorderRadius.circular(12),
                      border: isToday && !isSelected
                          ? Border.all(color: scheme.primary, width: 1.6)
                          : null,
                    ),
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Text(
                          '$dayNumber',
                          style: TextStyle(
                            fontSize: 14,
                            fontWeight: isSelected || isToday ? FontWeight.w700 : FontWeight.w500,
                            color: isSelected
                                ? scheme.onPrimary
                                : (isToday ? scheme.primary : scheme.onSurface),
                          ),
                        ),
                        const SizedBox(height: 3),
                        if (items.isNotEmpty)
                          Row(
                            mainAxisAlignment: MainAxisAlignment.center,
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              for (final hw in items.take(3))
                                Container(
                                  width: 5,
                                  height: 5,
                                  margin: const EdgeInsets.symmetric(horizontal: 1),
                                  decoration: BoxDecoration(
                                    shape: BoxShape.circle,
                                    color: isSelected ? scheme.onPrimary : _dotColor(hw, scheme),
                                  ),
                                ),
                            ],
                          )
                        else
                          const SizedBox(height: 5),
                      ],
                    ),
                  ),
                );
              },
            ),
          ],
        ),
      ),
    );
  }

  Color _dotColor(Homework hw, ColorScheme scheme) {
    if (hw.isDone) return const Color(0xFF16A34A);
    final diff = daysFromToday(hw.dueDate);
    if (diff < 0) return scheme.error;
    if (diff == 0) return const Color(0xFFEA580C);
    return scheme.primary;
  }
}
