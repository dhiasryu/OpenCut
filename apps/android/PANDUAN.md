# Panduan Pengembangan Ias Motion

Editor video Android native: ringan, offline, tanpa iklan dan pelacak. Dipakai untuk konten ilustrasi (speedpaint, tren). Aturan kerja ada di `/AGENTS.md`.

## Susunan kode (`app/src/main/java/id/iasryu/editor/`)
| Paket | Isi | Aturan |
|---|---|---|
| `domain` | Model dan operasi timeline: `Project` (klip, latar), `Background`, `TextItem`, `AudioItem`, `Arrange` (baris, kunci, visibilitas, sisip/ganti), `History`, `Transition`, `PlayClock`, `Ruler` | Kotlin murni, wajib diuji |
| `data` | `ProjectCodec` (JSON berversi), `ProjectStore` | Berkas lama tetap terbaca |
| `media` | Pemutar, audio pratinjau, ekspor, efek, galeri, pembaca berkas | Media3 non-UI hanya di sini |
| `ui` | Layar Compose dan ViewModel: `editor`, `export`, `gallery`, `home`, `splash` | Tanpa logika timeline |

Berkas editor: `EditorViewModel` (keadaan), `Timeline` + `TimelineExtras` + `ItemTracks` (area edit), `TimeRuler`, `Magnet`, `Toolbar` + `ToolPanel` + `QuickMenu` (menu), `Preview` + `TextLayer` + `ImageLayer` + `LayerGestures` (pratinjau), `media/ImageEffects` (foto pada ekspor).

## Perilaku yang disepakati pemilik
- Menu bawah mengikuti pilihan: tanpa pilihan = menu umum untuk semua klip; pilih klip, teks, atau audio = menu khusus.
- Menyentuh hanya memilih, tidak langsung mengganti isi.
- Teks dan audio bebas: jumlah, waktu, dan lama tidak terikat klip; tidak ikut bergeser saat klip diubah.
- Area edit adalah satu ruang baris untuk semua objek (teks, foto, video, audio). Satu objek menempati satu baris; objek berikutnya otomatis turun ke baris baru walau rentang waktunya tidak bertumpuk.
- Tiap objek tampil sebagai bar berwarna sesuai jenisnya, dengan isi objek di dalamnya: isi teks, nama audio, dan potongan gambar (thumbnail) untuk foto/video. Kolom kiri berisi satu baris ikon mata + ikon jenis per objek.
- Di bawah baris objek ada baris klip video utama (jenis dan tinggi sama dengan bar video, tidak bisa dipindah) dan baris latar (warna, opasitas, gambar) yang juga tidak bisa dipindah.
- Panjang video mengikuti objek (teks, foto, video) yang paling belakang, bukan klip. Klip dasar hanya mengisi bagian awal; sisa waktunya adalah bingkai latar kanvas, baik di pratinjau maupun di ekspor (`Project.totalMs`, `Project.padMs`, `Project.clipAt`, `Project.playbackClips`). Memanjangkan pegangan kanan teks atau foto otomatis memanjangkan video. Audio tidak memanjangkan video. Menambah klip baru sudah tidak ditawarkan lagi (`Project.clipMs` = klip dasar).
- Latar kanvas ikut ke hasil ekspor: warna dan gambar mengisi bagian bingkai yang tidak ditempati gambar klip (`media/BackgroundFrames`, bagian kosong dihitung `domain/backgroundFitRect`). Bingkai latar setelah klip terakhir diekspor dari PNG latar (`BackgroundFrames.canvasPng`). Video MP4 (H.264) tidak menyimpan kanal alfa; latar transparan tampil hitam saat diekspor, sedangkan di pratinjau tetap tembus pandang (papan catur).
- Penggeser latar memakai opasitas: 0% = tembus pandang, 100% = penuh berwarna. Foto tidak lagi menutup latar dengan warna hitam, jadi latar terlihat di sekitar foto yang tidak memenuhi bingkai.
- Baris atas tampil paling depan.
- Tombol + di awal, sambungan, dan akhir klip.
- Menu tahan: Split, Ganti/Edit, Kunci, Duplikat, Hapus.
- Magnet detik pada garis edit, pegangan, dan geseran item.
- Teks bisa dipilih, digeser, dan dicubit di pratinjau.
- Foto adalah lapisan bebas di atas video: baris sendiri di area edit bersama (bisa dipindah barisnya), waktu tidak terikat klip, titik tengah (X/Y), ukuran, transparansi, bentuk potong, dan urutan depan-belakang lewat baris (baris atas paling depan). Foto dipilih lewat pemilih bawaan sistem, digeser dan dicubit langsung di pratinjau, dan ikut diekspor.
- Foto bisa dipotong (Split) seperti teks dan audio: satu area menjadi dua di posisi garis putar, pengaturan tampilan ikut ke kedua bagian.
- Video overlay adalah lapisan video bisu di atas video utama: baris sendiri di area edit bersama, waktu bebas, titik tengah (X/Y), ukuran, transparansi, putaran, offset mulai di berkas, split, duplikat, kunci, sembunyi, dan urutan depan-belakang lewat baris. Dipilih lewat pemilih bawaan sistem, digeser dan dicubit di pratinjau, dan ikut diekspor (bisu).
- Foto bisa dibentuk (masker): Kotak, Sudut bulat (18% sisi terpendek), atau Lingkaran. Hanya bagian dalam bentuk yang tampil; pratinjau dan ekspor memakai jari-jari yang sama dari `domain` (`photoCornerRadius`).
- Proyek yang berkas sumbernya tidak terbaca lagi: bila hanya sebagian, ditawari membuka salinan tanpa berkas itu; bila seluruhnya, pemilik memilih ulang berkas (urut timeline) dan susunan/potongan/teks/audio tetap.
- Tampilan editor (zoom, pembatas, gulir) bertahan sampai proyek lain dibuka atau aplikasi ditutup.

## Rencana (urutan disarankan)
1. Lapisan foto: **selesai** (area timeline, X/Y, ukuran, putaran, bentuk potong, split, Z lewat baris, transparansi, gestur pratinjau, ekspor).
2. Lapisan video (lebih berat; uji kinerja di perangkat kelas bawah).
3. Teks lanjutan (huruf, gaya, animasi; periksa lisensi huruf), rotasi.
4. Menu FX (Dasar, Beats, Glitch, RGB, Blur, Rotasi, Split) dan menu Filter (Filter, Penyesuaian, intensitas); per klip, GLSL sendiri.
5. Tema gelap dengan aksen selaras logo.
6. Latar blur, ekspor di foreground service, keyframe, gelombang suara.
7. Rust + UniFFI setelah Tahap 1.

## Perbaikan tertunda
- Penggaris waktu memantul/tertinggal saat timeline digeser (kosmetik); sebaiknya mengikuti guliran langsung.
