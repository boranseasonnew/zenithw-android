# Third-party acknowledgements

ZenithW Android's own source remains under [AGPL-3.0-only](LICENSE).
Third-party libraries and bundled tools retain their respective licenses.

## AndroidX Compose Material Icons

The outlined vectors in
[OutlinedMaterialIcons.kt](app/src/main/java/space/zenithw/app/icons/OutlinedMaterialIcons.kt)
are adapted from [AndroidX Compose Material Icons Extended 1.7.8 sources](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-extended-android/1.7.8/material-icons-extended-android-1.7.8-sources.jar)
(SHA-256 `77b7e782a519a3e074fc91e09d59334ac1b815edd87d2e89c0c9ca7c95678e93`).
Copyright 2025 The Android Open Source Project.
The used vectors are grouped as internal extensions in the app's package. Their paths
and direction are preserved. The [Apache License, Version 2.0](app/src/main/assets/third_party/material-icons/LICENSE.txt)
is included in the APK at `assets/third_party/material-icons/LICENSE.txt`.

## Native browser transport candidate

Zenith links the curl 8.23.0 CLI against the Android curl-impersonate 2.3.2 static libraries from
[lexiforest/curl-impersonate](https://github.com/lexiforest/curl-impersonate/releases/tag/v2.3.2).
The yt-dlp adapter is independently implemented; it does not copy Seal code.
Exact source, archive and executable digests are recorded in
`native-curl-manifest.json`. All ten complete upstream component notices are
included in APK assets under `third_party/native-curl/`. See the
[provenance, notices and compatibility limits](docs/native-curl-NOTICES.md).

## WebP

Zenith rebuilds libwebp v1.6.0 from [the upstream source](https://github.com/webmproject/libwebp/tree/4fa21912338357f89e4fd51cf2368325b59e9bd9).
The five shared libraries replace the WebP components of the FFmpeg runtime.
See `assets/third_party/libwebp/COPYING` and `PATENTS` in the APK.

## Seal

- Project: [Seal by JunkFood02 and contributors](https://github.com/JunkFood02/Seal).
- Reference version: **v1.13.1**, commit
  [`a2d7e5d5819d0aa8b4f5dbb906731da283a28ed1`](https://github.com/JunkFood02/Seal/tree/a2d7e5d5819d0aa8b4f5dbb906731da283a28ed1).
- Source license: [GNU GPL version 3](https://github.com/JunkFood02/Seal/blob/a2d7e5d5819d0aa8b4f5dbb906731da283a28ed1/LICENSE).

Seal was studied as a behavioral and design reference for the 2.3.0 changes:

1. A minimal link-entry home screen and configuration that opens before metadata
   extraction completes.
2. Compact video/audio configuration, source-format selection and expandable controls.
3. Named yt-dlp command templates, task output, cancellation and restart.
4. Appearance, preview, remembered-choice, history and destination-folder preferences.
5. Discovery request timeouts, network preferences and unnecessary subtitle enumeration.

These behaviors were independently implemented in Zenith's existing Kotlin/Compose
architecture. **No Seal source files or source snippets, logo, icons, screenshots,
translations or APK binaries were copied into or bundled with this repository or its
APKs.** Zenith is not an official Seal build, and this acknowledgement does not imply
endorsement by Seal's maintainers. The application continues to be named Zenith.

The local APK was used only for static investigation; it is not a release asset or
runtime dependency. The pinned comparison, APK digest, source references and limits
of the performance conclusions are recorded in [the comparison report](docs/seal-comparison.md).

## Reuse policy

This acknowledgement is not a substitute for the license of any code actually reused.
If a later contribution incorporates Seal source, it must identify the exact origin
and modifications, retain the original copyright and license notices, include the
applicable license text, and meet the source-distribution obligations. GNU documents
specific GPLv3/AGPLv3 combination rules in
[License Compatibility and Relicensing](https://www.gnu.org/licenses/license-compatibility.en.html);
compatibility does not remove the obligations of the original license.

This document records the scope of the Seal comparison; it is not a legal opinion
or a claim that every dependency's distribution terms have been independently audited.
