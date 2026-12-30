package com.calondokter.jangkau.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.calondokter.jangkau.JangkauViewModel
import com.calondokter.jangkau.Sesi
import com.calondokter.jangkau.data.Ketersediaan
import com.calondokter.jangkau.data.StatusKasus
import com.calondokter.jangkau.data.bacaFoto
import com.calondokter.jangkau.data.pesanGalat
import com.calondokter.jangkau.data.samarkanNik
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow

private val Abu = Color(0xFF4A5370)

/** L-06 Detail kasus: data pasien, balasan dokter, chat, telepon/video call. Dipakai kedua peran. */
@Composable
fun LayarDetailKasus(vm: JangkauViewModel, id: Long, kembali: () -> Unit, jawab: (Long) -> Unit, videoCall: (Long) -> Unit) {
    val dokterSesi = vm.sesi is Sesi.Spesialis
    val muat = rememberMuat(id) { vm.dao.pantauKasus(id) }
    val data = (muat.value as? Muat.Ada)?.data
    val k = data?.kasus
    val pasien by remember(k?.nik) { vm.dao.pantauPasien(k?.nik ?: "") }.collectAsState(initial = null)
    val pesan by remember(id) { vm.dao.pesan(id) }.collectAsState(initial = emptyList())
    val dokterAktif by remember { if (dokterSesi) emptyFlow() else vm.awan.dokterAktif().catch { emit(emptyList()) } }.collectAsState(initial = emptyList())
    var ketik by rememberSaveable { mutableStateOf("") }
    val jaringan = rememberJaringan()
    val ctx = LocalContext.current
    // Aturan server memeriksa kasusnya dulu, jadi chat baru didengarkan setelah kasus sampai.
    LaunchedEffect(id, k?.terkirim) {
        if (k?.terkirim == true) try { vm.awan.cerminPesan(id) } catch (e: FirebaseFirestoreException) { vm.info = "Chat berhenti: ${pesanGalat(e)}" }
    }

    Scaffold(topBar = { BarAtas("Detail Kasus", kembali) { ChipJaringan(jaringan) } }) { pad ->
        when (val m = muat.value) {
            Muat.Memuat -> { Kosong("Memuat…"); return@Scaffold }
            is Muat.Gagal -> { Column(Modifier.padding(pad)) { Gagal(m.pesan, muat.ulang) }; return@Scaffold }
            is Muat.Ada -> if (k == null) { Column(Modifier.padding(pad)) { Kosong("Kasus tidak ditemukan.") }; return@Scaffold }
        }
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LabelPrioritas(k.prioritas); Text(k.status, color = Navy, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("${data!!.namaPasien}, ${data.umurPasien} th", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    pasien?.let { p ->
                        Text("NIK ${samarkanNik(p.nik)} · ${if (p.jenisKelamin == "P") "Perempuan" else "Laki-laki"}${p.beratBadan?.let { " · $it kg" } ?: ""}", color = Abu, style = MaterialTheme.typography.bodySmall)
                        Text("Riwayat: ${p.riwayatPenyakit.ifBlank { "-" }} · Obat: ${p.obatRutin.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                        if (p.alergi.isNotBlank()) Text("Alergi: ${p.alergi}", color = Merah, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        if (p.hamil) Text("Sedang hamil", color = Merah, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (!k.terkirim) BelumTerkirim()
            Bagian("Keluhan") { Text(k.keluhan) }
            Bagian("Tanda vital") {
                Text("Tensi ${k.sistolik ?: "-"}/${k.diastolik ?: "-"} · Suhu ${k.suhu ?: "-"} °C · Gula ${k.gulaDarah ?: "-"} mg/dL")
                if (k.sesakNapas) Text("Sesak napas", color = Merah)
                if (k.penurunanKesadaran) Text("Penurunan kesadaran", color = Merah)
                Text("Alasan prioritas: ${k.alasanPrioritas}", color = Abu, style = MaterialTheme.typography.bodySmall)
            }
            k.foto?.let { f -> Bagian("Foto") { TampilFoto(f) { bacaFoto(vm.awan.foto(k.id, f)) } } }
            Text("Dikirim ${k.petugas} · ${k.faskes} · ${waktu(k.dibuatPada)} · ke ${k.spesialis}", color = Abu, style = MaterialTheme.typography.bodySmall)

            Bagian("Balasan dokter spesialis") {
                if (k.diagnosis == null) Text("Menunggu jawaban dokter.", color = Abu)
                else {
                    Text("Diagnosis kerja: ${k.diagnosis}", fontWeight = FontWeight.Bold)
                    Text("Saran: ${k.saran}")
                    Text("Keputusan: ${k.keputusan}", fontWeight = FontWeight.Bold, color = if (k.keputusan?.startsWith("Rujuk") == true) Merah else Hijau)
                    Text("${k.dokter} · ${k.dijawabPada?.let(::waktu)}", color = Abu, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (dokterSesi && k.status == StatusKasus.MENUNGGU)
                Button(onClick = { jawab(k.id) }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Jawab kasus") }
            if (!dokterSesi && k.status == StatusKasus.DIJAWAB)
                OutlinedButton(onClick = { vm.tandaiSelesai(k.id) }, modifier = Modifier.fillMaxWidth()) { Text("Tandai selesai") }

            Text("Chat", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            if (pesan.isEmpty()) Text("Belum ada pesan.", color = Abu)
            pesan.forEach { m ->
                val milikSaya = m.pengirim == vm.namaPengguna
                Box(Modifier.fillMaxWidth(), contentAlignment = if (milikSaya) Alignment.CenterEnd else Alignment.CenterStart) {
                    Column(
                        Modifier.widthIn(max = 280.dp)
                            .background(if (milikSaya) Color(0xFFDCE2F2) else Color.White, RoundedCornerShape(12.dp)).padding(10.dp),
                    ) {
                        Text(m.pengirim, style = MaterialTheme.typography.labelSmall, color = Abu)
                        Text(m.isi)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(ketik, { ketik = it }, placeholder = { Text("Tulis pesan…") }, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.kirimPesan(k.id, ketik.trim()); ketik = "" }, enabled = ketik.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Kirim pesan", tint = Navy)
                }
            }
            // Dokter yang menjawab, atau yang paling siap di spesialisasi itu.
            val tujuan = dokterAktif.firstOrNull { it.nama == k.dokter }
                ?: dokterAktif.filter { it.spesialis == k.spesialis }.minByOrNull { Ketersediaan.SEMUA.indexOf(it.ketersediaan) }
            val nomor = tujuan?.telepon
            if (!dokterSesi && tujuan != null) Text("${tujuan.nama}: ${tujuan.ketersediaan.lowercase()}", color = Abu, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { ctx.startActivity(Intent(Intent.ACTION_DIAL, "tel:$nomor".toUri())) },
                    enabled = !dokterSesi && nomor != null, modifier = Modifier.weight(1f),
                ) { Icon(Icons.Default.Call, null); Text(" Telepon") }
                Button(
                    onClick = { videoCall(k.id) },
                    enabled = jaringan == Jaringan.KUAT && k.terkirim, modifier = Modifier.weight(1f),
                ) { Icon(Icons.Default.Videocam, null); Text(" Video call") }
            }
            if (jaringan != Jaringan.KUAT) Text("Video call hanya aktif saat sinyal kuat. Gunakan chat atau telepon.", color = Abu, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Bagian(judul: String, isi: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(judul.uppercase(), style = MaterialTheme.typography.labelMedium, color = Abu, fontWeight = FontWeight.Bold)
            isi()
        }
    }
}

/** L-08 Antrean kasus dokter spesialis, terurut prioritas. */
@Composable
fun LayarAntrean(vm: JangkauViewModel, bukaKasus: (Long) -> Unit, keluar: () -> Unit) {
    val dokter = (vm.sesi as? Sesi.Spesialis)?.dokter ?: return
    val antrean = rememberMuat(dokter.spesialis) { vm.dao.kasusSpesialis(dokter.spesialis) }
    val jaringan = rememberJaringan()
    Scaffold(topBar = {
        BarAtas("Antrean Kasus") {
            ChipJaringan(jaringan)
            IconButton(onClick = keluar) { Icon(Icons.AutoMirrored.Filled.Logout, "Keluar") }
        }
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("${dokter.nama} · ${dokter.spesialis}", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Status ketersediaan", color = Abu, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ketersediaan.SEMUA.forEach { s ->
                        FilterChip(selected = dokter.ketersediaan == s, onClick = { vm.ubahKetersediaan(s) }, label = { Text(s) })
                    }
                }
            }
            when (val m = antrean.value) {
                Muat.Memuat -> item { Kosong("Memuat…") }
                is Muat.Gagal -> item { Gagal(m.pesan, antrean.ulang) }
                is Muat.Ada -> {
                    val (menunggu, riwayat) = m.data.partition { it.kasus.status == StatusKasus.MENUNGGU }
                    if (menunggu.isEmpty()) item { Kosong("Tidak ada kasus yang menunggu.") }
                    items(menunggu, key = { it.kasus.id }) { k -> KartuKasus(k) { bukaKasus(k.kasus.id) } }
                    if (riwayat.isNotEmpty()) item { Text("Sudah dijawab", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
                    items(riwayat, key = { it.kasus.id }) { k -> KartuKasus(k) { bukaKasus(k.kasus.id) } }
                }
            }
        }
    }
}

/** L-09 Jawab kasus: diagnosis kerja, saran, keputusan rujuk. */
@Composable
fun LayarJawabKasus(vm: JangkauViewModel, id: Long, kembali: () -> Unit, selesai: () -> Unit) {
    var diagnosis by rememberSaveable { mutableStateOf("") }
    var saran by rememberSaveable { mutableStateOf("") }
    var rujuk by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = { BarAtas("Jawab Kasus", kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(diagnosis, { diagnosis = it }, label = { Text("Diagnosis kerja") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(saran, { saran = it }, label = { Text("Saran obat / tindakan / pemeriksaan") }, minLines = 4, modifier = Modifier.fillMaxWidth())
            Text("Keputusan", fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !rujuk, onClick = { rujuk = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Tangani di faskes") }
                SegmentedButton(selected = rujuk, onClick = { rujuk = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Rujuk ke RS") }
            }
            Button(
                onClick = { vm.jawabKasus(id, diagnosis.trim(), saran.trim(), if (rujuk) "Rujuk ke RS" else "Tangani di faskes", selesai) },
                enabled = diagnosis.isNotBlank() && saran.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Kirim jawaban") }
        }
    }
}
