package tr.com.techsai.mp3donusturucu

import android.content.SharedPreferences
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

enum class Tur { SES, VIDEO }

/** Kullanıcının seçimleri; uygulama kapanınca da hatırlanır. */
data class Ayarlar(
    val tur: Tur = Tur.SES,
    val sesBicimi: String = "mp3",
    val kalite: String = "320",
    val videoBicimi: String = "mp4",
    val cozunurluk: String = "1080p",
    val playlist: Boolean = false,
    val kapak: Boolean = true,
    val meta: Boolean = true,
    val uyumlu: Boolean = true,
    val altyazi: Boolean = false,
) {
    val bicim: String get() = if (tur == Tur.SES) sesBicimi else videoBicimi
    val kaliteSecilebilir: Boolean get() = tur == Tur.SES && sesBicimi !in KAYIPSIZ
    val kapakEklenebilir: Boolean get() = bicim !in KAPAK_DESTEKLEMEYEN

    fun yaz(p: SharedPreferences) {
        p.edit()
            .putString("tur", if (tur == Tur.VIDEO) "video" else "ses")
            .putString("sesBicimi", sesBicimi)
            .putString("kalite", kalite)
            .putString("videoBicimi", videoBicimi)
            .putString("cozunurluk", cozunurluk)
            .putBoolean("playlist", playlist)
            .putBoolean("kapak", kapak)
            .putBoolean("meta", meta)
            .putBoolean("uyumlu", uyumlu)
            .putBoolean("altyazi", altyazi)
            .apply()
    }

    /** yt-dlp'ye verilecek komutu hazırlar (masaüstü sürümdeki seçeneklerin aynısı). */
    fun istek(url: String, klasor: File, aralik: Pair<Long, Long?>?): YoutubeDLRequest {
        val r = YoutubeDLRequest(url)
        r.addOption("-o", File(klasor, "%(title).150B.%(ext)s").absolutePath)
        r.addOption("--windows-filenames") // bilgisayara kopyalanınca da sorun çıkmasın
        r.addOption("--no-mtime")
        r.addOption(if (playlist) "--yes-playlist" else "--no-playlist")
        r.addOption("--ignore-errors") // listede tek video bozuksa diğerleri insin

        if (tur == Tur.SES) {
            r.addOption("-f", "bestaudio/best")
            r.addOption("-x")
            r.addOption("--audio-format", sesBicimi)
            if (sesBicimi !in KAYIPSIZ) r.addOption("--audio-quality", "${kalite}K")
        } else {
            val yukseklik = cozunurluk.removeSuffix("p").toIntOrNull()
            val filtre = if (yukseklik != null) "[height<=$yukseklik]" else ""
            r.addOption("-f", "bv*$filtre+ba/b$filtre")
            r.addOption("--merge-output-format", videoBicimi)
            if (uyumlu) r.addOption("-S", "vcodec:h264,acodec:m4a")
            if (altyazi) {
                r.addOption("--write-subs")
                r.addOption("--sub-langs", "tr,en")
                r.addOption("--embed-subs")
            }
        }
        if (meta) r.addOption("--embed-metadata")
        if (kapak && kapakEklenebilir) r.addOption("--embed-thumbnail")
        if (aralik != null) {
            val bitis = aralik.second?.toString() ?: "inf"
            r.addOption("--download-sections", "*${aralik.first}-$bitis")
            r.addOption("--force-keyframes-at-cuts")
        }
        return r
    }

    companion object {
        val SES_BICIMLERI = listOf("mp3", "m4a", "opus", "flac", "wav")
        val VIDEO_BICIMLERI = listOf("mp4", "mkv")
        val KAYIPSIZ = setOf("flac", "wav") // bit hızı seçimi anlamsız
        val KAPAK_DESTEKLEMEYEN = setOf("wav")
        val SES_KALITELERI = listOf("320", "256", "192", "128", "96")
        val COZUNURLUKLER = listOf("En iyi", "2160p", "1440p", "1080p", "720p", "480p", "360p")

        fun oku(p: SharedPreferences): Ayarlar {
            val v = Ayarlar()
            fun secim(anahtar: String, liste: List<String>, varsayilan: String) =
                p.getString(anahtar, varsayilan).takeIf { it in liste } ?: varsayilan
            return Ayarlar(
                tur = if (p.getString("tur", "ses") == "video") Tur.VIDEO else Tur.SES,
                sesBicimi = secim("sesBicimi", SES_BICIMLERI, v.sesBicimi),
                kalite = secim("kalite", SES_KALITELERI, v.kalite),
                videoBicimi = secim("videoBicimi", VIDEO_BICIMLERI, v.videoBicimi),
                cozunurluk = secim("cozunurluk", COZUNURLUKLER, v.cozunurluk),
                playlist = p.getBoolean("playlist", v.playlist),
                kapak = p.getBoolean("kapak", v.kapak),
                meta = p.getBoolean("meta", v.meta),
                uyumlu = p.getBoolean("uyumlu", v.uyumlu),
                altyazi = p.getBoolean("altyazi", v.altyazi),
            )
        }

        /** "1:30", "90" veya "1:02:03" -> saniye. Boşsa null, hatalıysa -1. */
        fun sureOku(metin: String): Long? {
            val m = metin.trim()
            if (m.isEmpty()) return null
            val parcalar = m.split(":")
            if (parcalar.size > 3) return -1
            var toplam = 0L
            for (p in parcalar) {
                val sayi = p.trim().toLongOrNull() ?: return -1
                if (sayi < 0) return -1
                toplam = toplam * 60 + sayi
            }
            return toplam
        }
    }
}
