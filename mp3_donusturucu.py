"""MP3 Dönüştürücü: video bağlantılarını MP3 / MP4 olarak kaydeder (yt-dlp + ffmpeg, tkinter arayüzü)."""

import hashlib
import importlib.metadata
import json
import os
import queue
import shutil
import sys
import threading
import tkinter as tk
import urllib.request
from pathlib import Path
from tkinter import filedialog, messagebox, ttk

# exe olarak paketlendiğinde ayarlar, motor ve ffmpeg exe'nin yanında durur
KLASOR = Path(sys.executable if getattr(sys, "frozen", False) else __file__).resolve().parent
MOTOR_KLASORU = KLASOR / "motor"
VARSAYILAN_KLASOR = Path.home() / "Music" / "MP3 Dönüştürücü"
AYAR_DOSYASI = KLASOR / "ayarlar.json"
PYPI_ADRESI = "https://pypi.org/pypi/yt-dlp/json"


def surum(metin):
    """'2026.10.26' -> (2026, 10, 26), karşılaştırma için."""
    try:
        return tuple(int(p) for p in metin.split("."))
    except ValueError:
        return (0,)


def motoru_yukle():
    """motor/ klasöründe uygulamanın içindekinden yeni bir yt-dlp varsa onu kullanır."""
    try:
        gomulu = importlib.metadata.version("yt-dlp")
    except importlib.metadata.PackageNotFoundError:
        gomulu = "0"
    paketler = sorted(MOTOR_KLASORU.glob("yt_dlp-*.whl"), key=lambda p: surum(p.name.split("-")[1]))
    if not paketler or surum(paketler[-1].name.split("-")[1]) <= surum(gomulu):
        return
    yeni = str(paketler[-1])
    sys.path.insert(0, yeni)
    try:
        import yt_dlp  # noqa: F401
    except Exception:
        # Yeni motor açılmıyorsa sil, uygulamanın içindeki motora dön
        sys.path.remove(yeni)
        for ad in [m for m in sys.modules if m == "yt_dlp" or m.startswith("yt_dlp.")]:
            del sys.modules[ad]
        try:
            paketler[-1].unlink()
        except OSError:
            pass


def motoru_guncelle():
    """PyPI'de daha yeni yt-dlp varsa motor/ klasörüne indirir (sonraki açılışta devreye girer).

    Yeni sürüm numarasını, güncelleme yoksa None döndürür.
    """
    with urllib.request.urlopen(PYPI_ADRESI, timeout=15) as yanit:
        veri = json.load(yanit)
    son = veri["info"]["version"]
    if surum(son) <= surum(yt_dlp.version.__version__):
        return None
    paket = next(d for d in veri["urls"] if d["packagetype"] == "bdist_wheel")
    hedef = MOTOR_KLASORU / paket["filename"]
    if not hedef.exists():
        with urllib.request.urlopen(paket["url"], timeout=120) as yanit:
            icerik = yanit.read()
        if hashlib.sha256(icerik).hexdigest() != paket["digests"]["sha256"]:
            raise ValueError("İndirilen motor doğrulanamadı")
        MOTOR_KLASORU.mkdir(exist_ok=True)
        gecici = hedef.with_suffix(".indiriliyor")
        gecici.write_bytes(icerik)
        gecici.replace(hedef)
    for eski in MOTOR_KLASORU.glob("yt_dlp-*.whl"):
        if eski != hedef and str(eski) not in sys.path:
            eski.unlink(missing_ok=True)
    return son


motoru_yukle()
try:
    import mutagen  # noqa: F401  (opus/flac/m4a kapak resmi için yt-dlp kullanıyor)
    import yt_dlp
    from yt_dlp.utils import DownloadCancelled, download_range_func, parse_duration
except ImportError:
    tk.Tk().withdraw()
    messagebox.showerror("Eksik paket", "Gerekli paketler kurulu değil.\n\npython -m pip install -U yt-dlp mutagen")
    sys.exit(1)

