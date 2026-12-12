# Catatan serah terima

## 2026-12-12, Claude, `claude/ujicoba` (menu Efek)
- Versi 0.26.29 (versionCode 79). Belum diuji pemilik. Actions: hijau (run 48904610304).
- Efek untuk foto dan video overlay (teks dan klip utama belum). Tombol "Efek" di menu bar media membuka `EffectPanel`: kotak persegi bernama, penggeser model penggaris (ScrubBar), tombol keyframe, kurva, dan perluas. Tombol perluas membuka `EffectSheet` 80% layar dengan daftar kategori di kanan (Dasar, Blur, Fade; RGB, Glitch, Beats, Rotasi, Split berlabel "Segera").
- Efek: kecerahan, kontras, saturasi, hitam putih, sepia, negatif, blur, fade in, fade out. Model: `fx: Map<String, Float>` (param terakhir `ImageItem`, `VideoItem`); keyframe efek memakai `tracks` dengan kunci `fx.*`. Format proyek `VERSION` 18, berkas lama tetap terbaca. Rumus ada di `domain/Effects.kt` (matriks warna 4x5, fade, jari-jari blur) dan dites.
- Pratinjau: `Image(colorFilter)` untuk foto; `Modifier.fxColor` (saveLayer) untuk video; blur lewat `renderEffect` (hanya Android 12+). Ekspor: matriks warna yang sama lewat `Paint` pada bitmap; blur diperkirakan dengan memperkecil lalu membesarkan bitmap, jadi hasilnya mirip tetapi tidak identik dengan pratinjau. Foto dengan keyframe efek digambar ulang tiap bingkai (lebih lambat).
- Menyimpang dari aturan GLSL: efek foto dan video overlay dikerjakan di CPU (bitmap) agar pratinjau dan ekspor sama. Dilaporkan ke pemilik dan disetujui.
- Belum diuji di perangkat: semua. Yang paling berisiko: filter warna pada video di pratinjau (saveLayer pada PlayerView), blur video, kecepatan ekspor.
- Batas: durasi fade tidak punya keyframe; menggeser tanda keyframe memindahkan semua jalur (termasuk jalur transform) yang kebetulan berada di waktu yang sama.

## 2026-12-12, Claude, `claude/ujicoba` (perbaikan lanjutan)
- Versi 0.26.28 (versionCode 78). Belum diuji pemilik. Actions: hijau (run 48901152862).
- Geser keyframe dengan tahan tidak bergerak: `change.consume()` dipanggil sebelum `positionChange()`, sehingga delta selalu nol. Kini delta dibaca dulu. Ditambah magnet ringan (10dp) ke playhead.
- Objek melompat saat digeser di pratinjau: titik awal geseran, handle rotasi, dan skala memakai nilai dasar objek, bukan nilai hasil keyframe. Kini semua memakai `at(posisi - awal)` di `LayerGestures.kt`.
- Belum diuji di perangkat.

## 2026-12-11, Claude, `claude/ujicoba` (perbaikan Move & Transform)
- Versi 0.26.27 (versionCode 77). Belum diuji pemilik. Actions: hijau (run 48784039202; run pertama gagal karena visibilitas `moveKey`, sudah diperbaiki).
- Undo/redo: objek terpilih yang masih ada tetap terpilih dan menunya tetap terbuka (`restore` di `EditorViewModel`).
- Memilih objek lain dari jenis yang sama tidak menutup menu alat (`switchTo`); jenis berbeda tetap menutupnya.
- Penyebab goyang saat geser Move: nilai tampil dekat keyframe (jendela 80 ms) berbeda dari nilai yang ditulis ke keyframe itu, sehingga posisi dasar geseran tertinggal. Perbaikan: `Tracks.valueAt` kini sama dengan keyframe bila dalam jendela tempel, dan geseran di MovePage mengumpulkan posisinya sendiri.
- Pindah keyframe: tahan tanda keyframe di bar hingga terangkat, lalu geser. Dijepit di antara keyframe tetangga (`Tracks.moveKeys`); berlaku juga untuk keyframe volume. Sentuhan di tanda tidak menutup menu.
- Editor kurva: tinggi 264dp, rentang y -0.6..1.6, bingkai putih membatasi pegangan dan kurva.
- Belum diuji di perangkat: semuanya di atas.

## 2026-12-11, Claude, `claude/ujicoba` (keyframe Move & Transform)
- Versi 0.26.26 (versionCode 76). Belum diuji pemilik. Actions: hijau (run 48768513938).
- Tahap 1 permintaan "keyframe dan kurva di semua menu Move & Transform". Tahap 2 (menu Efek) belum dikerjakan.
- Model: `tracks: Map<String, List<Keyframe>>` (param terakhir) di `ImageItem`, `VideoItem`, `TextItem`; helper di `domain/Tracks.kt` (`at`, `edit`, `addKeys`, `removeKeys`). Format proyek `VERSION` 17 (kunci `tracks`, berkas lama tetap terbaca). Pangkas kiri dan split menggeser keyframe.
- Grup keyframe per mode: Pindah = x,y; Putar = rotasi; Ukuran = lebar+tinggi (teks: ukuran); Miring = skewX,skewY. Ikon keyframe memasang/menghapus grup di playhead; ikon kurva membuka `CurvePanel` untuk grup itu. Dengan keyframe, mengubah nilai (panel atau gestur di pratinjau) menulis keyframe di playhead.
- Tanda keyframe di timeline hanya muncul saat menu Move & Transform terbuka (semua jalur objek terpilih).
- Pratinjau: lapisan memakai `item.at(posisi - awal)`. Ekspor: foto dengan keyframe digambar ulang tiap bingkai (dua bitmap bergantian), video overlay memakai `at` di `getBitmap`, teks menganimasikan posisi/putaran dan ukuran (dibulatkan per 2%).
- Belum diuji di perangkat: seluruh alur di atas; kecepatan ekspor foto beranimasi; Z tidak punya keyframe.
- Langkah uji: pilih foto, buka Move & Transform, geser playhead, tekan keyframe, geser playhead lagi, ubah posisi, putar video; buka Kurva; ekspor.

## 2026-12-10, Claude, `claude/ujicoba` (revisi keyframe 2)
- Versi 0.26.25 (versionCode 75). Belum diuji pemilik. Actions: hijau (run 48500412374).
- Keyframe dipisah per jenis pengaturan: tanda keyframe volume di timeline hanya muncul saat menu Suara terbuka dan hanya untuk audio terpilih (`unifiedSpans(project, keyframeAudioId)`). Keyframe Move & Transform kelak akan punya data dan tanda sendiri yang muncul di menunya.
- Tanda keyframe menyala saat pemutar menyentuhnya: berlian membesar, terisi warna pilihan, dan bergaris tepi putih (`KeyframeMark`, memakai `derivedStateOf` agar tidak merekomposisi tiap bingkai).
- Editor kurva dilebarkan: kolom samping 44dp (sebelumnya 66dp), panel 176dp, kotak satuan lebih besar.
- Belum diuji di perangkat: lebar editor kurva, tanda keyframe menyala, tanda hilang saat menu lain dibuka.

## 2026-12-10, Claude, `claude/ujicoba` (revisi keyframe)
- Versi 0.26.24 (versionCode 74). Belum diuji pemilik. Actions: hijau (run 48445411605).
- Laporan pemilik: keyframe belum menampilkan tanda dan kurva belum nyaman. Perbaikan: (1) berlian putih di bar audio pada timeline di posisi tiap keyframe (`Span.markers` di `ItemTracks.kt`); (2) ikon keyframe di menu Suara berubah menjadi berlian penuh hijau saat ada keyframe di posisi pemutar (`ic_keyframe_filled`); (3) editor kurva diperbesar (panel 210dp, rentang y -0.25..1.25) dan footer menampilkan nilai awal -> akhir, dengan peringatan bila keduanya sama (kurva antara dua nilai yang sama memang tidak terdengar).
- Belum diuji di perangkat: seret pegangan kurva, tanda di timeline, pratinjau dan ekspor dengan keyframe.

