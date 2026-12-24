# Sonora — Universal Music Player for Android

Pemutar musik Android native (Kotlin, Jetpack Compose, Material 3) yang dirancang kompatibel dengan **AOSP, Samsung One UI, LineageOS, Evolution X, crDroid**, dan ROM Android lainnya tanpa ketergantungan SDK proprietary vendor.

## Target & Kompatibilitas
- **Perangkat referensi**: Samsung Galaxy A21s (SM-A217F), Exynos 850, RAM 3 GB, Android 15 AOSP.
- **SDK**: `minSdk = 24` (Android 7.0+), `compileSdk = 37`, `targetSdk = 37`.
- **JDK**: Java 21 (Temurin).
- **Gradle**: Gradle 9.3.1 / AGP 9.1.1 / Kotlin 2.4.21.

## Build Lokal
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
Hasil Debug APK:
`app/build/outputs/apk/debug/app-debug.apk`

## Build di GitHub Actions
Workflow otomatis tersedia di `.github/workflows/android-ci.yml` menggunakan action terbaru (`actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v6`, `actions/upload-artifact@v7`) dengan instalasi eksplisit `platforms;android-37.0` dan `build-tools;37.0.0`.

### 1. Debug APK & Unit Test (Otomatis)
Berjalan otomatis setiap `push` ke branch `main`/`master`, `pull_request`, atau manual via tab **Actions → Android CI → Run workflow**.
- Artifact yang dihasilkan: **`sonora-debug-apk`** dan **`unit-test-reports`**.
- Tidak wajib menyiapkan secret apa pun: workflow otomatis membuat `debug.keystore` sementara di runner jika secret tidak tersedia.
- *(Opsional)* Tambahkan secret **`DEBUG_KEYSTORE_BASE64`** jika ingin tanda tangan APK Debug sama dengan SHA-1 Firebase Anda.

### 2. Release APK (Bertanda Tangan)
Berjalan saat push tag versi (`v1.0.0`) atau via **Run workflow** dengan mencentang `build_release`.

Tambahkan secret berikut di **Settings → Secrets and variables → Actions**:
| Nama Secret | Keterangan |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Isi file keystore upload (`alias: upload`) yang di-encode Base64 (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Password keystore |
| `KEY_PASSWORD` | Password key alias `upload` |

> **Keamanan**: Jangan pernah mengunggah file `.jks`, `.keystore`, atau `debug.keystore.base64` ke repository Git. Semua ekstensi tersebut sudah dimasukkan ke `.gitignore`.
