package tr.com.techsai.mp3donusturucu

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class IndirmeModeli(private val app: Application) : AndroidViewModel(app) {

    private val tercihler = app.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    var ayarlar by mutableStateOf(Ayarlar.oku(tercihler))
        private set
    var linkler by mutableStateOf("")
    var baslangic by mutableStateOf("")
    var bitis by mutableStateOf("")

    var hazir by mutableStateOf(false)
        private set
    var calisiyor by mutableStateOf(false)
        private set
    var guncelleniyor by mutableStateOf(false)
        private set

    /** 0..1 arası ilerleme; -1 = süresi belli olmayan iş (bağlanma, dönüştürme). */
    var yuzde by mutableFloatStateOf(0f)
        private set
    var durum by mutableStateOf("Hazırlanıyor…")
        private set
    var motorSurumu by mutableStateOf("")
        private set

    /** Ekranın altında kısa süre görünen uyarı. */
    var uyari by mutableStateOf<String?>(null)

    val kayitlar = mutableStateListOf<String>()
    val bitenler = mutableStateListOf<Biten>()

    @Volatile private var iptalEdildi = false
    @Volatile private var aktifIs: String? = null
    private var simdikiAd = ""
    private var ogeSirasi = ""

    init {
        viewModelScope.launch {
            try {
                // İlk açılışta Python ve ffmpeg dosyaları açılır, birkaç saniye sürebilir
                withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().init(app)
                    FFmpeg.getInstance().init(app)
                }
            } catch (e: Exception) {
                durum = "Başlatılamadı"
                log("HATA: İndirme motoru başlatılamadı. ${e.message ?: ""}".trim())
                return@launch
            }
            hazir = true
            durum = "Hazır"
            motorSurumunuOku()
            // Siteler sık değiştiği için motoru günde bir kez kendiliğinden güncelle
            val son = tercihler.getLong("sonGuncellemeDenetimi", 0)
            if (System.currentTimeMillis() - son > 24 * 60 * 60 * 1000L) motoruGuncelle(sessiz = true)
        }
    }

    fun ayarla(yeni: Ayarlar) {
        ayarlar = yeni
        yeni.yaz(tercihler)
    }

    /** Paylaş menüsünden veya panodan gelen metindeki bağlantıları kutuya ekler. */
    fun linkEkle(metin: String) {
        val yeniler = LINK.findAll(metin).map { it.value }.toList()
        if (yeniler.isEmpty()) return
        val mevcut = LINK.findAll(linkler).map { it.value }.toSet()
        val eklenecek = yeniler.filter { it !in mevcut }
        if (eklenecek.isEmpty()) return
        linkler = (linkler.trimEnd().lines().filter { it.isNotBlank() } + eklenecek).joinToString("\n")
    }

    fun baslat() {
        if (calisiyor || guncelleniyor || !hazir) return
        val urller = LINK.findAll(linkler).map { it.value }.distinct().toList()
        if (urller.isEmpty()) {
            uyari = "Lütfen en az bir video bağlantısı yapıştırın."
            return
        }
        val bas = Ayarlar.sureOku(baslangic)
        val bit = Ayarlar.sureOku(bitis)
        val aralik: Pair<Long, Long?>? = when {
            bas == -1L || bit == -1L -> {
                uyari = "Başlangıç / bitiş zamanını 1:30 veya 90 gibi yazın."
                return
            }
            bas == null && bit == null -> null
            bit != null && bit <= (bas ?: 0) -> {
                uyari = "Bitiş, başlangıçtan sonra olmalı."
                return
            }
            else -> Pair(bas ?: 0, bit)
        }

        val secim = ayarlar
        calisiyor = true
        iptalEdildi = false
        yuzde = -1f

        viewModelScope.launch {
            var hatali = 0
            for ((sira, url) in urller.withIndex()) {
                if (iptalEdildi) break
                val onEk = if (urller.size > 1) "[${sira + 1}/${urller.size}] " else ""
                simdikiAd = ""
                ogeSirasi = ""
                durum = onEk + "Bağlanıyor…"
                yuzde = -1f

                val klasor = File(app.cacheDir, "indirme/${System.currentTimeMillis()}").apply { mkdirs() }
                val isNo = "is-${System.nanoTime()}"
                aktifIs = isNo
                var basarili = true
                try {
                    withContext(Dispatchers.IO) {
                        YoutubeDL.getInstance().execute(secim.istek(url, klasor, aralik), isNo) { ilerleme, _, satir ->
                            viewModelScope.launch { satirIsle(ilerleme, satir, onEk) }
                        }
                    }
                } catch (e: YoutubeDL.CanceledException) {
                    iptalEdildi = true
                } catch (e: Exception) {
                    if (iptalEdildi) {
                        // İptal edilen işlem bazen sıradan bir hata gibi biter
                    } else {
                        basarili = false
                        hataYaz(e.message)
                    }
                } finally {
                    aktifIs = null
                }

                if (iptalEdildi) {
                    withContext(Dispatchers.IO) { klasor.deleteRecursively() }
                    break
                }

                durum = onEk + "Kaydediliyor…"
                val kaydedilenler = withContext(Dispatchers.IO) { tasi(klasor) }
                for (b in kaydedilenler) {
                    bitenler.add(0, b)
                    log("✓ ${b.ad}")
                }
                if (!basarili || kaydedilenler.isEmpty()) hatali++
                withContext(Dispatchers.IO) { klasor.deleteRecursively() }
            }

            calisiyor = false
            when {
                iptalEdildi -> {
                    durum = "İptal edildi"
                    yuzde = 0f
                    log("— İptal edildi —")
                }
                hatali > 0 -> {
                    durum = "Tamamlandı ($hatali bağlantı hatalı)"
                    yuzde = 1f
                }
                else -> {
                    durum = "Tamamlandı"
                    yuzde = 1f
                    linkler = ""
                }
            }
        }
    }

    fun iptalEt() {
        if (!calisiyor) return
        iptalEdildi = true
        durum = "İptal ediliyor…"
        aktifIs?.let { YoutubeDL.getInstance().destroyProcessById(it) }
    }

    fun motoruGuncelle(sessiz: Boolean = false) {
        if (!hazir || calisiyor || guncelleniyor) return
        guncelleniyor = true
        if (!sessiz) durum = "İndirme motoru güncelleniyor…"
        viewModelScope.launch {
            try {
                val sonuc = withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().updateYoutubeDL(app, YoutubeDL.UpdateChannel.STABLE)
                }
                tercihler.edit().putLong("sonGuncellemeDenetimi", System.currentTimeMillis()).apply()
                if (sonuc == YoutubeDL.UpdateStatus.DONE) {
                    motorSurumunuOku()
                    log("İndirme motoru güncellendi ($motorSurumu).")
                } else if (!sessiz) {
                    log("İndirme motoru zaten güncel.")
                }
            } catch (e: Exception) {
                if (!sessiz) log("Motor güncellenemedi. İnternet bağlantınızı kontrol edin.")
            } finally {
                guncelleniyor = false
                if (!calisiyor) durum = "Hazır"
            }
        }
    }

    private suspend fun motorSurumunuOku() {
        motorSurumu = try {
            withContext(Dispatchers.IO) {
                YoutubeDL.getInstance()
                    .execute(YoutubeDLRequest(emptyList<String>()).addOption("--version"))
                    .out.trim()
            }
        } catch (e: Exception) {
            YoutubeDL.getInstance().versionName(app) ?: ""
        }
    }

    private fun satirIsle(ilerleme: Float, satir: String, onEk: String) {
        if (!calisiyor) return
        when {
            satir.startsWith("[download] Destination: ") ->
                simdikiAd = File(satir.removePrefix("[download] Destination: ")).nameWithoutExtension
            satir.startsWith("[download] Downloading item ") -> {
                // "[download] Downloading item 3 of 12"
                val sayilar = Regex("(\\d+) of (\\d+)").find(satir)?.groupValues
                if (sayilar != null) ogeSirasi = "(${sayilar[1]}/${sayilar[2]}) "
            }
            satir.startsWith("[download]") && satir.contains('%') && ilerleme >= 0 -> {
                yuzde = (ilerleme / 100f).coerceIn(0f, 1f)
                durum = "$onEk$ogeSirasi%${ilerleme.toInt()}  $simdikiAd"
            }
            DONUSUM.any { satir.startsWith(it) } -> {
                yuzde = -1f
                durum = "$onEk${ogeSirasi}Dönüştürülüyor…"
            }
        }
    }

    private fun tasi(klasor: File): List<Biten> {
        val dosyalar = klasor.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in Depolama.MEDYA_UZANTILARI }
            .sortedBy { it.lastModified() }
            .toList()
        val sonuc = mutableListOf<Biten>()
        for (d in dosyalar) {
            try {
                sonuc += Depolama.kaydet(app, d)
            } catch (e: Exception) {
                viewModelScope.launch { log("HATA: ${d.name} kaydedilemedi. ${e.message ?: ""}".trim()) }
            }
        }
        return sonuc
    }

    private fun hataYaz(mesaj: String?) {
        val satirlar = (mesaj ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val hatalar = satirlar.filter { it.startsWith("ERROR:") }.ifEmpty { listOfNotNull(satirlar.lastOrNull()) }
        if (hatalar.isEmpty()) {
            log("HATA: Bilinmeyen bir hata oluştu.")
            return
        }
        for (h in hatalar.take(3)) log("HATA: " + anlasilirHata(h.removePrefix("ERROR:").trim()))
    }

    private fun anlasilirHata(h: String): String = when {
        h.contains("Unsupported URL", true) -> "Bu bağlantı desteklenmiyor."
        h.contains("not a bot", true) || h.contains("Sign in to confirm", true) ->
            "Site bot doğrulaması istedi. Biraz sonra tekrar deneyin veya motoru güncelleyin."
        h.contains("Unable to resolve", true) || h.contains("getaddrinfo", true) ||
            h.contains("Failed to resolve", true) || h.contains("Network is unreachable", true) ->
            "İnternet bağlantısı yok."
        h.contains("Private video", true) -> "Bu video gizli."
        h.contains("Video unavailable", true) -> "Bu video kullanılamıyor."
        h.contains("HTTP Error 403", true) ->
            "Site indirmeye izin vermedi (403). Motoru güncelleyip tekrar deneyin."
        else -> h.take(300)
    }

    private fun log(metin: String) {
        kayitlar.add(metin)
        while (kayitlar.size > 100) kayitlar.removeAt(0)
    }

    companion object {
        val LINK = Regex("https?://\\S+")
        private val DONUSUM = listOf("[ExtractAudio]", "[Merger]", "[EmbedThumbnail]", "[Metadata]", "[EmbedSubtitle]", "[FixupM", "[VideoConvertor]")
    }
}
