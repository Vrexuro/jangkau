package com.calondokter.jangkau.data

import android.content.Context
import com.calondokter.jangkau.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException

private const val BATAS_TUNGGU = 10_000L

/** Kalimat yang bisa dipahami pengguna untuk kesalahan Firebase. */
fun pesanGalat(e: Throwable): String = when (e) {
    is FirebaseAuthWeakPasswordException -> "Kata sandi terlalu lemah"
    is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> "Email atau kata sandi salah"
    is FirebaseAuthUserCollisionException -> "Email ini sudah terdaftar"
    is FirebaseTooManyRequestsException -> "Terlalu banyak percobaan. Coba lagi beberapa menit lagi"
    is FirebaseNetworkException -> "Tidak ada koneksi internet"
    is FirebaseFirestoreException -> when (e.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Server menolak: akun ini tidak punya izin"
        FirebaseFirestoreException.Code.UNAVAILABLE -> "Tidak ada koneksi internet"
        else -> e.message
    }
    else -> e.message
} ?: "Kesalahan tidak diketahui"

/**
 * Pintu ke Firebase. Tulisan ke Firestore tidak ditunggu: Firestore menyimpannya di HP
 * lalu mengirimnya sendiri saat ada sinyal, termasuk setelah aplikasi dibuka ulang.
 */
class Awan(private val ctx: Context, private val dao: JangkauDao) {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // Pendaftaran memakai koneksi terpisah supaya sesi yang sedang masuk (misalnya admin) tidak terganti.
    private val pendaftar = FirebaseApp.getApps(ctx).firstOrNull { it.name == "pendaftar" }
        ?: FirebaseApp.initializeApp(ctx, FirebaseApp.getInstance().options, "pendaftar")
    private val authPendaftar = FirebaseAuth.getInstance(pendaftar)
    private val dbPendaftar = FirebaseFirestore.getInstance(pendaftar)

    init {
        if (BuildConfig.SERVER_UJI.isNotEmpty() && !serverUjiDipasang) {
            serverUjiDipasang = true
            listOf(auth, authPendaftar).forEach { it.useEmulator(BuildConfig.SERVER_UJI, 9099) }
            listOf(db, dbPendaftar).forEach { it.useEmulator(BuildConfig.SERVER_UJI, 8080) }
        }
    }

    val uid get() = auth.currentUser?.uid

    suspend fun masuk(email: String, sandi: String) { auth.signInWithEmailAndPassword(email, sandi).await() }
    suspend fun lupaSandi(email: String) { auth.sendPasswordResetEmail(email).await() }
    fun keluar() = auth.signOut()

    private suspend fun profil(koleksi: String): DocumentSnapshot {
        val dok = db.collection(koleksi).document(uid ?: throw IOException("Belum masuk"))
        // Tanpa sinyal, pakai salinan yang tersimpan di HP.
        return withTimeoutOrNull(BATAS_TUNGGU) { dok.get().await() } ?: dok.get(Source.CACHE).await()
    }
    suspend fun dokterSaya(): Dokter? = profil("dokter").toObject<Dokter>()
    suspend fun faskesSaya(): Faskes? = profil("faskes").toObject<Faskes>()
    suspend fun namaAdmin(): String? = profil("admin").let { if (it.exists()) it.getString("nama") ?: "Admin" else null }

    fun pantauDokter(uid: String): Flow<Dokter?> = db.collection("dokter").document(uid).snapshots().map { it.toObject<Dokter>() }
    fun pantauFaskes(uid: String): Flow<Faskes?> = db.collection("faskes").document(uid).snapshots().map { it.toObject<Faskes>() }
    fun semuaDokter(): Flow<List<Dokter>> = db.collection("dokter").orderBy("nama").snapshots().map { it.toObjects<Dokter>() }
    fun semuaFaskes(): Flow<List<Faskes>> = db.collection("faskes").orderBy("nama").snapshots().map { it.toObjects<Faskes>() }
    fun dokterAktif(): Flow<List<Dokter>> =
        db.collection("dokter").whereEqualTo("status", StatusAkun.AKTIF).snapshots().map { it.toObjects<Dokter>() }
    fun petugas(faskesUid: String): Flow<List<Petugas>> =
        db.collection("faskes").document(faskesUid).collection("petugas").orderBy("nama").snapshots().map { it.toObjects<Petugas>() }

