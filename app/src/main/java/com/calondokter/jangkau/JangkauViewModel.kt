package com.calondokter.jangkau

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.calondokter.jangkau.data.Awan
import com.calondokter.jangkau.data.Dokter
import com.calondokter.jangkau.data.Faskes
import com.calondokter.jangkau.data.JangkauDatabase
import com.calondokter.jangkau.data.Kasus
import com.calondokter.jangkau.data.Panggilan
import com.calondokter.jangkau.data.Pasien
import com.calondokter.jangkau.data.Pesan
import com.calondokter.jangkau.data.Petugas
import com.calondokter.jangkau.data.StatusAkun
import com.calondokter.jangkau.data.StatusKasus
import com.calondokter.jangkau.data.alasanBelumAktif
import com.calondokter.jangkau.data.berdering
import com.calondokter.jangkau.data.hapusFotoSementara
import com.calondokter.jangkau.data.hapusSemuaFoto
import com.calondokter.jangkau.data.nilaiPrioritas
import com.calondokter.jangkau.data.periksaIsian
import com.calondokter.jangkau.data.periksaLogin
import com.calondokter.jangkau.data.pesanGalat
import com.calondokter.jangkau.data.simpanFoto
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

val SPESIALIS = listOf("Penyakit Dalam", "Anak", "Kandungan", "Kulit dan Kelamin", "Jantung", "Saraf", "Paru", "Bedah", "Mata", "THT", "Jiwa")
val PENYAKIT = listOf("Hipertensi", "Diabetes", "Asma", "Jantung", "Ginjal", "TBC", "Stroke")

enum class Peran { FASKES, DOKTER, ADMIN }

sealed interface Sesi {
    data class Nakes(val petugas: Petugas, val faskes: Faskes) : Sesi
    data class Spesialis(val dokter: Dokter) : Sesi
    data class Admin(val nama: String) : Sesi
}

/** Nomor acak, karena kasus dan pesan bisa dibuat di banyak HP yang sedang tanpa sinyal. */
private fun nomorBaru() = Random.nextLong(1, Long.MAX_VALUE)

class JangkauViewModel(app: Application) : AndroidViewModel(app) {
    private val basisData = JangkauDatabase.get(app)
    val dao = basisData.dao()
    val awan = Awan(app, dao)

    var sesi by mutableStateOf<Sesi?>(null)
        private set
    /** Akun faskes yang sudah masuk; petugasnya memilih nama dan PIN setelah ini. */
    var faskes by mutableStateOf<Faskes?>(null)
        private set
    /** Pesan terakhir (berhasil atau gagal); ditampilkan sebagai snackbar lalu dikosongkan. */
    var info by mutableStateOf<String?>(null)
    /** Seperti [info], tetapi harus ditutup sendiri oleh pengguna. */
    var peringatan by mutableStateOf<String?>(null)
    /** Panggilan video yang sedang berdering untuk akun ini. */
    var panggilanMasuk by mutableStateOf<Panggilan?>(null)
        private set
    var video by mutableStateOf<SesiVideo?>(null)
        private set
    private var diterima: Panggilan? = null
    private var sinkron: Job? = null

    private fun aman(gagal: () -> Unit = {}, blok: suspend () -> Unit) = viewModelScope.launch {
        try { blok() } catch (e: Exception) {
            if (e is CancellationException) throw e
            info = pesanGalat(e)
            gagal()
        }
    }

    /** Kiriman yang ditolak server harus terlihat; tanpa sinyal, Firestore mencoba lagi sendiri. */
    private fun Task<Void>.laporkan(apa: String) = addOnFailureListener { info = "$apa: ${pesanGalat(it)}" }

    val namaPengguna get() = when (val s = sesi) {
        is Sesi.Nakes -> s.petugas.nama
        is Sesi.Spesialis -> s.dokter.nama
        is Sesi.Admin -> s.nama
        null -> ""
    }

    // ---- Masuk dan keluar ----