SES_BICIMLERI = ["mp3", "m4a", "opus", "flac", "wav"]
VIDEO_BICIMLERI = ["mp4", "mkv"]
KAYIPSIZ = {"flac", "wav"}  # bit hızı seçimi anlamsız
KAPAK_DESTEKLEMEYEN = {"wav"}
SES_KALITELERI = ["320", "256", "192", "128", "96"]
COZUNURLUKLER = ["En iyi", "2160p", "1440p", "1080p", "720p", "480p", "360p"]


def ffmpeg_bul():
    """ffmpeg'in klasörünü bulur: önce uygulamanın yanındaki ffmpeg/, sonra PATH, sonra winget kurulumu
    (winget kurulumundan sonra PATH henüz yenilenmemiş olabilir)."""
    adaylar = [KLASOR / "ffmpeg"]
    yol = shutil.which("ffmpeg")
    if yol:
        adaylar.append(Path(yol).parent)
    adaylar.append(Path(os.environ.get("LOCALAPPDATA", "")) / "Microsoft" / "WinGet" / "Links")
    paketler = Path(os.environ.get("LOCALAPPDATA", "")) / "Microsoft" / "WinGet" / "Packages"
    if paketler.is_dir():
        adaylar += [p.parent for p in paketler.glob("Gyan.FFmpeg*/*/bin/ffmpeg.exe")]
    for aday in adaylar:
        if (aday / "ffmpeg.exe").exists():
            # Kırpma özelliği ffmpeg'i ffmpeg_location'a bakmadan PATH'te arıyor
            os.environ["PATH"] = str(aday) + os.pathsep + os.environ.get("PATH", "")
            return str(aday)
    return None


class Kayitci:
    """yt-dlp hatalarını arayüzdeki kayıt alanına yönlendirir."""

    def __init__(self, mesajlar):
        self.mesajlar = mesajlar

    def debug(self, _):
        pass

    def info(self, _):
        pass

    def warning(self, _):
        pass

    def error(self, metin):
        self.mesajlar.put(("log", "HATA: " + metin.removeprefix("ERROR: ")))


