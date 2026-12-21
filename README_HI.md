<p align="center">
  <img src="docs/assets/zenithw-christmas-blink.png" width="88" height="88" alt="ZenithW logo">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22space.zenithw.app.stable%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fboranseasonnew%2Fzenithw-android%22%2C%22author%22%3A%22boranseasonnew%22%2C%22name%22%3A%22ZenithW%22%7D">Obtainium</a> · <a href="https://boranseasonnew.github.io/zenithw-android/">ZenithW F-Droid repo</a></p>

<p align="center">मीडिया सेव करें। अनुभव सरल रखें।<br>ओपन-सोर्स Android मीडिया डाउनलोडर और डिवाइस पर मीडिया टूल।</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/latest"><img src="https://img.shields.io/github/v/release/boranseasonnew/zenithw-android?style=flat-square&label=Latest%20release" alt="नवीनतम रिलीज़"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**README भाषाएँ:** [English](README.md) · [Türkçe](tr-readme.md) · [Azərbaycan dili](README_AZ.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Tiếng Việt](README_VI.md) · [हिन्दी](README_HI.md) · [Русский](README_RU.md) · [Bahasa Indonesia](README_ID.md) · [Português (Brasil)](README_PT_BR.md)

---

ZenithW Android, **Kotlin और Jetpack Compose** से बनाया गया एक नेटिव Android ऐप है। यह yt-dlp के ज़रिए समर्थित स्रोतों से वीडियो और ऑडियो डाउनलोड करता है और FFmpeg की मदद से आपके चुने हुए मीडिया फ़ाइलों को डिवाइस पर ही प्रोसेस करता है। डाउनलोड आपके डिवाइस के अपने नेटवर्क कनेक्शन से होते हैं।

## मुख्य सुविधाएँ

- **वीडियो और ऑडियो डाउनलोड:** स्रोत द्वारा वास्तव में उपलब्ध फ़ॉर्मैट, रिज़ॉल्यूशन, ऑडियो गुणवत्ता और codec चुनें।
- **प्लेलिस्ट और कतार:** कई लिंक जोड़ें, प्लेलिस्ट के अलग-अलग आइटम चुनें और प्राथमिकता तथा एक साथ चलने वाले डाउनलोड नियंत्रित करें।
- **सबटाइटल और metadata:** उपलब्ध सबटाइटल डाउनलोड करें, और समर्थित कवर आर्ट, चैप्टर तथा metadata जोड़ें।
- **SponsorBlock:** स्रोत डेटा उपलब्ध होने पर sponsor segments को वैकल्पिक रूप से प्रोसेस करें।
- **स्थानीय मीडिया टूल:** MP4/MKV remux, वीडियो mute और trim, ऑडियो निकालना, GIF और animated WebP बनाना।
- **सबटाइटल टूल:** SRT/VTT बदलना, timing समायोजित करना, समर्थित subtitle track जोड़ना और encoder उपलब्ध होने पर वीडियो में subtitle burn करना।
- **लाइब्रेरी:** खोज, फ़िल्टर, पसंदीदा आइटम, collections, शेयर, export और इतिहास।
- **सेटिंग्स:** डाउनलोड प्रोफ़ाइल, वैकल्पिक Smart Mode सुझाव, फ़ाइल नाम, नेटवर्क विकल्प और थीम।
- **सेशन:** Netscape-format cookies आयात करें या browser session सेव करें। Session डेटा Android Keystore से एन्क्रिप्ट होता है।

## गोपनीयता

ZenithW अकाउंट की आवश्यकता नहीं है। ऐप में विज्ञापन या analytics SDK नहीं हैं और यह किसी paid ZenithW cloud download सेवा पर निर्भर नहीं करता। डाउनलोड डिवाइस के अपने नेटवर्क से होते हैं; स्थानीय media processing डिवाइस पर ही रहती है। Cookies और session डेटा निजी रखें।

## डाउनलोड और इंस्टॉलेशन

[नवीनतम GitHub Release](https://github.com/boranseasonnew/zenithw-android/releases/latest) से अपने डिवाइस के architecture वाला APK डाउनलोड करें। **Android 7.0 या नया (API 24+)** आवश्यक है।

- `arm64-v8a`: अधिकांश आधुनिक Android फ़ोन और टैबलेट।
- `armeabi-v7a`: संगत 32-bit ARM डिवाइस।
- `x86_64`: संगत x86-64 डिवाइस और emulator।

Release में दिए गए `SHA256SUMS.txt` से APK का SHA-256 सत्यापित करें।

## ऐप की भाषा

ऐप का इंटरफ़ेस अभी **तुर्की, अंग्रेज़ी, जर्मन, फ़्रेंच और रूसी** भाषाओं में उपलब्ध है। इस हिंदी README का अर्थ यह नहीं है कि ऐप का इंटरफ़ेस हिंदी में भी उपलब्ध है। README की भाषा और ऐप के अंदर की भाषा अलग-अलग हैं।

## सीमाएँ

उपलब्ध फ़ॉर्मैट स्रोत और उसकी access policy पर निर्भर करते हैं। DRM-सुरक्षित streams समर्थित नहीं हैं और हर लिंक के काम करने की गारंटी नहीं है। **16 KB memory pages** वाले डिवाइसों पर पूर्ण native compatibility की पुष्टि नहीं हुई है। Stream-copy trimming keyframes पर निर्भर करती है; सटीक कट के लिए re-encoding आवश्यक है।

## Source से build करें

JDK 17, Android SDK Platform 36 और Build Tools 36.0.0 आवश्यक हैं।

```bash
python3 scripts/package_native_curl.py
python3 scripts/build_webp.py
./gradlew --no-daemon :app:assembleDebug
```

[GitHub source](https://github.com/boranseasonnew/zenithw-android) · [Releases](https://github.com/boranseasonnew/zenithw-android/releases) · [Issues](https://github.com/boranseasonnew/zenithw-android/issues)

प्रोजेक्ट **AGPL-3.0-only** लाइसेंस के अंतर्गत है। Third-party components अपने-अपने लाइसेंस के अंतर्गत रहते हैं; [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) देखें। केवल वही सामग्री डाउनलोड करें जिसे सेव करने का अधिकार आपके पास है।
