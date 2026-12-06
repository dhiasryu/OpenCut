# Catatan serah terima

Entri terbaru di atas. Setiap tugas menambah satu entri singkat:
tanggal, AI, branch, versi, yang diubah, status Actions, status uji perangkat, sisa pekerjaan.

## 2026-12-06, Freebuff, `freebuff/bersihkan-sisa-opencut`
- Versi tetap 0.17.0 (versionCode 23): tidak ada perubahan kode aplikasi, hanya pembersihan repo.
- Dihapus: sisa OpenCut yang tidak berhubungan dengan Ias Motion (`apps/web`, `apps/desktop`, `apps/api`, `crates`, `brand`, `changelog`, `.moon`, `moon.yml`, `.prototools`, `bunfig.toml`, `Cargo.*`, `.vscode`, `.tokeignore`, `.env.example`, workflow `bun-ci.yml` dan `media-deps.yml`, dokumen komunitas di `.github`).
- Ditulis ulang: `README.md` dan `.gitignore` khusus Android. Disesuaikan: `AGENTS.md` (ruang lingkup + bagian Kolaborasi Multi-AI).
- Berkas ter-track 222 -> 95. Di `apps/android/` hanya berkas ini yang berubah.
- Actions `Android arm64`: dipicu oleh push branch ini; hasilnya dilaporkan di chat, bukan di berkas ini.
- Belum: APK tidak berubah dan tidak perlu dipasang ulang; penghapusan `crates/` menunggu keputusan pemilik sebelum digabung ke `opencut-android`.

## 2026-12-05, Claude, `opencut-android`
- Versi 0.17.0 (versionCode 23). Diuji pemilik: semua berjalan baik.
- Sudah ada: galeri, banyak proyek, klip video/foto, teks dan audio bebas, menu kontekstual, undo/redo, zoom, magnet, kunci, sembunyikan, gestur teks, ekspor.
- Ditambahkan: panduan kerja dua AI (`AGENTS.md`), CI untuk branch tugas.
- Berikutnya: lapisan foto (belum dimulai).
