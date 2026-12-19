# ÖTS - Ödev Takip Sistemi

Günlük ödevlerini ve notlarını takip etmek, teslim tarihini kaçırmamak ve arkadaşlarınla ortak ödev eklemek için geliştirilmiş bir **Kotlin / Compose Multiplatform** uygulaması.

Android telefon ve Windows bilgisayarda aynı kod tabanıyla çalışır.

## Özellikler

- **Takvim görünümü:** Aylık takvimde ödevler renklerle işaretlenir; seçili günün ödevleri altta listelenir. Üstte "Bugün / Gecikmiş / 7 günde" özet kartları bulunur.
- **Ödev ekleme:** Ders, teslim tarihi, not, isteğe bağlı fotoğraf ve isteğe bağlı soru-cevap eklenebilir. Soru-cevaplar ödev kartında kapalı durur, dokununca açılır.
- **Ödev listesi:** Gecikmiş, Bugün, Önümüzdeki 7 Gün, Daha Sonra ve Tamamlananlar bölümleri; Türkçe harf duyarlı olmayan arama.
- **Hatırlatıcılar:** Her ödev için teslim tarihinden önce istediğin gün ve saatte yerel bildirim planlanır (varsayılan: 1 gün önce 19:00 ve teslim günü 09:00). Gecikmiş ödevler ve tamamlananlar için bildirim planlanmaz.
- **Eşleşme (ortak ödev):** Arkadaşınla 6 karakterlik bir kodla aynı gruba katılırsın. "Eşleşme Ödevi Ekle" ile eklenen ödev gruptaki herkesin takvimine ve listesine düşer; yapılan düzenleme ve silmeler de eşitlenir. "Ödev Ekle" ile eklenenler sadece kendi cihazında kalır.
- **Gruba özel dersler:** Maarif Modeli ders listesinde olmayan bir dersi, eşleşme grubunun ders listesine ekleyebilirsin. Eklenen ders gruptaki herkesin "Ödev Ekle" formunda öneri olarak görünür.
- **Uygulama içi güncelleme:** Üst çubuktaki güncelleme simgesiyle açılan ekrandan GitHub'da yayınlanan yeni sürümler denetlenir. Güncelleme kaynağı olarak ana depo (`mustafacetinkol7070/ots`) ya da fork (`ege-kilavuz/ots`) seçilebilir; seçim cihazda `update.json` içinde saklanır. Android'de yeni APK indirilip kurulum ekranı açılır; masaüstünde sürüm sayfası açılır.
- **Çevrimdışı çalışma:** Ödevler cihazda saklanır. İnternet yokken eklenen ortak ödevler bağlantı gelince otomatik olarak eşitlenir.

## Teknolojiler

