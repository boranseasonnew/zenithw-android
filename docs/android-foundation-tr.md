<p align="center">
  <img src="assets/zenithw-logo.png" width="64" height="64" alt="ZenithW logo">
</p>

# ZenithW Android 3.1.2 · Temel güncellemeler

## Arayüz ve araçlar

- Üst çubukta toplu indirme ve komutlara erişim var. Araçlar, daha kısa satırlar kullanan Ayarlar sayfasında erken sırada.
- Remux, paketli FFmpeg’in sunduğu biçimleri gösterir. MP4, MKV, MOV, WebM, AVI, MPEG-TS, FLV, Ogg, M4A, MKA, MP3, WAV ve FLAC tanımlı. Kullanılabilir biçimler cihazdaki muxer listesine bağlıdır. Kapsayıcı seçimi kaynak kodeklerini değiştirmez.
- Görsel dönüştürücü cihazda çalışır. PNG, JPEG ve WebP çıktısı verir. Boyut ve en boy oranı ayarlanabilir. Çıktı en fazla 16 megapiksel olarak sınırlandırılır. Web aracındaki tüm biçimler ve toplu görsel işleme bu temel kapsamına girmiyor.
- Hakkında ekranındaki yazar satırı kaldırıldı. Sürüm değişiklikleri Yenilikler kartında özetlenir.

## Dil kapsamı

Webdeki sekiz dil Türkçe, İngilizce, Almanca, Fransızca, Rusça, Vietnamca, Basitleştirilmiş Çince ve Japonca. Bunlara Azerbaycanca, Hintçe, Brezilya Portekizcesi ve bu çalışma için seçilen İspanyolca eklendi. Her dilde 581 çevrilebilir kaynak var. Kaynak adları ve biçim yer tutucuları karşılaştırıldı. Yeni yedi dil, makine destekli çeviri ile dolduruldu. Güncelleme ve kurulum yönergeleri ayrıca gözden geçirildi. Önceki beş dilin kaynakları korunuyor.

## İndirme başlangıcı

Kaydedilmiş metadata kullanılabiliyorsa yeniden çıkarım gerekmez. Arka plandaki eşleşen önizleme sürerken indirme en fazla 2,5 saniye bekler. Süre dolarsa indirme kendi çözümlemesine geçebilir. Bu sınır kaynak sunucunun yanıtı, kuyruk ve işlemin Python başlangıcı için bir süre garantisi vermez.

Önceki ZenithW telefon turunda kontrollü yerel kaynakta 95 ms metadata ve hazır metadata ile 3.131 ms toplam indirme çağrısı ölçüldü. Aynı telefonda Seal 1.13.1’in canlı YouTube biçim listesi arayüz örneklemesinde yaklaşık 24,6 saniyede görüldü. Bu iki ölçüm, kaynak ve bitiş noktası farklı olduğu için performans sıralaması oluşturmaz. Kullanıcının isteğiyle canlı karşılaştırma bu noktada sonlandırıldı.
