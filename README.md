<p align="center">
  <img src="docs/assets/zenithw-christmas-blink.png" width="88" height="88" alt="ZenithW logo">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22space.zenithw.app.stable%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fboranseasonnew%2Fzenithw-android%22%2C%22author%22%3A%22boranseasonnew%22%2C%22name%22%3A%22ZenithW%22%7D">Obtainium</a> · <a href="https://boranseasonnew.github.io/zenithw-android/">ZenithW F-Droid repo</a></p>

<p align="center">
  Save media. Keep it simple.<br>
  A native, open-source Android media downloader and local media workspace.
</p>

<p align="center">
  <a href="https://github.com/boranseasonnew/zenithw-android/releases/latest"><img src="https://img.shields.io/github/v/release/boranseasonnew/zenithw-android?style=flat-square&label=Latest%20release" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0 or later">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
  <a href="https://github.com/boranseasonnew/zenithw-android/releases"><img src="https://img.shields.io/github/downloads/boranseasonnew/zenithw-android/total?style=flat-square&label=GitHub%20downloads" alt="GitHub release downloads"></a>
</p>

<p align="center"><sub>The download counter counts GitHub release asset downloads across all releases. It does not represent unique users or installs from other stores.</sub></p>

<p align="center">
  <a href="https://github.com/boranseasonnew/zenithw-android/releases/latest">Download APK</a> ·
  <a href="https://zenithw.space">Website</a> ·
  <a href="https://github.com/boranseasonnew/zenithw-android/issues">Issues</a> ·
  <a href="https://github.com/boranseasonnew/zenithw">Main project</a>
</p>

**README languages:** [English](README.md) · [Türkçe](tr-readme.md) · [Azərbaycan dili](README_AZ.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Tiếng Việt](README_VI.md) · [हिन्दी](README_HI.md) · [Русский](README_RU.md) · [Bahasa Indonesia](README_ID.md) · [Português (Brasil)](README_PT_BR.md)

---

ZenithW Android is a native application built with **Kotlin and Jetpack Compose**. It combines yt-dlp-based downloads with a set of local media tools powered by FFmpeg. Downloads use your device's own network connection; local conversion and editing operate on files you select on the device.

