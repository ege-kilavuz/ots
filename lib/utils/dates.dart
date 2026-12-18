/// Tarih yardımcıları: Türkçe biçimlendirme ve gün karşılaştırmaları.
library;

const List<String> kMonthNames = [
  'Ocak',
  'Şubat',
  'Mart',
  'Nisan',
  'Mayıs',
  'Haziran',
  'Temmuz',
  'Ağustos',
  'Eylül',
  'Ekim',
  'Kasım',
  'Aralık',
];

/// Pazartesi = 0 ... Pazar = 6 (DateTime.weekday - 1).
const List<String> kDayNames = [
  'Pazartesi',
  'Salı',
  'Çarşamba',
  'Perşembe',
  'Cuma',
  'Cumartesi',
  'Pazar',
];

/// Kısa gün adları (takvim başlığı için).
const List<String> kShortDayNames = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'];

/// Saat bilgisini atıp sadece günü döndürür.
DateTime dateOnly(DateTime d) => DateTime(d.year, d.month, d.day);

/// Bugünün tarihi (saat 00:00).
DateTime today() => dateOnly(DateTime.now());

/// Tarihi 'yyyy-MM-dd' biçiminde anahtar metne çevirir.
String dateKey(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

/// 'yyyy-MM-dd' metnini tarihe çevirir. Hatalıysa bugünü döndürür.
DateTime parseDateKey(String value) {
  final parts = value.split('-');
  if (parts.length == 3) {
    final y = int.tryParse(parts[0]);
    final m = int.tryParse(parts[1]);
    final d = int.tryParse(parts[2]);
    if (y != null && m != null && d != null) {
      return DateTime(y, m, d);
    }
  }
  return today();
}

/// Bugünden hedef güne kaç gün kaldığını döndürür (geçmişse negatif).
int daysFromToday(DateTime date) => dateOnly(date).difference(today()).inDays;

/// Örn: "18 Aralık 2026, Cuma"
String formatLongDate(DateTime d) =>
    '${d.day} ${kMonthNames[d.month - 1]} ${d.year}, ${kDayNames[d.weekday - 1]}';

/// Örn: "18 Aralık 2026"
String formatShortDate(DateTime d) => '${d.day} ${kMonthNames[d.month - 1]} ${d.year}';

/// Örn: "Aralık 2026"
String formatMonthYear(DateTime d) => '${kMonthNames[d.month - 1]} ${d.year}';

/// Teslim tarihine göre kullanıcıya gösterilecek kısa etiket.
String relativeDueLabel(DateTime due, {bool isDone = false}) {
  if (isDone) return 'Tamamlandı';
  final diff = daysFromToday(due);
  if (diff == 0) return 'Bugün teslim';
  if (diff == 1) return 'Yarın teslim';
  if (diff > 1) {
    if (diff == 7) return '1 hafta kaldı';
    if (diff == 14) return '2 hafta kaldı';
    if (diff % 7 == 0) return '${diff ~/ 7} hafta kaldı';
    return '$diff gün kaldı';
  }
  final late = -diff;
  if (late == 1) return '1 gün gecikti';
  return '$late gün gecikti';
}