class Uygulama(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title(f"MP3 Dönüştürücü  (motor {yt_dlp.version.__version__})")
        self.geometry("680x620")
        self.minsize(580, 560)

        self.mesajlar = queue.Queue()
        self.iptal = threading.Event()
        self.calisiyor = False
        self.gecici = set()
        self.ffmpeg_yolu = ffmpeg_bul()

        # Kaydedilen ayarlar
        self.ayar = {
            "tur": tk.StringVar(value="ses"),
            "bicim": tk.StringVar(value="mp3"),
            "kalite": tk.StringVar(value="320"),
            "cozunurluk": tk.StringVar(value="1080p"),
            "klasor": tk.StringVar(value=str(VARSAYILAN_KLASOR)),
            "playlist": tk.BooleanVar(value=False),
            "kapak": tk.BooleanVar(value=True),
            "meta": tk.BooleanVar(value=True),
            "uyumlu": tk.BooleanVar(value=True),
            "altyazi": tk.BooleanVar(value=False),
        }
        self.son_bicim = {"ses": "mp3", "video": "mp4"}
        self._ayarlari_yukle()

        self.baslangic = tk.StringVar()
        self.bitis = tk.StringVar()
        self.durum = tk.StringVar(value="Hazır")

        self._arayuz()
        self._tur_degisti(ilk=True)
        self.after(100, self._mesajlari_isle)

        if not self.ffmpeg_yolu:
            self._log("UYARI: ffmpeg bulunamadı. Kurmak için: winget install Gyan.FFmpeg")
        threading.Thread(target=self._guncelleme_denetle, daemon=True).start()

    def _guncelleme_denetle(self):
        try:
            yeni = motoru_guncelle()
        except Exception:
            return  # internet yok, klasör yazılamıyor vb. — sessizce geç
        if yeni:
            self.mesajlar.put(("log", f"İndirme motoru güncellendi ({yeni}). "
                                      "Uygulamayı kapatıp açınca devreye girer."))

    # ---------- Ayarlar ----------

    def _ayarlari_yukle(self):
        try:
            kayitli = json.loads(AYAR_DOSYASI.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            return
        for anahtar, deger in kayitli.items():
            # Başka bilgisayarda kaydedilmiş, burada olmayan bir klasörü kullanma
            if anahtar == "klasor" and not Path(deger).parent.exists():
                continue
            if anahtar in self.ayar:
                try:
                    self.ayar[anahtar].set(deger)
                except tk.TclError:
                    pass

    def _ayarlari_kaydet(self):
        try:
            veri = {k: v.get() for k, v in self.ayar.items()}
            AYAR_DOSYASI.write_text(json.dumps(veri, ensure_ascii=False, indent=2), encoding="utf-8")
        except OSError:
            pass

    # ---------- Arayüz ----------

    def _arayuz(self):
        c = ttk.Frame(self, padding=12)
        c.pack(fill="both", expand=True)
        c.columnconfigure(0, weight=1)

        linkler = ttk.LabelFrame(c, text="Video bağlantıları (her satıra bir tane)", padding=8)
        linkler.grid(row=0, column=0, sticky="ew")
        linkler.columnconfigure(0, weight=1)
        self.link_kutusu = tk.Text(linkler, height=3, wrap="none", undo=True)
        self.link_kutusu.grid(row=0, column=0, sticky="ew")
        self.link_kutusu.bind("<Control-Return>", lambda _: (self.baslat(), "break")[1])
        self.link_kutusu.focus()

        bicim = ttk.LabelFrame(c, text="Biçim", padding=8)
        bicim.grid(row=1, column=0, sticky="ew", pady=(8, 0))
        ttk.Radiobutton(bicim, text="Sadece ses", value="ses", variable=self.ayar["tur"],
                        command=self._tur_degisti).grid(row=0, column=0, sticky="w")
        ttk.Radiobutton(bicim, text="Video", value="video", variable=self.ayar["tur"],
                        command=self._tur_degisti).grid(row=0, column=1, sticky="w", padx=(12, 0))

        ttk.Label(bicim, text="Dosya türü:").grid(row=1, column=0, sticky="w", pady=(8, 0))
        self.bicim_kutusu = ttk.Combobox(bicim, textvariable=self.ayar["bicim"], width=8, state="readonly")
        self.bicim_kutusu.grid(row=1, column=1, sticky="w", padx=(12, 0), pady=(8, 0))
        self.bicim_kutusu.bind("<<ComboboxSelected>>", lambda _: self._bicim_degisti())

        ttk.Label(bicim, text="Ses kalitesi (kbps):").grid(row=1, column=2, sticky="w", padx=(20, 0), pady=(8, 0))
        self.kalite_kutusu = ttk.Combobox(bicim, textvariable=self.ayar["kalite"], values=SES_KALITELERI,
                                          width=6, state="readonly")
        self.kalite_kutusu.grid(row=1, column=3, sticky="w", padx=(6, 0), pady=(8, 0))

        ttk.Label(bicim, text="Çözünürlük:").grid(row=2, column=2, sticky="w", padx=(20, 0), pady=(8, 0))
        self.cozunurluk_kutusu = ttk.Combobox(bicim, textvariable=self.ayar["cozunurluk"], values=COZUNURLUKLER,
                                              width=8, state="readonly")
        self.cozunurluk_kutusu.grid(row=2, column=3, sticky="w", padx=(6, 0), pady=(8, 0))

        secenek = ttk.LabelFrame(c, text="Seçenekler", padding=8)
        secenek.grid(row=2, column=0, sticky="ew", pady=(8, 0))
        ttk.Checkbutton(secenek, text="Oynatma listesinin tamamını indir",
                        variable=self.ayar["playlist"]).grid(row=0, column=0, sticky="w")
        self.kapak_kutu = ttk.Checkbutton(secenek, text="Kapak resmini ekle", variable=self.ayar["kapak"])
        self.kapak_kutu.grid(row=0, column=1, sticky="w", padx=(16, 0))
        ttk.Checkbutton(secenek, text="Başlık / sanatçı bilgisini ekle",
                        variable=self.ayar["meta"]).grid(row=1, column=0, sticky="w")
        self.uyumlu_kutu = ttk.Checkbutton(secenek, text="Uyumlu video (H.264, her oynatıcıda açılır)",
                                           variable=self.ayar["uyumlu"])
        self.uyumlu_kutu.grid(row=1, column=1, sticky="w", padx=(16, 0))
        self.altyazi_kutu = ttk.Checkbutton(secenek, text="Altyazıları göm (TR / EN)", variable=self.ayar["altyazi"])
        self.altyazi_kutu.grid(row=2, column=1, sticky="w", padx=(16, 0))

        kes = ttk.Frame(secenek)
        kes.grid(row=3, column=0, columnspan=2, sticky="w", pady=(8, 0))
        ttk.Label(kes, text="Sadece bir kısmını al:  başlangıç").pack(side="left")
        ttk.Entry(kes, textvariable=self.baslangic, width=8).pack(side="left", padx=4)
        ttk.Label(kes, text="bitiş").pack(side="left")
        ttk.Entry(kes, textvariable=self.bitis, width=8).pack(side="left", padx=4)
        ttk.Label(kes, text="(ör. 1:30 — boş = tamamı)", foreground="gray").pack(side="left", padx=4)

        kayit = ttk.Frame(c)
        kayit.grid(row=3, column=0, sticky="ew", pady=(8, 0))
        kayit.columnconfigure(1, weight=1)
        ttk.Label(kayit, text="Kayıt klasörü:").grid(row=0, column=0, sticky="w")
        ttk.Entry(kayit, textvariable=self.ayar["klasor"]).grid(row=0, column=1, sticky="ew", padx=6)
        ttk.Button(kayit, text="Seç…", command=self._klasor_sec).grid(row=0, column=2)

        butonlar = ttk.Frame(c)
        butonlar.grid(row=4, column=0, sticky="ew", pady=(12, 0))
        self.indir_btn = ttk.Button(butonlar, text="İndir  (Ctrl+Enter)", command=self.baslat)
        self.indir_btn.pack(side="left")
        self.iptal_btn = ttk.Button(butonlar, text="İptal", command=self._iptal_et, state="disabled")
        self.iptal_btn.pack(side="left", padx=6)
        ttk.Button(butonlar, text="Klasörü aç", command=self._klasoru_ac).pack(side="left")

        self.ilerleme = ttk.Progressbar(c, maximum=100)
        self.ilerleme.grid(row=5, column=0, sticky="ew", pady=(12, 0))
        ttk.Label(c, textvariable=self.durum).grid(row=6, column=0, sticky="w", pady=(4, 0))

        self.kayit = tk.Text(c, height=8, state="disabled", wrap="word")
        self.kayit.grid(row=7, column=0, sticky="nsew", pady=(8, 0))
        c.rowconfigure(7, weight=1)

        ttk.Label(c, text="Yalnızca hakkı sizde olan, serbest lisanslı ya da indirilmesine izin verilen "
                          "içerikleri indirin. Kullanım sorumluluğu kullanıcıya aittir.",
                  foreground="gray", wraplength=640, justify="left").grid(row=8, column=0, sticky="w", pady=(6, 0))

    def _tur_degisti(self, ilk=False):
        tur = self.ayar["tur"].get()
        secenekler = SES_BICIMLERI if tur == "ses" else VIDEO_BICIMLERI
        self.bicim_kutusu.configure(values=secenekler)
        if ilk:
            if self.ayar["bicim"].get() not in secenekler:
                self.ayar["bicim"].set(secenekler[0])
        else:
            eski = "video" if tur == "ses" else "ses"
            self.son_bicim[eski] = self.ayar["bicim"].get()
            self.ayar["bicim"].set(self.son_bicim[tur])

        video_durumu = "normal" if tur == "video" else "disabled"
        self.cozunurluk_kutusu.configure(state="readonly" if tur == "video" else "disabled")
        self.uyumlu_kutu.configure(state=video_durumu)
        self.altyazi_kutu.configure(state=video_durumu)
        self._bicim_degisti()

    def _bicim_degisti(self):
        bicim = self.ayar["bicim"].get()
        kalite_acik = self.ayar["tur"].get() == "ses" and bicim not in KAYIPSIZ
        self.kalite_kutusu.configure(state="readonly" if kalite_acik else "disabled")
        self.kapak_kutu.configure(state="disabled" if bicim in KAPAK_DESTEKLEMEYEN else "normal")

    def _klasor_sec(self):
        secilen = filedialog.askdirectory(initialdir=self.ayar["klasor"].get())
        if secilen:
            self.ayar["klasor"].set(secilen)

    def _klasoru_ac(self):
        klasor = Path(self.ayar["klasor"].get())
        klasor.mkdir(parents=True, exist_ok=True)
        os.startfile(klasor)

    def _log(self, metin):
        self.kayit.configure(state="normal")
        self.kayit.insert("end", metin + "\n")
        self.kayit.see("end")
        self.kayit.configure(state="disabled")

    # ---------- İndirme ----------

    def _aralik_oku(self):
        """Başlangıç/bitiş alanlarını saniyeye çevirir. Boşsa None, hatalıysa ValueError."""
        bas_metin, bit_metin = self.baslangic.get().strip(), self.bitis.get().strip()
        if not bas_metin and not bit_metin:
            return None
        bas = parse_duration(bas_metin) if bas_metin else 0
        bit = parse_duration(bit_metin) if bit_metin else float("inf")
        if bas is None or bit is None or bit <= bas:
            raise ValueError
        return (bas, bit)

    def baslat(self):
        if self.calisiyor:
            return
        urller = self.link_kutusu.get("1.0", "end").split()
        if not urller:
            messagebox.showwarning("Link yok", "Lütfen en az bir video bağlantısı yapıştır.")
            return
        try:
            aralik = self._aralik_oku()
        except ValueError:
            messagebox.showwarning("Hatalı zaman", "Başlangıç / bitiş zamanını 1:30 veya 90 gibi yaz.\n"
                                                   "Bitiş, başlangıçtan sonra olmalı.")
            return
        if not self.ffmpeg_yolu:
            self.ffmpeg_yolu = ffmpeg_bul()
            if not self.ffmpeg_yolu:
                messagebox.showerror("ffmpeg yok", "ffmpeg bulunamadı.\n\nwinget install Gyan.FFmpeg")
                return

        self._ayarlari_kaydet()
        secim = {k: v.get() for k, v in self.ayar.items()}
        secim["aralik"] = aralik

        self.calisiyor = True
        self.iptal.clear()
        self.indir_btn.configure(state="disabled")
        self.iptal_btn.configure(state="normal")
        self.ilerleme["value"] = 0
        threading.Thread(target=self._indir, args=(urller, self._ydl_ayarlari(secim)), daemon=True).start()

    def _iptal_et(self):
        self.iptal.set()
        self.durum.set("İptal ediliyor…")

    def _ydl_ayarlari(self, s):
        Path(s["klasor"]).mkdir(parents=True, exist_ok=True)
        islemler = []
        ayarlar = {
            "outtmpl": str(Path(s["klasor"]) / "%(title)s.%(ext)s"),
            "noplaylist": not s["playlist"],
            "ignoreerrors": True,  # listede tek bir video bozuksa diğerleri insin
            "ffmpeg_location": self.ffmpeg_yolu,
            "windowsfilenames": True,
            "progress_hooks": [self._ilerleme_kancasi],
            "postprocessor_hooks": [self._donusum_kancasi],
            "logger": Kayitci(self.mesajlar),
            "quiet": True,
            "no_warnings": True,
            "noprogress": True,
        }

        if s["tur"] == "ses":
            ayarlar["format"] = "bestaudio/best"
            islemler.append({"key": "FFmpegExtractAudio", "preferredcodec": s["bicim"],
                             "preferredquality": s["kalite"]})
        else:
            yukseklik = s["cozunurluk"].removesuffix("p")
            filtre = f"[height<={yukseklik}]" if yukseklik.isdigit() else ""
            ayarlar["format"] = f"bv*{filtre}+ba/b{filtre}"
            ayarlar["merge_output_format"] = s["bicim"]
            if s["uyumlu"]:
                ayarlar["format_sort"] = ["vcodec:h264", "acodec:m4a"]
            if s["altyazi"]:
                ayarlar.update(writesubtitles=True, subtitleslangs=["tr", "en"])
                islemler.append({"key": "FFmpegEmbedSubtitle"})

        if s["meta"]:
            islemler.append({"key": "FFmpegMetadata"})
        if s["kapak"] and s["bicim"] not in KAPAK_DESTEKLEMEYEN:
            ayarlar["writethumbnail"] = True
            islemler.append({"key": "EmbedThumbnail"})
        if s["aralik"]:
            ayarlar["download_ranges"] = download_range_func(None, [s["aralik"]])
            ayarlar["force_keyframes_at_cuts"] = True

        ayarlar["postprocessors"] = islemler
        return ayarlar

    def _indir(self, urller, ayarlar):
        hatali = 0
        try:
            with yt_dlp.YoutubeDL(ayarlar) as ydl:
                for sira, url in enumerate(urller, 1):
                    self.sira_metni = f"[{sira}/{len(urller)}] " if len(urller) > 1 else ""
                    if ydl.download([url]):
                        hatali += 1
            self.mesajlar.put(("bitti", hatali))
        except DownloadCancelled:
            self._gecicileri_sil()
            self.mesajlar.put(("iptal", None))
        except Exception as hata:
            self.mesajlar.put(("hata", str(hata)))

    def _gecicileri_sil(self):
        """İptal edilen videonun yarım kalan parçalarını ve kapak resmini siler."""
        for yol in self.gecici:
            for dosya in (Path(yol), Path(yol + ".ytdl")):
                try:
                    dosya.unlink(missing_ok=True)
                except OSError:
                    pass

    def _gecicileri_izle(self, d):
        bilgi = d.get("info_dict", {})
        # Yalnızca o an inen videonun dosyaları; daha önce bitenlere dokunulmaz
        if bilgi.get("id") != getattr(self, "gecici_id", None):
            self.gecici_id, self.gecici = bilgi.get("id"), set()
        self.gecici.update(filter(None, (d.get("tmpfilename"), d.get("filename"))))
        self.gecici.update(t["filepath"] for t in bilgi.get("thumbnails") or [] if t.get("filepath"))

    def _ilerleme_kancasi(self, d):
        self._gecicileri_izle(d)
        if self.iptal.is_set():
            raise DownloadCancelled()
        on_ek = getattr(self, "sira_metni", "")
        if d["status"] == "downloading":
            toplam = d.get("total_bytes") or d.get("total_bytes_estimate")
            yuzde = d.get("downloaded_bytes", 0) * 100 / toplam if toplam else 0
            ad = d.get("info_dict", {}).get("title") or Path(d.get("filename", "")).stem
            self.mesajlar.put(("ilerleme", (yuzde, on_ek + ad)))
        elif d["status"] == "finished":
            self.mesajlar.put(("ilerleme", (100, on_ek + "İşleniyor…")))

    def _donusum_kancasi(self, d):
        if d["status"] == "finished" and d["postprocessor"] == "MoveFiles":
            self.mesajlar.put(("log", "✓ " + Path(d["info_dict"]["filepath"]).name))

    def _mesajlari_isle(self):
        while not self.mesajlar.empty():
            tur, veri = self.mesajlar.get()
            if tur == "ilerleme":
                yuzde, metin = veri
                self.ilerleme["value"] = yuzde
                self.durum.set(f"%{yuzde:.0f}  {metin}")
            elif tur == "log":
                self._log(veri)
            else:
                self.calisiyor = False
                self.indir_btn.configure(state="normal")
                self.iptal_btn.configure(state="disabled")
                if tur == "bitti":
                    self.durum.set("Tamamlandı" + (f" ({veri} link hatalı)" if veri else ""))
                    if not veri:
                        self.link_kutusu.delete("1.0", "end")
                elif tur == "iptal":
                    self.durum.set("İptal edildi")
                    self._log("— İptal edildi —")
                else:
                    self.durum.set("Hata oluştu")
                    self._log("HATA: " + veri)
        self.after(100, self._mesajlari_isle)


if __name__ == "__main__":
    Uygulama().mainloop()