    /** Membuka akun yang sedang masuk sebagai [peran]. Mengembalikan alasan gagal, atau null. */
    private suspend fun bukaAkun(peran: Peran): String? {
        when (peran) {
            Peran.FASKES -> {
                val f = awan.faskesSaya() ?: return "Akun ini bukan akun faskes"
                alasanBelumAktif(f.status, f.catatan)?.let { return it }
                faskes = f
                mulaiSinkron({ awan.cerminKasusFaskes(f.uid) }, awan.panggilanFaskes(f.uid)) {
                    awan.pantauFaskes(f.uid).collect { it?.let { b -> if (b.status == StatusAkun.AKTIF) faskes = b else akunDitutup(b.status, b.catatan) } }
                }
            }
            Peran.DOKTER -> {
                val d = awan.dokterSaya() ?: return "Akun ini bukan akun dokter"
                alasanBelumAktif(d.status, d.catatan)?.let { return it }
                sesi = Sesi.Spesialis(d)
                mulaiSinkron({ awan.cerminKasusSpesialis(d.spesialis) }, awan.panggilanSpesialis(d.spesialis)) {
                    awan.pantauDokter(d.uid).collect { it?.let { b -> if (b.status == StatusAkun.AKTIF) sesi = Sesi.Spesialis(b) else akunDitutup(b.status, b.catatan) } }
                }
            }
            Peran.ADMIN -> sesi = Sesi.Admin(awan.namaAdmin() ?: return "Akun ini bukan akun admin")
        }
        return null
    }

    private fun mulaiSinkron(kasus: suspend () -> Unit, panggilan: Flow<List<Panggilan>>, akun: suspend () -> Unit) {
        sinkron?.cancel()
        sinkron = viewModelScope.launch {
            launch { coba { kasus() } }
            launch { coba { akun() } }
            launch { coba { panggilan.collect { panggilanMasuk = berdering(it, awan.uid.orEmpty(), System.currentTimeMillis()) } } }
        }
    }

    private suspend fun coba(blok: suspend () -> Unit) {
        try { blok() } catch (e: Exception) {
            if (e is CancellationException) throw e
            info = "Sinkronisasi berhenti: ${pesanGalat(e)}"
        }
    }

    private fun akunDitutup(status: String, catatan: String) {
        info = alasanBelumAktif(status, catatan)
        keluarAkun()
    }

    /** Melewati formulir kalau akun dengan peran ini masih masuk di HP ini. */
    fun lanjutkan(peran: Peran, hasil: (Boolean) -> Unit) = viewModelScope.launch {
        hasil(awan.uid != null && try { bukaAkun(peran) == null } catch (e: Exception) { if (e is CancellationException) throw e; false })
    }

    fun masuk(peran: Peran, email: String, sandi: String, hasil: (String?) -> Unit) = viewModelScope.launch {
        hasil(
            try {
                val sebelumnya = awan.uid
                awan.masuk(email.trim(), sandi)
                if (sebelumnya != null && sebelumnya != awan.uid) bersihkan()
                bukaAkun(peran)?.also { awan.keluar() }
            } catch (e: Exception) { if (e is CancellationException) throw e; pesanGalat(e) }
        )
    }

    fun lupaSandi(email: String) = aman {
        awan.lupaSandi(email.trim())
        info = "Kalau email ini terdaftar, tautan untuk mengganti kata sandi sudah dikirim"
    }

    fun masukPetugas(p: Petugas, pin: String): String? {
        if (p.pin != pin) return "PIN salah"
        sesi = Sesi.Nakes(p, faskes ?: return "Akun faskes belum masuk")
        return null
    }

    /** Ganti petugas; akun faskes tetap masuk. */
    fun gantiPetugas() { sesi = null }

    /** Keluar dari akun. Data pasien di HP dihapus; kiriman yang tertunda tetap disimpan Firestore untuk akun ini. */
    fun keluarAkun() {
        sinkron?.cancel()
        video?.tutup()
        panggilanMasuk = null
        sesi = null
        faskes = null
        awan.keluar()
        aman { bersihkan() }
    }

