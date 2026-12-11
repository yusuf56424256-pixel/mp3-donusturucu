package tr.com.techsai.mp3donusturucu

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** İndirilen dosya, telefonun Müzik / Filmler klasörüne kaydedildikten sonra. */
data class Biten(val ad: String, val uri: Uri, val mime: String)

object Depolama {
    const val KLASOR = "MP3 Dönüştürücü"

    /** Geçici klasörde kalan ve kaydedilecek medya dosyaları (kapak resmi, .part vb. hariç). */
    val MEDYA_UZANTILARI = setOf("mp3", "m4a", "aac", "opus", "ogg", "flac", "wav", "mka", "mp4", "mkv", "webm")

    fun mime(uzanti: String): String {
        val u = uzanti.lowercase()
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(u)?.let { return it }
        return when (u) {
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "opus", "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/x-wav"
            "mka" -> "audio/x-matroska"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            else -> "application/octet-stream"
        }
    }

    fun klasorAdi(video: Boolean) =
        (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC) + "/" + KLASOR

    /** Dosyayı herkese açık Müzik (ses) veya Filmler (video) klasörüne kopyalar. */
    fun kaydet(ctx: Context, dosya: File): Biten {
        val mime = mime(dosya.extension)
        val video = mime.startsWith("video")
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val koleksiyon = if (video) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val degerler = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, dosya.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, klasorAdi(video))
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val cozucu = ctx.contentResolver
            val yeni = cozucu.insert(koleksiyon, degerler) ?: throw IOException("Dosya oluşturulamadı")
            try {
                val cikis = cozucu.openOutputStream(yeni) ?: throw IOException("Dosya yazılamadı")
                cikis.use { o -> dosya.inputStream().use { it.copyTo(o) } }
                cozucu.update(yeni, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                cozucu.delete(yeni, null, null)
                throw e
            }
            yeni
        } else {
            eskiAndroidaKaydet(ctx, dosya, mime, video)
        }
        return Biten(dosya.name, uri, mime)
    }

    @Suppress("DEPRECATION")
    private fun eskiAndroidaKaydet(ctx: Context, dosya: File, mime: String, video: Boolean): Uri {
        val ana = Environment.getExternalStoragePublicDirectory(
            if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
        )
        val klasor = File(ana, KLASOR).apply { mkdirs() }
        var hedef = File(klasor, dosya.name)
        var n = 1
        while (hedef.exists()) hedef = File(klasor, "${dosya.nameWithoutExtension} (${n++}).${dosya.extension}")
        dosya.copyTo(hedef)

        // Galeri / müzik uygulamalarının görmesi için tarat, paylaşılabilir adresini al
        val bekle = CountDownLatch(1)
        var sonuc: Uri? = null
        MediaScannerConnection.scanFile(ctx, arrayOf(hedef.absolutePath), arrayOf(mime)) { _, uri ->
            sonuc = uri
            bekle.countDown()
        }
        bekle.await(10, TimeUnit.SECONDS)
        return sonuc ?: Uri.fromFile(hedef)
    }
}
