# Serula Bowser

Kumandayla kullanılabilen Android TV tarayıcısı ve Media3 video oynatıcısı. iPhone, aynı yerel ağda Safari üzerinden uygulamayı kontrol edebilir.

## Android TV için APK indir

[Serula-Bowser-debug.apk](https://raw.githubusercontent.com/M93hasan/serula-bowser/main/downloads/Serula-Bowser-debug.apk)

İndirme bağlantısındaki APK önceki test sürümüdür. Kaynak kodundaki 0.2.0 sürümü, kaydırma iyileştirmeleri, karekodsuz bağlantı, güncelleme düğmesi ve geçmiş ekranını içerir. Yeni APK’nin aynı imza anahtarıyla derlenmesi ve gerçek TV’de doğrulanması bekleniyor.

## iPhone (iOS) kumanda dosyası

[iPhone kumanda HTML dosyasını indir](https://raw.githubusercontent.com/M93hasan/serula-bowser/main/app/src/main/assets/remote/index.html)

Bu dosya iPhone için kumanda arayüzünün kaynak dosyasıdır; IPA uygulaması değildir. TV’yi kontrol etmek için Android TV uygulamasındaki **Telefon Kumandası** ekranında gösterilen adresi Safari’de aç. HTML dosyası tek başına TV’ye bağlanmaz.

## Etkileşimli ön gösterim

[Ön gösterim dosyasını indir](https://github.com/M93hasan/serula-bowser/raw/refs/heads/main/preview/index.html) ve tarayıcıda aç. Ana ekranı, video oynatıcıyı ve telefon bağlama menüsünü deneyebilirsin. Ön gösterim bu işlemleri simüle eder.

## Derleme

Android Studio’da bu klasörü aç. JDK 17 veya üstünü, Android SDK 35’i ve Gradle 8.9’u kullan. Android Studio’dan **Run** ile Android TV’ye yükle veya Gradle 8.9 ile `gradle :app:assembleDebug` çalıştır. Çıktı `app/build/outputs/apk/debug/app-debug.apk` altında oluşur.

## Kullanım

1. TV ve telefonu aynı yerel ağa bağla. Uygulama açıldığında kumanda sunucusu başlar.
2. **Telefon Kumandası** ekranındaki adresi telefonda aç ve ilk bağlantıyı TV’de onayla. Kayıtlı telefon, aynı tarayıcıdan aynı adrese sonraki ziyaretlerinde otomatik bağlanır. Tarayıcı verileri temizlenirse veya TV’nin IP adresi değişirse yeniden bağlantı gerekebilir.
3. İmleç alanıyla imleci hareket ettir. Yanındaki kaydırma şeridini sürükleyerek sayfayı kaydır. Kaydırma modunda büyük yüzey de sayfayı kaydırır. Yukarı ve aşağı düğmelerine basılı tutulabilir.
4. **Telefon Kumandası → Telefonu unut** kayıtlı telefonun yetkisini kaldırır. Yerel HTTP kumanda bağlantısını güvenilen kişisel ağda kullan.
5. **Geçmiş** düğmesi ziyaretleri en yeniden eskiye listeler. Bir satırı seçerek siteyi yeniden açabilirsin.
6. Ana ekranda **Güncellemeleri kontrol et** düğmesi yayınlanan APK’yi indirir ve sürüm, paket adı ve imzayı kontrol eder. Yeni sürüm varsa Android’in kurulum ekranı açılır. Gerekli yükleme izni TV’de kullanıcı tarafından verilir.

## Yeni sürüm yayınlama

Güncelleme kaynağı `downloads/Serula-Bowser-debug.apk` dosyasıdır. Her yeni sürümde `versionCode` artırılmalı, APK kurulu uygulamayla aynı anahtarla imzalanmalı ve bu dosya güncellenmelidir. Kaynak kodunun GitHub’a gönderilmesi APK’yi kendiliğinden derlemez. Güncelleme düğmesini içeren ilk sürüm TV’ye bir kez kurulmalıdır.

MP4, M4V, MOV, MKV, WebM, MPEG-TS ve diğer desteklenen video dosyaları ile HLS, DASH ve SmoothStreaming bağlantıları dahili oynatıcıyla açılır. Dosyanın kodekleri TV’de desteklenmelidir. Bilinen uzantısı olmayan adresler web tarayıcısında açılır. Web sayfasındaki gömülü oynatıcıya erişim ve video kontrolü sayfanın yapısına bağlıdır.

Dahili oynatıcı ileri geri sarılabilen videoların konumunu TV’de tutar. Kaydırılabilir canlı yayında kayıtlı zaman hâlâ yayın penceresindeyse oraya gider. Pencere kapanmışsa güncel yayını açar.
