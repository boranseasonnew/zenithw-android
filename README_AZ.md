<h1 align="center">ZenithW Android</h1>

<p align="center">Medianı saxla. Sadə saxla.<br>Açıq mənbəli Android media yükləyicisi və yerli media alətləri.</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2"><img src="https://img.shields.io/badge/Versiya-3.1.2-2563EB?style=flat-square" alt="Versiya 3.1.2"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**README dilləri:** [English](README.md) · [Türkçe](tr-readme.md) · [Deutsch](README_DE.md) · [Français](README_FR.md) · [Русский](README_RU.md) · [Tiếng Việt](README_VI.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Azərbaycan dili](README_AZ.md) · [हिन्दी](README_HI.md) · [Português (Brasil)](README_PT_BR.md) · [Español](README_ES.md) · [Bahasa Indonesia](README_ID.md)

---

ZenithW Android **Kotlin və Jetpack Compose** ilə hazırlanmış yerli Android tətbiqidir. yt-dlp mühərriki vasitəsilə dəstəklənən mənbələrdən video və audio yükləyir, FFmpeg ilə isə cihazınızda seçdiyiniz media fayllarını emal edir. Yükləmələr cihazınızın öz internet bağlantısından istifadə edir.

## Əsas imkanlar

- **Video və audio yükləmə:** mənbənin təqdim etdiyi format, keyfiyyət, kodek və qətnaməni seçin.
- **Pleylist və növbə:** bir neçə keçid əlavə edin, pleylist elementlərini seçin, prioritetləri və paralel yükləmələri idarə edin.
- **Altyazılar və metaverilənlər:** mövcud altyazıları, avtomatik altyazıları, üz qabığını və dəstəklənən media məlumatlarını saxlayın.
- **SponsorBlock:** mənbə məlumatı mövcud olduqda sponsor seqmentlərini istəyə bağlı emal edin.
- **Yerli media alətləri:** MP4/MKV remux, video kəsmə, səssizləşdirmə, audio çıxarma, GIF və animasiyalı WebP yaratma.
- **Altyazı alətləri:** SRT/VTT çevirmə, vaxtın tənzimlənməsi, uyğun altyazı axınlarının əlavə edilməsi və dəstəklənən hallarda videoya yandırılması.
- **Kitabxana:** axtarış, filtrlər, sevimlilər, kolleksiyalar, paylaşma və tarixçə.
- **Profillər və parametrlər:** xüsusi yükləmə profilləri, Smart Mode tövsiyələri, fayl adları, şəbəkə və mövzu seçimləri.
- **Sessiyalar:** cookie fayllarını idxal edin və ya brauzer sessiyasını saxlayın. Sessiya məlumatları Android Keystore ilə şifrələnir.

### 3.1.2 yenilikləri
- Daha sadə yükləmə pəncərəsi və çoxsaylı keçidlərin əlavə edilməsi.
- Şəkil çevirmə və ölçüləndirmə, uyğun remux üçün daha çox konteyner.
- Daha sürətli metaverilən ötürülməsi və mənbəyə uyğun cookie-lər.
- Yeniləmə yoxlaması rəsmi versiyanı endirir və Android quraşdırıcısını açır.

## Privacy

ZenithW hesabı tələb olunmur. Tətbiqdə reklam və analytics SDK yoxdur. Yükləmələr cihazınızın bağlantısı ilə aparılır; yerli media emalı cihazınızda qalır. Cookie və sessiya məlumatlarını məxfi saxlayın.

## Yükləmə və tələblər

[Ən son GitHub buraxılışından](https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2) cihazınıza uyğun APK-nı endirin. **Android 7.0+ (API 24)** tələb olunur.

- `arm64-v8a`: müasir telefonların əksəriyyəti.
- `armeabi-v7a`: uyğun 32-bit ARM cihazları.
- `x86_64`: uyğun x86-64 cihazlar və emulyatorlar.

Buraxılışdakı `SHA256SUMS.txt` faylı ilə APK-nın SHA-256 cəmini yoxlayın.

## Tətbiqin dilləri

Tətbiqin interfeysi 12 dildə mövcuddur: türk, ingilis, alman, fransız, rus, vyetnam, sadələşdirilmiş çin, yapon, azərbaycan, hindi, Braziliya portuqal və ispan dilləri. README tərcümələri sənədləşmə dilləridir.

## Məhdudiyyətlər

Mövcud formatlar mənbədən və onun giriş qaydalarından asılıdır. DRM ilə qorunan axınlar dəstəklənmir. Bütün keçidlərin işləyəcəyinə zəmanət yoxdur. **16 KB yaddaş səhifəli cihazlarda tam yerli uyğunluq hələ təsdiqlənməyib.**

## Mənbə kodu və lisenziya

JDK 17, Android SDK Platform 36 və Build Tools 36.0.0 tələb olunur:

```bash
python3 scripts/package_native_curl.py
./gradlew --no-daemon :app:assembleDebug
```

[GitHub mənbə kodu](https://github.com/boranseasonnew/zenithw-android) · [Buraxılışlar](https://github.com/boranseasonnew/zenithw-android/releases) · [Problemlər](https://github.com/boranseasonnew/zenithw-android/issues)

Layihə **AGPL-3.0-only** lisenziyası ilə yayımlanır. Üçüncü tərəf komponentləri öz lisenziyalarını saxlayır; [bildirişlərə](THIRD_PARTY_NOTICES.md) baxın. Yalnız yükləməyə icazəniz olan məzmunu endirin.
