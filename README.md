# Jangkau

Aplikasi Android untuk telekonsultasi antara tenaga kesehatan di faskes yang belum punya dokter spesialis (puskesmas, klinik, rumah sakit kecil) dan dokter spesialis di kota.

Proyek akhir mata kuliah Pengembangan Aplikasi Bergerak dan Pengembangan Aplikasi Informatika Medis, Informatika UII. Kelompok **Calon Doktor**:

| No | Nama | NIM |
|----|------|-----|
| 1 | Rifqi Dzakwan Nasution (ketua) | 24523061 |
| 2 | Zhilalul Furqan | 24523108 |
| 3 | Sajid Afif Muhammad | 24523271 |
| 4 | Muhammad Wahyu Ramadhani | 24523110 |
| 5 | M. Reza Pahlepi | 24523278 |

## Yang sudah bisa dipakai

- Faskes, dokter, dan admin masuk dengan email dan kata sandi (Firebase Authentication). Satu akun faskes dipakai bersama; petugas lalu memilih nama dan memasukkan PIN.
- Mencari pasien yang tersimpan di HP dengan nama, atau pasien dari faskes lain dengan NIK lengkap. Mendaftarkan pasien baru beserta riwayat, obat, alergi, dan persetujuan berbagi data.
- Membuat kasus. Prioritas (Darurat, Perlu segera, Biasa) dihitung dari tanda vital dengan aturan sederhana.
- Dokter spesialis melihat antrean sesuai spesialisasi, lalu menjawab dengan diagnosis, saran, dan keputusan rujukan.
- Dokter mendaftar dengan nomor STR dan SIP. Faskes mendaftar dengan kode fasyankes. Admin RS pengampu menyetujui, menolak, menonaktifkan, atau menambah akun keduanya. Hanya akun aktif yang bisa masuk.
- Melampirkan satu foto pada kasus, dari kamera atau galeri. Foto diperkecil dan data lokasinya dihapus.
- Dokter mengatur status ketersediaan, dan petugas melihatnya saat membuat kasus.
- Kasus, pasien, foto, chat, dan jawaban tersinkron antar HP. Tanpa sinyal, kiriman disimpan di HP dan dikirim saat aplikasi terbuka dan sinyal kembali.
- Chat per kasus, tombol telepon, penanda kekuatan sinyal, dan video call dua arah saat sinyal kuat.

Batasannya: panggilan hanya berdering saat aplikasi terbuka, dan video call bisa gagal di sebagian jaringan seluler karena belum memakai server TURN.

> Ambang prioritas di `Cdss.kt` masih aturan contoh dan belum divalidasi dokter. Jangan dipakai untuk pasien sungguhan.

## Menyiapkan Firebase

1. Simpan `google-services.json` di folder `app/`. Berkas ini tidak ada di repositori; minta ke ketua kelompok.
2. Di Firebase Console, aktifkan Authentication (Email/Password) dan Firestore.
3. Salin isi `firestore.rules` ke Firestore Database > Rules, lalu Publish.
4. Buat admin: tambah pengguna di Authentication, salin UID-nya, lalu buat dokumen Firestore di koleksi `admin` dengan Document ID sama dengan UID itu dan kolom `nama` (string).

Aturan keamanan bisa diuji di komputer sendiri (butuh Node.js dan Java 21):

```
cd uji-aturan
npm install
npm test
```

## Menjalankan

Buka folder ini di Android Studio, lalu jalankan konfigurasi `app` di emulator atau HP (minimal Android 7.0 / API 24).

Lewat terminal:

```
./gradlew assembleDebug testDebugUnitTest
```

## Teknologi

Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel, Room (KSP), Firebase Authentication, Cloud Firestore, WebRTC.
