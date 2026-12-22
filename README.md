# Remote Status App

Aplikasi Android sederhana (Kotlin) untuk menampilkan status **ON/OFF** aplikasi berdasarkan file `status.json` di repository GitHub. Status dapat diubah secara manual melalui GitHub Actions, dan APK didistribusikan lewat GitHub Releases.

## Fitur
- Mengecek status aplikasi dari URL GitHub Raw (`status.json`).
- Menampilkan halaman **ONLINE** saat `enabled: true`.
- Menampilkan halaman **OFFLINE** (dinonaktifkan administrator) saat `enabled: false`.
- Menampilkan pesan **koneksi gagal** + tombol **Coba Lagi** jika status tidak bisa diverifikasi.
- Tanpa backend, tanpa database, tanpa login.
- Cache diminimalkan (request no-cache + cache-buster) agar perubahan status cepat terdeteksi.

## Struktur Penting
- `app/` - source code Android (Kotlin)
- `status.json` - file status yang dibaca aplikasi
- `.github/workflows/set-status.yml` - workflow manual untuk mengubah status ON/OFF
- `.github/workflows/build-apk.yml` - workflow build APK & upload ke GitHub Releases (saat tag)

## 1. Persiapan Repository GitHub
1. Buat repository baru di GitHub (mis. `remote-status-app`).
2. Upload/push seluruh isi folder proyek ini ke repository tersebut (branch `main`).
3. Pastikan file `status.json` ada di root repository.

Contoh `status.json`:
```json
{
  "enabled": true,
  "message": "Aplikasi sedang aktif."
}
```

## 2. Atur URL Status di Aplikasi
Aplikasi membaca status dari GitHub Raw URL. Edit file berikut:

`app/src/main/java/com/example/remotestatusapp/MainActivity.kt`

Ubah nilai `statusUrl` menjadi URL raw repository Anda:

```kotlin
private val statusUrl =
    "https://raw.githubusercontent.com/USERNAME/REPO/main/status.json"
```

Contoh:
```kotlin
private val statusUrl =
    "https://raw.githubusercontent.com/aldiexample/remote-status-app/main/status.json"
```

> Catatan: Gunakan branch yang benar (`main`/`master`) dan pastikan repository dapat diakses publik (atau raw URL dapat diakses oleh perangkat).

Setelah mengubah URL, commit & push perubahan tersebut.

## 3. Build APK (Otomatis via GitHub Actions)
Workflow `Build Android APK` akan berjalan otomatis saat:
- push ke `main`/`master`,
- pull request,
- atau dijalankan manual (`workflow_dispatch`).

### Cara menjalankan manual
1. Buka tab **Actions** di repository GitHub.
2. Pilih workflow **Build Android APK**.
3. Klik **Run workflow**.

Hasil build dapat diunduh dari:
- **Artifacts** pada run workflow (file `RemoteStatusApp-debug`), atau
- **GitHub Releases** (jika build dipicu oleh tag `v*`, lihat langkah di bawah).

## 4. Rilis APK ke GitHub Releases
Untuk menerbitkan APK ke halaman **Releases**:

1. Pastikan kode sudah di-push ke GitHub.
2. Buat tag versi dan push tag-nya:

```bash
git tag v1.0.0
git push origin v1.0.0
```

3. Workflow `Build Android APK` akan berjalan untuk tag tersebut dan mengunggah `app-debug.apk` ke **GitHub Releases**.
4. Buka tab **Releases** di repository untuk mengunduh APK.

## 5. Mengubah Status Aplikasi (ON/OFF) via GitHub Actions
Workflow `Set App Status` dipakai untuk mengaktifkan/menonaktifkan aplikasi dengan memperbarui `status.json`.

### Langkah
1. Buka tab **Actions** di repository GitHub.
2. Pilih workflow **Set App Status**.
3. Klik **Run workflow**.
4. Isi input:
   - `enabled`: pilih `true` (ON) atau `false` (OFF)
   - `message`: pesan saat aplikasi aktif (opsional)
5. Klik **Run workflow** untuk menjalankan.

Workflow akan meng-commit perubahan `status.json` ke repository. Aplikasi akan membaca status terbaru saat dibuka (atau saat tombol **Coba Lagi** ditekan).

## 6. Perilaku Aplikasi
- **Saat dibuka:** aplikasi memeriksa `status.json` dari GitHub.
- **`enabled: true`:** tampil "Aplikasi Aktif" + status **ONLINE**.
- **`enabled: false`:** tampil "Aplikasi sedang dinonaktifkan oleh administrator." + status **OFFLINE**.
- **Gagal ambil status (internet/server/format salah):** tampil pesan koneksi/validasi gagal dan tombol **Coba Lagi**.
- Aplikasi **tidak** dianggap aktif jika status gagal diverifikasi.

## 7. Build Lokal (Opsional)
Jika ingin build di komputer sendiri:
- Install **JDK 17**
- Install **Android SDK** (Platform 34, Build-Tools 34.0.0)
- Jalankan:

```bash
# Windows
gradlew.bat assembleDebug

# Linux/macOS
./gradlew assembleDebug
```

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Catatan Keamanan/Operasional
- Ini adalah kontrol status sederhana berbasis file publik; jangan gunakan untuk kontrol keamanan kritis.
- Untuk respon lebih cepat, aplikasi memakai parameter cache-buster dan header no-cache.
- Pastikan `statusUrl` di aplikasi menunjuk ke repository yang sama dengan yang Anda kelola.