    private suspend fun bersihkan() = withContext(Dispatchers.IO) {
        basisData.clearAllTables()
        hapusSemuaFoto(getApplication())
        hapusFotoSementara(getApplication())
    }

    // ---- Akun ----

    private suspend fun tunggu(t: Task<Void>) {
        if (withTimeoutOrNull(10_000) { t.await(); true } == null) info = "Belum ada sinyal. Perubahan dikirim otomatis nanti."
    }

    /** Akun baru ([Dokter.uid] kosong) didaftarkan dengan [email] dan [sandi]; selain itu diubah oleh admin. */
    fun simpanDokter(d: Dokter, email: String, sandi: String, tolak: (String) -> Unit, selesai: () -> Unit) = aman({ tolak(info.orEmpty()) }) {
        val admin = sesi is Sesi.Admin
        val salah = periksaIsian(d) ?: (if (d.uid.isEmpty()) periksaLogin(email.trim(), sandi) else null)
            ?: if (admin && d.status == StatusAkun.AKTIF && awan.semuaDokter().first().any { it.uid != d.uid && it.status == StatusAkun.AKTIF && it.nomorStr == d.nomorStr })
                "Nomor STR ini sudah dipakai akun lain yang aktif" else null
        if (salah != null) return@aman tolak(salah)
        val isi = if (admin) d.copy(diperiksaOleh = namaPengguna, diperiksaPada = System.currentTimeMillis()) else d
        info = null
        if (d.uid.isEmpty()) awan.daftarDokter(isi, email.trim(), sandi, admin) else tunggu(awan.ubahDokter(isi))
        kabari(admin, d.nama, d.status)
        selesai()
    }

    fun simpanFaskes(f: Faskes, petugas: Petugas, email: String, sandi: String, tolak: (String) -> Unit, selesai: () -> Unit) = aman({ tolak(info.orEmpty()) }) {
        val admin = sesi is Sesi.Admin
        val baru = f.uid.isEmpty()
        val salah = periksaIsian(f) ?: (if (baru) periksaIsian(petugas) ?: periksaLogin(email.trim(), sandi) else null)
            ?: if (admin && f.status == StatusAkun.AKTIF && awan.semuaFaskes().first().any { it.uid != f.uid && it.status == StatusAkun.AKTIF && it.kode == f.kode })
                "Kode fasyankes ini sudah dipakai akun lain yang aktif" else null
        if (salah != null) return@aman tolak(salah)
        val isi = if (admin) f.copy(diperiksaOleh = namaPengguna, diperiksaPada = System.currentTimeMillis()) else f
        info = null
        if (baru) awan.daftarFaskes(isi, petugas, email.trim(), sandi, admin) else tunggu(awan.ubahFaskes(isi))
        kabari(admin, f.nama, f.status)
        selesai()
    }

    private fun kabari(admin: Boolean, nama: String, status: String) {
        if (info == null) info = if (admin) "Akun $nama: ${status.lowercase()}" else "Pendaftaran terkirim. Tunggu verifikasi admin RS pengampu."
    }

    fun tambahPetugas(p: Petugas, tolak: (String) -> Unit, selesai: () -> Unit) {
        val salah = periksaIsian(p)
        if (salah != null) return tolak(salah)
        awan.tambahPetugas(faskes?.uid ?: return, p).laporkan("Petugas gagal ditambahkan")
        info = "${p.nama} ditambahkan"
        selesai()
    }

    fun ubahKetersediaan(k: String) { awan.ubahKetersediaan(k).laporkan("Status gagal diubah") }

    // ---- Pasien ----

    fun simpanPasien(p: Pasien, selesai: (Pasien) -> Unit) = aman {
        val baru = p.copy(diubahOleh = namaPengguna, diubahPada = System.currentTimeMillis(), versi = p.versi + 1)
        dao.simpanPasien(baru)
        awan.simpanPasien(baru).addOnFailureListener {
            aman {
                awan.ambilPasien(p.nik)
                peringatan = "Perubahan data ${p.nama} tidak tersimpan karena sudah lebih dulu diubah di tempat lain. Data terbaru sudah dimuat. Periksa lagi, lalu ulangi perubahan Anda kalau masih perlu."
            }
        }
        selesai(baru)
    }

