<p align="center">
  <img src="docs/assets/zenithw-christmas-blink.png" width="88" height="88" alt="ZenithW logo">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22space.zenithw.app.stable%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fboranseasonnew%2Fzenithw-android%22%2C%22author%22%3A%22boranseasonnew%22%2C%22name%22%3A%22ZenithW%22%7D">Obtainium</a> · <a href="https://boranseasonnew.github.io/zenithw-android/">ZenithW F-Droid repo</a></p>

<p align="center">Simpan media. Tetap sederhana.<br>Pengunduh media Android sumber terbuka dengan alat pemrosesan media lokal.</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/latest"><img src="https://img.shields.io/github/v/release/boranseasonnew/zenithw-android?style=flat-square&label=Latest%20release" alt="Rilis terbaru"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**Bahasa README:** [English](README.md) · [Türkçe](tr-readme.md) · [Azərbaycan dili](README_AZ.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Tiếng Việt](README_VI.md) · [हिन्दी](README_HI.md) · [Русский](README_RU.md) · [Bahasa Indonesia](README_ID.md) · [Português (Brasil)](README_PT_BR.md)

---

ZenithW Android adalah aplikasi Android native yang dibuat dengan **Kotlin dan Jetpack Compose**. Aplikasi ini menggunakan yt-dlp untuk mengunduh video dan audio dari sumber yang didukung, serta FFmpeg untuk memproses file media pilihan Anda langsung di perangkat. Unduhan menggunakan koneksi jaringan perangkat Anda sendiri.

## Fitur utama

- **Unduh video dan audio:** pilih format, resolusi, kualitas audio, dan codec yang benar-benar tersedia dari sumber.
- **Playlist dan antrean:** tambahkan beberapa tautan, pilih item playlist, serta atur prioritas dan jumlah unduhan bersamaan.
- **Subtitle dan metadata:** unduh subtitle yang tersedia, termasuk subtitle otomatis jika disediakan sumber; sematkan sampul, bab, dan metadata yang didukung.
- **SponsorBlock:** pemrosesan kategori segmen sponsor bersifat opsional jika data sumber tersedia.
- **Alat media lokal:** remux MP4/MKV, bisukan dan potong video, ekstrak audio, buat GIF dan WebP animasi.
- **Alat subtitle:** konversi SRT/VTT, geser waktu, tambahkan track subtitle yang kompatibel, atau bakar subtitle ke video jika encoder/filter tersedia.
- **Perpustakaan:** pencarian, filter, favorit, koleksi, berbagi, ekspor, dan riwayat.
- **Pengaturan:** profil unduhan, saran Smart Mode opsional, nama file, jaringan, dan tema.
- **Sesi:** impor cookie format Netscape atau simpan sesi browser. Data sesi dienkripsi menggunakan Android Keystore.

## Privasi

Akun ZenithW tidak diperlukan. Aplikasi tidak memiliki iklan atau analytics SDK dan tidak bergantung pada layanan unduhan cloud ZenithW berbayar. Unduhan menggunakan jaringan perangkat sendiri; pemrosesan media lokal dilakukan di perangkat. Jaga kerahasiaan cookie dan data sesi.

## Unduh dan instal

Buka [rilis GitHub terbaru](https://github.com/boranseasonnew/zenithw-android/releases/latest), lalu unduh APK yang sesuai dengan arsitektur perangkat. Memerlukan **Android 7.0 atau lebih baru (API 24+)**.

- `arm64-v8a`: sebagian besar ponsel dan tablet Android modern.
- `armeabi-v7a`: perangkat ARM 32-bit yang kompatibel.
- `x86_64`: perangkat dan emulator x86-64 yang kompatibel.

Verifikasi SHA-256 APK menggunakan `SHA256SUMS.txt` yang disertakan dalam rilis.

## Bahasa aplikasi

Antarmuka aplikasi saat ini mendukung **bahasa Turki, Inggris, Jerman, Prancis, dan Rusia**. README berbahasa Indonesia tidak berarti antarmuka aplikasi juga tersedia dalam bahasa Indonesia. Bahasa dokumentasi dan bahasa di dalam aplikasi merupakan hal yang berbeda.

## Batasan

Format yang tersedia bergantung pada sumber dan aturan aksesnya. Stream yang dilindungi DRM tidak didukung dan tidak ada jaminan semua tautan dapat diunduh. Kompatibilitas native penuh pada perangkat dengan **halaman memori 16 KB** belum diverifikasi. Pemotongan stream-copy mengikuti keyframe; pemotongan akurat memerlukan encoding ulang.

## Build dari source

Memerlukan JDK 17, Android SDK Platform 36, dan Build Tools 36.0.0.

```bash
python3 scripts/package_native_curl.py
python3 scripts/build_webp.py
./gradlew --no-daemon :app:assembleDebug
```

[Source GitHub](https://github.com/boranseasonnew/zenithw-android) · [Rilis](https://github.com/boranseasonnew/zenithw-android/releases) · [Laporkan masalah](https://github.com/boranseasonnew/zenithw-android/issues)

Proyek ini menggunakan lisensi **AGPL-3.0-only**. Komponen pihak ketiga tetap menggunakan lisensinya masing-masing; lihat [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Unduh hanya konten yang Anda miliki atau diizinkan untuk disimpan.
