"""Taşınabilir sürümü (exe + ffmpeg + BENİOKU + lisanslar) "Taşınabilir/MP3 Dönüştürücü" klasörüne
ve "surum/MP3-Donusturucu-Windows.zip" dosyasına derler.

Gerekenler: bu klasörde "ffmpeg" klasörü (ffmpeg.exe, ffprobe.exe ve DLL'leri; README'ye bakın).

Kullanım:  python derle.py
"""

import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

KLASOR = Path(__file__).resolve().parent
AD = "MP3 Dönüştürücü"
DERLEME = KLASOR / "build"
HEDEF = KLASOR / "Taşınabilir" / AD
ZIP = KLASOR / "surum" / "MP3-Donusturucu-Windows.zip"
FFMPEG = KLASOR / "ffmpeg"


def calistir(*komut):
    subprocess.run([sys.executable, *komut], check=True, cwd=KLASOR)


def main():
    if not (FFMPEG / "ffmpeg.exe").exists():
        sys.exit("ffmpeg klasörü bulunamadı (README'deki 'Derleme' bölümüne bakın)")

    calistir("-m", "pip", "install", "-q", "-U", "pyinstaller", "yt-dlp", "mutagen")
    calistir(
        "-m", "PyInstaller", "--noconfirm", "--clean", "--windowed", "--onedir",
        "--name", AD,
        "--copy-metadata", "yt-dlp",  # motor güncellemesi gömülü sürümü buradan okuyor
        "--distpath", str(DERLEME / "dist"), "--workpath", str(DERLEME / "work"),
        "--specpath", str(DERLEME),
        "mp3_donusturucu.py",
    )

    if HEDEF.exists():
        shutil.rmtree(HEDEF)
    shutil.copytree(DERLEME / "dist" / AD, HEDEF)
    shutil.copytree(FFMPEG, HEDEF / "ffmpeg")
    for dosya in ("BENİOKU.txt", "LICENSE"):
        shutil.copy2(KLASOR / dosya, HEDEF / dosya)

    # Zip: dosya adları UTF-8 olarak yazılır (Türkçe karakterler her Windows'ta doğru görünür)
    ZIP.parent.mkdir(exist_ok=True)
    ZIP.unlink(missing_ok=True)
    with zipfile.ZipFile(ZIP, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for kok, _, dosyalar in os.walk(HEDEF):
            for ad in dosyalar:
                yol = Path(kok) / ad
                z.write(yol, yol.relative_to(HEDEF.parent))
    print(f"\nHazır: {HEDEF}\nZip:   {ZIP} ({ZIP.stat().st_size / 1e6:.0f} MB)")


if __name__ == "__main__":
    main()
