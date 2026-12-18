import 'package:material_ui/material_ui.dart';

import '../data/homework_store.dart';
import '../models/homework.dart';
import '../utils/dates.dart';
import '../widgets/empty_state.dart';
import '../widgets/homework_card.dart';
import '../widgets/month_calendar.dart';
import 'homework_detail_page.dart';
import 'homework_form_page.dart';

/// Takvim sekmesi: üstte ay takvimi, altında seçili günün ödevleri.
class CalendarPage extends StatefulWidget {
  const CalendarPage({super.key, required this.store, this.onSeeAll});

  final HomeworkStore store;

  /// Özet kartlarına dokununca Ödevler sekmesine geçmek için.
  final VoidCallback? onSeeAll;

  @override
  State<CalendarPage> createState() => _CalendarPageState();
}

class _CalendarPageState extends State<CalendarPage> {
  late DateTime _displayedMonth;
  late DateTime _selectedDay;

  @override
  void initState() {
    super.initState();
    final now = today();
    _displayedMonth = DateTime(now.year, now.month, 1);
    _selectedDay = now;
  }

  void _goToToday() {
    final now = today();
    setState(() {
      _displayedMonth = DateTime(now.year, now.month, 1);
      _selectedDay = now;
    });
  }

  Future<void> _openDetail(Homework homework) async {
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => HomeworkDetailPage(homeworkId: homework.id),
      ),
    );
  }

  Future<void> _addForSelectedDay() async {
    await Navigator.of(context).push<bool>(
      MaterialPageRoute<bool>(
        builder: (_) => HomeworkFormPage(initialDate: _selectedDay),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final store = widget.store;
    final scheme = Theme.of(context).colorScheme;

    // Takvimde gün başına nokta göstermek için ödevleri günlere grupla.
    final grouped = <String, List<Homework>>{};
    for (final hw in store.all) {
      grouped.putIfAbsent(dateKey(hw.dueDate), () => <Homework>[]).add(hw);
    }

    final selectedItems = store.forDay(_selectedDay);
    final isTodaySelected = dateKey(_selectedDay) == dateKey(today());

    final todayCount = store.forDay(today()).where((h) => !h.isDone).length;
    final overdueCount = store.overdue.length;
    final upcomingCount = store.pending
        .where((h) {
          final diff = daysFromToday(h.dueDate);
          return diff >= 1 && diff <= 7;
        })
        .length;

    return Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 760),
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 170),
          children: [
            Row(
              children: [
                Expanded(
                  child: _StatCard(
                    icon: Icons.today_rounded,
                    color: const Color(0xFFEA580C),
                    count: todayCount,
                    label: 'Bugün',
                    onTap: widget.onSeeAll,
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: _StatCard(
                    icon: Icons.warning_amber_rounded,
                    color: scheme.error,
                    count: overdueCount,
                    label: 'Gecikmiş',
                    onTap: widget.onSeeAll,
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: _StatCard(
                    icon: Icons.date_range_rounded,
                    color: scheme.primary,
                    count: upcomingCount,
                    label: '7 günde',
                    onTap: widget.onSeeAll,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),
            MonthCalendar(
              displayedMonth: _displayedMonth,
              selectedDay: _selectedDay,
              grouped: grouped,
              onDaySelected: (day) => setState(() => _selectedDay = day),
              onMonthChanged: (month) => setState(() => _displayedMonth = month),
              onToday: _goToToday,
            ),
            const SizedBox(height: 10),
            Wrap(
              spacing: 14,
              runSpacing: 4,
              alignment: WrapAlignment.center,
              children: [
                _LegendDot(color: scheme.error, label: 'Gecikmiş'),
                const _LegendDot(color: Color(0xFFEA580C), label: 'Bugün'),
                _LegendDot(color: scheme.primary, label: 'Yaklaşan'),
                const _LegendDot(color: Color(0xFF16A34A), label: 'Tamamlanan'),
              ],
            ),
            const SizedBox(height: 16),
            Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        formatLongDate(_selectedDay),
                        style: const TextStyle(fontSize: 17, fontWeight: FontWeight.w700),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        selectedItems.isEmpty
                            ? 'Bu güne ait ödev yok'
                            : '${selectedItems.length} ödev${isTodaySelected ? ' • Bugün' : ''}',
                        style: TextStyle(fontSize: 13, color: scheme.onSurfaceVariant),
                      ),
                    ],
                  ),
                ),
                const SizedBox(width: 8),
                FilledButton.tonalIcon(
                  onPressed: _addForSelectedDay,
                  icon: const Icon(Icons.add, size: 18),
                  label: const Text('Bu güne ekle'),
                ),
              ],
            ),
            const SizedBox(height: 10),
            if (selectedItems.isEmpty)
              Card(
                elevation: 0,
                margin: EdgeInsets.zero,
                color: scheme.surface,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(16),
                  side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                ),
                child: const EmptyState(
                  icon: Icons.event_available_outlined,
                  title: 'Bu gün boş görünüyor',
                  message: 'Seçtiğin güne ödev eklemek için "Bu güne ekle" butonunu kullanabilirsin.',
                ),
              )
            else
              ...selectedItems.map(
                (hw) => Padding(
                  padding: const EdgeInsets.only(bottom: 10),
                  child: HomeworkCard(
                    homework: hw,
                    onTap: () => _openDetail(hw),
                    onToggleDone: () => store.toggleDone(hw.id),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

/// Takvimin üstündeki özet kartı (Bugün / Gecikmiş / 7 günde).
class _StatCard extends StatelessWidget {
  const _StatCard({
    required this.icon,
    required this.color,
    required this.count,
    required this.label,
    this.onTap,
  });

  final IconData icon;
  final Color color;
  final int count;
  final String label;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Material(
      color: scheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(16),
        side: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 10),
          child: Row(
            children: [
              Container(
                padding: const EdgeInsets.all(7),
                decoration: BoxDecoration(
                  color: color.withValues(alpha: 0.13),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Icon(icon, size: 18, color: color),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      '$count',
                      style: TextStyle(
                        fontSize: 19,
                        fontWeight: FontWeight.w800,
                        color: count > 0 ? color : scheme.onSurfaceVariant,
                        height: 1.1,
                      ),
                    ),
                    Text(
                      label,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 11.5, color: scheme.onSurfaceVariant),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _LegendDot extends StatelessWidget {
  const _LegendDot({required this.color, required this.label});

  final Color color;
  final String label;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 8,
          height: 8,
          decoration: BoxDecoration(color: color, shape: BoxShape.circle),
        ),
        const SizedBox(width: 5),
        Text(label, style: TextStyle(fontSize: 11.5, color: scheme.onSurfaceVariant)),
      ],
    );
  }
}
