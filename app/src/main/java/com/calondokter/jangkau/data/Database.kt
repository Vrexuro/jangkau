package com.calondokter.jangkau.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.firebase.firestore.Exclude
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pasien")
data class Pasien(
    @PrimaryKey val nik: String = "",
    val nama: String = "",
    val umur: Int = 0,
    val jenisKelamin: String = "P",
    val beratBadan: Double? = null,
    val riwayatPenyakit: String = "", // dipisah koma
    val obatRutin: String = "",
    val alergi: String = "",
    val hamil: Boolean = false,
    val setujuBerbagiData: Boolean = false,
    val diubahOleh: String = "",
    val diubahPada: Long = 0,
    val versi: Int = 0, // naik satu setiap perubahan; server menolak versi yang ketinggalan
)

object StatusKasus {
    const val MENUNGGU = "Menunggu jawaban"
    const val DIJAWAB = "Dijawab"
    const val SELESAI = "Selesai"
}

@Entity(tableName = "kasus")
data class Kasus(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nik: String = "",
    val petugas: String = "",
    val faskes: String = "",
    val spesialis: String = "",
    val keluhan: String = "",
    val sistolik: Int? = null,
    val diastolik: Int? = null,
    val suhu: Double? = null,
    val gulaDarah: Int? = null,
    val sesakNapas: Boolean = false,
    val penurunanKesadaran: Boolean = false,
    val prioritas: String = Prioritas.BIASA.name,
    val alasanPrioritas: String = "",
    val status: String = StatusKasus.MENUNGGU,
    val dibuatPada: Long = System.currentTimeMillis(),
    val dokter: String? = null,
    val diagnosis: String? = null,
    val saran: String? = null,
    val keputusan: String? = null,
    val dijawabPada: Long? = null,
    val foto: String? = null, // nama berkas di penyimpanan aplikasi
    val faskesUid: String = "",
    @get:Exclude val terkirim: Boolean = true, // false = masih menunggu sinyal
) {
    /** Salinan pasien yang ikut dikirim, supaya dokter tidak perlu akses ke data pasien lain. */
    @Ignore var pasien: Pasien? = null
}

@Entity(tableName = "pesan")
data class Pesan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kasusId: Long = 0,
    val pengirim: String = "",
    val isi: String = "",
    val waktu: Long = System.currentTimeMillis(),
    val pengirimUid: String = "",
)

data class KasusPasien(@Embedded val kasus: Kasus, val namaPasien: String, val umurPasien: Int)

private const val URUT_PRIORITAS =
    "CASE k.prioritas WHEN 'DARURAT' THEN 0 WHEN 'SEGERA' THEN 1 ELSE 2 END"

@Dao
interface JangkauDao {
    @Upsert suspend fun simpanPasien(p: Pasien)
    @Query("SELECT * FROM pasien WHERE nik = :nik") suspend fun pasien(nik: String): Pasien?
    @Query("SELECT * FROM pasien WHERE nik = :nik") fun pantauPasien(nik: String): Flow<Pasien?>
    @Query("SELECT * FROM pasien WHERE nik LIKE :q || '%' OR nama LIKE '%' || :q || '%' ORDER BY nama LIMIT 30")
    fun cariPasien(q: String): Flow<List<Pasien>>

    @Upsert suspend fun simpanKasus(k: Kasus)
    @Query("DELETE FROM kasus WHERE id = :id") suspend fun hapusKasus(id: Long)
    @Query("SELECT * FROM kasus WHERE id = :id") suspend fun kasus(id: Long): Kasus?
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.id = :id")
    fun pantauKasus(id: Long): Flow<KasusPasien?>
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.faskesUid = :uid ORDER BY k.dibuatPada DESC")
    fun kasusFaskes(uid: String): Flow<List<KasusPasien>>
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.nik = :nik ORDER BY k.dibuatPada DESC")
    fun kasusPasien(nik: String): Flow<List<KasusPasien>>
    /** Yang menunggu lebih dulu menurut prioritas, lalu riwayat dari yang terbaru. */
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.spesialis = :spesialis ORDER BY k.status != '${StatusKasus.MENUNGGU}', CASE WHEN k.status = '${StatusKasus.MENUNGGU}' THEN $URUT_PRIORITAS END, CASE WHEN k.status = '${StatusKasus.MENUNGGU}' THEN k.dibuatPada ELSE -k.dibuatPada END")
    fun kasusSpesialis(spesialis: String): Flow<List<KasusPasien>>

    @Upsert suspend fun simpanPesan(p: Pesan)
    @Query("SELECT * FROM pesan WHERE kasusId = :kasusId ORDER BY waktu") fun pesan(kasusId: Long): Flow<List<Pesan>>
}

/** Versi 2 menambah foto dan kolom untuk sinkronisasi; data yang sudah ada tetap disimpan. */
private val MIGRASI_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pasien` ADD COLUMN `versi` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `kasus` ADD COLUMN `foto` TEXT")
        db.execSQL("ALTER TABLE `kasus` ADD COLUMN `faskesUid` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `kasus` ADD COLUMN `terkirim` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `pesan` ADD COLUMN `pengirimUid` TEXT NOT NULL DEFAULT ''")
    }
}

/** Salinan data di HP supaya aplikasi tetap jalan tanpa sinyal. Akun disimpan di Firestore, lihat [Awan]. */
@Database(entities = [Pasien::class, Kasus::class, Pesan::class], version = 2, exportSchema = false)
abstract class JangkauDatabase : RoomDatabase() {
    abstract fun dao(): JangkauDao

    companion object {
        @Volatile private var instance: JangkauDatabase? = null
        fun get(context: Context): JangkauDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, JangkauDatabase::class.java, "jangkau.db")
                .addMigrations(MIGRASI_1_2).build().also { instance = it }
        }
    }
}
