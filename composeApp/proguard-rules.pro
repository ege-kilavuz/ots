# ÖTS – R8 / ProGuard kuralları
# Kotlinx Serialization (JSON) ve derleme zamanında oluşturulan serializer'lar.
-keepattributes *Annotation*, InnerClasses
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

# Uygulama model sınıflarının JSON dönüşüm yardımcıları korunur.
-keep class com.example.proje.model.** { *; }

# Alarm/bildirim ve widget bileşenleri AndroidManifest'ten yansımayla oluşturulur.
-keep class com.example.proje.platform.NotificationReceiver { *; }
-keep class com.example.proje.platform.DailySummaryReceiver { *; }
-keep class com.example.proje.platform.BootReceiver { *; }
-keep class com.example.proje.widget.OtsWidgetProvider { *; }
