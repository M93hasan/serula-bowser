# Serula Bowser

Kumandayla kullanılabilen Android TV tarayıcısı ve Media3 video oynatıcısı. iPhone, aynı yerel ağda Safari üzerinden uygulamayı kontrol edebilir.

## Android TV için APK indir

[Serula-Bowser-debug.apk](https://raw.githubusercontent.com/M93hasan/serula-bowser/main/downloads/Serula-Bowser-debug.apk)

Bu test sürümünü Android TV’ye yükleyebilirsin. APK imzası doğrulandı. iPhone ile QR eşleştirme ve video oynatma henüz gerçek cihazlarda test edilmedi.

## iPhone (iOS) kumanda dosyası

[iPhone kumanda HTML dosyasını indir](https://raw.githubusercontent.com/M93hasan/serula-bowser/main/app/src/main/assets/remote/index.html)

Bu dosya iPhone için kumanda arayüzünün kaynak dosyasıdır; IPA uygulaması değildir. TV’yi kontrol etmek için Android TV uygulamasındaki **Telefon Bağla** QR kodunu iPhone ile okut ve Safari’de aç. HTML dosyası tek başına TV’ye bağlanmaz.

## Etkileşimli ön gösterim

[Ön gösterim dosyasını indir](https://github.com/M93hasan/serula-bowser/raw/refs/heads/main/preview/index.html) ve tarayıcıda aç. Ana ekranı, video oynatıcıyı ve telefon bağlama menüsünü deneyebilirsin. Ön gösterim bu işlemleri simüle eder.

## Derleme

Android Studio’da bu klasörü aç. JDK 17 veya üstünü, Android SDK 35’i ve Gradle 8.9’u kullan. Android Studio’dan **Run** ile Android TV’ye yükle veya Gradle 8.9 ile `gradle :app:assembleDebug` çalıştır. Çıktı `app/build/outputs/apk/debug/app-debug.apk` altında oluşur.

## Kullanım

1. TV’de **Telefon Bağla** seçeneğini aç.
2. Aynı ağdaki iPhone’un Kamera uygulamasıyla QR kodu okut ve Safari bağlantısına dokun. Kod iki dakika geçerli ve tek kullanımlık.
3. Safari’de web adresi veya doğrudan video bağlantısı gönder, dokunmatik yüzeyle imleci yönet ya da oynatma düğmelerini kullan.
4. TV’de **Bağlantıyı Kes** ile oturumu kapat. Kumanda bağlantısı yerel HTTP kullanır ve güvenilen kişisel ağ için tasarlanmıştır.

MP4, M4V, MOV, MKV, WebM, MPEG-TS ve diğer desteklenen video dosyaları ile HLS, DASH ve SmoothStreaming bağlantıları dahili oynatıcıyla açılır. Dosyanın kodekleri TV’de desteklenmelidir. Bilinen uzantısı olmayan adresler web tarayıcısında açılır. Web sayfasındaki gömülü oynatıcıya erişim ve video kontrolü sayfanın yapısına bağlıdır.

Dahili oynatıcı ileri geri sarılabilen videoların konumunu TV’de tutar. Kaydırılabilir canlı yayında kayıtlı zaman hâlâ yayın penceresindeyse oraya gider. Pencere kapanmışsa güncel yayını açar.
