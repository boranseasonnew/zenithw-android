<h1 align="center">ZenithW Android</h1>

<p align="center">保存媒体，保持简单。<br>开源 Android 媒体下载器与本地媒体工具。</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2"><img src="https://img.shields.io/badge/%E7%89%88%E6%9C%AC-3.1.2-2563EB?style=flat-square" alt="版本 3.1.2"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**README 语言:** [English](README.md) · [Türkçe](tr-readme.md) · [Deutsch](README_DE.md) · [Français](README_FR.md) · [Русский](README_RU.md) · [Tiếng Việt](README_VI.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Azərbaycan dili](README_AZ.md) · [हिन्दी](README_HI.md) · [Português (Brasil)](README_PT_BR.md) · [Español](README_ES.md) · [Bahasa Indonesia](README_ID.md)

---

ZenithW Android 是一款使用 **Kotlin 和 Jetpack Compose** 开发的原生 Android 应用。它通过 yt-dlp 下载受支持来源的视频和音频，并使用 FFmpeg 在设备本地处理您选择的媒体文件。下载使用设备自己的网络连接。

## 主要功能

- **视频与音频下载：** 选择来源实际提供的格式、分辨率、音质和编码。
- **播放列表与队列：** 添加多个链接，选择播放列表条目，管理任务优先级和并发下载。
- **字幕与媒体信息：** 下载可用字幕（包括来源提供的自动字幕），并嵌入支持的封面、章节和元数据。
- **SponsorBlock：** 在来源数据可用时，可选择处理赞助片段类别。
- **本地媒体工具：** MP4/MKV 封装转换、视频静音与剪辑、音频提取、GIF 和动态 WebP 导出。
- **字幕处理：** SRT/VTT 转换、时间偏移、添加兼容字幕轨道；在编码器支持时将字幕烧录到视频。
- **媒体库：** 搜索、筛选、收藏、合集、分享、导出和下载历史。
- **配置：** 下载配置文件、可选智能模式建议、文件命名、网络选项和主题。
- **会话：** 导入 Netscape 格式 Cookie 或保存浏览器会话。会话数据使用 Android Keystore 加密保存。

### 3.1.2 版本更新
- 更简洁的下载面板，支持批量输入链接。
- 新增图像转换与尺寸调整，并扩展兼容 remux 的容器选项。
- 加快元数据交接，并按来源限定 Cookie。
- 检查更新时下载官方版本并打开 Android 安装界面。

## Privacy

无需 ZenithW 账户。应用不包含广告或 analytics SDK，也不依赖付费的 ZenithW 云下载服务。下载通过设备自己的网络进行；本地媒体处理在设备上完成。请妥善保管 Cookie 和会话文件。

## 下载与安装

从[最新 GitHub Release](https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2)下载适合设备架构的 APK。要求 **Android 7.0 或更高版本（API 24+）**。

- `arm64-v8a`：大多数现代 Android 手机和平板。
- `armeabi-v7a`：兼容的 32 位 ARM 设备。
- `x86_64`：兼容的 x86-64 设备和模拟器。

请使用 Release 中的 `SHA256SUMS.txt` 校验 APK。

## 应用语言

应用界面支持 12 种语言：土耳其语、英语、德语、法语、俄语、越南语、简体中文、日语、阿塞拜疆语、印地语、巴西葡萄牙语和西班牙语。README 翻译属于文档语言。

## 限制与兼容性

可用格式取决于来源及其访问规则。DRM 保护的媒体流不受支持，无法保证所有链接都能下载。使用 **16 KB 内存页**的设备尚未完成完整的原生兼容性验证。复制媒体流进行剪辑时，切点可能受关键帧影响；精确剪辑需要重新编码。

## 从源码构建

需要 JDK 17、Android SDK Platform 36 和 Build Tools 36.0.0。

```bash
python3 scripts/package_native_curl.py
./gradlew --no-daemon :app:assembleDebug
```

[GitHub 源码](https://github.com/boranseasonnew/zenithw-android) · [版本发布](https://github.com/boranseasonnew/zenithw-android/releases) · [问题反馈](https://github.com/boranseasonnew/zenithw-android/issues)

项目采用 **AGPL-3.0-only** 许可证。第三方组件仍遵循各自许可证，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。请仅下载您拥有或获准保存的内容。
