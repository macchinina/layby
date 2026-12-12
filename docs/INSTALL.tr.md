# Layby nasıl yüklenir

**Diğer diller:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [العربية](INSTALL.ar.md)

Bu kılavuz sizi adım adım götürür: telefonu hazırlamaktan Layby'yi araç ekranında görmeye kadar. Yaklaşık 10 dakika sürer.

> **Yalnızca park halindeyken.** Araç hareket eder etmez Layby videoları ve web sayfalarını gizler (ses devam eder). Bu kapatılamaz; bilerek böyle yapılmıştır.

---

## Gerekenler

- **Android Auto**'lu (kablolu veya kablosuz), **Android 8.0 veya daha yeni** bir telefon.
- Dosyayı indirmek için internet bağlantısı (yaklaşık 25 MB).
- Android Auto'nun Layby'yi kabul etmesini sağlayan bir “yükleyici” uygulama (2. adıma bakın). En çok kullanılanlar **AA Enabler**, **UnknownAuto** ve **KingInstaller**'dır.

### Neden özel bir yükleyici gerekiyor?

Android Auto yalnızca Play Store'dan yüklenmiş gibi görünen uygulamaları gösterir. Layby Play Store'da değildir (Google şu anda telefonlardaki Android Auto için video ve web uygulamalarını kabul etmiyor). Dosyaya dokunup doğrudan yüklerseniz Layby telefonda çalışır ama **araçta görünmez**. Yukarıdaki yükleyiciler onu Android Auto'nun kabul edeceği şekilde yükler.

---

## 1. adım · Telefonun indirilen uygulamaları yüklemesine izin verin

Android, güvenlik için Play Store dışından gelen uygulamaları engeller. Yalnızca dosyayı açtığınız uygulamaya izin vermeniz yeterlidir (genellikle 2. adımdaki yükleyici, Chrome veya Dosyalar).

**Çoğu telefonda:**
1. **Ayarlar**'ı açın.
2. **Uygulamalar** › **Özel uygulama erişimi**'ne gidin (bazı telefonlarda sağ üstteki **⋮** menüsündedir).
3. **Bilinmeyen uygulamaları yükle**'ye dokunun.
4. Yükleme için kullanacağınız uygulamayı seçin (örneğin *UnknownAuto*, *Chrome* veya *Dosyalar*) ve **Bu kaynaktan izin ver**'i açın.

**Samsung'da:** Ayarlar › **Uygulamalar** › **⋮** › **Özel erişim** › **Bilinmeyen uygulamaları yükle**.

> Hemen bulamazsanız endişelenmeyin: yüklemeyi denediğinizde Android, sizi doğru yere götüren **Ayarlar** düğmeli bir uyarı gösterir.

---

## 2. adım · Yükleyici uygulamayı yükleyin

**Birini** seçin:

| Yükleyici | Fiyat | Notlar |
|---|---|---|
| **AA Enabler** | ücretli | yaygın, basit |
| **UnknownAuto** | ücretsiz | çoğu telefonda çalışır |
| **KingInstaller** | ücretsiz | diğerleri çalışmazsa deneyin (Shizuku modu daha fazla telefonda çalışır) |

Play Store'da veya geliştiricisinin sitesinde bulun ve herhangi bir uygulama gibi yükleyin.

---

## 3. adım · Layby'yi indirin

