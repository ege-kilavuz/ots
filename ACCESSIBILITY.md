# Erişilebilirlik

ÖTS – Ödev Takip Sistemi'ni mümkün olduğunca herkesin kullanabildiği bir uygulama
yapmayı hedefliyoruz. Bu belge uygulamada şu an hangi erişilebilirlik
özelliklerinin bulunduğunu, bilinen eksikleri ve katkı verirken uyulması gereken
kuralları anlatır.

## Şu an neler var

- **Material 3 bileşenleri:** Düğmeler, sekmeler, diyaloglar, form alanları ve
  kaydırma çubukları Compose Material 3'ün erişilebilirlik davranışlarını
  (odak, dokunma hedefi, ekran okuyucu rolleri) devralır.
- **Anlamlı ekran okuyucu etiketleri:** Geri, sil, düzenle, ara, kapat, önceki/sonraki
  ay, kodu kopyala gibi ikon düğmelerinde Türkçe `contentDescription` tanımlıdır
  (ör. "Geri", "Önceki ay", "Ödev Ekle").
- **Sadece renge bağlı olmayan bilgi:** Ödev durumu yalnızca renkle değil
  metin ve ikonla da belirtilir; listede "Gecikmiş", "Bugün", "Tamamlananlar"
  bölüm başlıkları ve tamamlanan ödevlerde üstü çizili metin kullanılır.
  Takvimde seçili günün ödevleri alttaki listede metinle gösterilir.
- **Yazı tipi ölçeği:** Metinler `sp` birimiyle tanımlıdır; Android'de sistem
  yazı tipi boyutu ayarına göre ölçeklenir.
- **Türkçe arayüz:** Tüm kullanıcı metinleri Türkçedir; kısaltma ve süslü
  karakterlerde Türkçe yazım kurallarına uyulur.
- **Çevrimdışı çalışma:** İnternet bağlantısı olmadan da temel özellikler
  kullanılabilir.

## Bilinen eksikler

- **Karanlık tema yok:** Uygulama şu an yalnızca açık renk şemasıyla gelir.
- **Küçük dokunma hedefleri:** Takvimdeki gün hücreleri dar ekranlarda 48 dp'nin
  altına düşebilir; ayrıca bazı özel (custom) tıklanabilir öğelerin hedef boyutu
  gözden geçirilmelidir.
- **Takvim gün noktaları:** Gün hücrelerindeki ödev noktaları renkle gösterilir;
  ekran okuyucu yalnızca gün numarasını okur, ödev sayısı/durumu okunmaz
  (seçili günün ödevleri alttaki listede metinle yer alır).
- **Kapsamlı ekran okuyucu testi yapılmadı:** TalkBack ve Windows Narrator ile
  baştan sona tüm ekranların duyuru sırası doğrulanmalıdır.
- **Masaüstünde özel klavye kısayolu yok:** Standart sekme/Enter odak akışı
  dışında kısayol tanımlı değildir.
- **Yüksek karşıtlık / büyük metin:** Sistemin yüksek karşıtlık modu için özel
  bir tema yoktur.

## Katkı verirken uyulacak kurallar

Yeni arayüz eklerken ya da mevcut ekranı değiştirirken:

1. **İkon düğmelerine açıklama yaz:** Anlam taşıyan her ikon için Türkçe
   `contentDescription` ver; yalnızca dekoratif ikonlarda `null` kullan.
2. **Dokunma hedefi en az 48 dp:** Küçük ikonları tıklanabilir alanı
   48 dp'ye tamamlayacak şekilde yerleştir.
3. **Bilgiyi yalnızca renge bağlama:** Durum, seçim ve uyarıları metin, ikon
   ya da biçimle (üstü çizili, kalın) da belirt.
4. **Metinleri `sp` ile yaz:** Sabit `dp` metin boyutu kullanma; büyük yazı
   tipiyle taşma olmayacak şekilde `maxLines`/`overflow` ayarla.
5. **Kontrast:** Metin–zemin kontrastı WCAG AA düzeyinde (normal metin için
   en az 4.5:1, büyük metin için 3:1) olmalı; renk seçerken tema rollerini
   (`onSurface`, `onPrimary` vb.) kullan.
6. **Odak sırası:** Ekran okuyucuda anlamlı bir okuma sırası olacak şekilde
   içerikleri yerleştir; diyaloglarda başlık ve kapatma düğmesi erişilebilir olsun.
7. **Türkçe içerik:** Ekran okuyucu metinleri de dahil tüm kullanıcı metinlerini
   Türkçe yaz.

## Erişilebilirlik sorunu bildirme

Bir erişilebilirlik sorunu ya da engel fark ettiysen GitHub'da
**"erişilebilirlik" etiketiyle** issue açabilirsin:

- Hangi ekran ya da akış, hangi cihaz/işletim sistemi ve hangi yardımcı
  teknoloji (TalkBack, Narrator, klavye vb.) kullanıldığında sorun oluştu?
- Beklediğin ve gerçekleşen davranışı yaz; mümkünse ekran görüntüsü ekle.

Güvenlik açıkları bu kapsamda değildir; onlar için [SECURITY.md](SECURITY.md)
belgesindeki özel bildirim kanallarını kullan.
