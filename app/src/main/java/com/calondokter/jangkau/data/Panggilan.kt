package com.calondokter.jangkau.data

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Dokumen Firestore panggilan/{kasusId}: hanya dipakai untuk mempertemukan dua HP, lalu dihapus.
 * Gambar dan suaranya tidak lewat Firestore.
 */
data class Panggilan(
    @DocumentId val kasusId: String = "",
    val nomor: Long = 0, // membedakan panggilan lama dan baru untuk kasus yang sama
    val faskesUid: String = "",
    val spesialis: String = "",
    val pemanggilUid: String = "",
    val pemanggil: String = "",
    val tawaran: String = "",
    val penjawabUid: String? = null,
    val jawaban: String? = null,
    @ServerTimestamp val dibuatPada: Date? = null,
)

private const val MASIH_BERDERING = 2 * 60_000L

/** Panggilan yang perlu berdering di HP milik akun [uid]. Sisa panggilan lama (misalnya HP pemanggil mati) dilewati. */
fun berdering(daftar: List<Panggilan>, uid: String, sekarang: Long): Panggilan? =
    daftar.firstOrNull { it.pemanggilUid != uid && it.jawaban == null && it.dibuatPada != null && sekarang - it.dibuatPada.time < MASIH_BERDERING }