## 2026-12-10, Claude, `claude/ujicoba`
- Versi 0.26.23 (versionCode 73). Belum diuji pemilik. Actions: hijau (run 48439927299); run pertama gagal karena urutan parameter AudioItem (sudah diperbaiki, test lama tidak diubah).
- Branch kerja Claude kini tetap `claude/ujicoba` (berisi menu Suara 0.26.22). Cabang `claude/move-transform` dan `claude/suara` sudah dihapus lokal; penghapusan di GitHub ditolak proxy sesi (403), pemilik perlu menghapusnya di GitHub (isinya sudah ada di `opencut-android` dan `claude/ujicoba`).
- Keyframe volume audio: `domain/Keyframes.kt` (Keyframe, Curve cubic bezier, `valueAt`, `withKey`, `withoutKey`, `withCurve`, `shifted`). `AudioItem.volumeKeys` (waktu relatif terhadap awal klip); `gainAt` memakai keyframe lalu dikalikan fade. Potong kiri dan bagi menggeser keyframe. Pratinjau (`AudioPreview`) dan ekspor (`GainProcessor`) otomatis memakai `gainAt`, jadi sama.
- Format proyek `VERSION` 16 dengan `volumeKeys` per audio (bawaan kosong); berkas lama terbaca. Test baru: `KeyframesTest`, `KeyframeCodecTest`.
- UI: di tab Volume, ikon keyframe menambah/menghapus keyframe di posisi pemutar (hijau bila ada); dengan keyframe, slider dan kotak angka mengubah keyframe di posisi pemutar. Ikon kurva membuka `CurvePanel.kt`: editor cubic bezier dua pegangan, preset Linear/Ease in/Ease out/Ease in-out di kanan, pemilih bagian (keyframe ke keyframe berikutnya) di bawah, "Kembalikan ke linear" di menu "•••".
- Ditunda (rencana): kurva COBA pantul dan tangga; ikon tukar di kolom kiri kurva masih nonaktif; keyframe belum tampil di timeline; keyframe properti Move & Transform dan video volume.
- Belum diuji di perangkat: seret pegangan kurva, kecocokan suara pratinjau dan ekspor dengan keyframe, tinggi panel kurva.

## 2026-12-09, Claude, `claude/suara` (revisi 2)
- Versi 0.26.22 (versionCode 72). Belum diuji pemilik. Actions: hijau (run 48272181282).
- `VolumePanel.kt` dibuat ulang agar mirip referensi: kartu gelap, pita tab di atas (Mulai, Fade, ikon speaker = tab Volume di kanan), keyframe dan kurva di kiri, slider hijau + kotak angka. Tab Mulai berisi titik mulai pada berkas, tab Fade berisi Fade in/out. Mengetuk ikon speaker saat tab Volume aktif menutup panel (tombol kembali dihapus).
- Keyframe dan kurva: ikon ada, belum berfungsi (perlu model keyframe volume di domain, pratinjau, ekspor; tugas terpisah).
- Video: panel yang sama menulis "belum bisa diatur"; volume video belum ada.

## 2026-12-09, Claude, `claude/suara`
- Versi 0.26.21 (versionCode 71). Belum diuji pemilik di perangkat. Actions: hijau (run 48197760106) — `testDebugUnitTest` + `assembleRelease` berhasil.
- Menu bar Suara (tombol speaker pada audio) memakai tata letak baru `ui/editor/VolumePanel.kt` sesuai referensi pemilik: pita atas (kembali, Fade in/out, ikon suara), slider volume hijau 0-100 dan kotak angka yang bisa diketik. Kotak angka memakai `NumberField` dari `TransformPanel.kt` (kini `internal`).
- "Mulai dari ... pada berkas" tetap ada (di bawah slider). Fade in/out dipindah ke pita atas.
- Keyframe dan kurva: ikon ada tetapi nonaktif.
- Klip video: tombol speaker pada video membuka panel yang menulis "belum bisa diatur". Video overlay belum punya volume (pratinjau menyetel 0, ekspor belum mencampur suara video); itu tugas terpisah.
- Tidak ada perubahan format proyek atau domain; `AudioPanel` lama di `ToolPanel.kt` tidak terpakai lagi (dibiarkan, bukan bagian tugas ini).
- Belum diuji: tampilan panel, mengetik angka, tinggi panel di layar kecil.
- Berikutnya (sudah dipilih pemilik): Border dan bayangan, lalu Pemetaan waktu (4 tombol atas = trim seperti di menu bar; yang nonaktif = perpanjang sampai pojok kiri/kanan).

## 2026-12-09, Claude, `claude/move-transform`
- Versi 0.26.20 (versionCode 70). Belum diuji pemilik di perangkat. Tanpa Android SDK lokal. Actions: hijau (run 48185630072) — `testDebugUnitTest` + `assembleRelease` berhasil; run pertama gagal karena impor yang kurang, sudah diperbaiki.
- Menu Move & Transform kini punya tata letak baru (`ui/editor/TransformPanel.kt`) untuk foto, video, dan teks. Kiri: kembali, keyframe, kurva, "•••". Kanan: Pindah, Putar, Ukuran, Miring.
  - Pindah: kolom X, Y (piksel bingkai), Z (urutan tumpukan = baris timeline bersama, lewat `setOverlayLane`) dan area geser.
  - Putar: dial lingkaran, -180..180 derajat.
  - Ukuran: Lebar dan Tinggi (piksel bingkai) dengan tombol kunci bentuk, dan pita penggaris. Teks hanya punya satu kolom Ukuran (%).
  - Miring: X SKEW dan Y SKEW (-60..60 derajat) dengan dua pita penggaris. Hanya foto dan video; tombol nonaktif untuk teks.
  - "•••" berisi "Atur ulang transformasi".
- Keyframe dan kurva: ikon ada tetapi sengaja nonaktif (belum ada fungsinya).
- Domain baru `domain/Transform.kt`: `stretch` (pengali tinggi, 1 = bentuk asli), `skewX`, `skewY` pada `ImageItem` dan `VideoItem`; fungsi `resizeWidth`/`resizeHeight` (dengan kunci bentuk), `stackIndex`/`setStackIndex`, ukuran bingkai piksel.
- Format proyek naik ke `VERSION` 15 dengan kunci `stretch`, `skewX`, `skewY` (nilai bawaan 1, 0, 0); berkas lama tetap terbaca. Test baru: `TransformTest`, `TransformCodecTest`. Test JSON tetap tidak diubah.
- Pratinjau dan ekspor sama: ukuran -> skew di titik tengah -> putar -> geser. Pratinjau: `Modifier.skewed` (`ui/editor/Skew.kt`); ekspor: `applySkew` di `media/ImageEffects.kt` (foto dan video).
- Slider "Mulai di berkas" video dipindah dari panel Posisi ke panel Ukuran video (karena panel Posisi diganti).
- Belum diuji di perangkat: skew pada pratinjau video (TextureView) dan ekspor, kecocokan pratinjau dengan ekspor untuk skew + putar + tinggi bebas, ketikan angka di kolom, dial, dan tinggi panel. Area sentuh foto/video belum memperhitungkan skew (hit-test masih kotak, bisa meleset sedikit).
- Sisa: keyframe dan kurva, skew untuk teks, pegangan gestur untuk skew.

