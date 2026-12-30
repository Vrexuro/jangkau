package com.calondokter.jangkau.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.material3.OutlinedButton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.calondokter.jangkau.data.KasusPasien
import com.calondokter.jangkau.data.Prioritas
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Navy = Color(0xFF1F3C88)
val Merah = Color(0xFFC0392B)
val Kuning = Color(0xFFB07800)
val Hijau = Color(0xFF2E8B57)

private val Skema: ColorScheme = lightColorScheme(
    primary = Navy, onPrimary = Color.White, secondary = Color(0xFFF2B705),
    primaryContainer = Color(0xFFDCE2F2), onPrimaryContainer = Navy, secondaryContainer = Color(0xFFDCE2F2),
    background = Color(0xFFF6F7FB), surface = Color.White, surfaceVariant = Color(0xFFEEF1FA),
    error = Merah,
)

@Composable
fun JangkauTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Skema, content = content)

fun warnaPrioritas(p: String) = when (p) {
    Prioritas.DARURAT.name -> Merah
    Prioritas.SEGERA.name -> Kuning
    else -> Hijau
}

fun labelPrioritas(p: String) = runCatching { Prioritas.valueOf(p).label }.getOrDefault(p)

fun waktu(ms: Long): String = SimpleDateFormat("d MMM yyyy, HH.mm", Locale.forLanguageTag("id")).format(Date(ms))

enum class Jaringan(val label: String) { TIDAK_ADA("Tanpa sinyal"), LEMAH("Sinyal lemah"), KUAT("Sinyal kuat") }

private fun bacaJaringan(cap: NetworkCapabilities?): Jaringan {
    if (cap == null) return Jaringan.TIDAK_ADA
    if (!cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return Jaringan.TIDAK_ADA
    // Video call butuh unduhan stabil; di bawah ~1,5 Mbps dianggap lemah.
    return if (cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) && cap.linkDownstreamBandwidthKbps >= 1500)
        Jaringan.KUAT else Jaringan.LEMAH
}

@Composable
fun rememberJaringan(): Jaringan {
    val cm = LocalContext.current.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    var status by remember { mutableStateOf(bacaJaringan(cm.getNetworkCapabilities(cm.activeNetwork))) }
    DisposableEffect(cm) {
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(n: Network, c: NetworkCapabilities) { status = bacaJaringan(c) }
            override fun onLost(n: Network) { status = Jaringan.TIDAK_ADA }
        }
        cm.registerDefaultNetworkCallback(cb)
        onDispose { cm.unregisterNetworkCallback(cb) }
    }
    return status
}

@Composable
fun ChipJaringan(j: Jaringan) {
    val w = when (j) { Jaringan.KUAT -> Hijau; Jaringan.LEMAH -> Kuning; Jaringan.TIDAK_ADA -> Merah }
    Row(
        Modifier.background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(w, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(j.label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarAtas(judul: String, kembali: (() -> Unit)? = null, aksi: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(judul, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (kembali != null) IconButton(onClick = kembali) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
        },
        actions = { aksi() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Navy, titleContentColor = Color.White,
            navigationIconContentColor = Color.White, actionIconContentColor = Color.White,
        ),
    )
}

@Composable
fun LabelPrioritas(p: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(warnaPrioritas(p), CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(labelPrioritas(p), color = warnaPrioritas(p), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun KartuKasus(k: KasusPasien, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LabelPrioritas(k.kasus.prioritas)
                Text(k.kasus.status, style = MaterialTheme.typography.labelMedium, color = Navy)
            }
            Text("${k.namaPasien}, ${k.umurPasien} th", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(k.kasus.keluhan, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            if (!k.kasus.terkirim) BelumTerkirim()
            Text(
                "${k.kasus.spesialis} · ${k.kasus.faskes} · ${waktu(k.kasus.dibuatPada)}",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5370),
            )
        }
    }
}

@Composable
fun BelumTerkirim() = Text("Belum terkirim. Dikirim otomatis saat ada sinyal.", color = Kuning, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)

@Composable
fun Kosong(teks: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(teks, color = Color(0xFF4A5370), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Keadaan pemuatan data dari Room: memuat, gagal, atau ada (boleh kosong). */
sealed interface Muat<out T> {
    data object Memuat : Muat<Nothing>
    data class Gagal(val pesan: String) : Muat<Nothing>
    data class Ada<T>(val data: T) : Muat<T>
}

class MuatState<T>(state: State<Muat<T>>, val ulang: () -> Unit) {
    val value by state
}

@Composable
fun <T> rememberMuat(key: Any?, sumber: () -> Flow<T>): MuatState<T> {
    var percobaan by remember { mutableIntStateOf(0) }
    val state = produceState<Muat<T>>(Muat.Memuat, key, percobaan) {
        value = Muat.Memuat
        sumber().catch { value = Muat.Gagal(it.message ?: "Kesalahan tidak diketahui") }.collect { value = Muat.Ada(it) }
    }
    return MuatState(state) { percobaan++ }
}

@Composable
fun Gagal(pesan: String, cobaLagi: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Gagal memuat data", color = Merah, fontWeight = FontWeight.Bold)
        Text(pesan, color = Color(0xFF4A5370), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = cobaLagi, modifier = Modifier.padding(top = 8.dp)) { Text("Coba lagi") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihanTurun(label: String, nilai: String, opsi: List<String>, pilih: (String) -> Unit) {
    var buka by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = buka, onExpandedChange = { buka = it }) {
        OutlinedTextField(
            value = nilai, onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(buka) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = buka, onDismissRequest = { buka = false }) {
            opsi.forEach { s -> DropdownMenuItem(text = { Text(s) }, onClick = { pilih(s); buka = false }) }
        }
    }
}

/** Foto dari penyimpanan, dimuat di luar thread utama. */
@Composable
fun TampilFoto(key: Any, muat: suspend () -> Bitmap) {
    val foto = rememberMuat(key) { flow { emit(muat().asImageBitmap()) }.flowOn(Dispatchers.IO) }
    when (val m = foto.value) {
        Muat.Memuat -> Kosong("Memuat foto…")
        is Muat.Gagal -> Gagal(m.pesan, foto.ulang)
        is Muat.Ada -> Image(m.data, "Foto kasus", Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.FillWidth)
    }
}
