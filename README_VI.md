<p align="center">
  <img src="docs/assets/zenithw-christmas-blink.png" width="88" height="88" alt="ZenithW logo">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22space.zenithw.app.stable%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fboranseasonnew%2Fzenithw-android%22%2C%22author%22%3A%22boranseasonnew%22%2C%22name%22%3A%22ZenithW%22%7D">Obtainium</a> · <a href="https://boranseasonnew.github.io/zenithw-android/">ZenithW F-Droid repo</a></p>

<p align="center">Lưu nội dung media. Giữ mọi thứ đơn giản.<br>Ứng dụng tải media Android mã nguồn mở cùng các công cụ xử lý media trên thiết bị.</p>

<p align="center">
<a href="https://github.com/boranseasonnew/zenithw-android/releases/latest"><img src="https://img.shields.io/github/v/release/boranseasonnew/zenithw-android?style=flat-square&label=Latest%20release" alt="Bản phát hành mới nhất"></a>
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android" alt="Android 7.0+">
<a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
</p>

**Ngôn ngữ README:** [English](README.md) · [Türkçe](tr-readme.md) · [Azərbaycan dili](README_AZ.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Tiếng Việt](README_VI.md) · [हिन्दी](README_HI.md) · [Русский](README_RU.md) · [Bahasa Indonesia](README_ID.md) · [Português (Brasil)](README_PT_BR.md)

---

ZenithW Android là ứng dụng Android gốc được xây dựng bằng **Kotlin và Jetpack Compose**. Ứng dụng sử dụng yt-dlp để tải video và âm thanh từ các nguồn được hỗ trợ, đồng thời dùng FFmpeg để xử lý các tệp media bạn chọn ngay trên thiết bị. Quá trình tải sử dụng kết nối mạng của chính thiết bị.

## Tính năng chính

- **Tải video và âm thanh:** chọn định dạng, độ phân giải, chất lượng âm thanh và codec mà nguồn thực sự cung cấp.
- **Danh sách phát và hàng đợi:** thêm nhiều liên kết, chọn từng mục trong playlist, quản lý thứ tự ưu tiên và số lượt tải đồng thời.
- **Phụ đề và metadata:** tải phụ đề có sẵn, kể cả phụ đề tự động nếu nguồn cung cấp; nhúng ảnh bìa, chương và metadata được hỗ trợ.
- **SponsorBlock:** tùy chọn xử lý các danh mục đoạn quảng cáo tài trợ khi dữ liệu nguồn có sẵn.
- **Công cụ media cục bộ:** remux MP4/MKV, tắt tiếng và cắt video, trích xuất âm thanh, tạo GIF và WebP động.
- **Công cụ phụ đề:** chuyển đổi SRT/VTT, điều chỉnh thời gian, thêm luồng phụ đề tương thích hoặc burn phụ đề vào video khi bộ mã hóa/bộ lọc hỗ trợ.
- **Thư viện:** tìm kiếm, bộ lọc, mục yêu thích, bộ sưu tập, chia sẻ, xuất dữ liệu và lịch sử.
- **Cài đặt:** hồ sơ tải xuống, gợi ý Smart Mode tùy chọn, tên tệp, mạng và giao diện.
- **Phiên đăng nhập:** nhập cookie định dạng Netscape hoặc lưu phiên trình duyệt. Dữ liệu phiên được mã hóa bằng Android Keystore.

## Quyền riêng tư

Không cần tài khoản ZenithW. Ứng dụng không có quảng cáo hoặc analytics SDK và không phụ thuộc vào dịch vụ tải xuống đám mây trả phí của ZenithW. Tải xuống sử dụng mạng của thiết bị; xử lý media cục bộ diễn ra ngay trên thiết bị. Hãy giữ cookie và dữ liệu phiên ở chế độ riêng tư.

## Tải xuống và cài đặt

Mở [bản phát hành GitHub mới nhất](https://github.com/boranseasonnew/zenithw-android/releases/latest) và tải APK phù hợp với kiến trúc thiết bị. Yêu cầu **Android 7.0 trở lên (API 24+)**.

- `arm64-v8a`: phần lớn điện thoại và máy tính bảng Android hiện đại.
- `armeabi-v7a`: thiết bị ARM 32-bit tương thích.
- `x86_64`: thiết bị và trình giả lập x86-64 tương thích.

Kiểm tra SHA-256 của APK bằng tệp `SHA256SUMS.txt` trong bản phát hành.

## Ngôn ngữ ứng dụng

Giao diện ứng dụng hiện hỗ trợ **tiếng Thổ Nhĩ Kỳ, tiếng Anh, tiếng Đức, tiếng Pháp và tiếng Nga**. README tiếng Việt không có nghĩa là giao diện ứng dụng đã hỗ trợ tiếng Việt. Ngôn ngữ tài liệu và ngôn ngữ trong ứng dụng là hai việc khác nhau.

## Giới hạn và khả năng tương thích

Định dạng khả dụng phụ thuộc vào nguồn và quy định truy cập của nguồn đó. Luồng được bảo vệ bằng DRM không được hỗ trợ và không thể đảm bảo mọi liên kết đều tải được. Khả năng tương thích native đầy đủ trên thiết bị dùng **trang bộ nhớ 16 KB** chưa được xác minh. Cắt bằng cách sao chép luồng phụ thuộc vào keyframe; cắt chính xác cần mã hóa lại.

## Biên dịch từ mã nguồn

Cần JDK 17, Android SDK Platform 36 và Build Tools 36.0.0.

```bash
python3 scripts/package_native_curl.py
python3 scripts/build_webp.py
./gradlew --no-daemon :app:assembleDebug
```

[Mã nguồn GitHub](https://github.com/boranseasonnew/zenithw-android) · [Bản phát hành](https://github.com/boranseasonnew/zenithw-android/releases) · [Báo lỗi](https://github.com/boranseasonnew/zenithw-android/issues)

Dự án sử dụng giấy phép **AGPL-3.0-only**. Các thành phần bên thứ ba giữ nguyên giấy phép riêng; xem [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Chỉ tải nội dung bạn sở hữu hoặc được phép lưu.
