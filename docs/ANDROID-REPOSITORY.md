# ZenithW's Android repository

[Choose a repository](https://boranseasonnew.github.io/zenithw-android/) for the CPU of your device. Add only one of the three sources. In F-Droid, go to Settings → Repositories → + and scan the QR code or paste the full address, including the fingerprint.

This independent channel carries the original GitHub stable APKs (`space.zenithw.app.stable`). They retain optional engine updates. The separate [F-Droid inclusion request](https://gitlab.com/fdroid/rfp/-/work_items/4542) concerns a different application ID and build configuration.

## Trust and releases

- The repository signing certificate has SHA-256 fingerprint `93E6A1C838606F594324F5000BC32515C257B6399035246E351221AB6F52EB34`.
- The APK signing certificate is pinned in [release-certificate.sha256](../release-certificate.sha256). The index job never receives the APK signing key.
- The repository only serves the latest stable release. APKs for different architectures share a version code. Separate indexes prevent an incompatible variant from being selected.
- The Android release workflow finishing successfully triggers a refresh even when the release was published by GitHub Actions. A manually published stable release also triggers a refresh. To retry, run **ZenithW Android repository** on the main branch.
- Before deploying, the workflow verifies checksums, certificate, package, version, ABI, signed indexes and the indexed APK hash. A failed job leaves the previous Pages deployment in place.

## Maintenance

Keep the encrypted repository keystore and its password backed up separately. Restoring the same certificate preserves subscriptions. The Actions secrets `ZENITH_INDEX_P12` (base64 of the encrypted PKCS12 file) and `ZENITH_INDEX_PASSWORD` must match the signing alias `zenithw`. Never commit either value. Changing the certificate requires a new fingerprint and a fresh subscription.
