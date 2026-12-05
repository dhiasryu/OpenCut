# Panduan Pengembangan Ias Motion

Editor video Android native: ringan, offline, tanpa iklan dan pelacak. Dipakai untuk konten ilustrasi (speedpaint, tren). Aturan kerja ada di `/AGENTS.md`.

## Susunan kode (`app/src/main/java/id/iasryu/editor/`)
| Paket | Isi | Aturan |
|---|---|---|
| `domain` | Model dan operasi timeline: `Project` (klip), `TextItem`, `AudioItem`, `Arrange` (baris, kunci, visibilitas, sisip/ganti), `History`, `Transition`, `PlayClock`, `Ruler` | Kotlin murni, wajib diuji |
| `data` | `ProjectCodec` (JSON berversi), `ProjectStore` | Berkas lama tetap terbaca |
| `media` | Pemutar, audio pratinjau, ekspor, efek, galeri, pembaca berkas | Media3 non-UI hanya di sini |
| `ui` | Layar Compose dan ViewModel: `editor`, `export`, `gallery`, `home`, `splash` | Tanpa logika timeline |

Berkas editor: `EditorViewModel` (keadaan), `Timeline` + `TimelineExtras` + `ItemTracks` (area edit), `TimeRuler`, `Magnet`, `Toolbar` + `ToolPanel` + `QuickMenu` (menu), `Preview` + `TextLayer` + `TextGestures` (pratinjau).

## Perilaku yang disepakati pemilik
- Menu bawah mengikuti pilihan: tanpa pilihan = menu umum untuk semua klip; pilih klip, teks, atau audio = menu khusus.
- Menyentuh hanya memilih, tidak langsung mengganti isi.
- Teks dan audio bebas: jumlah, waktu, dan lama tidak terikat klip; tidak ikut bergeser saat klip diubah.
- Area edit dikelompokkan per jenis berwarna tipis, memanjang ke bawah, kolom ikon (tambah, mata) menetap di kiri.
- Baris atas tampil paling depan.
- Tombol + di awal, sambungan, dan akhir klip.
- Menu tahan: Split, Ganti/Edit, Kunci, Duplikat, Hapus.
- Magnet detik pada garis edit, pegangan, dan geseran item.
- Teks bisa dipilih, digeser, dan dicubit di pratinjau.
- Tampilan editor (zoom, pembatas, gulir) bertahan sampai proyek lain dibuka atau aplikasi ditutup.

## Rencana (urutan disarankan)
1. Lapisan foto: area baru di timeline, X/Y, ukuran, urutan depan-belakang (Z), transparansi, gestur di pratinjau, ikut diekspor.
2. Lapisan video (lebih berat; uji kinerja di perangkat kelas bawah).
3. Teks lanjutan (huruf, gaya, animasi; periksa lisensi huruf), rotasi.
4. Menu FX (Dasar, Beats, Glitch, RGB, Blur, Rotasi, Split) dan menu Filter (Filter, Penyesuaian, intensitas); per klip, GLSL sendiri.
5. Tema gelap dengan aksen selaras logo.
6. Latar blur, ekspor di foreground service, keyframe, gelombang suara.
7. Rust + UniFFI setelah Tahap 1.

## Perbaikan tertunda
- Penggaris waktu memantul/tertinggal saat timeline digeser (kosmetik); sebaiknya mengikuti guliran langsung.
