# Remote Status App

Aplikasi Android (Kotlin) yang menampilkan status **ON/OFF** dan konten yang dapat dikonfigurasi dari jarak jauh melalui file `status.json` di repository GitHub. Aplikasi mengambil konfigurasi saat dibuka, saat kembali ke foreground, secara berkala saat aktif, dan saat tombol **Muat Ulang** ditekan.

APK cukup dipasang **sekali** untuk pembaruan konfigurasi/konten remote yang didukung. APK baru hanya diperlukan jika implementasi native Android berubah.

## Fitur

- **Remote ON/OFF**: aktif/nonaktifkan aplikasi dari GitHub (layar maintenance saat OFF).
- **Konten remote dinamis**: judul/pesan maintenance, pesan sambutan, pengumuman, deskripsi, label/deskripsi menu, dan visibilitas fitur (home/about/settings).
- **Pembaruan otomatis**: cek saat launch, saat resume/foreground, periodik (interval wajar), dan manual lewat tombol Muat Ulang.
- **Cache & fallback aman**: konfigurasi terakhir yang valid disimpan lokal. Jika jaringan gagal, aplikasi memakai cache (dengan indikator) bila tersedia; jika belum pernah ada cache valid, aplikasi menampilkan error koneksi dan tombol Coba Lagi (tidak menganggap aktif).
- **Validasi & kompatibilitas**: JSON divalidasi, field opsional punya default, kompatibel mundur dengan `status.json` lama (`enabled` + `message`).
- **Kontrol versi minimum**: `min_supported_version_code` dapat memaksa layar "Pembaruan Diperlukan".
- **UI state jelas**: loading, aktif, maintenance/OFF, error koneksi, info pembaruan terakhir.
- **Pengaturan lokal fungsional**: toggle notifikasi (disimpan lokal) dan mode gelap (disimpan lokal, diterapkan via DayNight).
- Tanpa backend/database/login berbayar. Sumber remote: GitHub Raw.

## Batasan penting (keamanan)

- Konfigurasi remote **hanya** mengontrol perilaku/konten yang sudah diimplementasikan di APK.
- Mengubah JSON **tidak** bisa menambah fitur native Kotlin/Android baru, mengubah resource biner, atau mengeksekusi kode arbitrer.
- Aplikasi **tidak** mengeksekusi script/kode yang diunduh. Hanya JSON konfigurasi yang diparse.
- Tidak ada token/credential GitHub di dalam APK.

## Struktur proyek

- `app/src/main/java/com/example/remotestatusapp/MainActivity.kt` - UI state machine, refresh lifecycle, penerapan config.
- `app/src/main/java/com/example/remotestatusapp/config/RemoteConfig.kt` - model + parsing/validasi JSON (aman & backward-compatible).
- `app/src/main/java/com/example/remotestatusapp/config/ConfigFetcher.kt` - fetch HTTP (timeout, no-cache, cache-buster).
- `app/src/main/java/com/example/remotestatusapp/config/ConfigRepository.kt` - cache lokal (SharedPreferences) + timestamp update terakhir.
- `app/src/main/res/layout/activity_main.xml` - layout UI (loading/blocked/app).
- `app/src/main/res/values/` - string, warna, tema (DayNight).
- `status.json` - konfigurasi remote yang dibaca aplikasi.
- `.github/workflows/set-status.yml` - workflow admin untuk update `status.json`.
- `.github/workflows/build-apk.yml` - CI: test, lint, build APK, (opsional) signed release.

## Skema konfigurasi remote (`status.json`)

```json
{
  "config_version": 1,
  "enabled": true,
  "min_supported_version_code": 1,
  "maintenance": {
    "title": "Pemeliharaan",
    "message": "Aplikasi sedang dalam pemeliharaan. Silakan coba lagi nanti."
  },
  "app": {
    "welcome_title": "Selamat Datang",
    "welcome_message": "Aplikasi siap digunakan.",
    "announcement": "Pengumuman penting",
    "about_description": "Deskripsi aplikasi...",
    "home_menu_label": "Beranda",
    "about_menu_label": "Tentang",
    "settings_menu_label": "Pengaturan",
    "about_menu_description": "Informasi tentang aplikasi",
    "settings_menu_description": "Atur preferensi aplikasi"
  },
  "features": {
    "home": true,
    "about": true,
    "settings": true
  },
  "last_updated": "2026-01-01T00:00:00Z"
}
```

