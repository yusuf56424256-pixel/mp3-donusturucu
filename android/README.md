# MP3 Dönüştürücü (Android)

[MP3 Dönüştürücü](../README.md) programının Android sürümü. Video bağlantılarını telefonda MP3, M4A, OPUS, FLAC, WAV ses ya da MP4 / MKV video olarak kaydeder. İnternet dışında hiçbir hesaba veya sunucuya bağlanmaz.

> **Yasal not:** Yalnızca hakkı sizde olan, serbest lisanslı ya da indirilmesine izin verilen içerikleri indirin. Bazı sitelerin kullanım koşulları indirmeyi yasaklar; kullanım sorumluluğu kullanıcıya aittir.

## Özellikler

- Ses (MP3 / M4A / OPUS / FLAC / WAV) veya video (MP4 / MKV) olarak kaydetme
- Ses kalitesi (96–320 kbps) ve video çözünürlüğü (360p–2160p) seçimi
- Kapak resmi, başlık / sanatçı bilgisi, altyazı (TR / EN) ekleme
- Videonun yalnızca bir bölümünü alma (ör. 1:30 – 2:45)
- Oynatma listesinin tamamını indirme
- Başka bir uygulamadaki **Paylaş** menüsünden bağlantıyı doğrudan gönderme
- İndirme motoru (yt-dlp) günde bir kez kendiliğinden güncellenir
- Dosyalar **Müzik / MP3 Dönüştürücü** (videolar **Filmler / MP3 Dönüştürücü**) klasörüne kaydedilir

## Kurulum

Uygulama Google Play'de yok (Play Store bu tür uygulamaları kabul etmiyor). APK dosyasını [Releases](https://github.com/yusuf56424256-pixel/mp3-donusturucu/releases) sayfasından indirip kurun:

| Dosya | Hangi telefon |
|---|---|
| `MP3-Donusturucu-arm64-v8a.apk` | Son yıllarda çıkmış telefonların neredeyse hepsi (önce bunu deneyin) |
| `MP3-Donusturucu-armeabi-v7a.apk` | Eski / düşük donanımlı 32 bit telefonlar |

1. APK'yı telefona indirin ve dosyaya dokunun.
2. Telefon "bilinmeyen kaynaklardan yükleme" izni isterse, tarayıcıya / dosya yöneticisine bu izni verin.
3. Kurulumdan sonra izni tekrar kapatabilirsiniz.

Android 8.0 veya üstü gerekir. İlk açılışta indirme motoru hazırlanırken birkaç saniye bekleyebilirsiniz.

## Derleme

Gerekenler: JDK 17, Android SDK (platform 35, build-tools 35).

```
gradlew assembleDebug
```

İmzalı sürüm için proje köküne `keystore.properties` dosyası oluşturun (bu dosya ve anahtar git'e eklenmez):

```
storeFile=imza/anahtar.jks
storePassword=...
keyAlias=...
keyPassword=...
```

```
gradlew assembleRelease
```

APK'lar `app/build/outputs/apk/release/` klasörüne çıkar.

## Lisans

GPL-3.0 (bkz. [LICENSE](../LICENSE)). Uygulama şu açık kaynak bileşenleri içerir:

| Bileşen | Lisans |
|---|---|
| [youtubedl-android](https://github.com/yausername/youtubedl-android) | GPL-3.0 |
| [yt-dlp](https://github.com/yt-dlp/yt-dlp) | Unlicense |
| FFmpeg (youtubedl-android ile gelen derleme) | GPL |
| Python | PSF |
| [mutagen](https://github.com/quodlibet/mutagen) | GPL-2.0 veya sonrası |
| [QuickJS](https://bellard.org/quickjs/) | MIT |
| AndroidX / Jetpack Compose | Apache-2.0 |
