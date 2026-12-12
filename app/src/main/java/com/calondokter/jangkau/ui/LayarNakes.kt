package com.calondokter.jangkau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.calondokter.jangkau.FASKES_DEMO
import com.calondokter.jangkau.JangkauViewModel
import com.calondokter.jangkau.PENYAKIT
import com.calondokter.jangkau.SPESIALIS
import com.calondokter.jangkau.data.Pasien
import com.calondokter.jangkau.data.nikValid
import com.calondokter.jangkau.data.nilaiPrioritas
import com.calondokter.jangkau.data.samarkanNik

private val Abu = Color(0xFF4A5370)

/** L-03 Beranda tenaga kesehatan: daftar kasus + cari pasien berdasarkan NIK/nama. */
@Composable
fun LayarBerandaNakes(
    vm: JangkauViewModel,
    bukaKasus: (Long) -> Unit,
    bukaPasien: (String) -> Unit,
    pasienBaru: (String) -> Unit,
    keluar: () -> Unit,
) {
    var cari by rememberSaveable { mutableStateOf("") }
    val kasus = rememberMuat(Unit) { vm.dao.kasusFaskes(FASKES_DEMO) }
    val hasil by remember(cari) { vm.dao.cariPasien(cari.trim()) }.collectAsState(initial = emptyList())
    val jaringan = rememberJaringan()
    Scaffold(
        topBar = {
            BarAtas(FASKES_DEMO) {
                ChipJaringan(jaringan)
                IconButton(onClick = keluar) { Icon(Icons.AutoMirrored.Filled.Logout, "Keluar") }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { pasienBaru("") },
                icon = { Icon(Icons.Default.PersonAdd, null) },
                text = { Text("Pasien baru") },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Masuk sebagai ${vm.namaPengguna}", color = Abu, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = cari, onValueChange = { cari = it },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    label = { Text("Cari pasien (NIK atau nama)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
            if (cari.isNotBlank()) {
                items(hasil, key = { it.nik }) { p ->
                    Card(
                        Modifier.fillMaxWidth().clickable { bukaPasien(p.nik) },
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${p.nama}, ${p.umur} th", fontWeight = FontWeight.Bold)
                            Text("NIK ${samarkanNik(p.nik)} · ${p.riwayatPenyakit.ifBlank { "tanpa riwayat penyakit" }}", color = Abu, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    if (hasil.isEmpty()) Kosong("Pasien tidak ditemukan.")
                    if (nikValid(cari.trim()) && hasil.none { it.nik == cari.trim() })
                        OutlinedButton(onClick = { pasienBaru(cari.trim()) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Daftarkan pasien dengan NIK ini")
                        }
                }
            } else {
                item { Text("Kasus terkirim", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
                when (val m = kasus.value) {
                    Muat.Memuat -> item { Kosong("Memuat…") }
                    is Muat.Gagal -> item { Gagal(m.pesan, kasus.ulang) }
                    is Muat.Ada -> if (m.data.isEmpty()) item { Kosong("Belum ada kasus. Cari atau daftarkan pasien untuk membuat kasus.") }
                        else items(m.data, key = { it.kasus.id }) { k -> KartuKasus(k) { bukaKasus(k.kasus.id) } }
                }
            }
        }
    }
}

/** L-04 Profil & riwayat pasien (tambah atau ubah). */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LayarPasien(
    vm: JangkauViewModel,
    nikAwal: String,
    kembali: () -> Unit,
    buatKasus: (String) -> Unit,
    bukaKasus: (Long) -> Unit,
) {
    var nik by rememberSaveable { mutableStateOf(nikAwal) }
    var nama by rememberSaveable { mutableStateOf("") }
    var umur by rememberSaveable { mutableStateOf("") }
    var jk by rememberSaveable { mutableStateOf("P") }
    var bb by rememberSaveable { mutableStateOf("") }
    var penyakit by rememberSaveable { mutableStateOf(setOf<String>()) }
    var obat by rememberSaveable { mutableStateOf("") }
    var alergi by rememberSaveable { mutableStateOf("") }
    var hamil by rememberSaveable { mutableStateOf(false) }
    var setuju by rememberSaveable { mutableStateOf(false) }
    var sudahAda by rememberSaveable { mutableStateOf(false) }
    var dimuat by rememberSaveable { mutableStateOf(false) }
    var galat by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(nikAwal) {
        if (dimuat || !nikValid(nikAwal)) return@LaunchedEffect
        vm.dao.pasien(nikAwal)?.let { p ->
            nama = p.nama; umur = p.umur.toString(); jk = p.jenisKelamin; bb = p.beratBadan?.toString() ?: ""
            penyakit = p.riwayatPenyakit.split(", ").filter { it.isNotBlank() }.toSet()
            obat = p.obatRutin; alergi = p.alergi; hamil = p.hamil; setuju = p.setujuBerbagiData; sudahAda = true
        }
        dimuat = true
    }
    val riwayatKasus by remember(nik) { vm.dao.kasusPasien(nik) }.collectAsState(initial = emptyList())

    fun simpan(lanjutKasus: Boolean) {
        galat = when {
            !nikValid(nik) -> "NIK harus 16 digit angka."
            nama.isBlank() -> "Nama wajib diisi."
            umur.toIntOrNull() == null -> "Umur wajib diisi dengan angka."
            !setuju -> "Pasien harus menyetujui datanya dibagikan ke dokter konsultan."
            else -> null
        }
        if (galat != null) return
        vm.cekDuplikatNik(nik, sudahAda) { duplikat ->
            if (duplikat) { galat = "NIK ini sudah terdaftar. Cari pasien lewat beranda."; return@cekDuplikatNik }
            vm.simpanPasien(
                Pasien(
                    nik, nama.trim(), umur.toInt(), jk, bb.replace(',', '.').toDoubleOrNull(),
                    penyakit.sorted().joinToString(", "), obat.trim(), alergi.trim(), jk == "P" && hamil, setuju, "", 0,
                )
            ) { sudahAda = true; if (lanjutKasus) buatKasus(nik) }
        }
    }

    Scaffold(topBar = { BarAtas(if (sudahAda) "Profil Pasien" else "Pasien Baru", kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = nik, onValueChange = { if (it.length <= 16 && it.all(Char::isDigit)) nik = it },
                label = { Text("NIK") }, enabled = !sudahAda, singleLine = true,
                supportingText = { Text("${nik.length}/16 digit") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(nama, { nama = it }, label = { Text("Nama lengkap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    umur, { if (it.length <= 3 && it.all(Char::isDigit)) umur = it }, label = { Text("Umur (th)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    bb, { bb = it }, label = { Text("Berat (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                )
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("P" to "Perempuan", "L" to "Laki-laki").forEachIndexed { i, (kode, label) ->
                    SegmentedButton(selected = jk == kode, onClick = { jk = kode }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            Text("Riwayat penyakit", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PENYAKIT.forEach { n ->
                    FilterChip(selected = n in penyakit, onClick = { penyakit = if (n in penyakit) penyakit - n else penyakit + n }, label = { Text(n) })
                }
            }
            OutlinedTextField(obat, { obat = it }, label = { Text("Obat yang sedang diminum") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(alergi, { alergi = it }, label = { Text("Alergi obat/makanan") }, modifier = Modifier.fillMaxWidth())
            if (jk == "P") CentangBaris("Sedang hamil", hamil) { hamil = it }
            CentangBaris("Pasien setuju datanya dikirim ke dokter konsultan", setuju) { setuju = it }
            galat?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = { simpan(true) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Simpan & buat kasus")
            }
            OutlinedButton(onClick = { simpan(false) }, modifier = Modifier.fillMaxWidth()) { Text("Simpan saja") }
            if (riwayatKasus.isNotEmpty()) {
                Text("Riwayat kasus", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                riwayatKasus.forEach { k -> KartuKasus(k) { bukaKasus(k.kasus.id) } }
            }
        }
    }
}

@Composable
fun CentangBaris(teks: String, nilai: Boolean, ubah: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { ubah(!nilai) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = nilai, onCheckedChange = ubah)
        Text(teks)
    }
}

/** L-05 Kasus baru dengan prioritas otomatis (CDSS). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarKasusBaru(vm: JangkauViewModel, nik: String, kembali: () -> Unit, terkirim: (Long) -> Unit) {
    val pasien by remember(nik) { vm.dao.pantauPasien(nik) }.collectAsState(initial = null)
    var keluhan by rememberSaveable { mutableStateOf("") }
    var sis by rememberSaveable { mutableStateOf("") }
    var dia by rememberSaveable { mutableStateOf("") }
    var suhu by rememberSaveable { mutableStateOf("") }
    var gula by rememberSaveable { mutableStateOf("") }
    var sesak by rememberSaveable { mutableStateOf(false) }
    var sadar by rememberSaveable { mutableStateOf(false) }
    var spesialis by rememberSaveable { mutableStateOf(SPESIALIS.first()) }
    var buka by remember { mutableStateOf(false) }
    var mengirim by remember { mutableStateOf(false) }
    val jaringan = rememberJaringan()
    val hasil = nilaiPrioritas(sis.toIntOrNull(), dia.toIntOrNull(), suhu.replace(',', '.').toDoubleOrNull(), gula.toIntOrNull(), sesak, sadar)

    Scaffold(topBar = { BarAtas("Kasus Baru", kembali) { ChipJaringan(jaringan) } }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            pasien?.let { p ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${p.nama}, ${p.umur} th", fontWeight = FontWeight.Bold)
                        Text("NIK ${samarkanNik(p.nik)} · ${p.riwayatPenyakit.ifBlank { "tanpa riwayat penyakit" }}", color = Abu, style = MaterialTheme.typography.bodySmall)
                        if (p.alergi.isNotBlank()) Text("Alergi: ${p.alergi}", color = Merah, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedTextField(keluhan, { keluhan = it }, label = { Text("Keluhan utama") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Text("Tanda vital", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AngkaField("Sistolik", sis, Modifier.weight(1f)) { sis = it }
                AngkaField("Diastolik", dia, Modifier.weight(1f)) { dia = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AngkaField("Suhu (°C)", suhu, Modifier.weight(1f), desimal = true) { suhu = it }
                AngkaField("Gula darah", gula, Modifier.weight(1f)) { gula = it }
            }
            CentangBaris("Sesak napas", sesak) { sesak = it }
            CentangBaris("Penurunan kesadaran", sadar) { sadar = it }
            ExposedDropdownMenuBox(expanded = buka, onExpandedChange = { buka = it }) {
                OutlinedTextField(
                    value = spesialis, onValueChange = {}, readOnly = true, label = { Text("Spesialis tujuan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(buka) },
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = buka, onDismissRequest = { buka = false }) {
                    SPESIALIS.forEach { s -> DropdownMenuItem(text = { Text(s) }, onClick = { spesialis = s; buka = false }) }
                }
            }
            Column(
                Modifier.fillMaxWidth().background(warnaPrioritas(hasil.prioritas.name).copy(alpha = 0.12f), RoundedCornerShape(12.dp)).padding(14.dp),
            ) {
                LabelPrioritas(hasil.prioritas.name)
                hasil.alasan.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Text("Prioritas dihitung otomatis dari aturan klinis.", color = Abu, style = MaterialTheme.typography.labelSmall)
            }
            Button(
                onClick = {
                    mengirim = true
                    vm.kirimKasus(nik, spesialis, keluhan.trim(), sis.toIntOrNull(), dia.toIntOrNull(), suhu.replace(',', '.').toDoubleOrNull(), gula.toIntOrNull(), sesak, sadar, { mengirim = false }, terkirim)
                },
                enabled = keluhan.isNotBlank() && pasien != null && !mengirim,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Kirim Kasus") }
        }
    }
}

@Composable
private fun AngkaField(label: String, nilai: String, modifier: Modifier, desimal: Boolean = false, ubah: (String) -> Unit) {
    OutlinedTextField(
        value = nilai,
        onValueChange = { v -> if (v.length <= 5 && v.all { it.isDigit() || (desimal && (it == ',' || it == '.')) }) ubah(v) },
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (desimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}
