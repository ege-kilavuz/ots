# ÖTS - Ödev Takip Sistemi

Günlük ödevlerini ve notlarını takip etmek, teslim tarihini kaçırmamak ve arkadaşlarınla ortak ödev eklemek için geliştirilmiş bir **Kotlin / Compose Multiplatform** uygulaması.

Android telefon ve Windows bilgisayarda aynı kod tabanıyla çalışır.

## Özellikler

- **Takvim görünümü:** Aylık takvimde ödevler renklerle işaretlenir; seçili günün ödevleri altta listelenir. Üstte "Bugün / Gecikmiş / 7 günde" özet kartları bulunur.
- **Ödev ekleme:** Ders, teslim tarihi, not, isteğe bağlı fotoğraf ve isteğe bağlı soru-cevap eklenebilir. Soru-cevaplar ödev kartında kapalı durur, dokununca açılır.
- **Ödev listesi:** Gecikmiş, Bugün, Önümüzdeki 7 Gün, Daha Sonra ve Tamamlananlar bölümleri; Türkçe harf duyarlı olmayan arama.
- **Hatırlatıcılar:** Her ödev için teslim tarihinden önce istediğin gün ve saatte yerel bildirim planlanır (varsayılan: 1 gün önce 19:00 ve teslim günü 09:00). Gecikmiş ödevler ve tamamlananlar için bildirim planlanmaz.
- **Eşleşme (ortak ödev):** Arkadaşınla 6 karakterlik bir kodla aynı gruba katılırsın. "Eşleşme Ödevi Ekle" ile eklenen ödev gruptaki herkesin takvimine ve listesine düşer; yapılan düzenleme ve silmeler de eşitlenir. "Ödev Ekle" ile eklenenler sadece kendi cihazında kalır.
- **Çevrimdışı çalışma:** Ödevler cihazda saklanır. İnternet yokken eklenen ortak ödevler bağlantı gelince otomatik olarak eşitlenir.

## Teknolojiler

- Kotlin 2.1 + Compose Multiplatform (Android ve Desktop/JVM) - Material 3 arayüz
- kotlinx.serialization - JSON veri saklama ve senkronizasyon biçimi
- OkHttp - Firebase REST API üzerinden eşleşme senkronizasyonu (Firebase Authentication anonim oturum + Cloud Firestore)
- Android: AlarmManager + NotificationManager (yerel bildirimler), ActivityResult (galeri/kamera), FileProvider
- Masaüstü: Swing/JFileChooser (fotoğraf seçimi), AWT panosu

Tüm uygulama kodu `composeApp/src/jvmCommonMain` altındadır; platforma özel kısımlar (bildirim, fotoğraf seçici, giriş noktaları, pano) `androidMain` ve `desktopMain` altında ayrılmıştır.

## Eşleşme için Firebase kurulumu

Eşleşme özelliği Google'ın ücretsiz Firebase servisini kullanır; kredi kartı gerekmez. Uygulama içinde **Eşleşme** sekmesindeki "Firebase bilgilerini nasıl alırım?" başlığında adım adım anlatılmıştır. Özetle:

1. [Firebase Console](https://console.firebase.google.com) üzerinde bir proje oluştur.
2. Authentication → Sign-in method → **Anonymous** oturum açmayı etkinleştir.
3. Firestore Database oluştur (test modu).
4. Firestore **Rules** sekmesine şu kuralı yapıştırıp yayınla:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /groups/{code} {
      allow read, write: if request.auth != null;
    }
  }
}
```

5. Project settings → General → "Your apps" altında bir **Web** uygulaması ekle; açılan koddaki `projectId` ve `apiKey` değerlerini uygulamada **Eşleşme** sekmesine gir.

Aynı `projectId` ve `apiKey` bilgilerini arkadaşın da kendi cihazında girer; biri **Eşleşme Oluştur** ile kod üretir, diğeri **Koda katıl** ile bu kodu yazar.

## Geliştirme

Gradle 8.14.3 için JDK 21 gerekir (`gradle.properties` içindeki `org.gradle.java.home`). Android SDK yolu `local.properties` dosyasında (`sdk.dir=...`) belirtilir.

```bash
./gradlew :composeApp:compileKotlinDesktop   # masaüstü Kotlin derlemesi
./gradlew :composeApp:desktopTest            # birim testleri
./gradlew :composeApp:run                    # masaüstü uygulamasını çalıştır
./gradlew :composeApp:assembleDebug          # Android hata ayıklama APK
./gradlew :composeApp:assembleRelease        # Android sürüm APK
./gradlew :composeApp:packageMsi             # Windows MSI kurulumu
```

## Veri saklama

Ödevler ve fotoğraflar cihazın belge klasörü altında `ots_data/` içinde tutulur (Android: uygulamanın kendi veri klasörü, Windows: `Belgeler\ots_data`). Eşleşme ayarları aynı klasördeki `sync.json` dosyasındadır.