## 2026-12-08, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.19 (versionCode 69). Belum diuji pemilik di perangkat.
- Impor huruf kini menolak huruf kembar. Isi setiap berkas yang masuk (berkas tunggal maupun hasil ekstrak .zip) dihitung sidik SHA-256-nya lalu dibandingkan dengan huruf yang sudah tampil di menu; berkas yang sama dihapus lagi dan tidak ditambahkan. Kembar di dalam satu arsip juga dilewati. `Fonts.install` kini mengembalikan `ImportResult(paths, duplicates, rejected)` sehingga menu bisa menulis "Huruf itu sudah ada di koleksi, tidak ditambahkan lagi" atau "N huruf ditambahkan, M sudah ada". Tanpa dependensi baru (`java.security.MessageDigest`).
- Huruf hasil Import bisa dihapus: tekan lama baris huruf di kelompok Import, lalu konfirmasi **Hapus**. Berkasnya di `files/fonts` dihapus lewat `Fonts.remove` (hanya berkas di folder itu yang boleh dihapus), simpanan huruf dibersihkan, dan bila huruf itu sedang dipakai teks, teks kembali ke huruf bawaan. Di kelompok Import ada keterangan "Tekan lama sebuah huruf untuk menghapusnya dari koleksi."
- Tidak ada perubahan format proyek; test JSON tetap.
- Belum diuji: impor huruf kembar, tekan lama lalu Hapus di perangkat, dan tampilan keterangan baru di menu huruf.
- Actions: hijau (run 48015025822, commit 73eae2f2) — `testDebugUnitTest` + `assembleRelease` berhasil.

## 2026-12-08, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.18 (versionCode 68). Belum diuji pemilik di perangkat.
- Impor huruf menerima arsip **.zip** selain .ttf/.otf/.ttc. `Fonts.install` mengembalikan daftar path: satu berkas langsung dipakai, arsip diekstrak lebih dulu dengan `ZipInputStream` lalu semua huruf di dalamnya disalin ke `files/fonts` dan muncul di kelompok Import (folder di arsip diabaikan, entri `__MACOSX` dilewati, nama bentrok diberi akhiran angka). Batas arsip: 40 huruf, 6 MB per huruf, 32 MB total.
- Setelah arsip diimpor, menu huruf tetap terbuka dan menampilkan keterangan "N huruf ditambahkan dari arsip" agar pemilik bisa memilih salah satunya; satu berkas huruf tetap langsung terpakai.
- Menu Tambah (+) diturunkan dari 82% menjadi 50% tinggi layar agar tidak menutupi seluruh pratinjau; kategori dan isi tetap muat.
- Tidak ada perubahan format proyek; test JSON tetap.
- Belum diuji: ekstrak .zip nyata di perangkat, tampilan menu Tambah setengah layar, dan perilaku pemilih berkas untuk zip di berbagai aplikasi berkas.
- Actions: hijau (run 48010016203, commit 3ed418fb) — `testDebugUnitTest` + `assembleRelease` berhasil.

## 2026-12-08, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.17 (versionCode 67). Belum diuji pemilik di perangkat.
- Menu huruf (`ui/editor/FontPicker.kt`): tombol **Import** dipindah dari bawah daftar ke kepala menu, di samping tombol tutup. Keterangan gagal baca/pemilih berkas tidak tersedia kini muncul tepat di bawah kepala menu.
- Huruf hasil Import dikelompokkan sendiri dengan judul **Import** di paling atas daftar, di atas kelompok "Bawaan aplikasi" dan "Penyimpanan ponsel". `DeviceFont` menambah tanda `imported` (berkas di `files/fonts`); huruf sistem tetap di kelompok "Penyimpanan ponsel". Kelompok Import hanya tampil bila sudah ada huruf yang ditambahkan.
- Semua tombol tutup kini hanya huruf X: tombol baru `MenuCloseButton` (38 dp, bentuk `MenuChip`) dipakai kepala menu huruf dan tampilan galeri penuh menu Tambah, tombol tutup kolom samping menu Tambah memakai X, dan tombol tutup layar Ekspor menjadi "✕" saja (tanpa "Batalkan").
- Tidak ada perubahan format proyek; test JSON tetap.
- Belum diuji: tampilan kepala menu huruf, kelompok Import setelah menambah berkas, dan tombol X di perangkat.
- Actions: hijau (run 48006575341, commit 3162d728) — `testDebugUnitTest` + `assembleRelease` berhasil.

## 2026-12-08, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.16 (versionCode 66). Belum diuji pemilik di perangkat.
- Panel Edit Teks: area huruf kini satu tombol panjang selebar panel yang menampilkan huruf yang sedang dipakai; menekannya membuka menu huruf tersendiri (`ui/editor/FontPicker.kt`). Menu itu berisi kelompok "Bawaan aplikasi" (Sans, Serif, Mono, Cursive) dan kelompok "Penyimpanan ponsel": huruf sistem dari `/system/fonts`, `/system/font`, `/product/fonts`, `/vendor/fonts`, `/system_ext/fonts` (tanpa izin) serta huruf .ttf/.otf/.ttc yang ditambahkan pemilik lewat tombol "Tambah huruf dari penyimpanan" (pemilih berkas sistem, salinannya disimpan di `files/fonts` agar tetap ada). Tiap baris ditulis dengan huruf itu sendiri.
- Huruf dari penyimpanan dipakai pratinjau (`FontFamily(Typeface)` hasil `media/Fonts.kt`) dan ekspor (`CustomFontSpan` pada `TextPaint` Media3). Berkas yang gagal dimuat atau sudah terhapus kembali ke keluarga bawaan. Berkas di atas 6 MB dilewati agar memori pratinjau aman; pemindaian folder dijalankan di luar thread utama.
- `TextItem` menambah `fontPath` (kosong = huruf bawaan) dan `TextFont` menambah `CURSIVE`. Format proyek naik ke `VERSION` 14; berkas lama tetap terbaca (huruf ponsel kosong). Test baru di `TextStyleCodecTest`: huruf ponsel bolak-balik dan berkas versi 13. Test JSON tetap tidak diubah.
- Belum diuji: tampilan menu huruf dan tombol panjangnya, hasil pemindaian huruf di perangkat, pemilih berkas font, serta kesesuaian huruf pada hasil ekspor. Papan ketik saat mengetik di panel bawah juga belum diperiksa.
- Actions: hijau (run 48002370185, commit d434004c) — build + `testDebugUnitTest` + `assembleRelease` berhasil.

## 2026-12-08, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.15 (versionCode 65). Belum diuji pemilik di perangkat.
- Model menu bar dan menu Tambah (+) dijadikan acuan bentuk: seluruh ukuran baku (tinggi 62dp, sudut 14dp, warna permukaan/garis, ikon 26dp, label 11sp, kolom samping 66dp, versi rapat 38dp) dipindah ke berkas baru `ui/editor/MenuTheme.kt` dan dipakai menu bar, menu Tambah, serta panel pengaturan. Aturannya ditulis di `PANDUAN.md` bagian "Bahasa bentuk tombol dan menu".
- Menu bar teks → Edit Teks kini membuka panel teks baru: kolom isi teks selebar layar (3–6 baris) di atas, lalu pengaturan pendukung huruf (Sans/Serif/Mono), gaya (tebal, miring, garis bawah), warna teks, garis tepi (aktif/mati, ketebalan, warna), dan bayangan (aktif/mati, radius, warna). Tombol "Border & Bayangan" pada menu bar teks membuka panel yang sama.
- Pengaturan teks disimpan di proyek dan dipakai pratinjau maupun ekspor: `TextItem` menambah `font`, `bold`, `italic`, `underline`, `outline`, `outlineColor`, `shadow`, `shadowColor`. Format proyek naik ke `VERSION` 13; berkas lama tetap terbaca dengan nilai bawaan (Sans, tanpa gaya, tanpa garis tepi/bayangan). Test JSON tetap tidak diubah; test baru `TextStyleCodecTest` (2 kasus).
- Garis tepi pada ekspor memakai dua lapisan teks (garis tepi di bawah, isi di atas) karena Media3 hanya menggambar satu lapisan per teks; bayangan memakai `setShadowLayer` pada span.
- Belum diuji: seluruh tampilan panel teks dan kesesuaian garis tepi/bayangan antara pratinjau dan hasil ekspor. Papan ketik saat mengetik di panel bawah juga belum diperiksa di perangkat.
- Actions: hijau (run 47993643394, commit 64bf17d6).