    /** Membuat akun login lalu dokumen profilnya. [olehAdmin]: profil ditulis dengan izin admin yang sedang masuk. */
    private suspend fun daftar(email: String, sandi: String, olehAdmin: Boolean, koleksi: String, profil: Any, petugas: Petugas?) {
        try {
            val akun = try { authPendaftar.createUserWithEmailAndPassword(email, sandi).await() } catch (e: FirebaseAuthUserCollisionException) {
                // Pendaftaran sebelumnya bisa terputus sebelum profil tersimpan; lanjutkan kalau kata sandinya cocok.
                try { authPendaftar.signInWithEmailAndPassword(email, sandi).await() } catch (_: FirebaseAuthInvalidCredentialsException) { throw e }
            }
            val tujuan = if (olehAdmin) db else dbPendaftar
            val dok = tujuan.collection(koleksi).document(akun.user!!.uid)
            if (dok.get(Source.SERVER).await().exists()) throw IOException("Email ini sudah terdaftar")
            tujuan.runBatch { b ->
                b.set(dok, profil)
                if (petugas != null) b.set(dok.collection("petugas").document(), petugas)
            }.await()
        } finally { authPendaftar.signOut() }
    }
    suspend fun daftarDokter(d: Dokter, email: String, sandi: String, olehAdmin: Boolean) = daftar(email, sandi, olehAdmin, "dokter", d, null)
    suspend fun daftarFaskes(f: Faskes, p: Petugas, email: String, sandi: String, olehAdmin: Boolean) = daftar(email, sandi, olehAdmin, "faskes", f, p)

    /** Ketersediaan sengaja tidak ikut ditulis: kolom itu milik dokter. */
    fun ubahDokter(d: Dokter): Task<Void> = db.collection("dokter").document(d.uid).set(
        d, SetOptions.mergeFields("nama", "spesialis", "nomorStr", "nomorSip", "telepon", "status", "catatan", "diperiksaOleh", "diperiksaPada"),
    )
    fun ubahFaskes(f: Faskes): Task<Void> = db.collection("faskes").document(f.uid).set(f)
    fun tambahPetugas(faskesUid: String, p: Petugas): Task<Void> =
        db.collection("faskes").document(faskesUid).collection("petugas").document().set(p)
    fun ubahKetersediaan(k: String): Task<Void> = db.collection("dokter").document(uid!!).update("ketersediaan", k)

    fun simpanPasien(p: Pasien): Task<Void> = db.collection("pasien").document(p.nik).set(p)

    /** Mengambil pasien dari server lalu menyimpannya di HP. Null kalau tidak terdaftar atau tidak ada sinyal. */
    suspend fun ambilPasien(nik: String): Pasien? =
        withTimeoutOrNull(5_000) { db.collection("pasien").document(nik).get().await().toObject<Pasien>() }?.also { dao.simpanPasien(it) }

    fun kirimKasus(k: Kasus, p: Pasien): Task<Void> = db.runBatch { b ->
        b.set(db.collection("kasus").document(k.id.toString()), k.copy().apply { pasien = p })
        if (k.foto != null) b.set(
            db.collection("foto").document(k.id.toString()),
            mapOf("faskesUid" to k.faskesUid, "spesialis" to k.spesialis, "isi" to Blob.fromBytes(berkasFoto(ctx, k.foto).readBytes())),
        )
    }
    fun ubahKasus(id: Long, perubahan: Map<String, Any?>): Task<Void> = db.collection("kasus").document(id.toString()).update(perubahan)
    fun kirimPesan(p: Pesan): Task<Void> =
        db.collection("kasus").document(p.kasusId.toString()).collection("pesan").document(p.id.toString()).set(p)