    /** Data terbaru dari server kalau ada sinyal, selain itu dari HP. */
    suspend fun muatPasien(nik: String): Pasien? {
        try { awan.ambilPasien(nik) } catch (e: Exception) { if (e is CancellationException) throw e } // tanpa sinyal
        return dao.pasien(nik)
    }

    // ---- Kasus ----

    fun kirimKasus(
        nik: String, spesialis: String, keluhan: String, sistolik: Int?, diastolik: Int?,
        suhu: Double?, gula: Int?, sesak: Boolean, sadar: Boolean, foto: Uri?, gagal: () -> Unit, selesai: (Long) -> Unit,
    ) = aman(gagal) {
        val hasil = nilaiPrioritas(sistolik, diastolik, suhu, gula, sesak, sadar)
        val app = getApplication<Application>()
        val f = (sesi as Sesi.Nakes).faskes
        val pasien = dao.pasien(nik) ?: throw IllegalStateException("Pasien tidak ditemukan")
        val id = nomorBaru()
        if (foto != null) withContext(Dispatchers.IO) { simpanFoto(app, foto, "$id.jpg"); hapusFotoSementara(app) }
        val kasus = Kasus(
            id = id, nik = nik, petugas = namaPengguna, faskes = f.nama, faskesUid = f.uid, spesialis = spesialis,
            keluhan = keluhan, sistolik = sistolik, diastolik = diastolik, suhu = suhu,
            gulaDarah = gula, sesakNapas = sesak, penurunanKesadaran = sadar,
            prioritas = hasil.prioritas.name, alasanPrioritas = hasil.alasan.joinToString("; "),
            foto = if (foto != null) "$id.jpg" else null, terkirim = false,
        )
        dao.simpanKasus(kasus)
        withContext(Dispatchers.IO) { awan.kirimKasus(kasus, pasien) }.laporkan("Kasus gagal dikirim")
        selesai(id)
    }

    fun jawabKasus(id: Long, diagnosis: String, saran: String, keputusan: String, selesai: () -> Unit) {
        awan.ubahKasus(
            id,
            mapOf(
                "status" to StatusKasus.DIJAWAB, "dokter" to namaPengguna, "diagnosis" to diagnosis,
                "saran" to saran, "keputusan" to keputusan, "dijawabPada" to System.currentTimeMillis(),
            ),
        ).laporkan("Jawaban gagal dikirim")
        selesai()
    }

    fun tandaiSelesai(id: Long) { awan.ubahKasus(id, mapOf("status" to StatusKasus.SELESAI)).laporkan("Status gagal diubah") }

    // ---- Video call ----

    /** Menghentikan dering. [terima]: jawab panggilan ini begitu layar video terbuka. */
    fun tanggapiPanggilan(terima: Boolean) {
        diterima = panggilanMasuk.takeIf { terima }
        panggilanMasuk = null
    }

    fun mulaiVideo(kasusId: Long, gagal: () -> Unit) = aman({ akhiriVideo(); gagal() }) {
        val p = diterima
        diterima = null
        val kasus = dao.kasus(kasusId) ?: throw IllegalStateException("Kasus tidak ditemukan")
        if (video != null) return@aman
        val v = SesiVideo(getApplication(), awan, viewModelScope)
        video = v
        if (p != null) v.jawab(p) else v.panggil(kasus, namaPengguna)
    }

    fun akhiriVideo() {
        diterima = null
        video?.tutup()
        video = null
    }

    override fun onCleared() { video?.tutup() }

    fun kirimPesan(kasusId: Long, isi: String) = aman {
        val p = Pesan(nomorBaru(), kasusId, namaPengguna, isi, pengirimUid = awan.uid.orEmpty())
        dao.simpanPesan(p)
        awan.kirimPesan(p).laporkan("Pesan gagal dikirim")
    }
}