Telefonda şu bağlantıyı açın: **[Layby'nin son sürümünü indir](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Ya da [Releases](https://github.com/macchinina/layby/releases/latest) sayfasına gidip **Layby.apk**'ya dokunun.

- Açmadan önce indirmenin **bitmesini** bekleyin (yaklaşık 25 MB).
- Chrome dosyanın “zararlı olabileceği” uyarısını verirse **Yine de indir**'e dokunun: bu, her APK dosyası için verilen standart uyarıdır.

---

## 4. adım · Layby'yi yükleyiciyle yükleyin

1. Seçtiğiniz yükleyiciyi açın (AA Enabler, UnknownAuto veya KingInstaller).
2. **İndirilenler** klasöründen **Layby.apk**'yı seçin.
3. Yüklemeyi onaylayın.

**Google Play Protect** “Güvenli olmayan uygulama” veya “Bilinmeyen uygulama” derse **Diğer ayrıntılar** › **Yine de yükle**'ye dokunun. Bu, Play Store dışından gelen her uygulamada olur. Layby açık kaynaklıdır: tüm kodu burada, GitHub'dadır.

---

## 5. adım · Android Auto'da “Bilinmeyen kaynaklar”ı açın

1. **Android Auto** ayarlarını açın:
   - birçok telefonda: Ayarlar › **Bağlı cihazlar** › **Bağlantı tercihleri** › **Android Auto**;
   - Samsung'da: Ayarlar › **Bağlı cihazlar** › **Android Auto**;
   - veya Ayarlar'da “Android Auto” diye arayın.
2. En alta inin ve **Sürüm**'e art arda **10 kez** dokunun. Geliştirici ayarlarını açmayı sorduğunda **Tamam**'a dokunun.
3. Sağ üstteki **⋮** › **Geliştirici ayarları**'na dokunun.
4. **Bilinmeyen kaynaklar**'ı açın.

---

## 6. adım · Layby'nin araçta görünmesini sağlayın

1. Yine Android Auto ayarlarında **Başlatıcıyı özelleştir**'e dokunun.
2. **Layby**'yi işaretleyin ve isterseniz en üste taşıyın.
3. Telefonu araca bağlayın (zaten bağlıysa yeniden bağlayın).

---

## 7. adım · Telefonda ilk kurulum

**Layby'yi telefonda** açın. Telefon Türkçeyse Layby de Türkçe açılır (3.1 sürümünden itibaren); dili **Yardım ve ayarlar** › **Dil**'den değiştirebilirsiniz. Layby 3.2.1'den itibaren teknik ayarlar (VPN, ses senkronu, reklam engelleme, Basit kontroller), kurulum kontrolü ve sorular ve yanıtlar **Yardım ve ayarlar** › **Gelişmiş ayarlar ve yardım** içindedir; eski sürümlerde doğrudan **Yardım ve ayarlar**'dadır.

1. **Yayın hizmetleri:** ilk açılışta Layby ülkenizdeki hizmetleri listeler. Kullandıklarınızın yanındaki **Ekle**'ye dokunun (sonradan: **Yayın hizmetlerini düzenle**).
2. Her hizmette telefonda **bir kez oturum açın**: araç aynı oturumları kullanır.
3. İsteğe bağlı:
   - **Araçta müzik:** **Yardım ve ayarlar**'da açın ve “bildirim erişimi”ne izin verin.
   - **Telefon videoları araçta:** telefonda kayıtlı videoları araçta izlemek için **İzin ver**'e dokunun.
   - **Takımlarım:** sonraki maçlarını araçta görmek için takım veya turnuva seçin (futbol, F1, NBA…).
   - **Ses ve görüntü eş zamanlı:** araçta ses görüntüden önce geliyorsa **Yardım ve ayarlar** › **Gelişmiş ayarlar ve yardım**'dan küçük bir gecikme ayarlayın.

Hazır! Araçta, park halindeyken, Android Auto'nun uygulama menüsünden **Layby**'yi açın.

---

## Güncellemeler

- Yeni sürüm çıktığında Layby size haber verir.
- Güncellemeyi **aynı yükleyiciyle** (AA Enabler, UnknownAuto veya KingInstaller), mevcut sürümün üzerine yükleyin.
- **Önce kaldırmayın**, yoksa oturumlarınızı ve ayarlarınızı kaybedersiniz. Tüm sürümler aynı anahtarla imzalanır, bu yüzden üst üste yüklenir.
- Güncellemek için Obtainium gibi uygulamalar kullanmayın: Android Auto o zaman Layby'yi gizler.
- İndirilen dosyayı **yükleyiciyle** açın. Bildirimden, Chrome'dan veya Dosyalar'dan dokunarak açmayın: Android Auto Layby'yi gizler. Böyle olursa Layby bunu telefonda söyler (**Android Auto Layby'yi gizliyor**, 3.1.4'ten itibaren).
- Yenilikleri önce denemek ister misiniz? **Yardım ve ayarlar** › **Beta sürümler**'i açın.

---

## Sık karşılaşılan sorunlar

**Layby, Android Auto'da görünmüyor**
- *Başlatıcıyı özelleştir*'de işaretli olduğunu kontrol edin (6. adım).
- Layby › **Yardım ve ayarlar** › **Gelişmiş ayarlar ve yardım**'da **Kurulum kontrolü**'ne bakın: **Android Auto, Layby'yi gizleyebilir** yazıyorsa doğru şekilde yüklenmemiştir.
- Önce aynı Layby dosyasını **yükleyiciyle, mevcut sürümün üzerine** tekrar yükleyin: kaldırmaya gerek yok, hiçbir şey kaybolmaz. Çoğu zaman bu yeterlidir.
- Bu da işe yaramazsa: Layby'yi kaldırın, Ayarlar › Uygulamalar › Android Auto › Depolama'ya gidip **Önbelleği temizle**'ye dokunun, sonra yükleyiciyle yeniden yükleyin (4. adım). Hâlâ görünmüyorsa **KingInstaller**'ı deneyin.

**“Paket ayrıştırılırken bir sorun oluştu” / “Android bu APK'yı ayrıştıramadı”**
Dosya eksik. Yeniden indirin, bitmesini bekleyin (yaklaşık 25 MB) ve İndirilenler klasöründen açın.

**Ses var ama ekran siyah**
Layby'yi telefonda bir kez açın, sonra aracı yeniden bağlayın.

**Hareket edince görüntü kayboluyor**
Bu bilerek yapılmıştır: görüntü yalnızca park halindeyken gösterilir. Ses ve direksiyon düğmeleri çalışmaya devam eder.

**Bir hizmet oynatmıyor veya düşük kalitede oynatıyor**
Bazı hizmetler uygulamaların içinde oynatmayı sınırlar. Bu Layby'ye bağlı değildir.

**Aracımda dokunmatik ekran yok (yalnızca çevirmeli düğme veya dokunmatik yüzey)**
Telefondaki Layby'de **Yardım ve ayarlar** › **Gelişmiş ayarlar ve yardım** › **Basit kontroller**'i açın (Layby 3.1 veya daha yenisi), sonra Layby'yi araçta yeniden açın. Mavi bir vurgu Layby'nin düğmelerinde ve web sitelerinin içinde hareket eder: **▲ ▼** onu bir satır, **◀ ▶** yana taşır, **✓** vurgulananı açar ve liste düğmesi Android Auto'nun kendi listelerini gösterir (Canlı TV, Telefon videoları). Onu yalnızca düğmeyi çevirerek taşımak için önce taşıma düğmesini (dört ok) seçip basın. Oyunlar ve Uzay gemisi modu hâlâ dokunmatik ekran gerektirir.

**Layby kendiliğinden kapandı**
Telefonda açın: hatayı **Hatayı kopyala** düğmesiyle gösterir. Bir [GitHub kaydına](https://github.com/macchinina/layby/issues) yapıştırın (Türkçe yazabilirsiniz) veya telefon bilgilerinizi sizin için dolduran **Yardım ve ayarlar** › **Sorun bildir**'i kullanın.

---

## Gizlilik

Layby ücretsizdir, reklamsızdır ve hesap gerektirmez. **Anonim** kullanım istatistikleri gönderir (ad, e-posta veya IP adresi yok); bunu **Yardım ve ayarlar**'dan kapatabilirsiniz. Ayrıntılar [gizlilik sayfasındadır](PRIVACY.md) (İngilizce).

Layby'yi beğendiniz mi? [Ko-fi](https://ko-fi.com/macchinina) üzerinden bana bir kahve ısmarlayabilirsiniz, ama her durumda ücretsiz kalır.
