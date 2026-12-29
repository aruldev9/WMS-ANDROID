# Semoga Makmur Android (Native Shell)

Aplikasi Android Native (Kotlin + Jetpack Compose + WebView) yang menyamakan fitur native **Semoga Makmur iOS**:

- **Header & Bottom Bar Native** (`NativeHeaderBar.kt` & `NativeBottomBar`) dengan dukungan Light & Dark Mode.
- **Bluetooth Printer Thermal** (`NativeBluetoothPrinter.kt` — SPP / ESC-POS + pemilih printer di Pengaturan).
- **Scanner Barcode / QR** (`NativeScannerActivity.kt` — CameraX + MLKit, mode sekali scan & *continuous scan* dengan overlay feedback).
- **Kamera Foto** (`NativePhotoCameraActivity.kt` — CameraX -> JPEG Base64).
- **Lokasi GPS** (`NativeGeolocationHelper.kt` — `FusedLocationProviderClient`).
- **Notifikasi Lokal** (`NativeNotificationHelper.kt` — support Android 13+ `POST_NOTIFICATIONS`).

## Build APK Otomatis di GitHub Actions

Workflow sudah tersedia di `.github/workflows/build-apk.yml`.
Setiap `push` ke branch `main` / `master`:
1. GitHub Actions menjalankan `gradle assembleDebug assembleRelease --no-daemon`.
2. File `.apk` dapat langsung diunduh dari tab **Actions → Artifacts** (`SemogaMakmur-debug-apk` dan `SemogaMakmur-release-apk`).

## Push ke Repository GitHub Baru

```bash
cd semoga-makmur-android
git init
git add .
git commit -m "Initial Android native app with Bluetooth, Scanner, Camera, GPS, and Notifications"
git branch -M main
git remote add origin https://github.com/USERNAME/semoga-makmur-android.git
git push -u origin main
```
