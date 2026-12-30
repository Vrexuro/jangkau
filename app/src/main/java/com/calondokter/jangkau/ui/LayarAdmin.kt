package com.calondokter.jangkau.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.calondokter.jangkau.JangkauViewModel
import com.calondokter.jangkau.SPESIALIS
import com.calondokter.jangkau.Sesi
import com.calondokter.jangkau.data.Dokter
import com.calondokter.jangkau.data.Faskes
import com.calondokter.jangkau.data.JENIS_FASKES
import com.calondokter.jangkau.data.PROFESI
import com.calondokter.jangkau.data.Petugas
import com.calondokter.jangkau.data.StatusAkun
import kotlinx.coroutines.flow.map

private val Abu = Color(0xFF4A5370)

private fun warnaStatus(s: String) = when (s) {
    StatusAkun.AKTIF -> Hijau
    StatusAkun.MENUNGGU -> Kuning
    else -> Merah
}

private class BarisAkun(val judul: String, val sub: String, val rinci: String, val status: String, val rute: String)

/** L-10 Verifikasi akun: admin RS pengampu mengelola akun dokter spesialis dan faskes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayarVerifikasi(vm: JangkauViewModel, buka: (rute: String) -> Unit, keluar: () -> Unit) {
    var saring by rememberSaveable { mutableStateOf(StatusAkun.MENUNGGU) }
    var faskes by rememberSaveable { mutableStateOf(false) }
    val akun = rememberMuat(faskes) {
        if (faskes) vm.awan.semuaFaskes().map { l ->
            l.map { BarisAkun(it.nama, it.jenis, "Kode fasyankes ${it.kode}", it.status, "akun-faskes/${it.uid}") }
        } else vm.awan.semuaDokter().map { l ->
            l.map { BarisAkun(it.nama, it.spesialis, "STR ${it.nomorStr} · SIP ${it.nomorSip}", it.status, "akun/${it.uid}") }
        }
    }
    val semua = (akun.value as? Muat.Ada)?.data.orEmpty()
    Scaffold(
        topBar = {
            BarAtas("Verifikasi Akun") { IconButton(onClick = keluar) { Icon(Icons.AutoMirrored.Filled.Logout, "Keluar") } }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { buka(if (faskes) "akun-faskes/baru" else "akun/baru") },
                icon = { Icon(Icons.Default.Add, null) }, text = { Text(if (faskes) "Tambah faskes" else "Tambah dokter") },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(vm.namaPengguna, fontWeight = FontWeight.Bold)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    SegmentedButton(selected = !faskes, onClick = { faskes = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Dokter") }
                    SegmentedButton(selected = faskes, onClick = { faskes = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Faskes") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusAkun.SEMUA.forEach { s ->
                        FilterChip(selected = saring == s, onClick = { saring = s }, label = { Text("$s (${semua.count { it.status == s }})") })
                    }
                }
            }
            when (val m = akun.value) {
                Muat.Memuat -> item { Kosong("Memuat…") }
                is Muat.Gagal -> item { Gagal(m.pesan, akun.ulang) }
                is Muat.Ada -> {
                    val tampil = m.data.filter { it.status == saring }
                    if (tampil.isEmpty()) item { Kosong("Tidak ada akun dengan status ini.") }
                    else items(tampil, key = { it.rute }) { a -> KartuAkun(a) { buka(a.rute) } }
                }
            }
        }
    }
}

@Composable
private fun KartuAkun(a: BarisAkun, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(a.judul, Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(a.status, color = warnaStatus(a.status), style = MaterialTheme.typography.labelMedium)
            }
            Text(a.sub, style = MaterialTheme.typography.bodyMedium)
            Text(a.rinci, style = MaterialTheme.typography.bodySmall, color = Abu)
        }
    }
}

/** L-11 Akun dokter: formulir pendaftaran (uid null) dan pemeriksaan akun oleh admin. */
@Composable
fun LayarAkunDokter(vm: JangkauViewModel, uid: String?, kembali: () -> Unit, selesai: () -> Unit) {
    if (uid == null) {
        FormDokter(vm, null, kembali, selesai)
        return
    }
    MuatAkun("Akun Dokter", rememberMuat(uid) { vm.awan.pantauDokter(uid) }, kembali) { FormDokter(vm, it, kembali, selesai) }
}

/** L-12 Akun faskes: formulir pendaftaran (uid null) dan pemeriksaan oleh admin. */
@Composable
fun LayarAkunFaskes(vm: JangkauViewModel, uid: String?, kembali: () -> Unit, selesai: () -> Unit) {
    if (uid == null) {
        FormFaskes(vm, null, kembali, selesai)
        return
    }
    MuatAkun("Akun Faskes", rememberMuat(uid) { vm.awan.pantauFaskes(uid) }, kembali) { FormFaskes(vm, it, kembali, selesai) }
}

