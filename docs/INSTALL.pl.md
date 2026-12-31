# Jak zainstalować Layby

**Inne języki:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

> 🚘 **Twój samochód nie ma Android Auto** (Tesla, Volvo, Polestar…)? Nic nie trzeba instalować: otwórz **[getlayby.com/car](https://getlayby.com/car)** w przeglądarce samochodu.

Ten poradnik prowadzi krok po kroku: od przygotowania telefonu do zobaczenia Layby na ekranie samochodu. Zajmuje to około 10 minut.

> **Tylko na postoju.** Layby ukrywa filmy i strony internetowe, gdy tylko samochód ruszy (dźwięk gra dalej). Nie da się tego wyłączyć, celowo.

---

## Czego potrzebujesz

- Telefonu z **Androidem 8.0 lub nowszym** i **Android Auto** (przewodowo lub bezprzewodowo).
- Internetu, żeby pobrać plik (około 25 MB).
- Aplikacji „instalatora”, dzięki której Android Auto zaakceptuje Layby (patrz krok 2). Najczęściej używane to **AA Enabler**, **UnknownAuto** i **KingInstaller**.

### Dlaczego potrzebny jest specjalny instalator?

Android Auto pokazuje tylko aplikacje, które wyglądają na zainstalowane ze Sklepu Play. Layby nie ma w Sklepie Play (Google na razie nie przyjmuje aplikacji wideo i internetowych dla Android Auto na telefonach). Jeśli po prostu dotkniesz pliku i go zainstalujesz, Layby działa na telefonie, ale **nie pojawia się w samochodzie**. Powyższe instalatory instalują ją tak, żeby Android Auto ją zaakceptował.

> **Własna poprawka Layby (eksperymentalna).** Layby jest już zainstalowane przez dotknięcie pliku? Otwórz je: jeśli żółte ostrzeżenie mówi **Android Auto ukrywa Layby**, dotknij **Napraw teraz**. Layby zainstaluje się ponownie tak, jak oczekuje Android Auto, zachowując ustawienia. To nowa, alternatywna droga, nie najczęstsza: działa na wielu telefonach, ale nie na wszystkich (niektóre Xiaomi, Honor i realme ją ignorują). Jeśli potem Layby napisze, że nie zadziałało, użyj jednego z instalatorów poniżej. Ustawienia zostają w każdym przypadku.

---

## Krok 1 · Pozwól telefonowi instalować pobrane aplikacje

Dla bezpieczeństwa Android blokuje aplikacje spoza Sklepu Play. Pozwolenie trzeba dać tylko aplikacji, którą otwierasz plik (zwykle instalatorowi z kroku 2 albo Chrome lub Plikom).

**Na prawie wszystkich telefonach:**
1. Otwórz **Ustawienia**.
2. Przejdź do **Aplikacje** › **Specjalny dostęp aplikacji** (na niektórych telefonach jest w menu **⋮** w prawym górnym rogu).
3. Dotknij **Instalowanie nieznanych aplikacji**.
4. Wybierz aplikację, którą będziesz instalować (na przykład *UnknownAuto*, *Chrome* lub *Pliki*), i włącz **Zezwalaj z tego źródła**.

**Na Samsungu:** Ustawienia › **Aplikacje** › **⋮** › **Dostęp specjalny** › **Instalowanie nieznanych aplikacji**.

> Nie martw się, jeśli nie znajdziesz tego od razu: przy próbie instalacji Android sam pokaże komunikat z przyciskiem **Ustawienia**, który prowadzi we właściwe miejsce.

---

## Krok 2 · Zainstaluj instalator

Wybierz **jeden**:

| Instalator | Cena | Uwagi |
|---|---|---|
| **AAAI** | darmowy | polecany: open source, ma Layby w katalogu i informuje o aktualizacjach |
| **AA Enabler** | płatny | popularny, prosty |
| **UnknownAuto** | darmowy | działa na większości telefonów |
| **KingInstaller** | darmowy | spróbuj, jeśli inne nie działają (tryb Shizuku działa na większej liczbie telefonów) |

> **Z AAAI możesz pominąć krok 3:** otwórz AAAI, znajdź **Layby** na liście (filtr **AA**) i dotknij **Zainstaluj**. Gdy wyjdzie nowa wersja Layby, AAAI da znać i zaktualizuje ją bez utraty danych. Pobierzesz go ze [strony wydań](https://github.com/pablosguajardo/AAAI/releases/latest).

Znajdź go w Sklepie Play lub na stronie twórcy i zainstaluj jak każdą inną aplikację.

---

## Krok 3 · Pobierz Layby

Na telefonie otwórz ten link: **[Pobierz najnowszą wersję Layby](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Albo wejdź na stronę [Releases](https://github.com/macchinina/layby/releases/latest) i dotknij **Layby.apk**.

- Zaczekaj, aż pobieranie się **skończy** (około 25 MB), zanim otworzysz plik.
- Jeśli Chrome ostrzeże, że plik „może być szkodliwy”, dotknij **Pobierz mimo to**: to standardowe ostrzeżenie dla każdego pliku APK.

---

## Krok 4 · Zainstaluj Layby instalatorem

1. Otwórz wybrany instalator (AA Enabler, UnknownAuto lub KingInstaller).
2. Wybierz **Layby.apk** z folderu **Pobrane**.
3. Potwierdź instalację.

Jeśli **Google Play Protect** pokaże „Niebezpieczna aplikacja” lub „Nieznana aplikacja”, dotknij **Więcej szczegółów** › **Zainstaluj mimo to**. Dzieje się tak z każdą aplikacją spoza Sklepu Play. Layby jest open source: cały kod jest tutaj na GitHubie.

---

## Krok 5 · Włącz „Nieznane źródła” w Android Auto

1. Otwórz ustawienia **Android Auto**:
   - na wielu telefonach: Ustawienia › **Połączone urządzenia** › **Ustawienia połączeń** › **Android Auto**;
   - na Samsungu: Ustawienia › **Połączone urządzenia** › **Android Auto**;
   - albo wyszukaj „Android Auto” w Ustawieniach.
2. Przewiń na sam dół i dotknij **Wersja** **10 razy** z rzędu. Dotknij **OK**, gdy zapyta o włączenie ustawień programisty.
3. Dotknij **⋮** w prawym górnym rogu › **Ustawienia programisty**.
4. Włącz **Nieznane źródła**.

---

## Krok 6 · Pokaż Layby w samochodzie

1. W ustawieniach Android Auto dotknij **Dostosuj menu z aplikacjami**.
2. Zaznacz **Layby** i, jeśli chcesz, przesuń ją na górę.
3. Podłącz telefon do samochodu (albo podłącz go ponownie, jeśli był już podłączony).

---

## Krok 7 · Pierwsza konfiguracja na telefonie

Otwórz **Layby na telefonie**. Jest po polsku, jeśli telefon jest po polsku; język zmienisz w **Pomoc i ustawienia** › **Język**. Od Layby 3.2.1 ustawienia techniczne (VPN, synchronizacja dźwięku, blokowanie reklam, Proste sterowanie), sprawdzenie konfiguracji oraz pytania i odpowiedzi są w **Pomoc i ustawienia** › **Ustawienia zaawansowane i pomoc**; w starszych wersjach bezpośrednio w **Pomoc i ustawienia**.

1. **Serwisy streamingowe:** przy pierwszym uruchomieniu Layby pokazuje serwisy dostępne w twoim kraju. Dotknij **Dodaj** przy tych, z których korzystasz (później: **Edytuj serwisy streamingowe**).
2. **Zaloguj się raz** do każdego serwisu na telefonie: samochód używa tych samych logowań.
3. Opcjonalnie:
   - **Muzyka w aucie:** w **Pomoc i ustawienia** włącz **Muzyka w aucie** i zezwól na „dostęp do powiadomień”.
   - **Filmy z telefonu w aucie:** dotknij **Zezwól**, żeby oglądać w samochodzie filmy zapisane w telefonie.
   - **Moje drużyny:** wybierz drużyny lub rozgrywki (piłka nożna, F1, NBA…), żeby widzieć ich najbliższe mecze w samochodzie.
   - **Dźwięk zsynchronizowany z obrazem:** jeśli w samochodzie dźwięk wyprzedza obraz, ustaw małe opóźnienie w **Pomoc i ustawienia** › **Ustawienia zaawansowane i pomoc**.

Gotowe! W samochodzie, na postoju, otwórz **Layby** z menu aplikacji Android Auto.

---

## Automatyczne aktualizacje z Obtainium (opcjonalnie)

[Obtainium](https://github.com/ImranR98/Obtainium) instaluje Layby prosto z GitHuba i samo je aktualizuje. Android Auto pokazuje Layby tylko wtedy, gdy wygląda na zainstalowane z Google Play, więc Obtainium musi instalować przez **Shizuku** z włączoną opcją **instalowania jako Google Play** (Obtainium › Ustawienia). Bez niej Android Auto ukrywa Layby.

1. Zainstaluj Obtainium i [Shizuku](https://shizuku.rikka.app), a potem uruchom Shizuku.
2. W Obtainium › Ustawienia wybierz Shizuku jako metodę instalacji i włącz instalowanie jako Google Play.
3. Na telefonie otwórz [ten link](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) (albo dodaj `https://github.com/macchinina/layby` w Obtainium) i zainstaluj.

Gdy Layby zainstalowało Obtainium, Layby zostawia mu powiadomienia o aktualizacjach.
## Napraw przez Shizuku (od 4.1.0-beta6)

Na telefonach Pixel, Xiaomi, Motorola, OPPO, OnePlus, Nothing, Nubia, realme i Oukitel Android zwykle ignoruje **Napraw teraz**, więc Layby najpierw pokazuje **Napraw przez Shizuku**. Zainstaluj darmową aplikację [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) i uruchom ją przez **Debugowanie bezprzewodowe** (Shizuku pokazuje kroki; opcje programisty włączysz w Ustawienia › Informacje o telefonie › dotknij 7 razy **Numer kompilacji**). Potem dotknij **Napraw przez Shizuku** w Layby i zezwól Layby w Shizuku: Layby zainstaluje się ponownie tak, jak oczekuje Android Auto, a ustawienia zostaną. Na Xiaomi włącz też ustawienia z następnej sekcji.

## Telefony Xiaomi, Redmi i POCO

Xiaomi ukrywa kilka ustawień potrzebnych instalatorom. Najpierw spróbuj **Napraw teraz** w Layby (działa na większości telefonów Xiaomi); jeśli Layby nadal nie pojawia się w samochodzie, użyj jednej z tych metod.

**Z instalatorem używającym Shizuku (UnknownAuto, KingInstaller, Obtainium)**

1. Włącz opcje programisty: Ustawienia › O telefonie › dotknij 7 razy **Wersja systemu** (lub **Wersja MIUI**).
2. W Ustawienia › Ustawienia dodatkowe › **Opcje programisty** włącz **Debugowanie USB**, **Debugowanie bezprzewodowe** i **Debugowanie USB (ustawienia zabezpieczeń)**. To ostatnie to krok typowy dla Xiaomi: bez niego Shizuku nie może instalować. Xiaomi wymaga do tego zalogowania na **konto Xiaomi**, a czasem karty SIM w telefonie.
3. W starszym MIUI, jeśli na dole opcji programisty jest **Włącz optymalizację MIUI**, wyłącz ją.
4. Potem wykonaj krok 4 z instalatorem, wybierając instalację jako Google Play.

**Z komputera (ADB), bez aplikacji instalatora**

1. Na telefonie w **Opcjach programisty** włącz **Debugowanie USB**, **Instaluj przez USB** i **Debugowanie USB (ustawienia zabezpieczeń)** (bez dwóch ostatnich Xiaomi odmawia z błędem `INSTALL_FAILED_USER_RESTRICTED`).
2. Na komputerze pobierz [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) Google i rozpakuj je, a także pobierz **Layby.apk** (krok 3).
3. Podłącz telefon kablem USB i dotknij **Zezwól** przy „Zezwolić na debugowanie USB?”. W terminalu w folderze platform-tools `./adb devices` musi pokazać telefon jako `device` (w Windows wpisz `adb` zamiast `./adb`).
4. Zainstaluj Layby tak, jakby pochodziło z Google Play (podaj ścieżkę, pod którą zapisano APK), i potwierdź na telefonie, jeśli Xiaomi o to poprosi:

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. Odpowiedź musi brzmieć `Success`. Uruchom ponownie Android Auto (lub podłącz ponownie samochód) i Layby się pojawi. Jeśli polecenie zostanie odrzucone, skopiuj APK na telefon i zainstaluj stamtąd:

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

Jeśli po późniejszej aktualizacji Layby zniknie z Android Auto, uruchom polecenie instalacji ponownie. Potem możesz wyłączyć debugowanie USB.

**Potem:** Xiaomi agresywnie zamyka aplikacje w tle. W Ustawienia › Aplikacje › Layby włącz **Autostart** i ustaw **Oszczędzanie baterii** na **Bez ograniczeń**, żeby Layby nie zamykało się w samochodzie, a zaplanowane nagrania TV się uruchamiały.

## Telefony z rootem: LSPosed lub Vector (od 4.1.0-beta1)

Jeśli telefon ma root z LSPosed lub Vector, możesz obejść się bez instalatora:

1. Zainstaluj Layby jak każdą aplikację (z pliku APK).
2. W LSPosed (lub Vector) › Moduły włącz **Layby** i zaznacz **Android Auto** w jego zakresie.
3. Wymuś zatrzymanie Android Auto (Ustawienia › Aplikacje › Android Auto › Wymuś zatrzymanie), a potem podłącz samochód.

Android Auto pokaże wtedy Layby bez względu na sposób instalacji, a aktualizacje instalują się jak w każdej aplikacji. Tylko w Android Auto i tylko dla Layby odpowiedzią na pytanie „kto to zainstalował” staje się Google Play. *Sprawdzenie konfiguracji* w Layby pokazuje, kiedy moduł jest włączony.

## Aktualizacje

- Layby sama powie ci, kiedy wyjdzie nowa wersja.
- W Layby możesz też dotknąć **Zainstaluj** w powiadomieniu o aktualizacji: aktualizacja instaluje się tak jak przy **Napraw teraz**, więc Android Auto dalej pokazuje Layby (na telefonach, na których poprawka działa).
- Instaluj aktualizację **tym samym instalatorem** (AA Enabler, UnknownAuto lub KingInstaller), na wersję, którą już masz.
- **Nie odinstalowuj wcześniej**, bo stracisz logowania i ustawienia. Wszystkie wersje są podpisane tym samym kluczem, więc instalują się jedna na drugą.
- Nie aktualizuj aplikacjami typu Obtainium: Android Auto ukryłby wtedy Layby.
- Otwórz pobrany plik **instalatorem**. Nie dotykaj go w powiadomieniu, Chrome ani w Plikach: Android Auto ukryłby Layby. Jeśli tak się stanie, Layby powie ci o tym na telefonie (**Android Auto ukrywa Layby**, od 3.1.4).
- Chcesz testować nowości wcześniej? Włącz **Pomoc i ustawienia** › **Wersje beta**.

---

## Częste problemy

**Layby nie pojawia się w Android Auto**
- Sprawdź, czy jest zaznaczona w *Dostosuj menu z aplikacjami* (krok 6).
- W Layby › **Pomoc i ustawienia** › **Ustawienia zaawansowane i pomoc** spójrz na **Sprawdzenie konfiguracji**: jeśli widnieje tam **Android Auto może ukryć Layby**, została zainstalowana niewłaściwie.
- Najpierw zainstaluj ponownie ten sam plik Layby **instalatorem, na obecną wersję**: nie trzeba odinstalowywać, nic nie stracisz. Zwykle to wystarcza.
- Dopiero jeśli nadal się nie pojawia: odinstaluj Layby, wejdź w Ustawienia › Aplikacje › Android Auto › Pamięć i dotknij **Wyczyść pamięć podręczną**, a potem zainstaluj ponownie instalatorem (krok 4). Jeśli nadal się nie pojawia, spróbuj **KingInstaller**.

**„Błąd podczas analizowania pakietu” / „Android nie może przeanalizować tego APK”**
Plik jest niekompletny. Pobierz go ponownie, zaczekaj do końca (około 25 MB) i otwórz go z folderu Pobrane.

**Jest dźwięk, ale ekran jest czarny**
Otwórz Layby raz na telefonie, a potem podłącz samochód ponownie.

**Obraz znika, gdy ruszam**
To celowe: obraz widać tylko na postoju. Dźwięk i przyciski na kierownicy działają dalej.

**Serwis nie gra albo gra w niskiej jakości**
Niektóre serwisy ograniczają odtwarzanie w aplikacjach. To nie zależy od Layby.

**Mój samochód nie ma ekranu dotykowego (tylko pokrętło lub touchpad)**
Włącz **Pomoc i ustawienia** › **Ustawienia zaawansowane i pomoc** › **Proste sterowanie** w Layby na telefonie (Layby 3.1 lub nowszy) i otwórz Layby w samochodzie ponownie. Niebieskie podświetlenie przesuwa się po przyciskach Layby i wewnątrz stron: **▲ ▼** przesuwają je o wiersz, **◀ ▶** w bok, **✓** otwiera to, co podświetlone, a przycisk listy pokazuje listy Android Auto (TV na żywo, Filmy z telefonu). Aby przesuwać je samym obracaniem pokrętła, najpierw wybierz przycisk przesuwania (cztery strzałki) i naciśnij go. Gry i Tryb statku kosmicznego nadal wymagają ekranu dotykowego.

**Layby sama się zamknęła**
Otwórz ją na telefonie: pokaże błąd z przyciskiem **Kopiuj błąd**. Wklej go w [zgłoszenie na GitHubie](https://github.com/macchinina/layby/issues) albo użyj **Pomoc i ustawienia** › **Zgłoś problem**, które samo uzupełni dane telefonu.

**Czarne strony WWW w samochodzie, ale przyciski Layby działają**
Na niektórych telefonach ekran za kierownicą zabiera zasoby stronie WWW. W Layby › **Pomoc i ustawienia** ustaw **Ekran za kierownicą** na *Poproś auto: wył.*, wyłącz animowane tło i podłącz ponownie samochód.

**Przycisk następny na kierownicy przewija film zamiast przejść do kolejnego**
W **Pomoc i ustawienia** › **Przyciski następny/poprzedni w filmach** wybierz *Następny film*. Działa w YouTube; na innych stronach nadal przewija o 30 sekund.

---

## Prywatność

Layby jest darmowa, bez reklam i bez konta. Wysyła **anonimowe** statystyki użycia (bez imienia, e-maila i adresu IP), które możesz wyłączyć w **Pomoc i ustawienia**. Szczegóły są na [stronie o prywatności](PRIVACY.md) (po angielsku).

Podoba ci się Layby? Możesz postawić mi kawę na [Ko-fi](https://ko-fi.com/macchinina), ale i tak zostaje darmowa.