    /** Foto dari HP, atau diunduh dulu kalau belum ada. */
    suspend fun foto(kasusId: Long, nama: String): File = berkasFoto(ctx, nama).also { f ->
        if (f.exists()) return@also
        val isi = withTimeoutOrNull(30_000) { db.collection("foto").document(kasusId.toString()).get().await().getBlob("isi") }
            ?: throw IOException("Foto belum bisa diunduh")
        f.writeBytes(isi.toBytes())
    }

    suspend fun cerminKasusFaskes(uid: String) = cerminKasus(db.collection("kasus").whereEqualTo("faskesUid", uid))
    suspend fun cerminKasusSpesialis(s: String) = cerminKasus(db.collection("kasus").whereEqualTo("spesialis", s))

    /** Menyalin setiap perubahan kasus di server ke Room, selama coroutine pemanggil hidup. */
    private suspend fun cerminKasus(q: Query) = q.snapshots(MetadataChanges.INCLUDE).collect { s ->
        for (c in s.getDocumentChanges(MetadataChanges.INCLUDE)) {
            val id = c.document.id.toLongOrNull() ?: continue
            if (c.type == DocumentChange.Type.REMOVED) { dao.hapusKasus(id); continue }
            val k = c.document.toObject<Kasus>()
            // Pasien di dalam kasus adalah salinan saat kasus dikirim; jangan menimpa data yang lebih baru.
            k.pasien?.let { p -> if ((dao.pasien(p.nik)?.versi ?: -1) < p.versi) dao.simpanPasien(p) }
            dao.simpanKasus(k.copy(terkirim = !c.document.metadata.hasPendingWrites()))
        }
    }

    suspend fun cerminPesan(kasusId: Long) =
        db.collection("kasus").document(kasusId.toString()).collection("pesan").snapshots().collect { s ->
            s.documentChanges.filter { it.type != DocumentChange.Type.REMOVED }.forEach { dao.simpanPesan(it.document.toObject<Pesan>()) }
        }

    // ---- Video call. Memakai transaksi supaya gagal langsung saat tanpa sinyal, bukan berdering belakangan. ----

    private fun dokPanggilan(kasusId: String) = db.collection("panggilan").document(kasusId)

    suspend fun mulaiPanggilan(p: Panggilan) { dokPanggilan(p.kasusId).let { d -> db.runTransaction { it.set(d, p) }.await() } }

    suspend fun jawabPanggilan(p: Panggilan, jawaban: String) {
        val d = dokPanggilan(p.kasusId)
        val berhasil = db.runTransaction { t ->
            val kini = t.get(d).toObject<Panggilan>()
            (kini?.nomor == p.nomor && kini.jawaban == null).also { if (it) t.update(d, "jawaban", jawaban, "penjawabUid", uid) }
        }.await()
        if (!berhasil) throw IOException("Panggilan sudah berakhir atau dijawab orang lain")
    }

    fun akhiriPanggilan(p: Panggilan) {
        val d = dokPanggilan(p.kasusId)
        db.runTransaction { t -> if (t.get(d).getLong("nomor") == p.nomor) t.delete(d) }
    }

    fun pantauPanggilan(kasusId: String): Flow<Panggilan?> = dokPanggilan(kasusId).snapshots().map { it.toObject<Panggilan>() }
    fun panggilanFaskes(uid: String) = panggilan("faskesUid", uid)
    fun panggilanSpesialis(s: String) = panggilan("spesialis", s)
    private fun panggilan(kolom: String, nilai: String): Flow<List<Panggilan>> =
        db.collection("panggilan").whereEqualTo(kolom, nilai).snapshots().map { it.toObjects<Panggilan>() }

    private companion object { var serverUjiDipasang = false }
}
