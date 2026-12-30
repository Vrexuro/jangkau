package com.calondokter.jangkau.data

import com.google.firebase.firestore.DocumentId

val JENIS_FASKES = listOf("Puskesmas", "Klinik", "Rumah sakit")
val PROFESI = listOf("Bidan", "Perawat", "Dokter umum")

/** Dokumen Firestore faskes/{uid}: akun bersama satu faskes, dipakai setelah disetujui admin RS pengampu. */
data class Faskes(
    @DocumentId val uid: String = "",
    val kode: String = "", // kode fasyankes
    val nama: String = "",
    val jenis: String = "",
    val telepon: String = "",
    val status: String = StatusAkun.MENUNGGU,
    val catatan: String = "",
    val diperiksaOleh: String? = null,
    val diperiksaPada: Long? = null,
)

/**
 * Dokumen faskes/{uid}/petugas/{id}. PIN hanya membedakan petugas di dalam satu akun faskes;
 * pengamannya adalah kata sandi akun faskes.
 */
data class Petugas(
    @DocumentId val id: String = "",
    val nama: String = "",
    val profesi: String = "",
    val pin: String = "",
)

fun periksaIsian(f: Faskes): String? = when {
    f.kode.isBlank() -> "Kode fasyankes belum diisi"
    f.nama.isBlank() -> "Nama faskes belum diisi"
    f.jenis.isBlank() -> "Jenis faskes belum dipilih"
    !teleponValid(f.telepon) -> SALAH_TELEPON
    else -> null
}

fun periksaIsian(p: Petugas): String? = when {
    p.nama.isBlank() -> "Nama petugas belum diisi"
    p.profesi.isBlank() -> "Profesi petugas belum dipilih"
    !pinValid(p.pin) -> SALAH_PIN
    else -> null
}