It is part of the wider [ZenithW project](https://zenithw.space), alongside the web and Windows applications. The Android app is maintained in this repository and has its own release cycle.

## Features

### Downloads and format control
- Download supported video and audio sources through the bundled yt-dlp engine.
- Choose from formats, resolutions, audio qualities and codecs actually offered by the source.
- Save audio as formats such as MP3, M4A, Opus, WAV or FLAC when the source and engine support the requested output.
- Select playlist entries, source chapters or clip ranges instead of always taking the entire item.
- Download available subtitles, including automatic subtitles where provided.
- Optionally process SponsorBlock categories when source data is available.
- Embed supported metadata, chapters and cover artwork; save a thumbnail separately.
- Use custom yt-dlp arguments and reusable download settings.

### Queue and download management
- Add links by pasting them or sharing text links from other Android apps.
- Add multiple links, import a bounded TXT list and review duplicates before starting.
- Manage a persistent queue with priorities, reordering and configurable concurrency (1–5 simultaneous downloads; default 2).
- Configure scheduled work and conditions such as Wi-Fi, unmetered network and charging.
- Follow progress, retry eligible temporary failures, cancel work and inspect privacy-conscious task logs.
- Keep download history and review the files saved by the app.

### Library and file organization
- Search and filter saved entries; switch between list and grid layouts.
- Sort by available details such as date, media type, resolution or status.
- Mark favorites and organize items into collections.
- Select multiple entries for sharing or export.
- Review duplicates before downloading another copy.
- Remove a history entry separately from permanently deleting its underlying file.

### Local media tools
Tools work with files that you choose on your device, using Android's Storage Access Framework and the bundled FFmpeg capabilities.

- Convert supported video to MP4 (H.264/AAC) and extract audio to MP3, M4A, WAV or FLAC.
- Remux compatible streams between MP4 and MKV containers without re-encoding.
- Mute a video, trim a clip using stream copy where possible, or use accurate re-encoding cuts when needed.
- Create GIF and animated WebP clips with bounded duration, dimensions and frame rates.
- Convert SRT and VTT subtitles, adjust timing, attach supported subtitle tracks or burn subtitles into video when the required encoder/filter is available.
- Check available FFmpeg encoders and filters before offering dependent operations. Original input files are not overwritten by these tools.

### Profiles, sessions and settings
- Save source-specific format profiles and use optional Smart Mode suggestions with manual control.
- Customize file naming, output folders, download behavior, themes and network preferences.
- Configure proxy, User-Agent and IP-family preferences where supported.
- Import Netscape-format cookies or save a browser session for sources that require authentication. Stored session data is encrypted with Android Keystore.
- Export and restore supported settings backups. Sensitive session secrets, passwords, proxy credentials, encryption keys and Android folder grants are excluded.
- Use Storage Guard to review eligible private temporary leftovers before cleanup.

## Privacy and responsible use

- No ZenithW account is required.
- The Android app contains no ads or analytics SDKs and does not rely on a paid ZenithW cloud download service.
- Downloads use the device's own network connection.
- Local media conversion and editing run on the device; selected media files are not uploaded to ZenithW for processing.
- Cookies and session data are sensitive. Keep them private and never attach them to public bug reports.

Only download content that you own or are authorized to save. Respect copyright, privacy and the terms of the source platform. ZenithW is an independent project and is not affiliated with the services from which users may download content.

## Download and installation

1. Open [the latest GitHub release](https://github.com/boranseasonnew/zenithw-android/releases/latest).
2. Download the APK that matches your device's CPU architecture.
3. Verify the APK against the SHA-256 values in `SHA256SUMS.txt` included with the release.
4. Install the APK. Android may ask you to allow installation from the app you used to open the file.

| APK architecture | Typical target |
| --- | --- |
| `arm64-v8a` | Most modern Android phones and tablets |
| `armeabi-v7a` | Compatible 32-bit ARM devices |
| `x86_64` | Compatible x86-64 devices and emulators |

**Requirements:** Android 7.0 or later (API 24+). Install the GitHub stable APK over the matching GitHub stable edition to update it while retaining its app identity. Preview and F-Droid editions use separate application identities and are not interchangeable with the stable build.

## Languages

The Android application's interface currently supports **Turkish, English, German, French and Russian**.

This repository also provides translated README files in eight additional languages. A translated README does **not** mean that the app interface is available in that language. In particular, Azerbaijani is not currently an in-app language; Azerbaijani-speaking users can choose **Turkish** in the app.

## Build from source

The project uses JDK 17, Android SDK Platform 36 and Android Build Tools 36.0.0. Set ANDROID_HOME to the SDK directory. Install Git, CMake, Ninja and Android NDK 28.2.13676358 to build libwebp v1.6.0 for the embedded FFmpeg archive.

```bash
python3 scripts/package_native_curl.py
python3 scripts/build_webp.py
./gradlew --no-daemon :app:assembleDebug
```

On Windows, use:

```powershell
python scripts/package_native_curl.py
python scripts/build_webp.py
.\gradlew.bat --no-daemon :app:assembleDebug
```

The native browser-transport packaging script downloads pinned upstream release artifacts and verifies their recorded hashes and provenance before packaging. It is not a source rebuild of those upstream native binaries. Signed stable releases are produced by [GitHub Actions](.github/workflows/android-release.yml).

## Compatibility notes and limitations

- Supported formats and available quality options depend on each source, its current access rules and the streams it provides.
- Login requirements, expired sessions, regional restrictions, rate limits, anti-bot checks and upstream changes can prevent a download. No downloader can guarantee that every link will work.
- DRM-protected streams are not supported.
- Stream-copy trimming follows keyframes and may not cut at the exact requested frame. Accurate cuts require re-encoding and take longer.
- GIF/WebP exports are intentionally limited by duration, dimensions and frame rate.
- Subtitle rendering and other encoder-dependent features appear only when the bundled FFmpeg build provides the required capability.
- The 3.1.4 build checks 16 KB ELF alignment in the APK and nested native archives. See [native build details](docs/native-curl-NOTICES.md).
- A successful build or automated test does not mean every Android device, storage provider, network or source has been tested.

## Documentation

- [All releases and changelogs](https://github.com/boranseasonnew/zenithw-android/releases)
- [Android 3.1.0 implementation and verification report](docs/android-3.1.0-report.md)
- [F-Droid packaging status and build notes](docs/FDROID.md)
- [Native browser transport provenance and limitations](docs/native-curl-NOTICES.md)
- [Third-party acknowledgements](THIRD_PARTY_NOTICES.md)
- [Release signing certificate fingerprint](release-certificate.sha256)

The F-Droid edition is a separate build variant. Its packaging/inclusion review is documented in [docs/FDROID.md](docs/FDROID.md); this repository does not claim that the app is already approved or published by F-Droid.

## Contributing

Bug reports, translations, documentation improvements and code contributions are welcome. Before opening an issue, check existing reports. Include the app version, Android version, device architecture and relevant redacted logs. **Do not share cookies, passwords, private URLs or session files.**

[Open an issue](https://github.com/boranseasonnew/zenithw-android/issues) · [View the source](https://github.com/boranseasonnew/zenithw-android)

## License and acknowledgements

ZenithW Android is licensed under **[GNU Affero General Public License v3.0 only (AGPL-3.0-only)](LICENSE)**. Third-party libraries and bundled tools retain their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and the native dependency notices.

Seal v1.13.1 was studied as a behavioral and design reference during development. No Seal source code or visual assets are bundled with this application. See the [Seal comparison](docs/seal-comparison.md) for scope and details.

---

<p align="center">Built independently by <a href="https://github.com/boranseasonnew">boranseason</a> · <a href="https://zenithw.space">zenithw.space</a></p>
