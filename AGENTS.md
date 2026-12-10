# Petunjuk untuk semua asisten AI (Claude, Freebuff, dan lainnya)

Baca berkas ini sampai habis sebelum mengubah apa pun.
Bahasa komunikasi dengan pemilik proyek: **Bahasa Indonesia, profesional**.

## Ruang lingkup
- Proyek yang dikerjakan: **Ias Motion**, editor video Android di `apps/android/`.
- Branch utama proyek ini: **`opencut-android`**.
- Repo ini hanya berisi aplikasi Android, CI, dan dokumen. Jangan menambah kembali sisa OpenCut (web, desktop, api, Rust/`crates`, moon/proto/bun).
- Jangan sentuh branch `main`.
- Yang boleh diubah di luar `apps/android/`: `.github/workflows/android.yml`, `AGENTS.md`, `CLAUDE.md`, `README.md`, `.gitignore`.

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

## Alur kerja (satu AI dalam satu waktu)
1. `git fetch` lalu `git switch opencut-android && git pull`.
2. Baca `CATATAN.md`. Bila ada branch tugas yang belum digabung, tanyakan pemilik dulu.
3. Claude bekerja di satu branch tetap **`claude/ujicoba`** (jangan membuat branch `claude/...` baru; keputusan pemilik 2026-12-10). Fitur baru dicoba di sini dan digabung ke `opencut-android` hanya setelah pemilik menyatakan aman. Freebuff memakai `freebuff/<tugas>`.
4. Kerjakan **satu tugas kecil**. Jangan merapikan atau menulis ulang kode di luar tugas.
5. Tambah atau perbarui unit test. Jangan menghapus atau melemahkan test agar lulus.
6. Push. GitHub Actions "Android arm64" harus **hijau**.
7. Perbarui `CATATAN.md` (dan `PANDUAN.md` bila perilaku berubah) di branch yang sama.
8. Pemilik memasang APK dari branch itu dan mengujinya.
9. Gabungkan ke `opencut-android` **hanya setelah pemilik menyatakan aman**.

Dilarang: `push --force`, `rebase` pada branch yang sudah di-push, menghapus branch tanpa izin.

## Kolaborasi Multi-AI
- Satu AI bekerja dalam satu waktu; jangan menyentuh branch tugas milik AI lain.
- Peran: **pemilik** = pemutus akhir dan penguji APK; **Claude** = keputusan arsitektur (jawab maksimal 10 baris); **Freebuff** = implementasi, build/test, verifikasi, dan push ke branch tugas.
- Serah terima lewat `apps/android/CATATAN.md`: yang diubah, status Actions, yang belum diuji, sisa pekerjaan.
- Keputusan yang belum diputuskan pemilik (mis. lokasi inti Rust) dicatat di laporan, bukan diputuskan sendiri.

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
