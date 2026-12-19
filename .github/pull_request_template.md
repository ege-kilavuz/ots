## Ne değişti?

<!-- Kısa ve net bir özet yaz. İlgili issue'yu bağla: Fixes #123 -->

## Neden?

<!-- Değişikliğin gerekçesi; hangi sorunu veya ihtiyacı çözüyor? -->

## Değişiklik türü

- [ ] Hata düzeltmesi
- [ ] Yeni özellik
- [ ] Arayüz / metin değişikliği
- [ ] Dokümantasyon
- [ ] Altyapı / bakım (bağımlılık, derleme vb.)

## Nasıl test edildi?

<!-- Çalıştırılan komutlar ve varsa ekran görüntüsü / çıktı -->

```bash
./gradlew :composeApp:desktopTest
./gradlew :composeApp:compileDebugKotlinAndroid
```

## Kontrol listesi

- [ ] Kod mevcut yapıya ve stile uygun.
- [ ] Kullanıcıya görünen metinler Türkçe ve mevcut akışa uyumlu.
- [ ] `desktopTest` geçti.
- [ ] `compileDebugKotlinAndroid` geçti.
- [ ] Davranış değişikliği varsa test eklendi veya mevcut test güncellendi.
- [ ] Gereksiz dosya, anahtar veya sır commit'lenmedi.
- [ ] Değişiklikler yalnızca bu PR'ın amacına odaklı (küçük ve okunabilir).
