# Android native HTTP runtime

Zenith builds the Android command-line tool using the full static library from
[lexiforest/curl-impersonate v2.3.2](https://github.com/lexiforest/curl-impersonate/releases/tag/v2.3.2)
to provide a supported browser TLS profile independently of Python's OpenSSL.
This integration is independently implemented; no Seal application code is copied.

`native-curl-manifest.json` pins upstream commit
`5b1c3542fc7fc0e9fe623a6c9a848d16f92fe99a`, the four release archive SHA-256
digests, each executable digest, architecture, interpreter and dependencies,
and the complete upstream license file digests. The selected profile is
`chrome136`, which is included in this release. Changing the pin requires
reviewing and verifying all of these records again.

Run `python scripts/package_native_curl.py` before the Android build. This
script uses Git, Python and Android NDK 28.2.13676358. It downloads from the pinned official HTTPS release, verifies
archive and member hashes, reads only named regular files without extracting
archive paths, and checks each Android PIE ELF before writing
`app/src/main/jniLibs/<abi>/libzenithcurl.so`. Downloaded executables are not run
by the packaging script. CI must additionally execute `--version` and a local
HTTPS fixture on Android to verify the actual runtime integration.

The full, unmodified upstream `LICENSE`, `LICENSE_BORINGSSL`, `LICENSE_BROTLI`,
`LICENSE_CARES`, `LICENSE_CURL`, `LICENSE_NGHTTP2`, `LICENSE_NGHTTP3`,
`LICENSE_NGTCP2`, `LICENSE_ZLIB`, and `LICENSE_ZSTD` files are packaged at
`assets/third_party/native-curl/`, alongside generated `provenance.json`.
These notices cover curl-impersonate and its bundled components; consult the
complete individual notices for terms, copyrights, and acknowledgments.
Some release notices cover components not linked into the Android variant.
The files are preserved rather than replacing their terms with this summary.

The rebuilt Android executables target API 24 and depend on Android's `libc`,
`libdl`, `libm`, and `libc++_shared.so`. Zenith already ships the latter with
its Python/aria2 runtime; subprocesses must retain its existing
`LD_LIBRARY_PATH`. This dependency must be tested for all supported ABIs.
Upstream's Android build uses the system threaded DNS resolver, so the
integration does not substitute public DNS servers or bypass the device VPN.
TLS certificate checks remain enabled; the HTTP adapter supplies the existing
Python CA bundle explicitly rather than relying on upstream build-machine paths.

## 3.1.4 packaging

The unmodified Android executables have 4 KiB alignment. Their original pins
remain in the manifest for license and archive checks. The APK uses a separate
16 KiB-aligned executable. The build applies the CLI and header changes from
the pinned curl-impersonate patch to curl 8.23.0, compiles the client with
the NDK and links the official full static archive. The manifest pins these
inputs and the resulting executables separately in `static_sha256` and
`linked_sha256` (Linux), with a separate `windows_linked_sha256` for the Windows NDK. No TLS library is compiled from scratch by this recipe.
Run `python scripts/check_apk_elf.py path/to/app.apk` after packaging.

Static artifact checks and local adapter tests do not prove that a particular
site accepts a particular real phone's network path, VPN or account cookies.
Keep real-device download verification separate from packaging checks.
