# Panduan Pengembangan Ias Motion

Editor video Android native: ringan, offline, tanpa iklan dan pelacak. Target Android 10+, arm64-v8a.

## Struktur (satu modul Gradle, dipisah per paket)
| Paket | Isi | Aturan |
|---|---|---|
| `domain` | Model proyek dan operasi timeline | Kotlin murni, tanpa Android/Media3, wajib ada uji |
| `data` | Format dan penyimpanan proyek | Perubahan format harus tetap membaca berkas lama |
| `media` | Pemutar, pembaca video, ekspor, galeri | Satu-satunya tempat kerja Media3 non-UI |
| `ui` | Layar Compose dan ViewModel (MVVM) | Tidak berisi logika timeline |

## Aturan
- Tanpa FFmpeg atau pustaka besar pihak ketiga.
- Tanpa SDK iklan/analitik dan tanpa izin INTERNET.
- Galeri memakai izin baca media; Photo Picker sebagai cadangan. Simpan lewat MediaStore (Scoped Storage).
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
1. Selesai: galeri di dalam aplikasi, klip foto, ikon aplikasi.
2. Selesai: banyak proyek dengan simpan otomatis (paket `data`, JSON berversi).
3. Timeline bebas (teks, musik, klip):
   - Teks dan musik/audio bisa ditambah sebanyak apa pun, tidak terikat jumlah video/foto; masing-masing punya waktu mulai dan lama sendiri, bisa digeser.
   - Klip video/foto, audio, dan teks: saat disentuh muncul pegangan kiri dan kanan untuk mengatur panjang.
   - Menyentuh hanya MEMILIH, tidak langsung mengganti teks atau lagu. Menambah lewat tombol tambah.
   - Tiap jenis punya toolbar dan pengaturan sendiri. Teks: ubah isi, huruf, ukuran, warna, gaya, animasi. Audio: volume, memudar, ganti, pisah, duplikat, hapus. Klip: potong, pisah, suara, bingkai, efek.
   - "Samakan semua" hanya menyalin pengaturan dari menu yang sedang dibuka (efek saja, teks saja, dan seterusnya).
   - Data: daftar teks dan daftar audio di Project; berkas proyek lama harus tetap terbaca.
   - Menu bawah mengikuti pilihan: tanpa pilihan = menu umum (berlaku untuk semua klip/proyek); pilih klip, teks, audio, atau jenis lain = menu khusus jenis itu. Sentuh area kosong atau tombol kembali untuk melepas pilihan.
   - Urutan: (a) Samakan semua per menu [selesai], (b) model data, teks bebas, dan menu bawah kontekstual [selesai di 0.9.0, belum diuji di perangkat], (c) beberapa audio [selesai di 0.10.0, belum diuji di perangkat], (d) pegangan panjang klip [selesai di 0.11.0, belum diuji di perangkat].

## Rencana kenyamanan edit (permintaan pengguna)
1. Menu alternatif: tahan objek di timeline (audio, teks, klip) memunculkan menu kecil di atasnya. Isi sedikit saja: Split, Duplikat, Hapus.
2. Pembatas pratinjau dan area edit bisa digeser naik/turun.
3. Zoom timeline dengan cubit dua jari (perbesar/perkecil skala waktu).
4. Manipulasi di pratinjau: sentuh untuk memilih objek, geser untuk memindahkan, cubit untuk mengubah ukuran. Teks lebih dulu; klip video/foto perlu data posisi dan skala baru (ikut dipakai saat ekspor).

5. Penggaris waktu di bawah tombol putar, selebar layar: garis kecil penanda detik dan pecahan detik, mengikuti zoom dan guliran timeline.
6. Magnet detik: saat garis putar mendekati detik bulat ketika digeser, posisinya tertarik ringan ke detik itu.
7. Tumpuk video dan foto (lapisan): posisi punya X, Y, dan Z (urutan depan-belakang). Bergantung pada nomor 4 untuk video/foto; perlu penggabungan lapisan di pratinjau dan ekspor.

Nomor 2 dan 3 selesai di 0.13.0 (belum diuji di perangkat).
Nomor 1, 5, dan 6 selesai di 0.14.0 (belum diuji di perangkat).
Magnet detik juga berlaku pada pegangan dan geseran klip, teks, audio sejak 0.14.1.
Nomor 4 untuk teks selesai di 0.15.0 (belum diuji di perangkat); video/foto belum.
Perbaikan kecil tertunda: penggaris waktu memantul/tertinggal saat timeline digeser (kosmetik); sebaiknya mengikuti guliran langsung.
0.16.0 (belum diuji di perangkat): thumbnail berukuran tetap, area per jenis berwarna tipis dan bisa digulir tegak, kolom ikon tambah + mata di kiri, geser item antar baris (baris atas tampil di depan), kunci, ganti klip/audio, tombol + di awal/sambungan/akhir.
0.17.0: tinggi area klip tetap, sembunyikan per objek (gambar dan suara), tampilan editor (zoom, pembatas, gulir) dipertahankan saat ke galeri.
Berikutnya: lapisan foto (area baru di timeline, X/Y/Z, ukuran, transparansi).
Undo/redo selesai di 0.12.0 (riwayat 50 langkah, tidak disimpan setelah proyek ditutup).

## Build dan uji
`gradle :app:testDebugUnitTest :app:assembleRelease` (Gradle 8.14.3, JDK 17).
