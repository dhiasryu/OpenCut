# Panduan Pengembangan Ias Motion

Editor video Android native: ringan, offline, tanpa iklan dan pelacak. Dipakai untuk konten ilustrasi (speedpaint, tren). Aturan kerja ada di `/AGENTS.md`.

## Susunan kode (`app/src/main/java/id/iasryu/editor/`)
| Paket | Isi | Aturan |
|---|---|---|
| `domain` | Model dan operasi timeline: `Project` (klip, latar), `Background`, `TextItem`, `AudioItem`, `Arrange` (baris, kunci, visibilitas, sisip/ganti), `History`, `Transition`, `PlayClock`, `Ruler` | Kotlin murni, wajib diuji |
| `data` | `ProjectCodec` (JSON berversi), `ProjectStore` | Berkas lama tetap terbaca |
| `media` | Pemutar, audio pratinjau, ekspor, efek, galeri, pembaca berkas | Media3 non-UI hanya di sini |
| `ui` | Layar Compose dan ViewModel: `editor`, `export`, `gallery`, `home`, `splash` | Tanpa logika timeline |

Berkas editor: `EditorViewModel` (keadaan), `Timeline` + `TimelineExtras` + `ItemTracks` (area edit), `TimeRuler`, `Magnet`, `Toolbar` + `ToolPanel` + `QuickMenu` + `FontPicker` (menu), `Preview` + `TextLayer` + `ImageLayer` + `VideoLayer` + `LayerGestures` (pratinjau), `media/ImageEffects` (foto dan video pada ekspor). Tidak ada klip video utama; pratinjau tidak memakai pemutar video (waktu dari `domain/PlayClock`).

## Perilaku yang disepakati pemilik
- Menu bawah mengikuti pilihan: tanpa pilihan = pengaturan latar kanvas; pilih teks, foto, video, atau audio = menu khusus objek itu.
- Menyentuh hanya memilih, tidak langsung mengganti isi.
- Semua isi adalah objek bebas di kanvas: teks, foto, video, dan audio. Jumlah, waktu, dan lamanya tidak terikat apa pun.
- Area edit adalah satu ruang baris untuk semua objek (teks, foto, video, audio). Satu objek menempati satu baris; objek berikutnya otomatis turun ke baris baru walau rentang waktunya tidak bertumpuk.
- Tiap objek tampil sebagai bar berwarna sesuai jenisnya, dengan isi objek di dalamnya: isi teks, nama audio, dan potongan gambar (thumbnail) untuk foto/video. Kolom kiri berisi satu baris ikon mata + ikon jenis per objek.
- Di bawah baris objek hanya ada baris latar (warna dan gambar) yang tidak bisa dipindah. Tidak ada baris klip, tombol tambah klip, atau efek sambungan.
- Panjang video mengikuti objek (teks, foto, video) yang paling belakang, atau panjang kanvas (`Project.lengthMs`), dengan panjang awal `CANVAS_MIN_MS` untuk proyek baru. Memanjangkan pegangan kanan teks atau foto otomatis memanjangkan video. Audio tidak memanjangkan video.
- Latar kanvas ikut ke hasil ekspor: `media/BackgroundFrames` melukis warna dan gambar latar seukuran bingkai, lalu menyimpannya sebagai PNG yang menjadi satu-satunya media acuan ekspor sepanjang video (`media/VideoExporter`). Foto, video, dan teks digambar sebagai lapisan di atasnya, jadi hasil ekspor sama dengan pratinjau. Video MP4 (H.264) tidak menyimpan kanal alfa.
- Proyek baru dibuat dari dialog yang memuat rasio, resolusi (kustom dengan kunci rasio), frame rate, dan latar (transparan atau warna), lalu langsung membuka editor kosong; video, foto, teks, dan audio ditambahkan lewat tombol + di dalam editor (pemilih bawaan sistem, tanpa izin galeri).
- Baris atas tampil paling depan.
- Tombol + di awal, sambungan, dan akhir klip.
- Menu tahan: Split, Ganti/Edit, Kunci, Duplikat, Hapus.
- Magnet detik pada garis edit, pegangan, dan geseran item.
- Teks bisa dipilih, digeser, dan dicubit di pratinjau. Panel Edit Teks berisi kolom isi teks selebar layar, lalu pengaturan pendukung: huruf, gaya (tebal, miring, garis bawah), warna teks, garis tepi (tebal + warna), dan bayangan (radius + warna).
- Huruf dipilih lewat satu tombol panjang yang membuka menu huruf (`ui/editor/FontPicker.kt`): kelompok **Import** (huruf yang ditambahkan pemilik, selalu di paling atas), huruf bawaan aplikasi (Sans, Serif, Mono, Cursive), lalu huruf lain dari penyimpanan ponsel (`media/Fonts.kt`, folder font sistem serta huruf .ttf/.otf/.ttc yang ditambahkan pemilik dan disalin ke `files/fonts`). Tombol Import juga menerima arsip **.zip**: semua huruf di dalamnya diekstrak (maksimal 40 huruf, 6 MB per huruf, 32 MB total) lalu masuk ke kelompok Import. Tombol **Import** ada di samping tombol tutup pada kepala menu, bukan di bawah daftar, sehingga tidak perlu menggulir. Huruf terpilih dipakai pratinjau dan ekspor; berkas yang hilang atau gagal dimuat kembali ke huruf bawaan. Impor menolak huruf kembar: isi berkas dibandingkan lewat sidik SHA-256 dengan huruf yang sudah ada, termasuk kembar di dalam satu arsip, dan menu menampilkan keterangan "Huruf itu sudah ada di koleksi". Huruf di kelompok Import dihapus dengan menekan lama barisnya lalu memilih **Hapus**; berkasnya di `files/fonts` ikut terhapus dan teks yang sedang memakai huruf itu kembali ke huruf bawaan.
- Foto adalah lapisan bebas di atas video: baris sendiri di area edit bersama (bisa dipindah barisnya), waktu tidak terikat klip, titik tengah (X/Y), ukuran, transparansi, bentuk potong, dan urutan depan-belakang lewat baris (baris atas paling depan). Foto dipilih lewat pemilih bawaan sistem, digeser dan dicubit langsung di pratinjau, dan ikut diekspor.
- Foto bisa dipotong (Split) seperti teks dan audio: satu area menjadi dua di posisi garis putar, pengaturan tampilan ikut ke kedua bagian.
- Video overlay adalah lapisan video bisu di atas video utama: baris sendiri di area edit bersama, waktu bebas, titik tengah (X/Y), ukuran, transparansi, putaran, offset mulai di berkas, split, duplikat, kunci, sembunyi, dan urutan depan-belakang lewat baris. Dipilih lewat pemilih bawaan sistem, digeser dan dicubit di pratinjau, dan ikut diekspor (bisu).
- Foto bisa dibentuk (masker): Kotak, Sudut bulat (18% sisi terpendek), atau Lingkaran. Hanya bagian dalam bentuk yang tampil; pratinjau dan ekspor memakai jari-jari yang sama dari `domain` (`photoCornerRadius`).
- Proyek yang berkas sumbernya tidak terbaca lagi: bila hanya sebagian, ditawari membuka salinan tanpa berkas itu; bila seluruhnya, pemilik memilih ulang berkas (urut timeline) dan susunan/potongan/teks/audio tetap.
- Tampilan editor (zoom, pembatas, gulir) bertahan sampai proyek lain dibuka atau aplikasi ditutup.

