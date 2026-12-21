<p align="center">
  <img src="docs/assets/zenithw-christmas-blink.png" width="88" height="88" alt="ZenithW logo">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22space.zenithw.app.stable%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fboranseasonnew%2Fzenithw-android%22%2C%22author%22%3A%22boranseasonnew%22%2C%22name%22%3A%22ZenithW%22%7D">Obtainium</a> · <a href="https://boranseasonnew.github.io/zenithw-android/">ZenithW F-Droid repo</a></p>

<p align="center">Сохраняйте медиа. Без лишней сложности.<br>Открытый Android-загрузчик медиа и инструменты для локальной обработки файлов.</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/latest"><img src="https://img.shields.io/github/v/release/boranseasonnew/zenithw-android?style=flat-square&label=Latest%20release" alt="Последний выпуск"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**Языки README:** [English](README.md) · [Türkçe](tr-readme.md) · [Azərbaycan dili](README_AZ.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Tiếng Việt](README_VI.md) · [हिन्दी](README_HI.md) · [Русский](README_RU.md) · [Bahasa Indonesia](README_ID.md) · [Português (Brasil)](README_PT_BR.md)

---

ZenithW Android — нативное приложение для Android, созданное на **Kotlin и Jetpack Compose**. Оно использует yt-dlp для загрузки видео и аудио из поддерживаемых источников, а FFmpeg — для обработки выбранных вами файлов прямо на устройстве. Загрузка выполняется через сетевое подключение самого устройства.

## Основные возможности

- **Загрузка видео и аудио:** выбор доступных у источника форматов, разрешения, качества звука и кодеков.
- **Плейлисты и очередь:** добавление нескольких ссылок, выбор отдельных элементов плейлиста, управление приоритетами и параллельными загрузками.
- **Субтитры и метаданные:** загрузка доступных субтитров, включая автоматические, а также добавление поддерживаемых обложек, глав и метаданных.
- **SponsorBlock:** необязательная обработка категорий спонсорских сегментов, если данные источника доступны.
- **Локальные медиаинструменты:** remux MP4/MKV, отключение звука и обрезка видео, извлечение аудио, создание GIF и анимированного WebP.
- **Работа с субтитрами:** преобразование SRT/VTT, сдвиг времени, добавление совместимых дорожек и встраивание субтитров в изображение при наличии нужного кодировщика.
- **Медиатека:** поиск, фильтры, избранное, коллекции, отправка, экспорт и история.
- **Настройки:** профили загрузки, необязательные подсказки Smart Mode, шаблоны имён файлов, сеть и темы.
- **Сессии:** импорт cookie в формате Netscape или сохранение сессии браузера. Данные сессий шифруются с помощью Android Keystore.

## Конфиденциальность

Аккаунт ZenithW не требуется. В приложении нет рекламы и analytics SDK; оно не использует платный облачный сервис загрузки ZenithW. Загрузка идёт через сеть устройства, а локальная обработка выполняется на нём же. Не публикуйте cookie и данные сессий.

## Загрузка и установка

Откройте [последний релиз GitHub](https://github.com/boranseasonnew/zenithw-android/releases/latest) и скачайте APK для архитектуры своего устройства. Требуется **Android 7.0 или новее (API 24+)**.

- `arm64-v8a`: большинство современных телефонов и планшетов Android.
- `armeabi-v7a`: совместимые 32-разрядные ARM-устройства.
- `x86_64`: совместимые устройства и эмуляторы x86-64.

Проверьте SHA-256 APK по файлу `SHA256SUMS.txt` в релизе.

## Языки приложения

Интерфейс приложения сейчас доступен на **турецком, английском, немецком, французском и русском** языках. Наличие этого README на русском не означает, что язык интерфейса приложения поддерживает все языки документации.

## Ограничения

Доступные форматы зависят от источника и его правил доступа. Потоки с DRM не поддерживаются; работа каждой ссылки не гарантируется. Полная нативная совместимость с устройствами, использующими **страницы памяти 16 КБ**, пока не подтверждена. Обрезка без перекодирования зависит от ключевых кадров; для точной обрезки требуется повторное кодирование.

## Сборка из исходного кода

Нужны JDK 17, Android SDK Platform 36 и Build Tools 36.0.0.

```bash
python3 scripts/package_native_curl.py
python3 scripts/build_webp.py
./gradlew --no-daemon :app:assembleDebug
```

[Исходный код на GitHub](https://github.com/boranseasonnew/zenithw-android) · [Релизы](https://github.com/boranseasonnew/zenithw-android/releases) · [Сообщить о проблеме](https://github.com/boranseasonnew/zenithw-android/issues)

Проект распространяется по лицензии **AGPL-3.0-only**. Сторонние компоненты сохраняют собственные лицензии; см. [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Загружайте только материалы, которые принадлежат вам или которые вам разрешено сохранять.
