<p align="center">
  <img src="app/src/main/res/drawable/zenithw.png" width="88" height="88" alt="ZenithW logosu">
</p>

<h1 align="center">ZenithW Android</h1>

<p align="center">
  Medyayı kaydet. Sade tut.<br>
  Yerel medya araçlarına sahip, yerel ve açık kaynaklı Android medya indiricisi.
</p>

<p align="center">
  <a href="https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2"><img src="https://img.shields.io/badge/S%C3%BCr%C3%BCm-3.1.2-2563EB?style=flat-square" alt="Sürüm 3.1.2"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0 ve üzeri">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-64748B?style=flat-square" alt="AGPL-3.0-only"></a>
  <a href="https://github.com/boranseasonnew/zenithw-android/releases"><img src="https://img.shields.io/github/downloads/boranseasonnew/zenithw-android/total?style=flat-square&label=GitHub%20indirmeleri" alt="GitHub indirmeleri"></a>
</p>

<p align="center"><sub>İndirme sayacı tüm GitHub yayınlarındaki dosya indirmelerini sayar; tekil kullanıcıları veya diğer mağazalardaki kurulumları göstermez.</sub></p>

<p align="center">
  <a href="https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2">APK indir</a> ·
  <a href="https://zenithw.space">Web sitesi</a> ·
  <a href="https://github.com/boranseasonnew/zenithw-android/issues">Sorun bildir</a> ·
  <a href="https://github.com/boranseasonnew/zenithw">Ana proje</a>
</p>

**README dilleri:** [English](README.md) · [Türkçe](tr-readme.md) · [Deutsch](README_DE.md) · [Français](README_FR.md) · [Русский](README_RU.md) · [Tiếng Việt](README_VI.md) · [简体中文](README_ZH_CN.md) · [日本語](README_JA.md) · [Azərbaycan dili](README_AZ.md) · [हिन्दी](README_HI.md) · [Português (Brasil)](README_PT_BR.md) · [Español](README_ES.md) · [Bahasa Indonesia](README_ID.md)

---

ZenithW Android, **Kotlin ve Jetpack Compose** ile geliştirilmiş yerel bir Android uygulamasıdır. yt-dlp tabanlı indirme motorunu FFmpeg destekli yerel medya araçlarıyla birleştirir. İndirmeler cihazının kendi internet bağlantısını kullanır; dönüştürme ve düzenleme işlemleri cihazında seçtiğin dosyalar üzerinde gerçekleşir.

