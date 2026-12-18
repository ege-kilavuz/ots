import 'package:material_ui/material_ui.dart';

import 'app_constants.dart';
import 'data/homework_store.dart';
import 'screens/home_shell.dart';
import 'services/notification_service.dart';
import 'services/sync_service.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  // Bildirimleri hazırla, kayıtlı ödevleri yükle ve hatırlatmaları planla.
  await NotificationService.instance.init();
  await HomeworkStore.instance.load();
  await NotificationService.instance.rescheduleAll(HomeworkStore.instance.all);

  // Eşleşme ayarlarını yükle; gruptaysak arka planda senkronizasyonu başlat.
  SyncService.instance.attachStore(HomeworkStore.instance);
  await SyncService.instance.load();
  SyncService.instance.start();

  runApp(const OtsApp());
}

class OtsApp extends StatelessWidget {
  const OtsApp({super.key});

  @override
  Widget build(BuildContext context) {
    final scheme = ColorScheme.fromSeed(seedColor: const Color(0xFF4F46E5));
    return MaterialApp(
      title: '$kAppName – $kAppLongName',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: scheme,
        scaffoldBackgroundColor: const Color(0xFFF6F6FB),
        appBarTheme: AppBarTheme(
          backgroundColor: scheme.surface,
          surfaceTintColor: Colors.transparent,
          elevation: 0,
          scrolledUnderElevation: 1,
        ),
        snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating),
      ),
      locale: const Locale('tr'),
      supportedLocales: const [Locale('tr')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      home: const HomeShell(),
    );
  }
}
