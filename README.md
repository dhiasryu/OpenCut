# Ias Motion

Editor video Android native untuk konten ilustrasi (speedpaint, tren). Ringan, offline, tanpa iklan, pelacak, dan **tanpa izin INTERNET**.

Repo ini hanya berisi aplikasi Android. Sisa kode OpenCut (web, desktop, api, Rust) sudah dihapus.

## Isi repo

| Lokasi | Isi |
|---|---|
| `apps/android/` | Aplikasi Android (Kotlin + Jetpack Compose, minSdk 29, arm64-v8a) |
| `apps/android/PANDUAN.md` | Susunan kode, perilaku fitur yang disepakati, rencana |
| `apps/android/CATATAN.md` | Catatan serah terima: tugas terakhir dan yang belum diuji |
| `AGENTS.md` | Aturan kerja untuk semua asisten AI |
| `.github/workflows/android.yml` | CI "Android arm64": unit test, APK rilis, pemeriksaan izin |

## Build

Butuh JDK 17, Gradle 8.14.3, dan Android SDK 36. Dari `apps/android/`:

```sh
gradle :app:testDebugUnitTest :app:assembleRelease
```

APK rilis: `apps/android/app/build/outputs/apk/release/`. Penandatanganan memakai berkas kunci dari variabel lingkungan/secret CI; tidak ada kunci yang disimpan di repo.

## Kontribusi

Proyek pribadi. Sebelum mengubah apa pun, baca `AGENTS.md` dan `apps/android/PANDUAN.md`.

## Lisensi

[MIT](LICENSE). Proyek ini berasal dari OpenCut (MIT).