- Kotlin 2.1 + Compose Multiplatform (Android ve Desktop/JVM) - Material 3 arayüz
- kotlinx.serialization - JSON veri saklama ve senkronizasyon biçimi
- OkHttp - Firebase REST API üzerinden eşleşme senkronizasyonu (Firebase Authentication anonim oturum + Cloud Firestore) ve GitHub Releases API üzerinden uygulama içi güncelleme denetimi/indirme
- GitHub Actions - her push/PR'da masaüstü testleri ve Android debug derlemesi; `main` dalına her push'ta ön sürüm (debug APK) yayını
- Android: AlarmManager + NotificationManager (yerel bildirimler), ActivityResult (galeri/kamera), FileProvider (fotoğraf ve güncelleme APK'sı)
- Masaüstü: Swing/JFileChooser (fotoğraf seçimi), AWT panosu, Desktop.browse

Tüm uygulama kodu `composeApp/src/jvmCommonMain` altındadır; platforma özel kısımlar (bildirim, fotoğraf seçici, giriş noktaları, pano) `androidMain` ve `desktopMain` altında ayrılmıştır.

## Eşleşme (Firebase) yapılandırması

Eşleşme özelliği uygulamayla birlikte gelen **ots-odev** Firebase projesini kullanır. Kullanıcıların Project ID veya API Key girmesine gerek yoktur; **Eşleşme** sekmesini açıp adını yazmaları, ardından eşleşme oluşturmaları ya da koda katılmaları yeterlidir.

Proje şu bileşenlerle yapılandırılmıştır:

- **Authentication → Anonymous** oturum açma etkin.
- **Cloud Firestore** veritabanı `eur3` (Avrupa) konumunda, Spark (ücretsiz) planında.
- Güvenlik kuralları yalnızca anonim oturum açmış kullanıcıların, 6 karakterli geçerli bir grup koduna karşılık gelen `groups/{code}` belgelerini okumasına/yazmasına izin verir; belge alanları ve boyutu sınırlıdır.

Sabit proje bilgileri `composeApp/src/jvmCommonMain/kotlin/com/example/proje/AppConstants.kt` dosyasındaki `kFirebaseProjectId` ve `kFirebaseApiKey` değerlerinde tutulur. Farklı bir Firebase projesi kullanmak istersen bu iki değeri değiştirmen yeterlidir. Uygulama içindeki ayrıntılı kurulum rehberi, gömülü yapılandırma olmayan derlemelerde **Eşleşme** sekmesinde görünür.

Firestore güvenlik kuralları:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /groups/{code} {
      allow read: if request.auth != null && code.matches('^[A-Z2-9]{6}$');
      allow create, update: if request.auth != null
        && code.matches('^[A-Z2-9]{6}$')
        && request.resource.data.keys().hasOnly(['members', 'names', 'itemsJson', 'subjects'])
        && request.resource.data.members is list
        && request.resource.data.members.size() <= 10
        && request.resource.data.names is map
        && request.resource.data.names.size() <= 10
        && request.resource.data.itemsJson is string
        && request.resource.data.itemsJson.size() <= 500000
        && (!('subjects' in request.resource.data)
            || (request.resource.data.subjects is list
                && request.resource.data.subjects.size() <= 100));
      allow delete: if request.auth != null;
    }
  }
}
```

## Güncelleme ve yayın otomasyonu

Uygulama içi güncelleme ekranı GitHub Releases API'sindeki en son **kararlı** sürümü denetler. Kaynak olarak ana depo (`mustafacetinkol7070/ots`) veya fork (`ege-kilavuz/ots`) seçilebilir; seçim `update.json` içinde tutulur. Sürüm karşılaştırması `AppConstants.kt` içindeki `kAppVersionName` ile yapılır.

Sürüm bilgileri şu iki dosyada tutulur ve iş akışı tarafından otomatik güncellenir:

- `composeApp/build.gradle.kts`: `versionCode`, `versionName` ve masaüstü `packageVersion`
- `composeApp/src/jvmCommonMain/kotlin/com/example/proje/AppConstants.kt`: `kAppVersionCode`, `kAppVersionName`

`.github/workflows/build.yml` iş akışı:

- Pull request ve manuel çalıştırmada (`workflow_dispatch`): `:composeApp:desktopTest` ve `:composeApp:assembleDebug` çalışır; debug APK artifact olarak yüklenir. Sürüm değiştirilmez, release oluşturulmaz.
- `main` dalına yapılan her push sonrasında `.github/scripts/bump_version.py` çalışır:
  - En son **kararlı** GitHub Release etiketi (`/releases/latest`, örn. `v1.0.2`) kaynak koddaki `versionName` ile sayısal olarak karşılaştırılır.
  - Kaynak sürüm en son sürümle aynıysa (ya da daha eskiyse) yama numarası 1 artırılır (`1.0.2` → `1.0.3`) ve `versionCode` 1 artırılır; beş alan birlikte güncellenir.
  - Yeni sürüm `Sürüm X.Y.Z (versionCode N) [skip ci]` mesajıyla `main` dalına commit'lenip push edilir. `[skip ci]` ve `GITHUB_TOKEN` sayesinde bu commit yeni bir iş akışı tetiklemez.
  - Kaynak sürüm elle en son sürümden ileriye yükseltilmişse (örn. `1.0.4` > `v1.0.2`) sürüm değiştirilmez.
- Ardından testler ve Android debug derlemesi güncel sürümle çalışır; başarılıysa `v<versionName>` etiketiyle **kararlı (pre-release olmayan)** GitHub Release oluşturulur ve `OTS-<versionName>-debug.apk` eklenir. Aynı sürüm etiketi zaten varsa APK ve sürüm notları güncellenir.
- Kararlı release'ler uygulama içi güncelleme ekranında (`/releases/latest`) görünür; Android'de yeni APK indirilip kurulum ekranı açılabilir.
- Tüm debug/CI APK'ları `signing/ots-ci-update.jks` içindeki sabit güncelleme anahtarıyla imzalanır; böylece yeni sürüm eskisinin üzerine doğrudan kurulabilir. Bu anahtar yalnızca herkese açık debug güncellemeleri içindir, mağaza sürümü için kullanılmamalıdır.
- Sabit imzalı ilk sürümden önce farklı bir debug anahtarıyla kurulmuş bir APK varsa Android "Uygulama yüklenmedi" der; uygulamayı bir kez kaldırıp yeni APK'yı kurmak gerekir. Sonraki güncellemeler doğrudan yüklenir. Uygulama içi güncelleme ekranı imza uyuşmazlığını önceden denetleyip açıklayıcı bir mesaj gösterir.

## Geliştirme

Gradle 8.14.3 için JDK 21 gerekir (`JAVA_HOME` JDK 21 klasörüne ayarlanmalı ya da `-Dorg.gradle.java.home=<jdk21-yolu>` verilmeli). Android SDK yolu `local.properties` dosyasında (`sdk.dir=...`) belirtilir.

```bash
./gradlew :composeApp:compileKotlinDesktop   # masaüstü Kotlin derlemesi
./gradlew :composeApp:desktopTest            # birim testleri
./gradlew :composeApp:run                    # masaüstü uygulamasını çalıştır
./gradlew :composeApp:assembleDebug          # Android hata ayıklama APK
./gradlew :composeApp:assembleRelease        # Android sürüm APK
./gradlew :composeApp:packageMsi             # Windows MSI kurulumu
```

## Veri saklama

Ödevler ve fotoğraflar cihazın belge klasörü altında `ots_data/` içinde tutulur (Android: uygulamanın kendi veri klasörü, Windows: `Belgeler\ots_data`). Eşleşme ayarları aynı klasördeki `sync.json`, güncelleme kaynağı `update.json`, indirilen güncellemeler `updates/` klasöründe saklanır.

## Lisans

Bu proje [MIT Lisansı](LICENSE) ile lisanslanmıştır. Telif hakkı © 2026 Mustafa Çetinkol.
