import 'package:material_ui/material_ui.dart';

import '../data/homework_store.dart';
import '../models/homework.dart';
import '../services/sync_service.dart';
import '../utils/dates.dart';
import '../widgets/empty_state.dart';
import '../widgets/homework_card.dart';
import 'homework_detail_page.dart';

/// Ödevler sekmesi: arama, gecikmiş, bugün, önümüzdeki 7 gün, daha sonra ve
/// tamamlananlar bölümleri. Aşağı çekince eşleşme varsa senkronize eder.
class HomeworkListPage extends StatefulWidget {
  const HomeworkListPage({super.key, required this.store, this.onAdd});

  final HomeworkStore store;
  final VoidCallback? onAdd;

  @override
  State<HomeworkListPage> createState() => _HomeworkListPageState();
}

class _HomeworkListPageState extends State<HomeworkListPage> {
  final TextEditingController _searchCtrl = TextEditingController();
  String _query = '';

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _openDetail(Homework homework) async {
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => HomeworkDetailPage(homeworkId: homework.id),
      ),
    );
  }

  Future<void> _refresh() async {
    if (SyncService.instance.inGroup) {
      await SyncService.instance.syncNow();
    }
  }

  /// Türkçe büyük/küçük harf farklarını gözetmeden arama için sadeleştirir.
  static String _norm(String value) => value
      .toLowerCase()
      .replaceAll('i̇', 'i')
      .replaceAll('ı', 'i')
      .replaceAll('İ', 'i')
      .replaceAll('I', 'i')
      .trim();

  List<Homework> _filter(List<Homework> items) {
    final q = _norm(_query);
    if (q.isEmpty) return items;
    return items
        .where((h) => _norm(h.title).contains(q) || _norm(h.subject).contains(q))
        .toList();
  }

  @override
  Widget build(BuildContext context) {
    final store = widget.store;
    final scheme = Theme.of(context).colorScheme;

    if (store.all.isEmpty) {
      return EmptyState(
        icon: Icons.assignment_outlined,
        title: 'Henüz ödev yok',
        message:
            'İlk ödevini eklemek için butona dokun. Teslim tarihi yaklaşınca seni hatırlatacağım. '
            'Arkadaşlarınla ortak ödev için "Eşleşme Ödevi Ekle" butonunu kullanabilirsin.',
        actionLabel: 'Ödev Ekle',
        onAction: widget.onAdd,
      );
    }

    final pending = _filter(store.pending);
    final completed = _filter(store.completed);
    final hasQuery = _query.trim().isNotEmpty;

    final overdue = <Homework>[];
    final todayItems = <Homework>[];
    final weekItems = <Homework>[];
    final laterItems = <Homework>[];
    for (final hw in pending) {
      final diff = daysFromToday(hw.dueDate);
      if (diff < 0) {
        overdue.add(hw);
      } else if (diff == 0) {
        todayItems.add(hw);
      } else if (diff <= 7) {
        weekItems.add(hw);
      } else {
        laterItems.add(hw);
      }
    }

    final sections = <Widget>[
      ..._section(
        context,
        title: 'Gecikmiş',
        subtitle: 'Teslim tarihi geçti',
        items: overdue,
        color: scheme.error,
        icon: Icons.warning_amber_rounded,
      ),
      ..._section(
        context,
        title: 'Bugün',
        subtitle: 'Bugün teslim edilmeli',
        items: todayItems,
        color: const Color(0xFFEA580C),
        icon: Icons.today_rounded,
      ),
      ..._section(
        context,
        title: 'Önümüzdeki 7 Gün',
        subtitle: 'Bu hafta içinde teslim edilecek',
        items: weekItems,
        color: scheme.primary,
        icon: Icons.date_range_rounded,
      ),
      ..._section(
        context,
        title: 'Daha Sonra',
        subtitle: 'Bir haftadan uzak ödevler',
        items: laterItems,
        color: scheme.primary,
        icon: Icons.event_note_rounded,
      ),
      ..._section(
        context,
        title: 'Tamamlananlar',
        subtitle: 'İşaretlediğin ödevler',
        items: completed,
        color: const Color(0xFF16A34A),
        icon: Icons.task_alt_rounded,
      ),
    ];

    final totalFound = pending.length + completed.length;

    return Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 760),
        child: RefreshIndicator(
          onRefresh: _refresh,
          child: ListView(
            physics: const AlwaysScrollableScrollPhysics(),
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 170),
            children: [
              TextField(
                controller: _searchCtrl,
                onChanged: (value) => setState(() => _query = value),
                textInputAction: TextInputAction.search,
                decoration: InputDecoration(
                  hintText: 'Ödev veya ders ara...',
                  prefixIcon: const Icon(Icons.search_rounded),
                  suffixIcon: hasQuery
                      ? IconButton(
                          tooltip: 'Aramayı temizle',
                          onPressed: () {
                            _searchCtrl.clear();
                            setState(() => _query = '');
                          },
                          icon: const Icon(Icons.close_rounded),
                        )
                      : null,
                  isDense: true,
                  filled: true,
                  fillColor: scheme.surface,
                  border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(16),
                    borderSide: BorderSide(color: scheme.outlineVariant),
                  ),
                  enabledBorder: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(16),
                    borderSide: BorderSide(color: scheme.outlineVariant.withValues(alpha: 0.6)),
                  ),
                ),
              ),
              if (hasQuery)
                Padding(
                  padding: const EdgeInsets.only(top: 10, left: 4, bottom: 4),
                  child: Text(
                    totalFound == 0
                        ? 'Aramanla eşleşen ödev yok'
                        : '"${_query.trim()}" için $totalFound sonuç',
                    style: TextStyle(fontSize: 13, color: scheme.onSurfaceVariant),
                  ),
                )
              else
                const SizedBox(height: 4),
              if (hasQuery && totalFound == 0)
                Padding(
                  padding: const EdgeInsets.only(top: 28),
                  child: EmptyState(
                    icon: Icons.search_off_rounded,
                    title: 'Sonuç bulunamadı',
                    message: 'Farklı bir kelimeyle aramayı dene. Örn: "matematik" veya "sayfa 45".',
                  ),
                )
              else
                ...sections,
            ],
          ),
        ),
      ),
    );
  }

  List<Widget> _section(
    BuildContext context, {
    required String title,
    required String subtitle,
    required List<Homework> items,
    required Color color,
    required IconData icon,
  }) {
    if (items.isEmpty) return const <Widget>[];
    final scheme = Theme.of(context).colorScheme;
    return [
      Padding(
        padding: const EdgeInsets.only(top: 12, bottom: 8),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Container(
              margin: const EdgeInsets.only(top: 1),
              padding: const EdgeInsets.all(6),
              decoration: BoxDecoration(
                color: color.withValues(alpha: 0.12),
                shape: BoxShape.circle,
              ),
              child: Icon(icon, size: 18, color: color),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Text(
                        title,
                        style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700, color: color),
                      ),
                      const SizedBox(width: 6),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 1),
                        decoration: BoxDecoration(
                          color: color.withValues(alpha: 0.12),
                          borderRadius: BorderRadius.circular(999),
                        ),
                        child: Text(
                          '${items.length}',
                          style: TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: color),
                        ),
                      ),
                    ],
                  ),
                  Text(subtitle, style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant)),
                ],
              ),
            ),
          ],
        ),
      ),
      for (final hw in items)
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: HomeworkCard(
            homework: hw,
            onTap: () => _openDetail(hw),
            onToggleDone: () => widget.store.toggleDone(hw.id),
          ),
        ),
    ];
  }
}
