import 'package:material_ui/material_ui.dart';

import '../app_constants.dart';
import '../data/homework_store.dart';
import '../services/sync_service.dart';
import 'calendar_page.dart';
import 'homework_form_page.dart';
import 'homework_list_page.dart';
import 'sync_page.dart';

/// Uygulamanın ana ekranı: alt sekmeler (Takvim / Ödevler / Eşleşme),
/// "Ödev Ekle" ve "Eşleşme Ödevi Ekle" butonları.
class HomeShell extends StatefulWidget {
  const HomeShell({super.key});

  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> with WidgetsBindingObserver {
  int _index = 0;
  final HomeworkStore _store = HomeworkStore.instance;
  final SyncService _sync = SyncService.instance;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Uygulama öne geldiğinde eşleşmeyi hemen güncelle.
    if (state == AppLifecycleState.resumed && _sync.inGroup) {
      _sync.syncNow();
    }
  }

  Future<void> _openAdd({bool group = false}) async {
    if (group && !_sync.inGroup) {
      setState(() => _index = 2);
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Eşleşme ödevi eklemek için önce Eşleşme sekmesinden grup oluştur ya da koda katıl.'),
        ),
      );
      return;
    }
    await Navigator.of(context).push<bool>(
      MaterialPageRoute<bool>(builder: (_) => HomeworkFormPage(groupMode: group)),
    );
  }

  Future<void> _syncNow() async {
    await _sync.syncNow();
    if (!mounted) return;
    final error = _sync.lastError;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(error ?? 'Eşleşme güncellendi.'),
          backgroundColor: error == null ? null : Theme.of(context).colorScheme.error,
        ),
      );
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return ListenableBuilder(
      listenable: Listenable.merge([_store, _sync]),
      builder: (context, _) {
        final overdueCount = _store.overdue.length;
        final inGroup = _sync.inGroup;
        return Scaffold(
          appBar: AppBar(
            titleSpacing: 16,
            title: Row(
              children: [
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                  decoration: BoxDecoration(
                    color: scheme.primary,
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: Text(
                    kAppName,
                    style: TextStyle(
                      color: scheme.onPrimary,
                      fontWeight: FontWeight.w900,
                      fontSize: 17,
                      letterSpacing: 0.5,
                    ),
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    kAppLongName,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 15,
                      fontWeight: FontWeight.w600,
                      color: scheme.onSurfaceVariant,
                    ),
                  ),
                ),
              ],
            ),
            actions: [
              if (inGroup)
                IconButton(
                  tooltip: _sync.lastError == null
                      ? 'Eşleşmeyi şimdi senkronize et'
                      : 'Senkronizasyon hatası: ${_sync.lastError}',
                  onPressed: _sync.isSyncing ? null : _syncNow,
                  icon: _sync.isSyncing
                      ? const SizedBox(
                          width: 18,
                          height: 18,
                          child: CircularProgressIndicator(strokeWidth: 2),
                        )
                      : Icon(
                          _sync.lastError == null
                              ? Icons.cloud_sync_outlined
                              : Icons.cloud_off_rounded,
                          color: _sync.lastError == null ? scheme.onSurfaceVariant : scheme.error,
                        ),
                ),
              if (overdueCount > 0)
                Padding(
                  padding: const EdgeInsets.only(right: 12),
                  child: Tooltip(
                    message: '$overdueCount gecikmiş ödev',
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 5),
                      decoration: BoxDecoration(
                        color: scheme.errorContainer,
                        borderRadius: BorderRadius.circular(999),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(Icons.warning_amber_rounded,
                              size: 16, color: scheme.onErrorContainer),
                          const SizedBox(width: 3),
                          Text(
                            '$overdueCount',
                            style: TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w800,
                              color: scheme.onErrorContainer,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
          body: IndexedStack(
            index: _index,
            children: [
              CalendarPage(
                store: _store,
                onSeeAll: () => setState(() => _index = 1),
              ),
              HomeworkListPage(store: _store, onAdd: _openAdd),
              const SyncPage(),
            ],
          ),
          floatingActionButton: _index == 2
              ? null
              : Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    FloatingActionButton.extended(
                      heroTag: 'fab_group',
                      onPressed: () => _openAdd(group: true),
                      tooltip: 'Eşleşme Ödevi Ekle',
                      backgroundColor:
                          inGroup ? scheme.tertiaryContainer : scheme.surfaceContainerHighest,
                      foregroundColor:
                          inGroup ? scheme.onTertiaryContainer : scheme.onSurfaceVariant,
                      icon: Icon(inGroup ? Icons.group_add_outlined : Icons.group_outlined),
                      label: const Text('Eşleşme Ödevi Ekle'),
                    ),
                    const SizedBox(height: 12),
                    FloatingActionButton.extended(
                      heroTag: 'fab_personal',
                      onPressed: _openAdd,
                      tooltip: 'Ödev Ekle',
                      icon: const Icon(Icons.add),
                      label: const Text('Ödev Ekle'),
                    ),
                  ],
                ),
          bottomNavigationBar: NavigationBar(
            selectedIndex: _index,
            onDestinationSelected: (value) => setState(() => _index = value),
            destinations: [
              const NavigationDestination(
                icon: Icon(Icons.calendar_month_outlined),
                selectedIcon: Icon(Icons.calendar_month),
                label: 'Takvim',
              ),
              const NavigationDestination(
                icon: Icon(Icons.checklist_outlined),
                selectedIcon: Icon(Icons.checklist_rounded),
                label: 'Ödevler',
              ),
              NavigationDestination(
                icon: Badge(
                  isLabelVisible: inGroup && _sync.lastError != null,
                  backgroundColor: scheme.error,
                  child: const Icon(Icons.group_outlined),
                ),
                selectedIcon: Badge(
                  isLabelVisible: inGroup && _sync.lastError != null,
                  backgroundColor: scheme.error,
                  child: const Icon(Icons.group_rounded),
                ),
                label: 'Eşleşme',
              ),
            ],
          ),
        );
      },
    );
  }
}
