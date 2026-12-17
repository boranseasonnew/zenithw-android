#!/usr/bin/env bash
set -euo pipefail
base=https://boranseasonnew.github.io/zenithw-android
fingerprint=93E6A1C838606F594324F5000BC32515C257B6399035246E351221AB6F52EB34
abis=(arm64-v8a armeabi-v7a x86_64)
root=$PWD
work="$RUNNER_TEMP/zenith-index"
mkdir -p "$work"
cd "$work"
if [[ $1 == fetch ]]; then
  tag=$(gh api "repos/$GITHUB_REPOSITORY/releases/latest" --jq .tag_name)
  [[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]
  echo "$tag" > tag
  gh release download "$tag" -R "$GITHUB_REPOSITORY" -p '*-stable-*.apk' -p SHA256SUMS.txt
  for abi in "${abis[@]}"; do
    apk="Zenith-${tag#v}-stable-$abi.apk"
    sha256sum "$apk" | grep -Fx -f SHA256SUMS.txt
    apksigner verify --print-certs "$apk" > cert
    grep -Fx "Signer #1 certificate SHA-256 digest: $(cat "$root/release-certificate.sha256")" cert
    aapt dump badging "$apk" > badging
    grep -F "package: name='space.zenithw.app.stable' " badging | grep -F "versionName='${tag#v}'"
    grep -Fx "native-code: '$abi'" badging
  done
  exit 0
fi
umask 077
trap 'rm -f "$work/index.p12" "$work"/*/config.yml' EXIT
if [[ $1 == test ]]; then
  export INDEX_PASSWORD="$(openssl rand -hex 32)"
  keytool -genkeypair -alias zenithw -keystore index.p12 -storetype PKCS12 -storepass:env INDEX_PASSWORD -keyalg RSA -keysize 3072 -validity 2 -dname CN=Test
  fingerprint=$(keytool -exportcert -alias zenithw -keystore index.p12 -storepass:env INDEX_PASSWORD | sha256sum | cut -d' ' -f1 | tr a-f A-F)
else
  [[ $1 == sign && -n $INDEX_PASSWORD ]]
  printf '%s' "$KEY_B64" | base64 -d > index.p12
  unset KEY_B64
fi
keytool -exportcert -alias zenithw -keystore index.p12 -storepass:env INDEX_PASSWORD > index.der
echo "$fingerprint  index.der" | sha256sum -c -
tag=$(cat tag)
for abi in "${abis[@]}"; do
  mkdir -p "$abi/repo" "$abi/metadata"
  cd "$work/$abi"
  apk="Zenith-${tag#v}-stable-$abi.apk"
  cp "../$apk" repo/
  cp "$root/fastlane/metadata/android/en-US/images/icon.png" icon.png
  cat > config.yml <<EOF
repo_url: $base/$abi/fdroid/repo
repo_name: ZenithW ($abi)
repo_description: ZenithW independent repository for GitHub stable releases ($abi)
repo_icon: icon.png
repo_keyalias: zenithw
keystore: $work/index.p12
keystorepass: '$INDEX_PASSWORD'
keypass: '$INDEX_PASSWORD'
archive_older: 0
EOF
  cat > metadata/space.zenithw.app.stable.yml <<EOF
Categories:
  - Multimedia
License: AGPL-3.0-only
WebSite: https://zenithw.space
SourceCode: https://github.com/boranseasonnew/zenithw-android
IssueTracker: https://github.com/boranseasonnew/zenithw-android/issues
Name: ZenithW
Summary: Download video and audio with yt-dlp and FFmpeg
Description: |-
  GitHub stable edition for $abi. ZenithW downloads and processes media on your device.
  This edition allows optional engine updates outside this repository.
EOF
  fdroid update
  cmp "$work/$apk" "repo/$apk"
  # Use modern digests for the legacy API as well as the current index.
  (cd repo && jar cfM ../modern.jar index-v1.json)
  jarsigner -keystore "$work/index.p12" -storepass:env INDEX_PASSWORD -digestalg SHA-256 -sigalg SHA256withRSA -signedjar repo/index-v1.jar modern.jar zenithw
  for jar in entry.jar index-v1.jar; do
    echo "Verifying $abi $jar"
    jarsigner -verify "repo/$jar" | tee verify.log
    grep -F 'jar verified' verify.log
    keytool -printcert -jarfile "repo/$jar" -rfc > signer.pem
    openssl x509 -in signer.pem -outform DER -out signer.der
    cmp signer.der "$work/index.der"
  done
  jq -e --arg name "/$apk" --arg hash "$(sha256sum "repo/$apk" | cut -d' ' -f1)" '.packages["space.zenithw.app.stable"].versions[$hash].file.name == $name' repo/index-v2.json
  dest="$root/public/$abi/fdroid"
  mkdir -p "$dest"
  cp -r repo "$dest/"
  qrencode -o "$dest/qr.png" "$base/$abi/fdroid/repo?fingerprint=$fingerprint"
  cd "$work"
done
python3 "$root/scripts/android-repo-page.py" "$root/public" "$fingerprint" "$tag"
chmod -R u=rwX,go=rX "$root/public"
