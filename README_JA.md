<p align="center">
  <img src="docs/assets/zenithw-christmas-blink.png" width="88" height="88" alt="ZenithW logo">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22space.zenithw.app.stable%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fboranseasonnew%2Fzenithw-android%22%2C%22author%22%3A%22boranseasonnew%22%2C%22name%22%3A%22ZenithW%22%7D">Obtainium</a> · <a href="https://boranseasonnew.github.io/zenithw-android/">ZenithW F-Droid repo</a></p>

<p align="center">メディアを保存。シンプルに。<br>オープンソースの Android メディアダウンローダーとローカルメディアツール。</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/latest"><img src="https://img.shields.io/github/v/release/boranseasonnew/zenithw-android?style=flat-square&label=Latest%20release" alt="最新リリース"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**README の言語：** [English](README.md) · [Türkçe](tr-readme.md) · [Azərbaycan dili](README_AZ.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Tiếng Việt](README_VI.md) · [हिन्दी](README_HI.md) · [Русский](README_RU.md) · [Bahasa Indonesia](README_ID.md) · [Português (Brasil)](README_PT_BR.md)

---

ZenithW Android は **Kotlin と Jetpack Compose** で開発されたネイティブ Android アプリです。yt-dlp を使って対応するソースから動画や音声をダウンロードし、FFmpeg を使って端末上で選択したメディアファイルを処理します。ダウンロードには端末自身のネットワーク接続を使用します。

## 主な機能

- **動画・音声のダウンロード：** ソースが実際に提供する形式、解像度、音質、コーデックを選択できます。
- **プレイリストとキュー：** 複数のリンクを追加し、プレイリスト内の項目を選択して、優先順位や同時ダウンロード数を管理できます。
- **字幕とメタデータ：** 利用可能な字幕や自動字幕を取得し、対応するカバー画像、チャプター、メタデータを埋め込めます。
- **SponsorBlock：** ソースの情報が利用できる場合、スポンサー区間の処理を任意で適用できます。
- **ローカルメディアツール：** MP4/MKV のリマックス、動画のミュート・トリミング、音声抽出、GIF・アニメーション WebP の作成。
- **字幕ツール：** SRT/VTT 変換、タイミング調整、対応字幕トラックの追加、必要なエンコーダーがある場合の字幕焼き込み。
- **ライブラリ：** 検索、フィルター、お気に入り、コレクション、共有、エクスポート、履歴。
- **設定：** ダウンロードプロファイル、任意の Smart Mode 提案、ファイル名、ネットワーク設定、テーマ。
- **セッション：** Netscape 形式の Cookie をインポートするか、ブラウザーセッションを保存できます。セッション情報は Android Keystore で暗号化されます。

## プライバシー

ZenithW アカウントは不要です。アプリに広告や analytics SDK は含まれておらず、有料の ZenithW クラウドダウンロードサービスにも依存しません。ダウンロードは端末の接続を使用し、ローカルメディア処理は端末内で行われます。Cookie とセッション情報は他人に共有しないでください。

## ダウンロードとインストール

[最新の GitHub Release](https://github.com/boranseasonnew/zenithw-android/releases/latest) から端末に合った APK を取得してください。**Android 7.0 以降（API 24+）**が必要です。

- `arm64-v8a`：ほとんどの最新 Android スマートフォン・タブレット。
- `armeabi-v7a`：対応する 32 ビット ARM 端末。
- `x86_64`：対応する x86-64 端末とエミュレーター。

Release に含まれる `SHA256SUMS.txt` で APK の SHA-256 を確認してください。

## アプリの表示言語

アプリの UI は現在、**トルコ語、英語、ドイツ語、フランス語、ロシア語**に対応しています。この日本語 README は、アプリ内 UI が日本語に対応していることを意味しません。README の翻訳言語とアプリ内言語は別です。

## 制限事項

利用可能な形式はソースとアクセス条件によって異なります。DRM で保護されたストリームには対応しておらず、すべてのリンクの動作を保証するものではありません。**16 KB メモリページ**を使用する端末での完全なネイティブ互換性は未検証です。ストリームコピーによるカットはキーフレームに左右され、正確なカットには再エンコードが必要です。

## ソースからビルド

JDK 17、Android SDK Platform 36、Build Tools 36.0.0 が必要です。

```bash
python3 scripts/package_native_curl.py
python3 scripts/build_webp.py
./gradlew --no-daemon :app:assembleDebug
```

[GitHub ソースコード](https://github.com/boranseasonnew/zenithw-android) · [リリース](https://github.com/boranseasonnew/zenithw-android/releases) · [Issue](https://github.com/boranseasonnew/zenithw-android/issues)

ライセンスは **AGPL-3.0-only** です。サードパーティコンポーネントにはそれぞれのライセンスが適用されます。[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照してください。自分が所有する、または保存する許可を得たコンテンツのみをダウンロードしてください。
