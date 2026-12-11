package tr.com.techsai.mp3donusturucu

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private val model: IndirmeModeli by viewModels()

    private val izinIste = registerForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        if (verildi) model.baslat()
        else model.uyari = "Dosyaları Müzik klasörüne kaydetmek için depolama izni gerekiyor."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) paylasilaniAl(intent)

        setContent {
            // İndirme sürerken ekran kapanıp uygulama arka plana düşmesin
            LaunchedEffect(model.calisiyor) {
                if (model.calisiyor) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            Tema {
                Ekran(
                    model = model,
                    indir = ::indir,
                    ac = ::ac,
                    paylas = ::paylas,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        paylasilaniAl(intent)
    }

    private fun paylasilaniAl(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { model.linkEkle(it) }
        }
    }

    private fun indir() {
        val izinGerekli = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (izinGerekli) izinIste.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else model.baslat()
    }

    private fun ac(b: Biten) {
        val niyet = Intent(Intent.ACTION_VIEW)
            .setDataAndType(b.uri, b.mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(niyet)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Bu dosyayı açacak bir uygulama bulunamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun paylas(b: Biten) {
        val niyet = Intent(Intent.ACTION_SEND)
            .setType(b.mime)
            .putExtra(Intent.EXTRA_STREAM, b.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(niyet, b.ad))
    }
}
