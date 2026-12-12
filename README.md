# Jangkau

Aplikasi Android untuk telekonsultasi antara tenaga kesehatan di faskes yang belum punya dokter spesialis (puskesmas, klinik, rumah sakit kecil) dan dokter spesialis di kota.

Proyek akhir mata kuliah Pengembangan Aplikasi Bergerak dan Pengembangan Aplikasi Informatika Medis, Informatika UII. Kelompok **Calon Dokter**:

| No | Nama | NIM |
|----|------|-----|
| 1 | Rifqi Dzakwan Nasution (ketua) | 24523061 |
| 2 | Zhilalul Furqan | 24523108 |
| 3 | Sajid Afif Muhammad | 24523271 |
| 4 | Muhammad Wahyu Ramadhani | 24523110 |
| 5 | M. Reza Pahlepi | 24523278 |

## Yang sudah bisa dipakai

- Petugas faskes masuk dengan memilih nama dan memasukkan PIN.
- Mencari pasien dengan NIK atau nama, mendaftarkan pasien baru beserta riwayat, obat, alergi, dan persetujuan berbagi data.
- Membuat kasus. Prioritas (Darurat, Perlu segera, Biasa) dihitung dari tanda vital dengan aturan sederhana.
- Dokter spesialis melihat antrean sesuai spesialisasi, lalu menjawab dengan diagnosis, saran, dan keputusan rujukan.
- Chat per kasus, tombol telepon, dan penanda kekuatan sinyal. Video call baru aktif saat sinyal kuat dan belum tersambung ke layanan video.

Data masih disimpan di perangkat (Room). Akun masih data contoh di kode dengan PIN `1234`. Sinkronisasi server, verifikasi akun oleh admin, dan video call menyusul.

> Ambang prioritas di `Cdss.kt` masih aturan contoh dan belum divalidasi dokter. Jangan dipakai untuk pasien sungguhan.

## Menjalankan

Buka folder ini di Android Studio, lalu jalankan konfigurasi `app` di emulator atau HP (minimal Android 7.0 / API 24).

Lewat terminal:

```
./gradlew assembleDebug testDebugUnitTest
```

## Teknologi

Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel, Room (KSP).
