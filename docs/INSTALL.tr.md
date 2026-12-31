# Layby nasıl yüklenir

**Diğer diller:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [العربية](INSTALL.ar.md)

> 🚘 **Aracınızda Android Auto yok mu** (Tesla, Volvo, Polestar…)? Hiçbir şey yüklemeniz gerekmez: aracın tarayıcısında **[getlayby.com/car](https://getlayby.com/car)** adresini açın.

Bu kılavuz sizi adım adım götürür: telefonu hazırlamaktan Layby'yi araç ekranında görmeye kadar. Yaklaşık 10 dakika sürer.

> **Yalnızca park halindeyken.** Araç hareket eder etmez Layby videoları ve web sayfalarını gizler (ses devam eder). Bu kapatılamaz; bilerek böyle yapılmıştır.

---

## Gerekenler

- **Android Auto**'lu (kablolu veya kablosuz), **Android 8.0 veya daha yeni** bir telefon.
- Dosyayı indirmek için internet bağlantısı (yaklaşık 25 MB).
- Android Auto'nun Layby'yi kabul etmesini sağlayan bir “yükleyici” uygulama (2. adıma bakın). En çok kullanılanlar **AA Enabler**, **UnknownAuto** ve **KingInstaller**'dır.

### Neden özel bir yükleyici gerekiyor?

Android Auto yalnızca Play Store'dan yüklenmiş gibi görünen uygulamaları gösterir. Layby Play Store'da değildir (Google şu anda telefonlardaki Android Auto için video ve web uygulamalarını kabul etmiyor). Dosyaya dokunup doğrudan yüklerseniz Layby telefonda çalışır ama **araçta görünmez**. Yukarıdaki yükleyiciler onu Android Auto'nun kabul edeceği şekilde yükler.

> **Layby'nin kendi düzeltmesi (deneysel).** Layby'yi dosyaya dokunarak mı yüklediniz? Açın: sarı bir uyarı **Android Auto Layby'yi gizliyor** diyorsa **Şimdi düzelt**'e dokunun. Layby ayarlarınızı koruyarak kendini Android Auto'nun beklediği şekilde yeniden yükler. Bu yeni ve alternatif bir yol, en yaygın olanı değil: birçok telefonda çalışır ama hepsinde değil (bazı Xiaomi, Honor ve realme telefonlar bunu yok sayar). Layby ardından işe yaramadığını söylerse aşağıdaki yükleyicilerden birini kullanın. Ayarlarınız her durumda korunur.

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
| **AAAI** | ücretsiz | önerilen: açık kaynak, kataloğunda Layby var ve güncellemeleri bildirir |
| **AA Enabler** | ücretli | yaygın, basit |
| **UnknownAuto** | ücretsiz | çoğu telefonda çalışır |
| **KingInstaller** | ücretsiz | diğerleri çalışmazsa deneyin (Shizuku modu daha fazla telefonda çalışır) |

> **AAAI ile 3. adımı atlayabilirsiniz:** AAAI'yi açın, listede **Layby**'yi bulun (**AA** filtresi) ve **Yükle**'ye dokunun. Layby'nin yeni sürümü çıktığında AAAI size haber verir ve hiçbir şey kaybetmeden günceller. [Sürümler sayfasından](https://github.com/pablosguajardo/AAAI/releases/latest) indirin.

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

## Obtainium ile otomatik güncellemeler (isteğe bağlı)

[Obtainium](https://github.com/ImranR98/Obtainium), Layby'yi doğrudan GitHub'dan yükler ve kendisi günceller. Android Auto, Layby'yi yalnızca Google Play'den yüklenmiş gibi görünürse gösterir; bu yüzden Obtainium **Shizuku** üzerinden, **Google Play olarak yükleme** seçeneği açıkken yüklemelidir (Obtainium › Ayarlar). Bu olmadan Android Auto Layby'yi gizler.

1. Obtainium'u ve [Shizuku](https://shizuku.rikka.app)'yu yükle, Shizuku'yu başlat.
2. Obtainium › Ayarlar'da yükleme yöntemi olarak Shizuku'yu seç ve Google Play olarak yüklemeyi aç.
3. Telefonda [bu bağlantıyı](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) aç (ya da Obtainium'a `https://github.com/macchinina/layby` ekle), sonra yükle.

Layby'yi Obtainium yüklediyse, Layby güncelleme bildirimlerini Obtainium'a bırakır.
## Shizuku ile düzelt (4.1.0-beta6'dan itibaren)

Pixel, Xiaomi, Motorola, OPPO, OnePlus, Nothing, Nubia, realme ve Oukitel telefonlarda Android genellikle **Şimdi düzelt**'i yok sayar; bu yüzden Layby önce **Shizuku ile düzelt**'i gösterir. Ücretsiz [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) uygulamasını yükleyin ve **Kablosuz hata ayıklama** ile başlatın (Shizuku adımları gösterir; geliştirici seçenekleri Ayarlar › Telefon hakkında › **Yapı numarası**'na 7 kez dokunarak açılır). Sonra Layby'de **Shizuku ile düzelt**'e dokunun ve Shizuku'da Layby'ye izin verin: Layby, Android Auto'nun beklediği şekilde yeniden yüklenir ve ayarlarınız korunur. Xiaomi'de sonraki bölümdeki ayarları da açın.

## Xiaomi, Redmi ve POCO telefonlar

Xiaomi, yükleyicilerin ihtiyaç duyduğu bazı ayarları gizler. Önce Layby'de **Şimdi düzelt**'i deneyin (çoğu Xiaomi'de çalışır); Layby hâlâ araçta görünmüyorsa bu yöntemlerden birini kullanın.

**Shizuku kullanan bir yükleyiciyle (UnknownAuto, KingInstaller, Obtainium)**

1. Geliştirici seçeneklerini açın: Ayarlar › Telefon hakkında › **OS sürümü**'ne (veya **MIUI sürümü**'ne) 7 kez dokunun.
2. Ayarlar › Ek ayarlar › **Geliştirici seçenekleri**'nde **USB hata ayıklama**, **Kablosuz hata ayıklama** ve **USB hata ayıklama (Güvenlik ayarları)**'nı açın. Sonuncusu Xiaomi'ye özgü adımdır: o olmadan Shizuku yükleme yapamaz. Xiaomi bunun için bir **Xiaomi hesabıyla** oturum açmanızı, bazen de telefonda SIM kart olmasını ister.
3. Eski MIUI'de geliştirici seçeneklerinin altında **MIUI optimizasyonunu aç** varsa kapatın.
4. Ardından yükleyiciyle 4. adımı izleyin ve Google Play olarak yüklemeyi seçin.

**Bilgisayardan (ADB), yükleyici uygulama olmadan**

1. Telefonda **Geliştirici seçenekleri**'nde **USB hata ayıklama**, **USB ile yükle** ve **USB hata ayıklama (Güvenlik ayarları)**'nı açın (son ikisi olmadan Xiaomi `INSTALL_FAILED_USER_RESTRICTED` hatasıyla reddeder).
2. Bilgisayarda Google'ın [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) paketini indirip açın ve **Layby.apk**'yı indirin (3. adım).
3. Telefonu USB kablosuyla bağlayın ve "USB hata ayıklamaya izin verilsin mi?" sorusunda **İzin ver**'e dokunun. platform-tools klasöründe açılan bir terminalde `./adb devices` telefonu `device` olarak göstermelidir (Windows'ta `./adb` yerine `adb` yazın).
4. Layby'yi Google Play'den gelmiş gibi yükleyin (APK'yı kaydettiğiniz yolu kullanın) ve Xiaomi sorarsa telefonda onaylayın:

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. Yanıt `Success` olmalıdır. Android Auto'yu yeniden başlatın (veya aracı yeniden bağlayın), Layby görünür. Komut reddedilirse APK'yı telefona kopyalayıp oradan yükleyin:

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

Sonraki bir güncellemeden sonra Layby Android Auto'dan kaybolursa yükleme komutunu yeniden çalıştırın. Sonra USB hata ayıklamayı kapatabilirsiniz.

**Sonra:** Xiaomi arka plandaki uygulamaları sert biçimde kapatır. Ayarlar › Uygulamalar › Layby'de **Otomatik başlatma**'yı açın ve **Pil tasarrufu**'nu **Kısıtlama yok** yapın; böylece Layby araçta kapanmaz ve planlı TV kayıtları başlar.

## Root'lu telefonlar: LSPosed veya Vector (4.1.0-beta1'den itibaren)

Telefonunda LSPosed veya Vector ile root varsa yükleyici uygulamaya gerek yok:

1. Layby'yi her uygulama gibi yükle (APK'dan).
2. LSPosed (veya Vector) › Modüller'de **Layby**'yi aç ve kapsamında **Android Auto**'yu işaretle.
3. Android Auto'yu durdurmaya zorla (Ayarlar › Uygulamalar › Android Auto › Durmaya zorla), sonra arabayı bağla.

Android Auto bundan sonra Layby'yi nasıl yüklenmiş olursa olsun gösterir ve güncellemeler her uygulamadaki gibi yüklenir. Yalnızca Android Auto içinde ve yalnızca Layby için "kim yükledi" sorusunun cevabı Google Play olur. Layby'deki *Kurulum kontrolü* modülün ne zaman açık olduğunu gösterir.

## Güncellemeler

- Yeni sürüm çıktığında Layby size haber verir.
- Layby içinde güncelleme uyarısındaki **Yükle**'ye de dokunabilirsiniz: güncelleme **Şimdi düzelt** gibi yüklenir, böylece Android Auto Layby'yi göstermeye devam eder (düzeltmenin çalıştığı telefonlarda).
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

**Arabada web sayfaları siyah ama Layby düğmeleri çalışıyor**
Bazı telefonlarda direksiyonun arkasındaki ekran web sayfasının kaynaklarını alır. Layby › **Yardım ve ayarlar**'da **Direksiyonun arkasındaki ekran**ı *Araca sor: kapalı* yapın, hareketli arka planı kapatın ve arabayı yeniden bağlayın.

**Direksiyondaki ileri düğmesi sonraki videoya geçmek yerine videoda atlıyor**
**Yardım ve ayarlar** › **Videolarda ileri/geri düğmeleri**'nde *Sonraki video*yu seçin. YouTube'da çalışır; diğer siteler 30 saniye atlamaya devam eder.

---

## Gizlilik

Layby ücretsizdir, reklamsızdır ve hesap gerektirmez. **Anonim** kullanım istatistikleri gönderir (ad, e-posta veya IP adresi yok); bunu **Yardım ve ayarlar**'dan kapatabilirsiniz. Ayrıntılar [gizlilik sayfasındadır](PRIVACY.md) (İngilizce).

Layby'yi beğendiniz mi? [Ko-fi](https://ko-fi.com/macchinina) üzerinden bana bir kahve ısmarlayabilirsiniz, ama her durumda ücretsiz kalır.