## Bahasa bentuk tombol dan menu
Menu bar bawah dan menu Tambah (+) adalah acuan bentuk untuk semua menu berikutnya. Nilai bakunya ada di `ui/editor/MenuTheme.kt`; layar baru memakai konstanta dan komponen itu, bukan angka sendiri.
- Tinggi tombol menu 62 dp (`MenuButtonHeight`), sudut 14 dp (`MenuCorner`), latar `SurfaceSoft` (#2A2A32), garis tepi 1 dp (#3A3A42), ikon 26 dp, label 11 sp satu baris.
- Tombol aktif memakai warna utama: latar warna utama 22% + garis warna utama; tombol mati berlatar sama dengan label #66666E.
- Satu baris tombol mengisi lebar layar; tiap tombol memakai bobot (`Modifier.weight`), jarak antartombol 4–8 dp, tanpa margin luar.
- Menu Tambah: lembar setinggi 50% layar (hampir setengah, agar pratinjau tetap terlihat), baris kategori memakai tombol menu 62 dp, kolom tombol samping kanan selebar 66 dp (`MenuSideWidth`), isi memakai kisi dan kotak "Lebih" untuk tampilan penuh.
- Panel pengaturan yang memuat banyak pilihan memakai versi rapat `MenuChip` (38 dp) dengan bentuk, garis, dan warna yang sama; judul kelompok memakai `MenuSectionTitle`. Isi panel digulir dan tingginya dibatasi agar pratinjau tetap terlihat.
- Tombol yang fungsinya menutup selalu ringkas: hanya huruf **X** (`MenuCloseButton`, 38 dp, bentuk sama dengan `MenuChip`), tanpa kata "Tutup".
- Panel pengaturan menggantikan menu bar (tidak menumpuk) dan memakai tombol Selesai kecil (26 dp) untuk kembali.

## Rencana (urutan disarankan)
- Keyframe: volume audio sudah ada (0.26.23). Properti Move & Transform sudah punya keyframe (0.26.26, `domain/Tracks.kt`). Berikutnya efek, lalu video volume.
- Kurva "COBA" (pantul/bounce dan tangga/steps) ditunda; masuk rencana setelah kurva cubic bezier stabil.
- Suara klip video (volume video + campuran di ekspor); border dan bayangan (stroke: lebar, ujung, sudut, Mulai/End); pemetaan waktu (kecepatan 0,1x-10x, 4 tombol trim/perpanjang).
1. Lapisan foto: **selesai** (area timeline, X/Y, ukuran, putaran, bentuk potong, split, Z lewat baris, transparansi, gestur pratinjau, ekspor).
2. Lapisan video (lebih berat; uji kinerja di perangkat kelas bawah).
3. Teks lanjutan: **sebagian selesai** (huruf bawaan dan huruf dari penyimpanan ponsel, tebal, miring, garis bawah, warna, garis tepi, bayangan; semuanya ikut pratinjau dan ekspor). Sisa: animasi teks.
4. Menu FX (Dasar, Beats, Glitch, RGB, Blur, Rotasi, Split) dan menu Filter (Filter, Penyesuaian, intensitas); per klip, GLSL sendiri.
5. Tema gelap dengan aksen selaras logo.
6. Latar blur, ekspor di foreground service, keyframe, gelombang suara.
7. Rust + UniFFI setelah Tahap 1.

## Perbaikan tertunda
- Penggaris waktu memantul/tertinggal saat timeline digeser (kosmetik); sebaiknya mengikuti guliran langsung.