Kompatibilitas mundur: format lama `{"enabled": false, "message": "..."}` tetap didukung (`message` dipakai sebagai maintenance message).

## Apa yang bisa diubah tanpa install APK baru

- ON/OFF aplikasi.
- Judul/pesan maintenance.
- Pesan sambutan, pengumuman, deskripsi.
- Label/deskripsi menu yang didukung.
- Visibilitas fitur (home/about/settings).
- `min_supported_version_code` (untuk memaksa upgrade).

## Apa yang butuh APK baru

- Perubahan kode Kotlin/Java, layout/resource native, dependensi, izin, ikon, atau perilaku baru apa pun yang belum ada di APK.
- Perubahan `applicationId` (tidak dilakukan; harus tetap sama).

## Cara mengaktifkan / menonaktifkan & mengubah pesan (GitHub Actions)

1. Buka tab **Actions** di repository.
2. Pilih workflow **Set App Status / Remote Config**.
3. Klik **Run workflow**.
4. Isi input (`enabled`, judul/pesan maintenance, welcome, announcement, dll).
5. Jalankan. Workflow akan memvalidasi JSON, menulis `status.json`, dan commit hanya jika ada perubahan.

Catatan:
- Workflow memakai `env` untuk input (aman dari shell injection) dan Python untuk generate/validasi JSON.
- Permission minimal: `contents: write`.
- Update `status.json` **tidak** memicu build APK (workflow build dipicu hanya oleh perubahan kode/app/gradle).

## Perilaku aplikasi

- **Saat dibuka / resume / periodik / tombol Muat Ulang**: ambil `status.json` dari GitHub Raw.
- **`enabled: true`**: tampilkan UI normal dengan konten remote.
- **`enabled: false`**: tampilkan layar maintenance dengan judul/pesan remote + tombol Coba Lagi + Keluar.
- **Gagal verifikasi status**: jangan anggap aktif. Tampilkan error + Coba Lagi. Jika ada cache valid sebelumnya, pakai cache dan tampilkan peringatan.
- **Versi di bawah minimum**: tampilkan layar "Pembaruan Diperlukan".

## Konfigurasi URL status

URL default di-set via `BuildConfig.STATUS_URL` (di `app/build.gradle.kts`) ke:
`https://raw.githubusercontent.com/ochirame/remote-status-app/main/status.json`

Untuk fork/repo lain, ubah nilai `STATUS_URL` di `app/build.gradle.kts` lalu build APK baru.

## Build & test (lokal)

Prasyarat: JDK 17, Android SDK (Platform 34, Build-Tools 34.0.0).

```bat
:: Windows
gradlew.bat testDebugUnitTest
gradlew.bat lintDebug
gradlew.bat assembleDebug
```

```bash
# Linux/macOS
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Output APK debug: `app/build/outputs/apk/debug/app-debug.apk`

## Signed release APK (GitHub Actions / Secrets)

Workflow `Build Android APK` mendukung signed release APK **tanpa commit keystore**.

Siapkan GitHub Secrets:
- `SIGNING_KEYSTORE_BASE64` (base64 dari file `.jks`)
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Perilaku workflow:
- Selalu: unit test + lint + build debug APK + upload artifact.
- Jika secrets signing tersedia (bukan PR): build **signed release** APK, verifikasi signature (`apksigner verify`), upload artifact.
- Push ke `main` (kode/app/gradle): update release stabil **`latest`** (URL stabil) dengan APK signed terbaru.
- Tag `v*`: publish release versioned.
- Perubahan `status.json` saja **tidak** memicu workflow build.

Catatan penting:
- Jangan commit file `.jks`/`.keystore` atau credential (sudah di-ignore).
- Pertahankan `applicationId` tetap sama.
- Naikkan `versionCode` (dan `versionName`) saat merilis APK yang dimaksudkan untuk upgrade instalasi existing.

## GitHub Actions

- **Set App Status / Remote Config** (`.github/workflows/set-status.yml`): update konfigurasi remote (manual). Validasi JSON, minimal permission, no-op jika tidak berubah.
- **Build Android APK** (`.github/workflows/build-apk.yml`): test, lint, build debug, signed release + verify (jika secrets ada), upload artifacts, publish release stabil/latest untuk perubahan kode.

## Catatan operasional

- Kontrol status bergantung pada ketersediaan GitHub Raw dan koneksi perangkat; desainnya fail-closed saat belum ada cache valid.
- Interval refresh periodik dibuat wajar untuk menghindari request berlebihan; ada throttle minimum antar-fetch.