## 2026-12-08, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.14 (versionCode 64). Belum diuji pemilik di perangkat.
- Perubahan menu Tambah (+): baris kategori (Bentuk/Media/Audio/Kosong) kini berbentuk tombol menu bar setinggi 62dp dan mengisi lebar kiri-kanan; tombol Teks dipindah ke kolom samping kanan bersama Gambar freehand, Gambar vektor, dan × (tutup), masing-masing setinggi tombol menu bar; judul/header lama dihapus. Area isi menyesuaikan kategori: Media berisi galeri foto/video, Audio berisi daftar lagu.
- Media: ada penyaring Semua/Foto/Video sehingga galeri bisa menampilkan foto saja atau video saja. Media dan Audio kini punya kotak "Lebih" seukuran isi lain di awal kisi yang membuka tampilan layar penuh berisi lebih banyak isi (5 kolom media, 3 kolom audio). Batas muat galeri dinaikkan (120 foto + 120 video).
- Tombol Gambar freehand dan Gambar vektor masih placeholder: menekannya menampilkan keterangan "belum tersedia" di area isi. Fitur menggambar belum dikerjakan.
- Tidak ada perubahan format proyek; test JSON tetap.
- Actions: hijau (run 47976383940, commit 143c0a9a).

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.13 (versionCode 63). Belum diuji pemilik di perangkat.
- Perubahan: tombol + kini mengambang di pojok kanan bawah area timeline dengan jarak dari tepi (end 14dp, bawah 10dp) dan tidak lagi memakai baris tersendiri. Tombol Selesai di menu bar utama dihapus; panel pengaturan (Move & Transform, Blending & Opacity, Color & Fill, Ukuran, Posisi, Latar, Audio) kini menggantikan menu bar utama, dan tombol Selesai di panel mengembalikan ke menu bar utama. Tombol Selesai panel diperkecil (tinggi 26dp, teks 11sp). Semua tombol baris atas menu objek kini setinggi tombol baris bawah (62dp) dan berbagi lebar penuh kiri-kanan (5 bagian, bagian trim/split/trim menjadi satu kelompok).
- Tidak ada perubahan format proyek; test JSON tetap.
- Actions: hijau (run 47883826525, commit d2d38739).

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.12 (versionCode 62). Belum diuji pemilik di perangkat.
- Perubahan: tata letak menu objek disesuaikan: tombol kembali (TopBar, Selesai, panel tool, tutup menu tambah) diperkecil; baris atas menu objek kini tersebar penuh dari kiri ke kanan dengan tombol lebih kecil; menekan tombol menu bar tidak lagi menumpuk menu (menu tambah ditutup saat panel tool dibuka).
- Tidak ada perubahan format proyek; test JSON tetap.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.11 (versionCode 61). Belum diuji pemilik di perangkat.
- Perubahan: menu bar bawah ketika objek dipilih ditata ulang menyerupai referensi: baris atas 5 tombol kecil (kecepatan, 3 tombol split terkelompok, suara), baris tengah 3 tombol besar (Color & Fill, Border & Bayangan, Blending & Opacity), baris bawah 4 tombol (Move & Transform, Edit Bentuk/Teks, Presets, Efek). Untuk teks, tombol suara dibuat abu-abu dengan coreng dan Edit Bentuk menjadi Edit Teks. Untuk audio, hanya baris atas ditampilkan lalu area kosong diisi menu Presets.
- Trim kiri/kanan pada 3 tombol split baru memakai pengaturan start/end yang sudah ada; split tengah memakai split yang ada.
- Tidak ada perubahan format proyek; test JSON tetap.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.10 (versionCode 60). Belum diuji pemilik di perangkat.
- Perubahan: setiap menambah item/objek (teks, foto, video overlay, audio) kini otomatis berada di baris paling atas pada area edit (lane bernilai negatif id baru, sehingga urutan `overlayLanes` menempatkannya paling atas); perilaku geser antar baris tidak berubah.
- Tidak ada perubahan format proyek; test JSON tetap.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.9 (versionCode 59). Belum diuji pemilik di perangkat.
- Perbaikan build APK 0.26.8 yang gagal: hapus impor `ContextCompat` duplikat, ganti parameter `selectedIconColor` yang tidak ada pada `FilterChipDefaults.filterChipColors` dengan `selectedLeadingIconColor`, dan perbaiki urutan argumen `Text` (modifier dinamai) pada teks kosong galeri.
- Menu + tetap: kategori Bentuk/Media/Audio/Kosong, galeri media/audio perangkat, tombol tambah teks.
- Tidak ada perubahan logika/format proyek.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.8 (versionCode 58). Belum diuji pemilik di perangkat.
- Catatan: build Actions gagal (commit a93ec6a3); diperbaiki pada 0.26.9.
- Menu + (Tambah) ditata ulang: baris kategori Bentuk/Media/Audio/Kosong, area galeri di bawah, tombol tambah teks di pojok kanan atas. Media menampilkan galeri foto/video perangkat; Audio menampilkan daftar lagu perangkat dalam kotak dengan nama dan durasi; Bentuk dan Kosong masih placeholder.
- Menambah izin baca media (READ_MEDIA_* / READ_EXTERNAL_STORAGE) untuk galeri.
- Tidak ada perubahan logika/format proyek.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.7 (versionCode 57). Belum diuji pemilik di perangkat.
- Menu + (Tambah) ditata ulang menyerupai panel objek/elemen pada referensi: panel gelap, judul dengan tombol tutup, grid 2 kolom kartu ikon (Teks, Foto, Video, Audio) dengan ikon video yang benar.
- Tidak ada perubahan logika/format proyek.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.6 (versionCode 56). Belum diuji pemilik di perangkat.
- Warna dikembalikan ke palet sebelum 0.26.4 (biru primer #2F7CF6, latar gelap #17171B, permukaan abu #2A2A32/#3A3A42, aksen gradien biru #55BDF7/#2457CC) tanpa mengubah penataan tombol/panel menu terbaru.
- Tidak ada perubahan logika/format proyek.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.5 (versionCode 55). Belum diuji pemilik di perangkat.
- Penataan tombol dan panel menu diperbarui mengikuti referensi Alight Motion: tombol kontrol berlatar rounded, item toolbar berbentuk chip dengan border dan latar aktif, menu tambah (bottom sheet) ber sudut membulat, menu cepat dengan ikon dalam kotak, panel tool dengan tombol Selesai dan swatch lebih besar, baris proyek di beranda dengan border. Warna tetap tema navy-teal sebelumnya.
- Tidak ada perubahan logika/format proyek.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/iasmotion-test`
- Versi 0.26.4 (versionCode 54). Belum diuji pemilik di perangkat.
- Segar tampilan editor: tema Material 3 navy gelap dengan aksen teal dan badge amber; panel, track, menu cepat, dan bilah atas disesuaikan. Tidak ada perubahan logika/format proyek.
- Referensi UI baru di `reff/` dipakai sebagai acuan; implementasi bertahap.
- Actions: menunggu hasil.

## 2026-12-07, Freebuff, `freebuff/preview-export-parity`
- Versi 0.26.2 (versionCode 52). Belum diuji pemilik di perangkat.
- Perbaikan kesesuaian pratinjau/ekspor: foto dan video overlay tidak lagi dibatasi ke lebar bingkai di pratinjau (skala bisa melebihi kanvas), sehingga pratinjau dan ekspor menampilkan area yang sama; ekspor tetap memotong ke area kanvas.
- Batas skala foto/video dinaikkan dari 2x menjadi 10x (ganda pinch dan slider).
- Teks: tinggi baris pratinjau disesuaikan ke nilai bawaan agar sesuai ekspor.
- Ekspor transparan dibatalkan: hasil tetap MP4 buram (hitam untuk latar transparan), tanpa perubahan encoder.
- Format proyek tidak berubah (VERSION 12); test JSON tetap.

## 2026-12-07, Freebuff, `freebuff/lapisan-video`
- Versi 0.26.1 (versionCode 51). Belum diuji pemilik di perangkat.
- Dialog proyek baru diperkaya: rasio, resolusi kustom dengan tombol kunci rasio, frame rate, latar transparan/warna (palet banyak + slider kecerahan), serta tampilan Precompose/Re-timing dan total edit time. Resolusi dan frame rate disimpan ke proyek dan dipakai sebagai awal di ekspor.
- Perbaikan menu bertumpuk: panel ditutup saat pilihan berubah; mengetuk baris latar membersihkan pilihan sebelum membuka panel latar; toggle panel menutup menu tahan.
- Latar transparan ditandai papan catur di pratinjau; ekspor tetap pada hitam (MP4 tidak menyimpan alfa).
- Micro-optimasi ekspor: bingkai latar kanvas disimpan sebagai JPEG (bukan PNG).
- 0.26.1 (versionCode 51): perbaiki impor Compose yang hilang (dp, verticalScroll, painterResource, border) agar build rilis berhasil; versi naik tanpa perubahan perilaku.
- Format proyek naik ke VERSION 12 dengan kunci resolution dan fps; berkas lama tetap terbaca (nilai bawaan 1080/30).

## 2026-12-07, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.9 (versionCode 49). Belum diuji pemilik di perangkat.
- **Klip video utama dihapus.** `Project` kini hanya kanvas: latar, teks, foto, video, dan audio (`domain/Project.kt`). Tidak ada lagi daftar klip, pilihan klip, split/trim/insert/ganti klip, transisi, atau `Track.VIDEO`. Berkas proyek lama tetap terbaca: tiap klip diubah menjadi objek video/foto sepanjang durasinya saat dibuka (`data/ProjectCodec.kt`, `VERSION` 11; kunci `clips` tetap ditulis kosong agar berkas tetap terbaca versi sebelumnya, kunci baru `lengthMs`).
- Proyek baru: dialog rasio membuat kanvas kosong dan langsung membuka editor. Tidak ada pemilihan media di awal; video, foto, teks, dan audio ditambahkan lewat tombol + di dalam editor. Galeri internal dan izin baca media dihapus (media dipilih lewat pemilih bawaan sistem).
- Panjang video mengikuti objek paling belakang atau panjang kanvas (`Project.lengthMs`), dengan panjang awal 3 detik untuk proyek baru. Pegangan kanan teks dan foto memanjangkan video.
- Pratinjau tidak lagi memakai pemutar video utama (`Preview`, `domain/PlayClock`), sehingga latar kanvas selalu terlihat. Waktu berjalan dari selang bingkai; pemutar hanya dipakai untuk objek video dan audio.
- Ekspor ditulis ulang: `media/BackgroundFrames` melukis latar kanvas (warna + gambar, di atas hitam) menjadi PNG seukuran bingkai, lalu PNG itu menjadi satu-satunya media acuan sepanjang video; foto, video, dan teks digambar sebagai lapisan di atasnya, dan audio dicampur sebagai urutan terpisah (`media/VideoExporter`). Tidak ada lagi penyambungan klip per potongan.
- Fitur opasitas latar dihapus (`Background` hanya warna + gambar; penggeser dan catatan transparansi dibuang). Latar warna kini terlihat di pratinjau karena tidak ada lagi video yang menutupinya.
- Kode yang dihapus: `domain/Transition.kt`, `media/TransitionEffects.kt`, `media/Playback.kt`, `ui/gallery/GalleryScreen.kt`, `media/MediaLibrary.kt`, `readClips`, serta tes `TransitionTest` dan `BackgroundTest` (fiturnya tidak ada lagi).
- Test: `ProjectTest` dan `ArrangeTest` ditulis ulang untuk kanvas tanpa klip; `ProjectCodecTest` memakai JSON tetap yang sama, harapan versi 4 kini berupa objek video hasil migrasi. `ImageItemTest`, `TextItemTest`, `VideoItemTest`, dan `AudioItemTest` kini membangun kanvas 10 detik lewat `Project(lengthMs = ...)`. Seluruh 58 test domain/kodek lulus dijalankan lokal (JDK 17 + kotlinc).
- Belum diuji di perangkat: pratinjau tanpa pemutar, penambahan video/foto di kanvas kosong, memanjangkan objek melewati panjang kanvas, dan hasil ekspor dari bingkai latar PNG (termasuk audio).

## 2026-12-07, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.8 (versionCode 48). Belum diuji pemilik di perangkat; belum ada hasil Actions untuk commit ini.
- Penggeser latar dibetulkan: label dan arahnya sekarang opasitas (0% = tembus pandang, 100% = penuh berwarna). Sebelumnya label "transparansi" terbalik sehingga 0% membuat latar penuh dan 100% menghilangkannya; nilai yang sudah tersimpan di proyek tidak berubah makna (`Background.alpha` tetap 1 = penuh).
- Latar warna kini terlihat di pratinjau: lapisan foto tidak lagi menutupi seluruh bingkai dengan hitam, sehingga latar kanvas tampil di sekitar foto yang tidak memenuhi bingkai. Saat latar tembus pandang, pratinjau menampilkan papan catur (`TransparencyGrid`) sebagai penanda transparansi.
- Panjang video tidak lagi ditentukan klip. `Project.totalMs` = yang terpanjang antara klip dasar dan akhir objek (teks, foto, video) paling belakang; sisa waktu setelah klip terakhir diisi bingkai latar kanvas (`Project.padMs`, `Project.clipAt`, `Project.playbackClips`). Pratinjau memuat satu sumber hening tambahan untuk bingkai itu (`media/Playback`, `EditorViewModel.ensureCanvasSource`), dan ekspor menambahkan satu bingkai PNG latar (`BackgroundFrames.canvasPng`) sehingga hasil ekspor ikut sepanjang objek paling belakang. Audio tidak memanjangkan video.
- Pegangan kanan teks dan foto tidak lagi dibatasi akhir klip, sehingga memanjangkan objek memanjangkan video. Dua test yang mengharapkan batas lama disesuaikan (`TextItemTest`, `ImageItemTest`); test JSON tidak diubah. Test baru `CanvasTest` (enam kasus). Seluruh 78 test domain/kodek lulus dijalankan lokal (JDK 17 + kotlinc).
- Fitur tambah klip dihapus dari antarmuka: pilihan "Klip" di lembar tambah dan "Tambah klip di sini" di menu sambungan. Baris klip dasar tetap ada karena Media3 Transformer membutuhkan media acuan untuk pratinjau dan ekspor; baris itu kini hanya mengisi bagian awal dan tidak lagi menjadi patokan panjang video.
- Belum diuji di perangkat: tampilan latar warna/gambar di sekitar foto, papan catur transparansi, memanjangkan teks/foto melewati akhir klip, dan hasil ekspor yang ikut memanjang (bingkai latar di ujung video).
- Sisa permintaan pemilik yang belum dikerjakan: menghapus baris klip sepenuhnya. Ini menuntut penggantian dasar pratinjau dan ekspor Media3 (butuh media acuan), jadi perlu diputuskan terpisah.

## 2026-12-07, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.7 (versionCode 47). Belum diuji pemilik di perangkat.
- Perubahan: latar kanvas kini ikut ke hasil ekspor. Warna latar, transparansinya, dan gambar latar dilukis pada bagian bingkai yang tidak ditempati gambar klip, sehingga hasil ekspor sama dengan pratinjau (`media/BackgroundFrames.kt`; bagian kosong dihitung di `domain/Background.kt` lewat `backgroundFitRect`). Latar bawaan (hitam penuh) tidak menambah efek apa pun, jadi ekspor lama tidak berubah.
- Klip dengan "Penuhi bingkai" atau rasio yang sama dengan bingkai tidak memakai latar (seluruh bingkai sudah ditempati gambar). Klip yang disembunyikan tetap hitam penuh. Bila ukuran gambar klip tidak terbaca, latar tidak digambar agar gambar klip tidak tertutup.
- Batas teknis: video MP4/H.264 tidak menyimpan kanal alfa, dan Media3 tidak menyediakan pembuat video beralfa. Jadi latar dengan transparansi diekspor sebagai campuran warna latar di atas hitam, bukan video berlatar transparan. Panel Latar kini menuliskan batas ini. Untuk video benar-benar transparan perlu encoder beralfa (mis. VP9 alfa lewat pustaka tambahan) yang harus disetujui pemilik lebih dulu.
- Test baru: `BackgroundTest` (empat kasus `backgroundFitRect`). Test JSON tetap tidak diubah; format proyek tetap `VERSION` 10.
- Perbaikan test: `satuObjekSatuBarisWalauTidakBertumpuk` dari 0.25.6 menulis harapan baris terbalik (teks pertama di baris 0, teks kedua di baris 1); harapannya dibetulkan, perilakunya tidak diubah. Seluruh 72 test domain/kodek lulus dijalankan lokal (JDK 17 + kotlinc), dan GitHub Actions run #81 sebelumnya merah hanya karena test itu.
- Actions sudah aktif kembali; run #81 (commit 2725c83d) merah karena test di atas. Run berikutnya untuk commit perbaikan ini.
- Belum: uji perangkat untuk latar warna/gambar pada hasil ekspor, serta uji baris satu objek dan baris klip dari 0.25.6.
- Catatan keputusan pemilik: semua item di area edit adalah klip (teks = klip teks, foto = klip foto, video = klip video, audio = klip audio). Baris video utama adalah baris klip video tersebut, bukan jenis terpisah.

## 2026-12-07, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.6 (versionCode 46). Belum diuji pemilik di perangkat.
- Perubahan: satu objek satu baris. Objek tidak lagi berbagi baris walau rentang waktunya tidak bertumpuk; memindah objek ke baris lain menggeser urutan objek lain (`Project.overlayLanes` / `Project.setOverlayLane` di `domain/Arrange.kt`).
- Baris klip di bawah area edit kini berjenis sama dengan bar video di atasnya: tinggi sama (32dp), warna video, sudut membulat, dan potongan gambar (thumbnail) sebagai isi. Baris ini tetap terkunci posisinya.
- Bar berwarna foto dan video kini memuat potongan gambarnya (thumbnail) di dalam bar, dan label isi objek diberi latar gelap agar tetap terbaca.
- Latar kanvas baru (`domain/Background.kt`): warna, transparansi, dan gambar opsional. Latar memenuhi bingkai pratinjau, selalu di bawah semua objek, dan tidak bisa dipindah. Baris latar ada di paling bawah area edit (kolom kiri memakai ikon `ic_background`); ketuk baris itu atau panel Latar untuk memilih warna, transparansi, dan gambar (pemilih foto bawaan sistem).
- Format proyek naik ke `VERSION` 10 dengan kunci `background` (nilai bawaan hitam penuh bila tidak ada). Test JSON tetap tidak diubah; test baru: `satuObjekSatuBarisWalauTidakBertumpuk` (`ArrangeTest`), `latarBawaanHitamPenuh` dan `latarTersimpanDanTerbaca` (`ProjectCodecTest`).
- Belum: latar belum ikut ke hasil ekspor (ekspor masih hitam di luar gambar video); lihat sisa pekerjaan.
- Sisa: uji perangkat untuk baris satu objek, baris klip, thumbnail di dalam bar, latar warna/transparansi/gambar, dan pemilihan objek.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.5 (versionCode 45). Belum diuji pemilik di perangkat.
- Perubahan: area edit kini benar-benar satu ruang baris untuk semua objek (audio, teks, foto, video). Tidak ada lagi area "overlay" terpisah per jenis; objek bisa digeser ke baris mana pun. Baris bersama dihitung di domain (`OverlayKind`, `Project.overlayLanes`, `Project.setOverlayLane` di `domain/Arrange.kt`), jadi pratinjau, kolom kiri, dan area edit memakai susunan yang sama.
- Kolom kiri kini satu baris per objek (mengikuti jumlah objek, bukan empat baris per jenis): setiap baris berisi ikon mata (sembunyikan/tampilkan objek di baris itu) dan ikon jenis objeknya. Ikon video baru `ic_video`.
- Objek tampil sebagai bar berwarna penuh sesuai jenisnya dengan isi objek di dalamnya (isi teks, nama foto/video/audio); bar warna tipis di sisi kiri dihapus.
- Tambah objek tetap lewat tombol + mengambang; tombol tambah per jenis di kolom kiri dihapus.
- Test baru `ruangBarisBersamaLintasJenis` di `ArrangeTest`. Format proyek tidak berubah (`VERSION` 6), test JSON tetap tidak diubah.
- Sisa: uji perangkat pada area edit baru (geser objek antar baris, tombol mata, warna bar, pemilihan objek).

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.4 (versionCode 44). Belum diuji pemilik di perangkat.
- Perubahan: penataan bebas lintas jenis: semua item overlay (audio/teks/foto/video) kini berbagi lajur yang sama (UnifiedTracks), tanpa area terpisah per jenis. Warna jenis tetap pada bar kiri objek.
- Tidak ada perubahan format proyek; test domain/codec tetap.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.3 (versionCode 43). Belum diuji pemilik di perangkat.
- Perubahan: tampilan proyek baru diperbarui: dialog pemilihan rasio (16:9, 9:16, 4:5, 1:1, 4:3) sebelum membuka galeri; rasio dipakai untuk proyek baru. Ditambahkan preset 4:3 pada AspectRatio.
- Belum: panel dial putar terpisah, pengaturan resolusi/frame rate/background/precompose/re-timing (belum didukung), penataan bebas lintas jenis.
- Tidak ada perubahan format proyek; test domain/codec tetap.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.2 (versionCode 42). Belum diuji pemilik di perangkat.
- Perubahan: panel Posisi (teks/foto/video) diperkaya menyerupai Move & Transform referensi: input angka X/Y, area geser "Geser di sini untuk memindah lapisan", serta slider ukuran dan putaran (selain slider X/Y yang sudah ada). Menu item tetap sama; pengaturan lama masih tersedia.
- Belum: tampilan proyek baru dengan pengaturan resolusi/frame rate/dll, panel dial putar terpisah, penataan bebas lintas jenis.
- Tidak ada perubahan format proyek; test domain/codec tetap.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.1 (versionCode 41). Belum diuji pemilik di perangkat.
- Perubahan: menu tombol + diubah dari DropdownMenu menjadi bottom sheet (ModalBottomSheet) dengan opsi tambah berupa kotak ikon+label (Klip, Teks, Foto, Video, Audio) menyerupai panel media referensi. Menu item/object di bilah bawah diubah dari baris gulir horizontal menjadi FlowRow (beberapa baris) agar lebih dekat dengan tata letak referensi.
- Belum: tampilan proyek baru dengan pengaturan resolusi/frame rate/dll, panel Move & Transform gaya referensi, penataan bebas lintas jenis.
- Tidak ada perubahan format proyek; test domain/codec tetap.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.25.0 (versionCode 40). Belum diuji pemilik di perangkat.
- Perubahan: area edit tidak lagi diwarnai per jenis; warna jenis dipindah menjadi bar di sisi kiri setiap objek; menu umum (pengaturan umum) dihilangkan dari bilah bawah dan diganti tombol + mengambang (FAB) yang membuka pilihan tambah (klip, teks, foto, video, audio). Tata letak dibuat lebih kreatif namun tetap memakai tema warna saat ini.
- Tidak ada perubahan format proyek; test domain/codec tetap.
- Catatan: penataan bebas lintas jenis (semua objek di lajur yang sama) belum diimplementasikan penuh; saat ini tiap jenis tetap lajur sendiri namun warna jenis menjadi bar pada objek.
- Sisa: uji perangkat tampilan baru, tombol +, rasa magnet/garis.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.9 (versionCode 39). Belum diuji pemilik di perangkat.
- Perubahan: magnet dibuat lebih ringan (ambang snap 1% dari 3%) agar item mudah lepas dari garis panduan; tombol toggle garis panduan kini juga mematikan efek magnet (dan membersihkan garis snap tambahan); ditambahkan alignment antar-item (snap ke posisi X/Y item lain yang terlihat) dengan ambang yang sama; garis panduan tambahan digambar saat snap ke item lain.
- Tidak ada perubahan format proyek; test domain/codec tetap.
- Sisa: uji perangkat rasa magnet ringan, toggle mematikan magnet, alignment antar-item.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.8 (versionCode 38). Belum diuji pemilik di perangkat.
- Perubahan: garis panduan simetri (vertikal & horizontal di tengah pratinjau) yang muncul hanya saat menggeser item; magnet ringan ke tengah (snap 3%) untuk X/Y; tombol toggle di bilah atas (samping rasio) untuk menonaktifkan; ikon `ic_guide`.
- Tidak ada perubahan format proyek; test domain/codec tetap.
- Sisa: uji perangkat rasa magnet/garis, toggle, item-to-item alignment (belum diimplementasi; lihat jawaban).

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.7 (versionCode 37). Belum diuji pemilik di perangkat.
- Perbaikan: outline kuning ditambahkan pada overlay video yang terpilih (sebelumnya hanya foto/teks). Perbaikan rasa putar: hapus efek magnet ke ±180° dengan membungkus sudut delta putaran, sehingga putaran bebas dan tidak loncat di setengah lingkaran.
- Sisa: uji perangkat outline video, rasa putar bebas, kilat hitam, kesesuaian pratinjau/ekspor, kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.6 (versionCode 36). Belum diuji pemilik di perangkat.
- Perbaikan: ikon rotasi sekarang mengikuti rotasi objek (foto/video/teks) dan tidak terpotong oleh bentuk masker; ikon rotasi juga ditambahkan pada teks (rotasi teks didukung di pratinjau, slider, ekspor, dan format proyek VERSION 9). Perbaikan asal putar foto agar berpusat di objek. Perbaikan rasa geser foto agar mengikuti jari.
- Sisa: uji perangkat rotasi lewat ikon, rasa geser, kilat hitam, kesesuaian pratinjau/ekspor, kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.5 (versionCode 35). Belum diuji pemilik di perangkat.
- Ditambahkan ikon rotasi di sudut atas objek terpilih (foto dan video overlay) pada pratinjau. Seret ikon tersebut untuk memutar objek langsung di pratinjau; sudut putaran mengikuti posisi jari relatif terhadap pusat objek. Nilai putaran tetap dibatasi ke rentang yang sama dengan slider (-180..180) dan disimpan ke model, sehingga pratinjau dan ekspor tetap sesuai. Perbaikan asal putar pratinjau foto agar berpusat di objek (transformOrigin) agar sama dengan ekspor.
- Sisa: uji perangkat rotasi lewat ikon, rasa geser, kilat hitam, kesesuaian pratinjau/ekspor, kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.4 (versionCode 34). Belum diuji pemilik di perangkat.
- Perbaikan rasa geser overlay video: lapisan transparan per-item yang menangani geser/cubit sendiri dihapus, agar overlay video memakai jalur gestur yang sama dengan teks/foto (`layerGestures`), sehingga gerakan mengikuti jari dan tidak dobel (sebelumnya dua handler memperbarui posisi sekaligus, terasa terlalu licin). `PlayerView` tetap non-clickable/focusable dan touch listener false.
- Sisa: uji perangkat rasa geser/cubit overlay, kilat hitam, kesesuaian pratinjau/ekspor, kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.3 (versionCode 33). Belum diuji pemilik di perangkat.
- Perbaikan lanjutan lapisan video: geser/cubit overlay kini ditangani lapisan transparan di atas video (tidak bergantung pada PlayerView), shutter overlay dibuat transparan untuk menghilangkan kilat hitam di awal, dan kondisi geser di LayerGestures tetap mencakup video.
- Perbaikan build: impor gestur di `VideoLayer.kt` diperbaiki (awaitEachGesture/awaitFirstDown/calculatePan/calculateZoom dari androidx.compose.foundation.gestures; awaitPointerEvent anggota AwaitPointerEventScope). Actions run #60 hijau (build + unit test).
- Sisa: uji perangkat untuk geser/cubit overlay, kilat hitam, kesesuaian pratinjau/ekspor, dan kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.2 (versionCode 32). Belum diuji pemilik di perangkat.
- Perbaikan: overlay video kini bisa digeser di pratinjau (sentuhan satu jari) — sebelumnya kondisi geser hanya memasukkan teks dan foto, video tidak ikut, dan `PlayerView` overlay kini tidak mengambil sentuhan. Ekspor tetap memakai bingkai per frame.
- Sisa: uji perangkat untuk geser overlay video, perbesaran hingga memenuhi layar, kesesuaian pratinjau/ekspor, dan kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.1 (versionCode 31). Belum diuji pemilik di perangkat.
- Perbaikan lapisan video: pratinjau kini memakai aspek rasio video asli (bukan 16:9 tetap), lebar overlay bisa diperbesar hingga batas skala (tidak lagi dibatasi ke lebar bingkai), dan putaran di sekitar titik tengah video agar sama dengan ekspor. Ekspor tetap memakai bingkai per frame.
- Sisa: uji perangkat untuk perbesaran memenuhi layar, kesesuaian pratinjau/ekspor, dan kinerja ekspor.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.24.0 (versionCode 30). Belum diuji pemilik di perangkat.
- Ditambahkan UI lapisan video overlay: area timeline (Video), pemilih berkas video, pemilihan/geser/cubit di pratinjau, menu pengaturan (posisi, ukuran, transparansi, putaran, offset mulai), split, duplikat, kunci, sembunyi, ganti berkas, dan urutan depan-belakang lewat baris. Pratinjau memutar overlay video sinkron; ekspor menggabungkan bingkai overlay per klip.
- Overlay bersifat bisu (tanpa suara) untuk kinerja.
- Test domain/codec tetap: VideoItemTest (6) + ProjectCodecTest (8) + ImageItemTest lulus.
- Sisa: uji kinerja di perangkat kelas bawah; periksa sinkronisasi overlay pada putar/jeda/seek.

## 2026-12-06, Freebuff, `freebuff/lapisan-video`
- Versi 0.23.0 (versionCode 29). Belum diuji pemilik di perangkat.
- Ditambahkan **domain lapisan video** (overlay video / stiker bergerak): model `VideoItem` dengan waktu bebas, X/Y, ukuran, transparansi, putaran, split, duplikat, kunci, sembunyi, dan urutan depan-belakang lewat baris. Track baru `VIDEO_OVERLAY` untuk show/hide. Format proyek naik ke `VERSION` 8 dengan kunci `videos`; berkas lama tanpa kunci itu dibaca kosong.
- Belum ada UI/media/ekspor untuk lapisan video; pratinjau dan ekspor belum memutar overlay video. Tugas berikutnya: UI tambah dari pemilih, pratinjau, dan ekspor.
- Test: `VideoItemTest` (6) + `ProjectCodecTest` tetap lulus (31 total).

Entri terbaru di atas. Setiap tugas menambah satu entri singkat:
tanggal, AI, branch, versi, yang diubah, status Actions, status uji perangkat, sisa pekerjaan.

## 2026-12-06, Freebuff, `freebuff/masker-foto`
- Versi 0.22.0 (versionCode 28). Belum diuji pemilik di perangkat.
- Ditambahkan **bentuk potong (masker) foto** di panel Ukuran: Kotak, Sudut bulat, dan Lingkaran. Hanya bagian dalam bentuk yang tampil; bagian luar transparan dan tidak ikut diekspor.
- Jari-jari sudut bulat = 18% sisi terpendek foto, dihitung di `domain` (`photoCornerRadius`) dan dipakai pratinjau maupun ekspor, jadi hasilnya sama. Bentuk ikut berputar bersama foto, ikut saat digeser, diduplikat, dipotong (Split), dan saat berkasnya diganti. Foto terkunci tidak bisa diubah bentuknya.
- Pratinjau memakai `clip` di `ImageLayer`; ekspor memakai `clipPath` di `ImageEffects`. Format proyek naik ke `VERSION` 7 dengan kunci `shape`; berkas lama tanpa kunci itu dibaca sebagai Kotak.
- Test: 3 di `ImageItemTest` (bawaan kotak, bentuk ikut operasi, jari-jari sudut), 1 di `ProjectCodecTest` (bentuk tersimpan/terbaca) + 1 JSON tetap versi 6 tanpa `shape` dibaca Kotak.
- Sisa: masker tidak ada lagi; berikutnya tinggal rencana di `PANDUAN.md` (lapisan video, teks lanjutan, menu FX).

## 2026-12-06, Freebuff, `freebuff/split-foto`
- Versi 0.21.0 (versionCode 27). Belum diuji pemilik di perangkat.
- Ditambahkan **Split** untuk foto: memotong satu area foto menjadi dua di posisi garis putar, dengan posisi, ukuran, transparansi, dan putaran yang sama di kedua bagian. Tombol ada di menu bawah saat foto dipilih dan di menu tahan; hanya aktif bila garis putar berada di dalam foto dan kedua bagian minimal 0,5 detik. Objek terkunci tidak bisa dipotong. Dua test baru di `ImageItemTest`.
- Belum diubah: pratinjau dan ekspor tetap memakai `startMs`/`endMs` yang sama, jadi kedua potongan tampil seperti sebelumnya. Format proyek tidak berubah (`VERSION` 6).
- Sisa: masker/bentuk potong foto.

## 2026-12-06, Freebuff, `freebuff/lapisan-foto`
- Versi 0.20.0 (versionCode 26). Belum diuji pemilik di perangkat.
- Perbaikan: proyek lama menampilkan "Berkas sumber proyek ini tidak ditemukan atau izinnya dicabut" lalu tidak bisa dibuka. Pemeriksaan keterbacaan kini mencoba `openInputStream` sebelum `openAssetFileDescriptor`, karena sebagian penyedia (pemilih foto/galeri) hanya melayani salah satunya.
- Ditambahkan pemulihan: bila seluruh klip sebuah proyek tidak terbaca, muncul dialog "Berkas sumber tidak terbaca" dengan tombol **Pilih berkas**. Berkas dicocokkan urut timeline, potongan/teks/audio tetap, dan proyek langsung disimpan serta dibuka. Logika di `domain/Project.relinkMissing` + 2 test.
- Sisa: split foto, masker/bentuk potong.

## 2026-12-06, Freebuff, `freebuff/lapisan-foto`
- Versi 0.19.0 (versionCode 25). Belum diuji pemilik di perangkat.
- Perbaikan: foto terbalik pada hasil ekspor. Media3 `BitmapOverlay` membalik sumbu Y lewat `getVertexTransformation`; pembungkus `TimedImage` kini meneruskan matriks itu.
- Ditambahkan putaran foto (derajat, searah jarum jam, -180..180) di panel Ukuran: pratinjau memakai `rotationZ`, ekspor memutar bingkai di sekitar titik tengah foto. Format proyek naik ke `VERSION` 6 dengan kunci `rotation`; berkas lama tetap terbaca.
- Sisa: split foto, masker/bentuk potong.
- Actions `Android arm64`: dipicu push branch ini; hasilnya dilaporkan di chat.

## 2026-12-06, Freebuff, `freebuff/lapisan-foto`
- Versi 0.18.0 (versionCode 24). Belum diuji pemilik di perangkat.
- Ditambahkan lapisan foto: area foto di timeline (tambah lewat pemilih bawaan sistem), waktu bebas seperti teks/audio, titik tengah X/Y, ukuran (lebar terhadap bingkai), transparansi, urutan depan-belakang lewat baris timeline, pilih/geser/cubit di pratinjau, kunci, sembunyikan, duplikat, ganti berkas, dan ikut diekspor.
- Pratinjau dan ekspor memakai aturan yang sama: lebar foto = `scale` x lebar bingkai, titik tengah di (x, y), tinggi mengikuti bentuk asli foto.
- Format proyek naik ke `VERSION` 5 dengan kunci `images`; berkas lama tetap terbaca (test JSON tetap lulus). Foto yang berkasnya hilang ikut ditangani saat proyek dibuka.
- Belum ada: split foto, rotasi, masker/bentuk potong.
- Actions `Android arm64`: dipicu push branch ini; hasilnya dilaporkan di chat.

## 2026-12-06, Freebuff, `freebuff/bersihkan-sisa-opencut`
- Versi tetap 0.17.0 (versionCode 23): tidak ada perubahan kode aplikasi, hanya pembersihan repo.
- Dihapus: sisa OpenCut yang tidak berhubungan dengan Ias Motion (`apps/web`, `apps/desktop`, `apps/api`, `crates`, `brand`, `changelog`, `.moon`, `moon.yml`, `.prototools`, `bunfig.toml`, `Cargo.*`, `.vscode`, `.tokeignore`, `.env.example`, workflow `bun-ci.yml` dan `media-deps.yml`, dokumen komunitas di `.github`).
- Ditulis ulang: `README.md` dan `.gitignore` khusus Android. Disesuaikan: `AGENTS.md` (ruang lingkup + bagian Kolaborasi Multi-AI).
- Berkas ter-track 222 -> 95. Di `apps/android/` hanya berkas ini yang berubah.
- Actions `Android arm64`: dipicu oleh push branch ini; hasilnya dilaporkan di chat, bukan di berkas ini.
- APK tidak berubah dan tidak perlu dipasang ulang; pemilik sudah menyetujui penghapusan permanen sisa OpenCut. Entri ini sudah digabung ke `opencut-android` bersama `freebuff/lapisan-foto` dan `freebuff/split-foto`.

## 2026-12-05, Claude, `opencut-android`
- Versi 0.17.0 (versionCode 23). Diuji pemilik: semua berjalan baik.
- Sudah ada: galeri, banyak proyek, klip video/foto, teks dan audio bebas, menu kontekstual, undo/redo, zoom, magnet, kunci, sembunyikan, gestur teks, ekspor.
- Ditambahkan: panduan kerja dua AI (`AGENTS.md`), CI untuk branch tugas.
- Berikutnya: lapisan foto (belum dimulai).
