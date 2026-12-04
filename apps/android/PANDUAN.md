# Panduan Pengembangan Ias Motion

Editor video Android native: ringan, offline, tanpa iklan dan pelacak. Target Android 10+, arm64-v8a.

## Struktur (satu modul Gradle, dipisah per paket)
| Paket | Isi | Aturan |
|---|---|---|
| `domain` | Model proyek dan operasi timeline | Kotlin murni, tanpa Android/Media3, wajib ada uji |
| `media` | Pemutar, pembaca video, ekspor, galeri | Satu-satunya tempat kerja Media3 non-UI |
| `ui` | Layar Compose dan ViewModel (MVVM) | Tidak berisi logika timeline |

## Aturan
- Tanpa FFmpeg atau pustaka besar pihak ketiga.
- Tanpa SDK iklan/analitik dan tanpa izin INTERNET.
- Pakai Photo Picker dan MediaStore (Scoped Storage).
- Efek video memakai GLSL melalui `GlEffect`, bukan AGSL (butuh Android 13).
- Frame video diolah di GPU, bukan disalin ke CPU.
- Kunci tanda tangan tidak pernah dimasukkan ke repo.

## Rencana
1. Selesai Tahap 1: teks lanjutan, latar blur.
2. Rust + UniFFI (ditunda sampai Tahap 1 selesai): timeline, undo/redo, waveform. Frame video tidak lewat UniFFI.
3. Ekspor di foreground service dengan notifikasi; WorkManager untuk tugas latar lain.
4. Keyframe dan lapisan.

Belum ada target terukur ukuran APK dan waktu ekspor.

## Rencana tambahan (belum dikerjakan)
- Menu FX: tab kategori (Dasar, Beats, Glitch, RGB, Blur, Rotasi, Split), kartu pratinjau, pilihan "Tanpa", tombol batal/terapkan semua/selesai. Per klip, GLSL buatan sendiri.
- Menu Filter: tab Filter dan Penyesuaian, kartu pratinjau, penggeser intensitas. Per klip.
- Tema: tetap gelap; aksen biru muda/teal selaras logo, aksen pendamping merah muda, disusun dengan teori warna dan kontras yang cukup.
- Timeline: pegangan potong di tepi klip dan menu aksi klip (duplikat, hapus), undo/redo.

## Rencana berikutnya (urutan disarankan)
1. Galeri di dalam aplikasi: tab Semua/Video/Foto, durasi, pilihan bernomor, bar pilihan + tombol Lanjut.
   - Izin: READ_MEDIA_VIDEO/IMAGES (Android 13+, tangani akses sebagian di 14), READ_EXTERNAL_STORAGE (10-12). Photo Picker tetap jadi cadangan bila ditolak.
   - Foto perlu dukungan klip gambar diam (durasi bisa diatur).
2. Simpan banyak proyek: daftar di bawah tombol Video Baru, simpan otomatis, buka/duplikat/hapus. Tangani file sumber yang hilang.
3. Teks dan musik di timeline: bisa digeser dan diubah panjangnya lewat pegangan, menu aksi (edit, duplikat, hapus, ganti), toolbar khusus.
   - Teks: gaya, huruf, ukuran, warna, animasi. Musik: volume, memudar, trim, pisah.
   - Perlu ubah model data: teks dan musik punya waktu mulai dan lama sendiri.

## Build dan uji
`gradle :app:testDebugUnitTest :app:assembleRelease` (Gradle 8.14.3, JDK 17).
