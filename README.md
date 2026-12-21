# BLOCK AI

Tahap 1: Android native foundation, floating bubble, dan one-shot screen capture.

## Konfigurasi
- Kotlin
- Android Gradle Plugin 8.7.3
- Kotlin Gradle Plugin 2.0.21
- Compile SDK 35
- Target SDK 35
- Minimum SDK 26 (Android 8.0)
- JDK 17
- Gradle 8.9

## Build lokal
Pastikan Android SDK dan Gradle 8.9 tersedia:

```bash
gradle assembleDebug
```

APK:
`app/build/outputs/apk/debug/app-debug.apk`

## Build GitHub Actions
Push repository ke branch `main`, lalu buka tab Actions. Workflow `BLOCK AI Android Build` akan menghasilkan artifact APK.

## Pengujian tahap 1
1. Install APK.
2. Buka BLOCK AI.
3. Tekan AKTIFKAN FLOATING BUBBLE.
4. Izinkan "Display over other apps".
5. Kembali ke aplikasi. Bubble B akan muncul.
6. Tekan IZINKAN SCREEN CAPTURE dan setujui dialog Android.
7. Screenshot satu kali disimpan di folder aplikasi:
   `Android/data/com.blockai/files/captures/block-ai-latest.png`

## Catatan
Screen capture ini hanya mengambil satu frame setelah persetujuan pengguna. Tahap ini belum mendeteksi grid, belum menjalankan solver, dan belum melakukan auto-drag. Accessibility Service sengaja belum ditambahkan.
