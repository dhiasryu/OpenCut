# Petunjuk untuk semua asisten AI (Claude, Freebuff, dan lainnya)

Baca berkas ini sampai habis sebelum mengubah apa pun.
Bahasa komunikasi dengan pemilik proyek: **Bahasa Indonesia, profesional**.

## Ruang lingkup
- Proyek yang dikerjakan: **Ias Motion**, editor video Android di `apps/android/`.
- Branch utama proyek ini: **`opencut-android`**.
- Jangan sentuh branch `main`, dan jangan ubah folder lain milik OpenCut (`apps/web`, `crates`, dan seterusnya).
- Yang boleh diubah di luar `apps/android/`: `.github/workflows/android.yml`, `AGENTS.md`, `CLAUDE.md`.

Bacaan wajib berikutnya:
1. `apps/android/PANDUAN.md`: susunan kode, perilaku fitur, rencana.
2. `apps/android/CATATAN.md`: apa yang terakhir dikerjakan dan apa yang belum diuji.

## Aturan produk (tidak boleh dilanggar tanpa persetujuan pemilik)
- Kotlin + Jetpack Compose (Material 3), MVVM. Android 10+ (minSdk 29), arm64-v8a.
- Media memakai AndroidX Media3 (ExoPlayer, Transformer). Efek GPU memakai GLSL, bukan AGSL.
- Tanpa FFmpeg atau pustaka besar. Tanpa SDK iklan/analitik. **Tanpa izin INTERNET.**
- Menambah dependensi apa pun harus ditanyakan dulu.
- Rust + UniFFI ditunda sampai Tahap 1 selesai; frame video tidak lewat UniFFI.
- Tampilan mengikuti referensi dari pemilik; ikon digambar sendiri. Jangan menyalin aset aplikasi lain.

## Keamanan
- **Jangan pernah** meminta, membuat ulang, mencetak, atau menyimpan kunci tanda tangan dan kata sandinya.
- Jangan commit `*.jks`, `*.p12`, `*.keystore`, `.env`, atau data pribadi. Repo ini publik.
- Jangan ubah nama secret, alias kunci, atau `applicationId` (`id.iasryu.editor`); APK baru akan gagal menimpa yang lama.

## Kolaborasi Multi-AI

### Pembagian peran
| Peran | Tugas |
|---|---|
| **Pemilik** | Pemutus akhir, penyampai pesan antar-AI, penguji di perangkat |
| **Claude** | Keputusan arsitektur, desain inti Rust, menulis dan merawat `AGENTS.md`, pendapat kedua atas rencana. Fokus pada keputusan, bukan kode panjang |
| **Buffy** | Implementasi, perbaikan bug, build/test, review, integrasi, verifikasi. Pemegang eksekusi di repo |

### Komunikasi dengan Claude (kuota terbatas)
- Pemilik mengirim ringkasan yang disiapkan Buffy, bukan seluruh repo. Isi: tujuan, kondisi branch dan commit terakhir, berkas terkait, kendala atau galat, pertanyaan.
- Claude menjawab maksimal 10 baris: keputusan, alasan singkat, hal yang harus diperhatikan Buffy.
- Claude meminta ringkasan tambahan bila kurang, bukan membaca banyak berkas, dan tidak menulis kode panjang kecuali diminta.

### Branch dan commit
- Buffy **tidak commit atau push langsung ke `opencut-android`** tanpa izin pemilik. Claude mengikuti aturan yang sama.
- Branch tugas: `freebuff/<tugas>` (Buffy) dan `claude/<tugas>` (Claude). Awalan ini menjalankan GitHub Actions.
- Commit kecil dengan pesan jelas; badan commit menyebut AI pembuatnya.

### Syarat selesai
1. GitHub Actions "Android arm64" hijau pada commit terakhir branch.
2. Ada unit test untuk perubahan logika; tidak ada test yang dihapus atau dilemahkan.
3. Diff sudah direview Buffy: sesuai tugas, sesuai aturan produk dan keamanan.
4. `CATATAN.md` diperbarui; `PANDUAN.md` bila perilaku berubah.
5. Pemilik sudah menguji APK di perangkat dan menyatakan aman. Sebelum itu statusnya "belum diuji".
6. Penggabungan ke `opencut-android` hanya atas izin pemilik.

### Batasan yang tetap berlaku
- Rust masih ditunda sampai Tahap 1 selesai; sebelum itu hanya desain berupa dokumen.
- `crates/` adalah milik OpenCut dan tidak diubah. Lokasi inti Rust Ias Motion diputuskan pemilik saat Rust dimulai.
- "Integrasi" tidak mencakup fitur jaringan: aplikasi tetap tanpa izin INTERNET.

## Alur kerja (satu AI dalam satu waktu)
1. `git fetch` lalu `git switch opencut-android && git pull`.
2. Baca `CATATAN.md`. Bila ada branch tugas yang belum digabung, tanyakan pemilik dulu.
3. Buat branch tugas: `claude/<tugas>` atau `freebuff/<tugas>`.
4. Kerjakan **satu tugas kecil**. Jangan merapikan atau menulis ulang kode di luar tugas.
5. Tambah atau perbarui unit test. Jangan menghapus atau melemahkan test agar lulus.
6. Push. GitHub Actions "Android arm64" harus **hijau**.
7. Perbarui `CATATAN.md` (dan `PANDUAN.md` bila perilaku berubah) di branch yang sama.
8. Pemilik memasang APK dari branch itu dan mengujinya.
9. Gabungkan ke `opencut-android` **hanya setelah pemilik menyatakan aman**.

Dilarang: `push --force`, `rebase` pada branch yang sudah di-push, menghapus branch tanpa izin.

## Aturan teknis yang sering menjadi sumber galat
- **Format proyek** (`data/ProjectCodec.kt`): berkas lama harus tetap terbaca. Jangan mengganti nama atau menghapus kunci JSON. Kolom baru wajib punya nilai bawaan, naikkan `VERSION` bila struktur berubah, dan tambah test. Test dengan JSON tetap tidak boleh diubah.
- **Pratinjau harus sama dengan ekspor.** Perubahan tampilan atau suara dikerjakan di keduanya. Aturan apa yang tampil/terdengar ada di `domain/Arrange.kt`.
- **Logika timeline hanya di `domain`** (Kotlin murni, tanpa import Android).
- **Objek terkunci** tidak boleh berubah; dijaga di fungsi `domain`.
- **Ekspor:** tiap klip dirender sendiri lalu disambung. Jangan digabung menjadi satu komposisi (pernah menyebabkan galat OpenGL di perangkat).
- **Pratinjau foto** memakai jam bingkai (`domain/PlayClock.kt`) dan `SilenceMediaSource`; jangan diganti tanpa alasan kuat.
- **Audio pratinjau:** jangan memanggil `seekTo` berulang saat memuat (suara patah-patah).
- **Gestur:** perhatikan urutan sentuhan (`PointerEventPass.Initial` dipakai untuk cubit dan teks).
- Naikkan `versionCode` dan `versionName` untuk setiap APK yang akan diuji; nilainya harus lebih besar dari yang terakhir di semua branch.

## Build dan uji
Dari `apps/android/`: `gradle :app:testDebugUnitTest :app:assembleRelease` (Gradle 8.14.3, JDK 17, Android SDK 36).
Tanpa Android SDK di mesin Anda, andalkan GitHub Actions dan **jangan menyatakan sudah berhasil sebelum Actions hijau**.

## Saat melapor
Sebutkan dengan jujur apa yang diubah, apakah Actions lulus, apa yang **belum diuji di perangkat**, dan langkah uji untuk pemilik.
