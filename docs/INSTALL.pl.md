# Jak zainstalować Layby

**Inne języki:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

Ten poradnik prowadzi krok po kroku: od przygotowania telefonu do zobaczenia Layby na ekranie samochodu. Zajmuje to około 10 minut.

> **Tylko na postoju.** Layby ukrywa filmy i strony internetowe, gdy tylko samochód ruszy (dźwięk gra dalej). Nie da się tego wyłączyć, celowo.

---

## Czego potrzebujesz

- Telefonu z **Androidem 8.0 lub nowszym** i **Android Auto** (przewodowo lub bezprzewodowo).
- Internetu, żeby pobrać plik (około 25 MB).
- Aplikacji „instalatora”, dzięki której Android Auto zaakceptuje Layby (patrz krok 2). Najczęściej używane to **AA Enabler**, **UnknownAuto** i **KingInstaller**.

### Dlaczego potrzebny jest specjalny instalator?

Android Auto pokazuje tylko aplikacje, które wyglądają na zainstalowane ze Sklepu Play. Layby nie ma w Sklepie Play (Google na razie nie przyjmuje aplikacji wideo i internetowych dla Android Auto na telefonach). Jeśli po prostu dotkniesz pliku i go zainstalujesz, Layby działa na telefonie, ale **nie pojawia się w samochodzie**. Powyższe instalatory instalują ją tak, żeby Android Auto ją zaakceptował.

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
| **AA Enabler** | płatny | popularny, prosty |
| **UnknownAuto** | darmowy | działa na większości telefonów |
| **KingInstaller** | darmowy | spróbuj, jeśli inne nie działają (tryb Shizuku działa na większej liczbie telefonów) |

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

## Aktualizacje

- Layby sama powie ci, kiedy wyjdzie nowa wersja.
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

---

## Prywatność

Layby jest darmowa, bez reklam i bez konta. Wysyła **anonimowe** statystyki użycia (bez imienia, e-maila i adresu IP), które możesz wyłączyć w **Pomoc i ustawienia**. Szczegóły są na [stronie o prywatności](PRIVACY.md) (po angielsku).

Podoba ci się Layby? Możesz postawić mi kawę na [Ko-fi](https://ko-fi.com/macchinina), ale i tak zostaje darmowa.