@Composable
private fun <T : Any> MuatAkun(judul: String, muat: MuatState<T?>, kembali: () -> Unit, isi: @Composable (T) -> Unit) {
    val m = muat.value
    val data = (m as? Muat.Ada)?.data
    if (data != null) return isi(data)
    Scaffold(topBar = { BarAtas(judul, kembali) }) { pad ->
        Column(Modifier.padding(pad)) {
            when (m) {
                Muat.Memuat -> Kosong("Memuat…")
                is Muat.Gagal -> Gagal(m.pesan, muat.ulang)
                is Muat.Ada -> Kosong("Akun tidak ditemukan.")
            }
        }
    }
}

@Composable
private fun FormDokter(vm: JangkauViewModel, lama: Dokter?, kembali: () -> Unit, selesai: () -> Unit) {
    val admin = vm.sesi is Sesi.Admin
    var nama by rememberSaveable { mutableStateOf(lama?.nama.orEmpty()) }
    var spesialis by rememberSaveable { mutableStateOf(lama?.spesialis.orEmpty()) }
    var str by rememberSaveable { mutableStateOf(lama?.nomorStr.orEmpty()) }
    var sip by rememberSaveable { mutableStateOf(lama?.nomorSip.orEmpty()) }
    var telepon by rememberSaveable { mutableStateOf(lama?.telepon.orEmpty()) }
    var email by rememberSaveable { mutableStateOf("") }
    var sandi by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    var catatan by rememberSaveable { mutableStateOf(lama?.catatan.orEmpty()) }
    var salah by rememberSaveable { mutableStateOf<String?>(null) }

    fun simpan(status: String) {
        sibuk = true
        salah = null
        vm.simpanDokter(
            (lama ?: Dokter()).copy(
                nama = nama.trim(), spesialis = spesialis, nomorStr = str.trim(), nomorSip = sip.trim(),
                telepon = telepon, status = status, catatan = if (status == StatusAkun.AKTIF) "" else catatan.trim(),
            ),
            email, sandi, { salah = it; sibuk = false }, selesai,
        )
    }

    Scaffold(topBar = { BarAtas(if (lama != null) "Akun Dokter" else if (admin) "Tambah Dokter" else "Daftar Akun Dokter", kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KepalaAkun(lama?.status, lama?.diperiksaOleh, lama?.diperiksaPada, admin, "STR dan SIP")
            Isian("Nama dan gelar", nama) { nama = it }
            PilihanTurun("Spesialisasi", spesialis, SPESIALIS) { spesialis = it }
            Isian("Nomor STR", str) { str = it }
            Isian("Nomor SIP", sip) { sip = it }
            Isian("Nomor telepon", telepon, KeyboardType.Phone) { v -> if (v.all(Char::isDigit)) telepon = v }
            if (lama == null) IsianLogin(email, { email = it }, sandi, { sandi = it })
            KakiAkun(lama?.status, admin, catatan, { catatan = it }, salah, sibuk, ::simpan)
        }
    }
}

@Composable
private fun FormFaskes(vm: JangkauViewModel, lama: Faskes?, kembali: () -> Unit, selesai: () -> Unit) {
    val admin = vm.sesi is Sesi.Admin
    var kode by rememberSaveable { mutableStateOf(lama?.kode.orEmpty()) }
    var nama by rememberSaveable { mutableStateOf(lama?.nama.orEmpty()) }
    var jenis by rememberSaveable { mutableStateOf(lama?.jenis.orEmpty()) }
    var telepon by rememberSaveable { mutableStateOf(lama?.telepon.orEmpty()) }
    var petugas by rememberSaveable { mutableStateOf("") }
    var profesi by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var sandi by remember { mutableStateOf("") }
    var sibuk by remember { mutableStateOf(false) }
    var catatan by rememberSaveable { mutableStateOf(lama?.catatan.orEmpty()) }
    var salah by rememberSaveable { mutableStateOf<String?>(null) }

    fun simpan(status: String) {
        sibuk = true
        salah = null
        vm.simpanFaskes(
            // Nama faskes tercatat di setiap kasus, jadi tidak diubah setelah terdaftar.
            (lama ?: Faskes()).copy(
                kode = kode.trim(), nama = nama.trim(), jenis = jenis, telepon = telepon, status = status,
                catatan = if (status == StatusAkun.AKTIF) "" else catatan.trim(),
            ),
            Petugas(nama = petugas.trim(), profesi = profesi, pin = pin), email, sandi, { salah = it; sibuk = false }, selesai,
        )
    }

    Scaffold(topBar = { BarAtas(if (lama != null) "Akun Faskes" else if (admin) "Tambah Faskes" else "Daftar Akun Faskes", kembali) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KepalaAkun(lama?.status, lama?.diperiksaOleh, lama?.diperiksaPada, admin, "kode fasyankes")
            Isian("Kode fasyankes", kode, aktif = lama == null) { kode = it }
            Isian("Nama faskes", nama, aktif = lama == null) { nama = it }
            PilihanTurun("Jenis faskes", jenis, JENIS_FASKES) { jenis = it }
            Isian("Nomor telepon", telepon, KeyboardType.Phone) { v -> if (v.all(Char::isDigit)) telepon = v }
            if (lama == null) {
                Text("Petugas pertama", fontWeight = FontWeight.Bold)
                Isian("Nama petugas", petugas) { petugas = it }
                PilihanTurun("Profesi", profesi, PROFESI) { profesi = it }
                IsianPin(pin) { pin = it }
                Text("Akun faskes", fontWeight = FontWeight.Bold)
                IsianLogin(email, { email = it }, sandi, { sandi = it })
            }
            KakiAkun(lama?.status, admin, catatan, { catatan = it }, salah, sibuk, ::simpan)
        }
    }
}

/** Status dan riwayat pemeriksaan, atau penjelasan untuk pendaftar. [status] null berarti akun baru. */
@Composable
private fun KepalaAkun(status: String?, oleh: String?, pada: Long?, admin: Boolean, yangDiperiksa: String) {
    if (status != null) {
        Text(status, color = warnaStatus(status), fontWeight = FontWeight.Bold)
        if (pada != null) Text("Diperiksa $oleh · ${waktu(pada)}", color = Abu, style = MaterialTheme.typography.bodySmall)
    } else if (!admin) {
        Text("Akun bisa dipakai setelah $yangDiperiksa diperiksa admin RS pengampu.", color = Abu, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Alasan, pesan kesalahan, dan tombol simpan sesuai status akun. */
@Composable
private fun KakiAkun(status: String?, admin: Boolean, catatan: String, ubahCatatan: (String) -> Unit, salah: String?, sibuk: Boolean, simpan: (String) -> Unit) {
    if (status != null) Isian("Alasan (wajib untuk menolak atau menonaktifkan)", catatan, ubah = ubahCatatan)
    salah?.let { Text(it, color = Merah, fontWeight = FontWeight.Bold) }
    val penuh = Modifier.fillMaxWidth().height(50.dp)
    if (status == null) {
        Button({ simpan(if (admin) StatusAkun.AKTIF else StatusAkun.MENUNGGU) }, penuh, enabled = !sibuk) { Text(if (admin) "Simpan dan aktifkan" else "Kirim pendaftaran") }
        return
    }
    Button({ simpan(StatusAkun.AKTIF) }, penuh, enabled = !sibuk) {
        Text(when (status) { StatusAkun.AKTIF -> "Simpan perubahan"; StatusAkun.MENUNGGU -> "Setujui"; else -> "Aktifkan kembali" })
    }
    val tutup = when (status) { StatusAkun.MENUNGGU -> StatusAkun.DITOLAK; StatusAkun.AKTIF -> StatusAkun.NONAKTIF; else -> return }
    OutlinedButton({ simpan(tutup) }, penuh, enabled = !sibuk && catatan.isNotBlank()) {
        Text(if (tutup == StatusAkun.DITOLAK) "Tolak" else "Nonaktifkan", color = if (catatan.isNotBlank()) Merah else Abu)
    }
}

@Composable
private fun IsianPin(pin: String, ubah: (String) -> Unit) =
    Isian("PIN (4 sampai 6 angka)", pin, KeyboardType.NumberPassword, PasswordVisualTransformation()) { v ->
        if (v.length <= 6 && v.all(Char::isDigit)) ubah(v)
    }

@Composable
private fun Isian(
    label: String, nilai: String, tipe: KeyboardType = KeyboardType.Text,
    tampilan: VisualTransformation = VisualTransformation.None, aktif: Boolean = true, ubah: (String) -> Unit,
) = OutlinedTextField(
    nilai, ubah, enabled = aktif, label = { Text(label) }, singleLine = true, visualTransformation = tampilan,
    keyboardOptions = KeyboardOptions(keyboardType = tipe), modifier = Modifier.fillMaxWidth(),
)

/** L-13 Menambah petugas ke akun faskes yang sedang masuk. */
@Composable
fun LayarTambahPetugas(vm: JangkauViewModel, kembali: () -> Unit) {
    var nama by rememberSaveable { mutableStateOf("") }
    var profesi by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var salah by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(topBar = { BarAtas("Tambah Petugas", kembali) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Isian("Nama petugas", nama) { nama = it }
            PilihanTurun("Profesi", profesi, PROFESI) { profesi = it }
            IsianPin(pin) { pin = it }
            salah?.let { Text(it, color = Merah, fontWeight = FontWeight.Bold) }
            Button({ vm.tambahPetugas(Petugas(nama = nama.trim(), profesi = profesi, pin = pin), { salah = it }, kembali) }, Modifier.fillMaxWidth().height(50.dp)) { Text("Simpan") }
        }
    }
}
