package com.calondokter.jangkau.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pasien")
data class Pasien(
    @PrimaryKey val nik: String,
    val nama: String,
    val umur: Int,
    val jenisKelamin: String,
    val beratBadan: Double?,
    val riwayatPenyakit: String, // dipisah koma
    val obatRutin: String,
    val alergi: String,
    val hamil: Boolean,
    val setujuBerbagiData: Boolean,
    val diubahOleh: String,
    val diubahPada: Long,
)

object StatusKasus {
    const val MENUNGGU = "Menunggu jawaban"
    const val DIJAWAB = "Dijawab"
    const val SELESAI = "Selesai"
}

@Entity(tableName = "kasus")
data class Kasus(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nik: String,
    val petugas: String,
    val faskes: String,
    val spesialis: String,
    val keluhan: String,
    val sistolik: Int?,
    val diastolik: Int?,
    val suhu: Double?,
    val gulaDarah: Int?,
    val sesakNapas: Boolean,
    val penurunanKesadaran: Boolean,
    val prioritas: String,
    val alasanPrioritas: String,
    val status: String = StatusKasus.MENUNGGU,
    val dibuatPada: Long = System.currentTimeMillis(),
    val dokter: String? = null,
    val diagnosis: String? = null,
    val saran: String? = null,
    val keputusan: String? = null,
    val dijawabPada: Long? = null,
)

@Entity(tableName = "pesan")
data class Pesan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kasusId: Long,
    val pengirim: String,
    val isi: String,
    val waktu: Long = System.currentTimeMillis(),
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

    @Insert suspend fun tambahKasus(k: Kasus): Long
    @Update suspend fun ubahKasus(k: Kasus)
    @Query("SELECT * FROM kasus WHERE id = :id") suspend fun kasus(id: Long): Kasus?
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.id = :id")
    fun pantauKasus(id: Long): Flow<KasusPasien?>
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.faskes = :faskes ORDER BY k.dibuatPada DESC")
    fun kasusFaskes(faskes: String): Flow<List<KasusPasien>>
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.nik = :nik ORDER BY k.dibuatPada DESC")
    fun kasusPasien(nik: String): Flow<List<KasusPasien>>
    @Query("SELECT k.*, p.nama AS namaPasien, p.umur AS umurPasien FROM kasus k JOIN pasien p ON p.nik = k.nik WHERE k.spesialis = :spesialis AND k.status = '${StatusKasus.MENUNGGU}' ORDER BY $URUT_PRIORITAS, k.dibuatPada")
    fun antrean(spesialis: String): Flow<List<KasusPasien>>

    @Insert suspend fun kirimPesan(p: Pesan)
    @Query("SELECT * FROM pesan WHERE kasusId = :kasusId ORDER BY waktu") fun pesan(kasusId: Long): Flow<List<Pesan>>
}

@Database(entities = [Pasien::class, Kasus::class, Pesan::class], version = 1, exportSchema = false)
abstract class JangkauDatabase : RoomDatabase() {
    abstract fun dao(): JangkauDao

    companion object {
        @Volatile private var instance: JangkauDatabase? = null
        fun get(context: Context): JangkauDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, JangkauDatabase::class.java, "jangkau.db").build().also { instance = it }
        }
    }
}
