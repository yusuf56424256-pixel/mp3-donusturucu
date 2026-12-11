package tr.com.techsai.mp3donusturucu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Ekran(
    model: IndirmeModeli,
    indir: () -> Unit,
    ac: (Biten) -> Unit,
    paylas: (Biten) -> Unit,
) {
    val bildirim = remember { SnackbarHostState() }
    LaunchedEffect(model.uyari) {
        model.uyari?.let {
            bildirim.showSnackbar(it)
            model.uyari = null
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("MP3 Dönüştürücü") }) },
        snackbarHost = { SnackbarHost(bildirim) },
    ) { ic ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(ic)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LinkAlani(model)
            BicimSecimi(model)
            Secenekler(model)
            IndirmeAlani(model, indir)
            if (model.bitenler.isNotEmpty()) Bitenler(model, ac, paylas)
            if (model.kayitlar.isNotEmpty()) Kayit(model)
            Alt(model)
        }
    }
}

@Composable
private fun LinkAlani(model: IndirmeModeli) {
    val pano = LocalClipboardManager.current
    Column {
        OutlinedTextField(
            value = model.linkler,
            onValueChange = { model.linkler = it },
            label = { Text("Video bağlantıları (her satıra bir tane)") },
            placeholder = { Text("https://…") },
            minLines = 2,
            maxLines = 6,
            enabled = !model.calisiyor,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (model.linkler.isNotEmpty() && !model.calisiyor) {
                TextButton(onClick = { model.linkler = "" }) { Text("Temizle") }
            }
            TextButton(
                enabled = !model.calisiyor,
                onClick = {
                    val metin = pano.getText()?.text.orEmpty()
                    if (IndirmeModeli.LINK.containsMatchIn(metin)) model.linkEkle(metin)
                    else model.uyari = "Panoda bağlantı yok. Önce videonun bağlantısını kopyalayın."
                },
            ) { Text("Yapıştır") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BicimSecimi(model: IndirmeModeli) {
    val a = model.ayarlar
    val acik = !model.calisiyor
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = a.tur == Tur.SES,
                onClick = { model.ayarla(a.copy(tur = Tur.SES)) },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                enabled = acik,
            ) { Text("Sadece ses") }
            SegmentedButton(
                selected = a.tur == Tur.VIDEO,
                onClick = { model.ayarla(a.copy(tur = Tur.VIDEO)) },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                enabled = acik,
            ) { Text("Video") }
        }

        Baslik("Dosya türü")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val liste = if (a.tur == Tur.SES) Ayarlar.SES_BICIMLERI else Ayarlar.VIDEO_BICIMLERI
            for (b in liste) {
                FilterChip(
                    selected = a.bicim == b,
                    onClick = {
                        model.ayarla(if (a.tur == Tur.SES) a.copy(sesBicimi = b) else a.copy(videoBicimi = b))
                    },
                    label = { Text(b.uppercase()) },
                    enabled = acik,
                )
            }
        }

        if (a.kaliteSecilebilir) {
            Baslik("Ses kalitesi (kbps)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in Ayarlar.SES_KALITELERI) {
                    FilterChip(
                        selected = a.kalite == k,
                        onClick = { model.ayarla(a.copy(kalite = k)) },
                        label = { Text(k) },
                        enabled = acik,
                    )
                }
            }
        }
        if (a.tur == Tur.VIDEO) {
            Baslik("Çözünürlük")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in Ayarlar.COZUNURLUKLER) {
                    FilterChip(
                        selected = a.cozunurluk == c,
                        onClick = { model.ayarla(a.copy(cozunurluk = c)) },
                        label = { Text(c) },
                        enabled = acik,
                    )
                }
            }
        }
    }
}

@Composable
private fun Secenekler(model: IndirmeModeli) {
    val a = model.ayarlar
    val acik = !model.calisiyor
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Anahtar("Oynatma listesinin tamamını indir", a.playlist, acik) { model.ayarla(a.copy(playlist = it)) }
            Anahtar("Kapak resmini ekle", a.kapak && a.kapakEklenebilir, acik && a.kapakEklenebilir) {
                model.ayarla(a.copy(kapak = it))
            }
            Anahtar("Başlık / sanatçı bilgisini ekle", a.meta, acik) { model.ayarla(a.copy(meta = it)) }
            if (a.tur == Tur.VIDEO) {
                Anahtar("Uyumlu video (H.264, her oynatıcıda açılır)", a.uyumlu, acik) {
                    model.ayarla(a.copy(uyumlu = it))
                }
                Anahtar("Altyazıları göm (TR / EN)", a.altyazi, acik) { model.ayarla(a.copy(altyazi = it)) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Sadece bir kısmını al (boş = tamamı)", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = model.baslangic,
                        onValueChange = { model.baslangic = it },
                        label = { Text("Başlangıç") },
                        placeholder = { Text("0:00") },
                        singleLine = true,
                        enabled = acik,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = model.bitis,
                        onValueChange = { model.bitis = it },
                        label = { Text("Bitiş") },
                        placeholder = { Text("1:30") },
                        singleLine = true,
                        enabled = acik,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun IndirmeAlani(model: IndirmeModeli, indir: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (model.calisiyor) {
            OutlinedButton(onClick = model::iptalEt, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Default.Close, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("İptal")
            }
        } else {
            Button(
                onClick = indir,
                enabled = model.hazir && !model.guncelleniyor,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("İndir")
            }
        }
        if (model.calisiyor || model.guncelleniyor || !model.hazir) {
            if (model.yuzde < 0 || model.guncelleniyor || !model.hazir) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { model.yuzde }, modifier = Modifier.fillMaxWidth())
            }
        }
        Text(
            model.durum,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Bitenler(model: IndirmeModeli, ac: (Biten) -> Unit, paylas: (Biten) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "İndirilenler",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Text(
                "Telefonda: Müzik / ${Depolama.KLASOR} (videolar: Filmler / ${Depolama.KLASOR})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            for (b in model.bitenler.take(20)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { ac(b) }
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        b.ad,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { paylas(b) }) {
                        Icon(Icons.Default.Share, contentDescription = "Paylaş")
                    }
                }
            }
        }
    }
}

@Composable
private fun Kayit(model: IndirmeModeli) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (satir in model.kayitlar.takeLast(30)) {
                Text(
                    satir,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (satir.startsWith("HATA")) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Alt(model: IndirmeModeli) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Text(
            "Yalnızca hakkı sizde olan, serbest lisanslı ya da indirilmesine izin verilen içerikleri " +
                "indirin. Kullanım sorumluluğu kullanıcıya aittir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (model.motorSurumu.isNotEmpty()) "Motor: yt-dlp ${model.motorSurumu}" else "Motor: —",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { model.motoruGuncelle() },
                enabled = model.hazir && !model.calisiyor && !model.guncelleniyor,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Motoru güncelle")
            }
        }
    }
}

@Composable
private fun Baslik(metin: String) {
    Text(metin, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Anahtar(metin: String, acik: Boolean, etkin: Boolean, degisti: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = etkin) { degisti(!acik) }
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            metin,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(checked = acik, onCheckedChange = degisti, enabled = etkin)
    }
}
