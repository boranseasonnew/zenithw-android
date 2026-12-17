<p align="center">
  <img src="assets/zenithw-logo.png" width="64" height="64" alt="ZenithW logo">
</p>

# ZenithW Android APK boyut denetimi

## Ölçüm temeli

GitHub’daki resmî Zenith Android 3.1.1 `arm64-v8a` APK’sı **80.206.933 bayt (76,49 MiB)**. SHA-256 değeri hem GitHub sürüm verisindeki özetle hem de `SHA256SUMS.txt` ile eşleşti. Dış APK ZIP’inin ve içteki üç motor ZIP’inin tüm girişleri CRC denetiminden geçti. [3.1.1 sürümü](https://github.com/boranseasonnew/zenithw-android/releases/tag/v3.1.1) · [Yayımlanan SHA-256 listesi](https://github.com/boranseasonnew/zenithw-android/releases/download/v3.1.1/SHA256SUMS.txt)

- Dosya `Zenith-3.1.1-stable-arm64-v8a.apk`
- `versionName` 3.1.1, `versionCode` 3001001
- SHA-256 `082fdb6d4c92157589aec7b79f1bb8700c667becf7969d574b3a9f5e3fd00185`
- APK v2 imza bloğundaki sertifika parmak izi depodaki `release-certificate.sha256` ile eşleşiyor. SHA-256 değeri `f50c51220091475f2a05f10036311c0a4d8afd8f9d2527e3d924b9bc74abd5e1`.
- Etiketin commit’i `8e4047aef32213ecee1422474323782eb92443d0`. Denetimin başlangıcındaki `c6424e9` ile arasında yalnızca on README dosyası değişmişti. Uygulama ve derleme kaynakları eşleşiyordu.

Tablolardaki APK boyutu ZIP kayıtlarının `compress_size` değeridir. Açık boyut dış ZIP’in bir defa açılmasından elde edilen `file_size` değeridir. İç ZIP’ler ayrıca ölçüldü. MiB, 1.048.576 bayttır.

## APK’da yer kaplayan bileşenler

| Bileşen | APK’da (bayt) | Açık (bayt) | APK payı |
| --- | ---: | ---: | ---: |
| `lib/arm64-v8a/` (10 giriş) | 61.678.488 | 77.767.392 | %76,90 |
| DEX (3 giriş) | 14.047.566 | 50.007.456 | %17,51 |
| `res/` ve `resources.arsc` | 4.313.125 | 4.419.944 | %5,38 |
| `assets/` | 22.553 | 36.691 | %0,03 |
| Diğer girişler | 76.580 | 161.214 | %0,10 |
| ZIP başlıkları, dizin, hizalama ve APK imza verisi | 68.621 | — | %0,09 |
| **Toplam** | **80.206.933** | **132.392.697** | **%100** |

| Büyük bileşen | APK’da (bayt) | APK’da (MiB) | İçerik |
| --- | ---: | ---: | --- |
| FFmpeg | 35.658.494 | 34,01 | `libffmpeg.zip.so` 35.438.741 bayt, kalan `libffmpeg.so` ve `libffprobe.so` |
| Python ve QuickJS | 14.488.748 | 13,82 | `libpython.zip.so` 14.052.725 bayt, kalan `libpython.so` ve `libqjs.so` |
| Tarayıcı taşıma ikilisi | 6.345.843 | 6,05 | `libzenithcurl.so`, manifestteki sabit SHA-256 ile birebir eşleşiyor |
| aria2 | 5.181.017 | 4,94 | `libaria2c.zip.so` 4.245.010 bayt, kalan `libaria2c.so` |
| Gömülü yt-dlp | 3.074.818 | 2,93 | `res/Nc` ZIP’te sıkıştırmasız. SHA-256, `yt-dlp-bundle.json` içindeki 2026.10.21 paketiyle eşleşiyor. İlk açılışta doğrulanmış bir kopya uygulama verisine yazılıyor. |

Üç DEX dosyasında 30.188 sınıf tanımı bulundu. 11.400’ü `androidx.compose.material.icons` altında. Bu sayı sınıf adedi, boyut kazancı ise derleme ile ölçülür. 3.1.1 sürüm yapılandırmasında R8 kapalı ve `material-icons-extended` doğrudan bağımlılık olarak ekli.

## Kurulum ve motor verisi

Manifestte `extractNativeLibs=true`, Gradle’da `jniLibs.useLegacyPackaging=true`. Android, arm64 dizinindeki çalıştırılabilir dosyaları ve `.zip.so` adlı veri arşivlerini kurulumda dışarı çıkarır. Motor ise ihtiyacı oluştuğunda bu ZIP’leri `no_backup/youtubedl-android/packages/` altında ikinci kez açar. [Android manifest paketleme ayarı](https://developer.android.com/guide/topics/manifest/application-element#extractNativeLibs) · [youtubedl-android 0.18.1](https://github.com/yausername/youtubedl-android/tree/0.18.1)

| Motor ZIP’i | APK içinde (bayt) | Native dizindeki ZIP (bayt) | Motor açtıktan sonra (bayt) |
| --- | ---: | ---: | ---: |
| FFmpeg | 35.438.741 | 35.624.931 | 78.092.771 |
| Python | 14.052.725 | 14.305.904 | 41.680.927 |
| aria2 | 4.245.010 | 4.296.181 | 9.099.520 |
| **Toplam** | **53.736.476** | **54.227.016** | **128.873.218** |

FFmpeg arşivinde 123 DEFLATE dosyası ve 55 sembolik bağlantı, Python’da 887 DEFLATE ve 6 STORED dosya ile 49 sembolik bağlantı, aria2’de 15 DEFLATE dosyası ve 8 sembolik bağlantı var. Yukarıdaki açık boyutlar, ZIP’teki sembolik bağlantı hedef metinlerini küçük birer veri girdisi olarak sayar.

Mevcut içeriklerden hesaplanan yaklaşık toplam, APK ile 74,16 MiB’lik native kopyalar, açılan motor paketleri ve 2,93 MiB’lik yt-dlp veri kopyası dahil olmak üzere şu şekilde değişir:

- Python ve gömülü yt-dlp hazır olduğunda **193,34 MiB**.
- FFmpeg de hazır olduğunda **267,81 MiB**.
- aria2 de hazır olduğunda **276,49 MiB**.

Bu değerler dosya içeriklerinin toplamıdır. Cihazdaki depolama raporu dosya sistemi blokları, ART çıktısı, güncellenen motor, önbellek ve indirilen medya nedeniyle farklı olabilir. Python uygulama başlatılırken, FFmpeg indirme veya medya araçları kullanılırken, aria2 ise ilgili indirme yolu seçildiğinde açılır.

## Boyut azaltma seçenekleri

1. **Release DEX ve kaynak küçültme.** R8 ve kaynak küçültme, uygulama ile Compose kodunun kullanılmayan bölümlerini hedefler. Uygulamanın kullandığı simgeleri koruyup geniş simge bağımlılığını kaldırmak mevcut class sayımıyla doğrudan gerekçelendirilebilir. Aynı ABI’de DEX, kaynak ve toplam APK farkı ölçülmeli. Release smoke testi motor başlatmayı, paylaşım girişini, WorkManager indirmesini, oturum ve medya araçlarını kapsamalı. APK’daki native dosyaları ayrıca hash karşılaştırmasıyla doğrulamak mümkün. [Android R8 ve kaynak küçültme](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization)
2. **Native arşiv biçimini ayrı bir aşamada değiştir.** FFmpeg tek başına APK’nın %44,46’sı. Arşivi kayıpsız sıkıştırmak mevcut codec ve filtreleri ve çalıştırılabilir dosyaları korur. Aşağıdaki deney indirilen dosyadaki native arşiv içeriğini doğrudan kullandı. Üretim etkisi seçilen decoder, paketleme ve CPU maliyetiyle birlikte ölçülmeli.
3. **Arşivler arası tekrarlar ve derleme girdileri.** 18 fazla normal dosya kopyasının SHA-256’sı arşivler arasında birebir eşleşti. Bunlar iç ZIP’lerde 4.355.077 bayt sıkışmış ve 9.214.296 bayt açık yer tutuyor. Bunları ortak bir dizinden yüklemek, bağımsız motor başlatma akışını ve `LD_LIBRARY_PATH` sırasını değiştirir. Python paketindeki `usr/lib/quickjs/libquickjs.a` ise çalışma zamanındaki ayrı `libqjs.so` yanında bulunan bir statik derleme arşivi. Yalnız bu girdiyi örnek yeniden paketlemede dışarıda bırakmak, eşdeğer seviye 9 Python paketine göre 1.613.059 bayt kazandırdı. Desteklenen ABI’lerde bağımlılık ve çalışma zamanı doğrulaması gerekir.

FFmpeg codec’lerini, aria2’yi veya hash’i sabitlenen tarayıcı ikilisini çıkarmak ürün davranışını değiştirir. Mevcut çalışma kopyası zaten GitHub’da ABI başına APK üretiyor. Native klasörünü topluca sıkıştırmasız paketlemek APK’yı büyütür ve dosya yolundan çalıştırılan motorlar için paket tanımını değiştirir.

## Kayıpsız sıkıştırma deneyi

Motor arşivleri içindeki girdiler mevcut biçimde ayrı ayrı DEFLATE ile sıkıştırılıyor. Deneyde aynı girişleri, sıralamayı, Unix modlarını ve sembolik bağlantı metadata’sını koruyan bir STORED ZIP oluşturuldu. Bu ZIP tek bir Zstandard veya XZ akışı olarak sıkıştırıldı. Akıştan alınan ZIP başlangıçtaki STORED ZIP ile birebir eşleşti ve giriş CRC’leri doğrulandı. Tablodaki Zstandard ve XZ değerleri, decoder ve yeni APK paketleme giderleri hariç ham akış boyutlarıdır.

| Arşiv | Mevcut APK girdisi (bayt) | DEFLATE 9 iç ve dış (bayt) | Zstandard 19 (bayt) | XZ 6 (bayt) |
| --- | ---: | ---: | ---: | ---: |
| FFmpeg | 35.438.741 | 35.199.153 | 29.310.223 | 25.079.620 |
| Python | 14.052.725 | 13.973.406 | 10.954.943 | 9.966.752 |
| aria2 | 4.245.010 | 4.211.460 | 3.471.697 | 2.975.172 |
| **Toplam** | **53.736.476** | **53.384.019** | **43.736.863** | **38.021.544** |

Biçimi koruyan DEFLATE seviye 9 deneyi üç pakette **352.457 bayt (0,34 MiB)** kazandırdı. Zstandard 19 ile **9.999.613 bayt (9,54 MiB)**, XZ seviye 6 ile **15.714.932 bayt (14,99 MiB)** brüt kazanç ölçüldü. XZ’nin bunun **10.359.121 baytını (9,88 MiB)** FFmpeg tek başına sağlıyor. Mevcut APK’da yalnızca bu üç girdinin boyutu XZ deneyindeki boyutla değiştirilse toplam **64.492.001 bayt (61,50 MiB)** olur. Bu, iki APK arasında ölçülen bir fark yerine aynı APK içindeki girdilerden hesaplanan bir projeksiyon. Bu seçenekler aynı baytlar üzerinde çalıştığı için kazançları toplanmaz. Tekrarları ayıklama ve statik arşivi çıkarma tahminleri de yeni sıkıştırma biçimi üzerinde tekrar ölçülmelidir.

Mevcut youtubedl-android açıcı native dizinden `.zip.so` arıyor ve Commons Compress `ZipFile` üzerinden sembolik bağlantıları kuruyor. Aynı yardımcıdaki `InputStream` sürümü sembolik bağlantıları normal dosya gibi yazıyor. Akışı açıp önce geçici ZIP oluşturmak mevcut `ZipFile` davranışını korur ancak FFmpeg için yaklaşık 74,51 MiB geçici ZIP alanı gerekir. Doğrudan hedefe açma için sembolik bağlantıları ve izinleri işleyen bir arşiv okuyucu ile yarım kurulumda eski paketi koruyan geçici hedef dizin gerekir. İlk kullanım süresi, en yüksek disk/RAM kullanımı ve güncelleme sırasında motorun tekrar açılması Android üzerinde ölçülmeli. [0.18.1 ZIP açıcı](https://github.com/yausername/youtubedl-android/blob/0.18.1/common/src/main/java/com/yausername/youtubedl_common/utils/ZipUtils.kt)

Paket arşivlerini APK’daki ABI’ye uygun `assets/` konumundan okumak, mevcut üç arşivin native dizindeki **51,71 MiB** kalıcı kopyasına olan ihtiyacı kaldırabilir. Çalıştırılabilir `libffmpeg.so`, `libffprobe.so`, `libpython.so`, `libqjs.so` ve diğer ikililer için mevcut native yollar korunabilir. Bu yol motor başlatıcılarının değiştirilmesini ve hem GitHub ABI paketlerinde hem F-Droid paketinde doğrulamayı gerektirir.

## Simge bağımlılığı değişikliğinin ölçümü

Başlangıç commit’i `c6424e9` ve uygulamanın kullandığı 40 Material simgesini yerel vektörlere taşıyan sürüm, ayrı dizinlerde aynı JDK 17, Gradle 8.13 ve Android SDK 36 ile `:app:assembleRelease` kullanılarak derlendi. İki derlemede de release lint geçti. Tabloda yerel, imzasız `arm64-v8a` APK’larının bayt değerleri yer alıyor.

| Ölçüm | Önce (bayt) | Sonra (bayt) | Azalma (bayt) |
| --- | ---: | ---: | ---: |
| APK toplamı | 80.194.653 | 76.090.976 | **4.103.677 (%5,12)** |
| APK içindeki sıkıştırılmış DEX | 14.047.566 | 9.939.493 | 4.108.073 |
| Açılmış DEX | 50.007.456 | 27.998.424 | 22.009.032 |
| APK içindeki 10 sıkıştırılmış native girdi | 61.678.488 | 61.678.488 | 0 |

Her iki APK’nın tüm ZIP girişleri CRC denetiminden geçti. Açılan 10 native girdinin SHA-256 değerleri iki APK’da da eşleşti. Paket kimliği, sürüm ve SDK değerleri de aynı kaldı. Yeni simge lisansı APK’da 4.444 bayt yer kaplıyor.

## Fiziksel cihazda depolama

TECNO SPARK 20 Pro, Android 13, arm64. Bu tabloda kararlı 3.1.1 için Android `dumpsys diskstats` anlık görüntüsü kullanıldı. Kararlı paketin özel dosyaları okunmadı.

| Kararlı 3.1.1 | Bayt | MiB |
| --- | ---: | ---: |
| Uygulama | 216.729.088 | 206,69 |
| Veri | 489.041.920 | 466,39 |
| Önbellek | 0 | 0 |
| Toplam | 705.771.008 | 673,08 |

Ayrı test paketinde motorları kullanan ilk test grubundan sonra `du -sk` özel dizinde **128.172 KiB (125,17 MiB)** bildirdi. Bunun 76.565 KiB'si FFmpeg, 48.100 KiB'si Python, 3.016 KiB'si kurulu yt-dlp kopyası. Bu değerler dosya sistemi blok kullanımını ölçüyor, tablonun üstündeki Android verisi farklı bir pakete ve farklı bir ölçüm yöntemine ait. Kararlı uygulamadaki ek verinin arızalı indirmelerden kaynaklandığı doğrulanmadı.

Bu cihazda en büyük yer, kararlı kurulumun veri alanında. İkon değişikliği APK ve DEX boyutunu azaltır. Kullanıcı verisindeki yüzlerce MiB'nin kaynağı ayrı araştırılmalı. XZ deneyinin APK tahmini ve yerel motor dizinlerinin gerçek kullanımı farklı ölçümlerdir.

## 3.1.2 yerel release adayı

Aynı arm64 ABI’si ve yerel imzasız release koşullarında APK **80.194.653 → 76.141.720 bayt**. Azalma **4.052.933 bayt (3,87 MiB, %5,05)**. On native girdinin açılmış SHA-256 değerleri ve toplam sıkıştırılmış boyutu aynı. Adayın paket kimliği `space.zenithw.app.stable`, sürüm kodu `3001002`. Bu ölçüm GitHub’da yayımlanacak imzalı dosyanın boyutuna imza bloğunun ekleyeceği baytları içermez.
