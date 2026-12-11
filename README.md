# MP3 Dönüştürücü

Video bağlantılarını MP3 (ses) veya MP4 (video) olarak kaydeden, ücretsiz ve açık kaynak bir Windows programı. Basit bir arayüzle [yt-dlp](https://github.com/yt-dlp/yt-dlp) ve [FFmpeg](https://ffmpeg.org) kullanır.

> **Uyarı:** Yalnızca hakkı sizde olan, serbest lisanslı ya da indirilmesine izin verilen içerikleri indirin. Telif hakkıyla korunan içerikleri izinsiz indirmek sitelerin kullanım koşullarına ve yasalara aykırı olabilir. Kullanım sorumluluğu tamamen kullanıcıya aittir.

## İndirme

[Releases](https://github.com/yusuf56424256-pixel/mp3-donusturucu/releases/latest) sayfasından `MP3-Donusturucu-Windows.zip` dosyasını indirin (Windows 10 / 11, 64 bit).

1. Zip dosyasını bir klasöre çıkarın.
2. `MP3 Dönüştürücü.exe` dosyasına çift tıklayın. Kurulum gerekmez.
3. Windows "Bilgisayarınız korundu" derse: **Ek bilgi → Yine de çalıştır**. Program dijital olarak imzalanmadığı için bu uyarı görünür.

Ayrıntılı kullanım: [BENİOKU.txt](BENİOKU.txt)

### Android

Telefon sürümü de var: [Releases](https://github.com/yusuf56424256-pixel/mp3-donusturucu/releases) sayfasından `MP3-Donusturucu-arm64-v8a.apk` dosyasını telefona indirip kurun (Android 8.0 ve üstü; çok eski 32 bit telefonlar için `armeabi-v7a`). Google Play'de yoktur. Kaynak kodu ve ayrıntılar: [android/](android/README.md)

## Özellikler

- Ses: mp3, m4a, opus, flac, wav (128–320 kbps)
- Video: mp4, mkv (360p – 4K)
- Birden fazla bağlantıyı sırayla indirme, oynatma listesi desteği
- Kapak resmi ve başlık / sanatçı bilgisi ekleme
- Videonun yalnızca bir bölümünü alma (başlangıç / bitiş)
- İndirme motoru (yt-dlp) her açılışta kendini günceller

## Kaynak koddan çalıştırma

Python 3.10 veya daha yenisi ve `PATH`'te ya da bu klasörde `ffmpeg\` olarak FFmpeg gerekir:

```
python -m pip install yt-dlp mutagen
pythonw mp3_donusturucu.py
```

### Derleme (taşınabilir sürüm)

1. FFmpeg'in Windows "gpl-shared" derlemesini [FFmpeg-Builds](https://github.com/FFmpeg-Builds/FFmpeg-Builds/releases) sayfasından indirin. `bin\` içindeki `ffmpeg.exe`, `ffprobe.exe` ve `.dll` dosyalarını ve `LICENSE.txt` dosyasını (adı `FFMPEG-LICENSE.txt` olarak) bu depodaki `ffmpeg\` klasörüne koyun.
2. `python derle.py` komutunu çalıştırın. Sonuç `Taşınabilir\MP3 Dönüştürücü\` klasörüne ve `surum\MP3-Donusturucu-Windows.zip` dosyasına yazılır.

## Lisans

Bu program [GNU Genel Kamu Lisansı v3](LICENSE) (GPL-3.0) ile dağıtılır. Ücretsizdir; kaynak kodu bu depodadır. Program **olduğu gibi** sunulur, hiçbir garanti verilmez.

Programın içinde kullanılan açık kaynak bileşenler ve lisansları:

| Bileşen | Lisans | Kaynak kodu |
|---|---|---|
| FFmpeg n9.1 (FFmpeg-Builds "win64-gpl-shared" derlemesi) | GPL-3.0 | [FFmpeg](https://github.com/FFmpeg/FFmpeg) · [derleme betikleri](https://github.com/FFmpeg-Builds/FFmpeg-Builds) |
| [yt-dlp](https://github.com/yt-dlp/yt-dlp) | Unlicense | bağlantıda |
| [mutagen](https://github.com/quodlibet/mutagen) | GPL-2.0+ | bağlantıda |
| [Python](https://www.python.org) (tkinter dahil) | PSF | bağlantıda |
| [PyInstaller](https://pyinstaller.org) | GPL-2.0 (paketlenen programlar için istisnalı) | bağlantıda |

FFmpeg'in lisans metni dağıtılan pakette `ffmpeg\FFMPEG-LICENSE.txt` dosyasındadır. Kullanılan FFmpeg sürümünün kaynak kodunu almakta sorun yaşarsanız bu depoda bir "Issue" açın.
