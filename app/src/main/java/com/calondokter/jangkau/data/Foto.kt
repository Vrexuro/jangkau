package com.calondokter.jangkau.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

private const val SISI_MAKS = 1280 // cukup untuk melihat luka atau ruam, tetap ringan saat sinyal lemah

private fun folderFoto(ctx: Context) = File(ctx.filesDir, "foto").apply { mkdirs() }
private fun folderKamera(ctx: Context) = File(ctx.cacheDir, "kamera").apply { mkdirs() }

/** Tempat aplikasi kamera menaruh hasil jepretan sebelum kasus dikirim. */
fun uriKamera(ctx: Context): Uri {
    hapusFotoSementara(ctx)
    return FileProvider.getUriForFile(ctx, "${ctx.packageName}.berkas", File(folderKamera(ctx), "${UUID.randomUUID()}.jpg"))
}

fun hapusFotoSementara(ctx: Context) { folderKamera(ctx).listFiles()?.forEach { it.delete() } }

/** Pembagi ukuran (pangkat dua) supaya foto besar tidak menghabiskan memori. */
fun pembagiUkuran(lebar: Int, tinggi: Int, maks: Int = SISI_MAKS): Int {
    var n = 1
    while (maxOf(lebar, tinggi) / (n * 2) >= maks) n *= 2
    return n
}

/** Membaca foto dari kamera atau galeri: diperkecil dan ditegakkan sesuai EXIF. */
fun muatFoto(ctx: Context, uri: Uri): Bitmap {
    fun buka() = ctx.contentResolver.openInputStream(uri) ?: throw IOException("Foto tidak bisa dibuka")
    val ukuran = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    buka().use { BitmapFactory.decodeStream(it, null, ukuran) }
    val opsi = BitmapFactory.Options().apply { inSampleSize = pembagiUkuran(ukuran.outWidth, ukuran.outHeight) }
    val asli = buka().use { BitmapFactory.decodeStream(it, null, opsi) } ?: throw IOException("Berkas bukan foto")
    val putar = buka().use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }
    val skala = minOf(1f, SISI_MAKS.toFloat() / maxOf(asli.width, asli.height))
    return Bitmap.createBitmap(asli, 0, 0, asli.width, asli.height, Matrix().apply { postScale(skala, skala); postRotate(putar) }, true)
}

fun berkasFoto(ctx: Context, nama: String) = File(folderFoto(ctx), nama)
fun hapusSemuaFoto(ctx: Context) { folderFoto(ctx).listFiles()?.forEach { it.delete() } }

/** Menyimpan foto ke penyimpanan pribadi aplikasi, tanpa EXIF (lokasi ikut terhapus). */
fun simpanFoto(ctx: Context, uri: Uri, nama: String) {
    val foto = muatFoto(ctx, uri)
    // Satu dokumen Firestore paling besar 1 MiB.
    val isi = listOf(75, 55, 35, 15).firstNotNullOfOrNull { mutu ->
        ByteArrayOutputStream().also { foto.compress(Bitmap.CompressFormat.JPEG, mutu, it) }.toByteArray().takeIf { it.size in 1..900_000 }
    } ?: throw IOException("Foto terlalu besar")
    berkasFoto(ctx, nama).writeBytes(isi)
}

fun bacaFoto(berkas: File): Bitmap = BitmapFactory.decodeFile(berkas.path) ?: throw IOException("Foto rusak")
