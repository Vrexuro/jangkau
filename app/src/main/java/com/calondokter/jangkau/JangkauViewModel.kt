package com.calondokter.jangkau

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.calondokter.jangkau.data.JangkauDatabase
import com.calondokter.jangkau.data.Kasus
import com.calondokter.jangkau.data.Pasien
import com.calondokter.jangkau.data.Pesan
import com.calondokter.jangkau.data.StatusKasus
import com.calondokter.jangkau.data.nilaiPrioritas
import kotlinx.coroutines.launch

data class Petugas(val id: String, val nama: String, val profesi: String, val pin: String)
data class Dokter(val id: String, val nama: String, val spesialis: String, val telepon: String, val pin: String)

// shortcut: akun masih data contoh di kode; diganti Firebase Authentication pada periode berikutnya.
const val FASKES_DEMO = "Puskesmas Kalasan"
val PETUGAS = listOf(
    Petugas("P-01", "Bidan Rina", "Bidan", "1234"),
    Petugas("P-02", "dr. Sari", "Dokter umum", "1234"),
    Petugas("P-03", "Ners Budi", "Perawat", "1234"),
)
val DOKTER = listOf(
    Dokter("D-01", "dr. Andi, Sp.PD", "Penyakit Dalam", "081200000001", "1234"),
    Dokter("D-02", "dr. Maya, Sp.A", "Anak", "081200000002", "1234"),
    Dokter("D-03", "dr. Lina, Sp.OG", "Kandungan", "081200000003", "1234"),
    Dokter("D-04", "dr. Tono, Sp.KK", "Kulit dan Kelamin", "081200000004", "1234"),
)
val SPESIALIS = DOKTER.map { it.spesialis }
val PENYAKIT = listOf("Hipertensi", "Diabetes", "Asma", "Jantung", "Ginjal", "TBC", "Stroke")

sealed interface Sesi {
    data class Nakes(val petugas: Petugas) : Sesi
    data class Spesialis(val dokter: Dokter) : Sesi
}

enum class StatusDokter(val label: String) { TERSEDIA("Tersedia"), SIBUK("Sibuk"), TIDAK_BERTUGAS("Tidak bertugas") }

class JangkauViewModel(app: Application) : AndroidViewModel(app) {
    val dao = JangkauDatabase.get(app).dao()

    var sesi by mutableStateOf<Sesi?>(null)
        private set
    var statusDokter by mutableStateOf(StatusDokter.TERSEDIA)
    /** Pesan galat terakhir saat menyimpan; ditampilkan sebagai snackbar lalu dikosongkan. */
    var galat by mutableStateOf<String?>(null)

    private fun aman(gagal: () -> Unit = {}, blok: suspend () -> Unit) = viewModelScope.launch {
        try { blok() } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            galat = "Gagal menyimpan data: ${e.message ?: "kesalahan tidak diketahui"}"
            gagal()
        }
    }

    val namaPengguna get() = when (val s = sesi) {
        is Sesi.Nakes -> s.petugas.nama
        is Sesi.Spesialis -> s.dokter.nama
        null -> ""
    }

    fun masukNakes(p: Petugas, pin: String) = (p.pin == pin).also { if (it) sesi = Sesi.Nakes(p) }
    fun masukDokter(d: Dokter, pin: String) = (d.pin == pin).also { if (it) sesi = Sesi.Spesialis(d) }
    fun keluar() { sesi = null }

    fun simpanPasien(p: Pasien, selesai: () -> Unit) = aman {
        dao.simpanPasien(p.copy(diubahOleh = namaPengguna, diubahPada = System.currentTimeMillis()))
        selesai()
    }

    /** NIK baru tidak boleh sama dengan pasien yang sudah terdaftar. */
    fun cekDuplikatNik(nik: String, sudahAda: Boolean, lanjut: (Boolean) -> Unit) = aman {
        lanjut(!sudahAda && dao.pasien(nik) != null)
    }

    fun kirimKasus(
        nik: String, spesialis: String, keluhan: String, sistolik: Int?, diastolik: Int?,
        suhu: Double?, gula: Int?, sesak: Boolean, sadar: Boolean, gagal: () -> Unit, selesai: (Long) -> Unit,
    ) = aman(gagal) {
        val hasil = nilaiPrioritas(sistolik, diastolik, suhu, gula, sesak, sadar)
        val id = dao.tambahKasus(
            Kasus(
                nik = nik, petugas = namaPengguna, faskes = FASKES_DEMO, spesialis = spesialis,
                keluhan = keluhan, sistolik = sistolik, diastolik = diastolik, suhu = suhu,
                gulaDarah = gula, sesakNapas = sesak, penurunanKesadaran = sadar,
                prioritas = hasil.prioritas.name, alasanPrioritas = hasil.alasan.joinToString("; "),
            )
        )
        selesai(id)
    }

    fun jawabKasus(id: Long, diagnosis: String, saran: String, keputusan: String, selesai: () -> Unit) =
        aman {
            val k = dao.kasus(id) ?: return@aman
            dao.ubahKasus(
                k.copy(
                    status = StatusKasus.DIJAWAB, dokter = namaPengguna, diagnosis = diagnosis,
                    saran = saran, keputusan = keputusan, dijawabPada = System.currentTimeMillis(),
                )
            )
            selesai()
        }

    fun tandaiSelesai(id: Long) = aman {
        dao.kasus(id)?.let { dao.ubahKasus(it.copy(status = StatusKasus.SELESAI)) }
    }

    fun kirimPesan(kasusId: Long, isi: String) = aman {
        dao.kirimPesan(Pesan(kasusId = kasusId, pengirim = namaPengguna, isi = isi))
    }
}
