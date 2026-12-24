# ÖTS – R8 / ProGuard kuralları
# Yayınlanan APK'lar R8 ile küçültülür, sıkıştırılır (optimize) ve
# sınıf/metot/adları karıştırılarak tersine mühendisliği zorlaştırılır.

# Kotlinx Serialization (JSON) ve derleme zamanında oluşturulan serializer'lar.
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature
-dontnote kotlinx.serialization.**

# OkHttp / Okio isteğe bağlı platform bağımlılıkları.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn okhttp3.internal.platform.**

# ML Kit metin tanıma (isteğe bağlı sınıflar).
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Yalnızca AndroidManifest'ten yansımayla oluşturulan giriş bileşenleri korunur.
-keep class com.example.proje.MainActivity { *; }
-keep class com.example.proje.platform.NotificationReceiver { *; }
-keep class com.example.proje.platform.DailySummaryReceiver { *; }
-keep class com.example.proje.platform.BootReceiver { *; }
-keep class com.example.proje.widget.OtsWidgetProvider { *; }

# Uygulama sınıflarının adları karıştırılır, tek bir kısa pakete taşınır,
# erişim değiştiricileri gevşetilir ve birden fazla optimizasyon turu uygulanır.
-repackageclasses 'o'
-allowaccessmodification
-optimizationpasses 5
-renamesourcefileattribute SourceFile
