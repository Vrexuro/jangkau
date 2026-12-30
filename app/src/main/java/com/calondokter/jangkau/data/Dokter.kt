package com.calondokter.jangkau.data

import com.google.firebase.firestore.DocumentId

object StatusAkun {
    const val MENUNGGU = "Menunggu verifikasi"
    const val AKTIF = "Aktif"
    const val DITOLAK = "Ditolak"
    const val NONAKTIF = "Nonaktif"
    val SEMUA = listOf(MENUNGGU, AKTIF, DITOLAK, NONAKTIF)
}

object Ketersediaan {
    const val TERSEDIA = "Tersedia"
    const val SIBUK = "Sibuk"
    const val TIDAK_BERTUGAS = "Tidak bertugas"
    val SEMUA = listOf(TERSEDIA, SIBUK, TIDAK_BERTUGAS)
}

/** Dokumen Firestore dokter/{uid}. Baru bisa dipakai setelah STR dan SIP diperiksa admin RS pengampu. */
data class Dokter(
    @DocumentId val uid: String = "",
    val nama: String = "",
    val spesialis: String = "",
    val nomorStr: String = "",
    val nomorSip: String = "",
    val telepon: String = "",
    val status: String = StatusAkun.MENUNGGU,
    val catatan: String = "",
    val diperiksaOleh: String? = null,
    val diperiksaPada: Long? = null,
    val ketersediaan: String = Ketersediaan.TERSEDIA,
)

const val SALAH_TELEPON = "Nomor telepon harus 9 sampai 15 angka"
const val SALAH_PIN = "PIN harus 4 sampai 6 angka"
fun teleponValid(t: String) = t.length in 9..15 && t.all(Char::isDigit)
fun pinValid(p: String) = p.length in 4..6 && p.all(Char::isDigit)

/** Pesan kesalahan isian akun, atau null kalau sudah benar. */
fun periksaIsian(d: Dokter): String? = when {
    d.nama.isBlank() -> "Nama belum diisi"
    d.spesialis.isBlank() -> "Spesialisasi belum dipilih"
    d.nomorStr.isBlank() -> "Nomor STR belum diisi"
    d.nomorSip.isBlank() -> "Nomor SIP belum diisi"
    !teleponValid(d.telepon) -> SALAH_TELEPON
    else -> null
}

fun periksaLogin(email: String, sandi: String): String? = when {
    !email.matches(Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) -> "Alamat email belum benar"
    sandi.length < 8 -> "Kata sandi minimal 8 karakter"
    else -> null
}

/** Alasan akun belum bisa dipakai, atau null kalau aktif. */
fun alasanBelumAktif(status: String, catatan: String): String? = when (status) {
    StatusAkun.AKTIF -> null
    StatusAkun.MENUNGGU -> "Akun masih menunggu verifikasi admin RS pengampu"
    else -> "Akun ${status.lowercase()}" + if (catatan.isBlank()) "" else ": $catatan"
}