Uygulama, web ve Windows sürümleri de bulunan [ZenithW projesinin](https://zenithw.space) bir parçasıdır. Android uygulamasının kendi kaynak deposu ve sürüm takvimi vardır.

## Özellikler

### İndirme ve biçim kontrolü
- yt-dlp motoruyla desteklenen kaynaklardan video ve ses indir.
- Kaynağın gerçekten sunduğu biçim, çözünürlük, ses kalitesi ve codec seçeneklerini belirle.
- Kaynak ve motor desteklediğinde MP3, M4A, Opus, WAV veya FLAC gibi ses çıktılarını kullan.
- Oynatma listesinden öğeler, kaynak bölümleri veya video kesitleri seç.
- Kaynakta bulunan normal ve otomatik altyazıları indir.
- Kaynak verisi mevcutsa SponsorBlock kategorilerini isteğe bağlı uygula.
- Desteklenen metaveri, bölüm ve kapak görsellerini dosyaya ekle; küçük resmi ayrıca kaydet.
- Özel yt-dlp parametreleri ve yeniden kullanılabilir indirme ayarları kullan.

### Kuyruk ve indirme yönetimi
- Bağlantıları yapıştır veya başka Android uygulamalarından paylaş.
- Birden fazla bağlantı ekle, sınırlandırılmış TXT listesi içe aktar ve yinelenenleri kontrol et.
- Kalıcı kuyruğu öncelik, sıralama ve eşzamanlı indirme sayısıyla yönet (1–5; varsayılan 2).
- Wi-Fi, ölçülmeyen ağ, şarj ve zamanlama koşullarını ayarla.
- İlerlemeyi takip et, uygun geçici hataları yeniden dene, görevleri iptal et ve gizliliği gözeten günlükleri incele.
- İndirme geçmişini ve uygulamanın kaydettiği dosyaları yönet.

### Kütüphane ve dosya düzeni
- Kayıtları ara ve filtrele; liste veya ızgara görünümünü kullan.
- Tarih, medya türü, çözünürlük veya durum gibi mevcut bilgilere göre sırala.
- Favoriler oluştur ve dosyaları koleksiyonlarla düzenle.
- Birden fazla kaydı seçerek paylaş veya dışa aktar.
- Yeni bir kopya indirmeden önce yinelenen dosyaları incele.
- Geçmiş kaydını kaldırmayı, dosyayı cihazdan kalıcı olarak silmekten ayrı yönet.

### Yerel medya araçları
Araçlar, Android Storage Access Framework ve uygulamanın FFmpeg yetenekleriyle cihazında seçtiğin dosyalar üzerinde çalışır.

- Desteklenen videoları MP4 (H.264/AAC) biçimine dönüştür; MP3, M4A, WAV veya FLAC ses çıkar.
- Uyumlu akışları yeniden kodlamadan MP4 ve MKV kapsayıcıları arasında remux et.
- Videonun sesini kaldır, mümkün olduğunda akış kopyalama ile kes veya gerektiğinde yeniden kodlamayla hassas kesim yap.
- Süre, boyut ve kare hızı sınırları içinde GIF ve animasyonlu WebP oluştur.
- SRT ve VTT altyazılarını dönüştür, zamanlarını kaydır, desteklenen altyazı akışlarını ekle veya gerekli kodlayıcı/filtre varsa altyazıyı görüntüye işle.
- Kodlayıcıya bağlı işlemleri sunmadan önce FFmpeg yeteneklerini kontrol et. Bu araçlar özgün dosyaların üzerine yazmaz.

### Profiller, oturumlar ve ayarlar
- Kaynağa özel biçim profilleri kaydet; isteğe bağlı Akıllı Mod önerilerini manuel kontrolle kullan.
- Dosya adlarını, çıktı klasörlerini, indirme davranışını, temaları ve ağ tercihlerini özelleştir.
- Desteklendiğinde proxy, User-Agent ve IP ailesi tercihlerini ayarla.
- Giriş gerektiren kaynaklar için Netscape biçiminde cookie içe aktar veya tarayıcı oturumu kaydet. Oturum verileri Android Keystore ile şifrelenir.
- Desteklenen ayar yedeklerini dışa aktar ve geri yükle. Hassas oturum bilgileri, parolalar, proxy kimlik bilgileri, şifreleme anahtarları ve Android klasör izinleri yedeğe dahil edilmez.
- Temizlikten önce uygun özel geçici dosyaları Storage Guard ile incele.

### 3.1.2 yenilikleri
- Daha sade indirme penceresi ve toplu bağlantı girişi.
- Görsel dönüştürme ve boyutlandırma; uyumlu remux için daha fazla kapsayıcı.
- Daha hızlı metadata aktarımı ve kaynağa özel cookie kullanımı.
- Güncelleme kontrolü resmî sürümü indirip Android kurulum ekranını açar.

## Privacy ve sorumlu kullanım

- ZenithW hesabı gerekmez.
- Android uygulamasında reklam veya analytics SDK'sı bulunmaz; ücretli ZenithW bulut indirme hizmetine dayanmaz.
- İndirmeler cihazının kendi ağ bağlantısıyla yapılır.
- Yerel medya dönüştürme ve düzenleme cihazında çalışır; seçtiğin medya işlenmek üzere ZenithW'ye yüklenmez.
- Cookie ve oturum verileri hassastır. Bunları gizli tut ve herkese açık hata bildirimlerine ekleme.

Yalnızca sahibi olduğun veya kaydetme iznine sahip olduğun içerikleri indir. Telif hakkına, gizliliğe ve kaynak platformun koşullarına uy. ZenithW bağımsız bir projedir ve içerik indirebileceğin platformlarla bağlantılı değildir.

## İndirme ve kurulum

1. [En güncel GitHub sürümünü](https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.2) aç.
2. Cihazının işlemci mimarisine uygun APK'yı indir.
3. Yayındaki `SHA256SUMS.txt` dosyasındaki SHA-256 değerleriyle APK'yı doğrula.
4. APK'yı kur. Android, dosyayı açtığın uygulama için bilinmeyen kaynaklardan yükleme izni isteyebilir.

| APK mimarisi | Kullanım |
| --- | --- |
| `arm64-v8a` | Güncel Android telefon ve tabletlerin çoğu |
| `armeabi-v7a` | Uyumlu 32 bit ARM cihazlar |
| `x86_64` | Uyumlu x86-64 cihazlar ve emülatörler |

**Gereksinim:** Android 7.0 veya üzeri (API 24+). Uygulama kimliğini ve verilerini koruyarak güncellemek için GitHub stable sürümünü yine aynı GitHub stable sürümünün üzerine kur. Preview ve F-Droid sürümleri ayrı uygulama kimlikleri kullanır.

## Diller

Uygulama arayüzü 12 dilde kullanılabilir: Türkçe, İngilizce, Almanca, Fransızca, Rusça, Vietnamca, Basitleştirilmiş Çince, Japonca, Azerbaycanca, Hintçe, Brezilya Portekizcesi ve İspanyolca. README çevirileri belge dilleridir.

## Kaynak koddan derleme

JDK 17, Android SDK Platform 36 ve Android Build Tools 36.0.0 gerekir.

```bash
python3 scripts/package_native_curl.py
./gradlew --no-daemon :app:assembleDebug
```

Windows için:

```powershell
python scripts/package_native_curl.py
.\gradlew.bat --no-daemon :app:assembleDebug
```

Yerel tarayıcı aktarımı paketleme betiği, sabitlenmiş upstream yayın dosyalarını indirir ve paketlemeden önce hash/provenance kayıtlarını doğrular. Bu işlem, upstream yerel ikililerini kaynak koddan yeniden derlemek değildir. İmzalı stable sürümler [GitHub Actions](.github/workflows/android-release.yml) ile oluşturulur.

## Uyumluluk ve sınırlamalar

- Desteklenen biçimler ve kalite seçenekleri kaynağa, güncel erişim kurallarına ve sunduğu akışlara bağlıdır.
- Giriş gereksinimleri, süresi dolan oturumlar, bölgesel kısıtlamalar, istek sınırları, bot kontrolleri ve kaynak değişiklikleri indirmeyi engelleyebilir. Her bağlantının çalışacağı garanti edilemez.
- DRM korumalı akışlar desteklenmez.
- Akış kopyalamayla kesme keyframe noktalarını izler; istenen karede tam kesim yapmayabilir. Hassas kesim yeniden kodlama gerektirir ve daha uzun sürer.
- GIF/WebP dışa aktarımları süre, boyut ve kare hızı bakımından sınırlıdır.
- Altyazı işleme ve kodlayıcıya bağlı özellikler yalnızca uygulamayla gelen FFmpeg derlemesi gerekli yeteneği sağlıyorsa sunulur.
- **16 KB bellek sayfası kullanan cihazlarda tam yerel uyumluluk doğrulanmamıştır.** Sabitlenmiş yerel tarayıcı çalıştırılabilir dosyası şu anda 4 KB ELF yük hizalamasına sahiptir; APK ZIP hizalaması bu sınırlamayı çözmez.
- Başarılı derleme veya otomatik test, her Android cihazının, depolama sağlayıcısının, ağın ya da kaynağın test edildiği anlamına gelmez.

## Belgeler

- [Tüm sürümler ve değişiklik notları](https://github.com/boranseasonnew/zenithw-android/releases)
- [Android 3.1.0 uygulama ve doğrulama raporu](docs/android-3.1.0-report.md)
- [F-Droid paketleme durumu ve derleme notları](docs/FDROID.md)
- [Yerel tarayıcı aktarımı: kaynak ve sınırlamalar](docs/native-curl-NOTICES.md)
- [Üçüncü taraf bildirimleri](THIRD_PARTY_NOTICES.md)
- [Sürüm imza sertifikası parmak izi](release-certificate.sha256)

F-Droid sürümü ayrı bir derleme çeşididir. Paketleme ve dahil edilme incelemesi [docs/FDROID.md](docs/FDROID.md) içinde açıklanır; bu depo uygulamanın F-Droid tarafından onaylandığını veya yayımlandığını iddia etmez.

## Katkıda bulun

Hata bildirimleri, çeviriler, dokümantasyon iyileştirmeleri ve kod katkıları memnuniyetle karşılanır. Sorun açmadan önce mevcut bildirimleri kontrol et. Uygulama sürümünü, Android sürümünü, cihaz mimarisini ve hassas bilgilerden arındırılmış günlükleri ekle. **Cookie, parola, özel URL veya oturum dosyası paylaşma.**

[Hata bildir](https://github.com/boranseasonnew/zenithw-android/issues) · [Kaynak kodu incele](https://github.com/boranseasonnew/zenithw-android)

## Lisans ve teşekkürler

ZenithW Android **[GNU Affero Genel Kamu Lisansı v3.0 yalnızca (AGPL-3.0-only)](LICENSE)** ile lisanslanmıştır. Üçüncü taraf kütüphaneler ve paketlenmiş araçlar kendi lisanslarını korur; [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) ve yerel bağımlılık bildirimlerine bak.

Seal v1.13.1 geliştirme sırasında davranış ve tasarım referansı olarak incelenmiştir. Uygulama içinde Seal kaynak kodu veya görsel varlıkları bulunmaz. Kapsam ve ayrıntılar için [Seal karşılaştırmasına](docs/seal-comparison.md) bak.

---

<p align="center"><a href="https://github.com/boranseasonnew">boranseason</a> tarafından bağımsız olarak geliştirildi · <a href="https://zenithw.space">zenithw.space</a></p>
