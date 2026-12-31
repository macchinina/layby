# Layby installieren

**Andere Sprachen:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

> 🚘 **Dein Auto hat kein Android Auto** (Tesla, Volvo, Polestar…)? Nichts zu installieren: Öffne **[getlayby.com/car](https://getlayby.com/car)** im Browser des Autos.

Diese Anleitung führt dich Schritt für Schritt vom Vorbereiten des Handys bis zu Layby auf dem Bildschirm im Auto. Das dauert etwa 10 Minuten.

> **Nur im Stand.** Layby blendet Videos und Webseiten aus, sobald das Auto fährt (der Ton läuft weiter). Das lässt sich nicht abschalten, mit Absicht.

---

## Was du brauchst

- Ein Handy mit **Android 8.0 oder neuer** und **Android Auto** (per Kabel oder kabellos).
- Eine Internetverbindung zum Herunterladen der Datei (etwa 25 MB).
- Eine „Installer“-App, damit Android Auto Layby akzeptiert (siehe Schritt 2). Üblich sind **AA Enabler**, **UnknownAuto** und **KingInstaller**.

### Warum ein besonderer Installer?

Android Auto zeigt nur Apps, die aussehen, als kämen sie aus dem Play Store. Layby ist nicht im Play Store (Google nimmt derzeit keine Video- und Web-Apps für Android Auto auf Handys an). Wenn du die Datei einfach antippst und installierst, läuft Layby auf dem Handy, **erscheint aber nicht im Auto**. Die Installer oben installieren Layby so, dass Android Auto sie akzeptiert.

> **Laybys eigene Korrektur (experimentell).** Layby schon per Tippen auf die Datei installiert? Öffne sie: Wenn eine gelbe Warnung **Android Auto blendet Layby aus** zeigt, tippe auf **Jetzt beheben**. Layby installiert sich selbst so neu, wie Android Auto es erwartet, und behält deine Einstellungen. Das ist ein neuer, alternativer Weg, nicht der übliche: Er funktioniert auf vielen Handys, aber nicht auf allen (manche Xiaomi-, Honor- und realme-Handys ignorieren ihn). Sagt Layby danach, dass es nicht geklappt hat, nimm einen der Installer unten. Deine Einstellungen bleiben in jedem Fall erhalten.

---

## Schritt 1 · Dem Handy erlauben, heruntergeladene Apps zu installieren

Zur Sicherheit blockiert Android Apps, die nicht aus dem Play Store kommen. Erlauben musst du es nur der App, mit der du die Datei öffnest (meist der Installer aus Schritt 2, oder Chrome oder Dateien).

**Auf fast allen Handys:**
1. Öffne **Einstellungen**.
2. Gehe zu **Apps** › **Spezieller App-Zugriff** (bei manchen Handys im Menü **⋮** oben rechts).
3. Tippe auf **Installieren unbekannter Apps**.
4. Wähle die App, mit der du installierst (zum Beispiel *UnknownAuto*, *Chrome* oder *Dateien*), und schalte **Dieser Quelle vertrauen** ein.

**Auf Samsung:** Einstellungen › **Apps** › **⋮** › **Besonderer Zugriff** › **Unbekannte Apps installieren**.

> Keine Sorge, wenn du es nicht sofort findest: Beim Installieren zeigt Android selbst einen Hinweis mit der Schaltfläche **Einstellungen**, die direkt an die richtige Stelle führt.

---

## Schritt 2 · Den Installer installieren

Wähle **einen**:

| Installer | Preis | Hinweise |
|---|---|---|
| **AAAI** | kostenlos | empfohlen: Open Source, hat Layby im Katalog und meldet Updates |
| **AA Enabler** | kostenpflichtig | weit verbreitet, einfach |
| **UnknownAuto** | kostenlos | läuft auf den meisten Handys |
| **KingInstaller** | kostenlos | versuch ihn, wenn die anderen nicht gehen (sein Shizuku-Modus läuft auf mehr Handys) |

> **Mit AAAI kannst du Schritt 3 überspringen:** Öffne AAAI, suche **Layby** in der Liste (Filter **AA**) und tippe auf **Installieren**. Wenn eine neue Layby-Version erscheint, meldet AAAI das und aktualisiert sie, ohne dass etwas verloren geht. Du bekommst es auf seiner [Release-Seite](https://github.com/pablosguajardo/AAAI/releases/latest).

Suche ihn im Play Store oder auf der Website des Entwicklers und installiere ihn wie jede andere App.

---

## Schritt 3 · Layby herunterladen

Öffne auf dem Handy diesen Link: **[Die neueste Layby-Version herunterladen](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Oder gehe auf die Seite [Releases](https://github.com/macchinina/layby/releases/latest) und tippe auf **Layby.apk**.

- Warte, bis der Download **fertig** ist (etwa 25 MB), bevor du die Datei öffnest.
- Wenn Chrome warnt, die Datei „könnte schädlich sein“, tippe auf **Trotzdem herunterladen**: Das ist die übliche Warnung bei jeder APK-Datei.

---

## Schritt 4 · Layby mit dem Installer installieren

1. Öffne den gewählten Installer (AA Enabler, UnknownAuto oder KingInstaller).
2. Wähle **Layby.apk** im Ordner **Download**.
3. Bestätige die Installation.

Wenn **Google Play Protect** „Unsichere App“ oder „Unbekannte App“ meldet, tippe auf **Weitere Details** › **Trotzdem installieren**. Das passiert bei jeder App, die nicht aus dem Play Store kommt. Layby ist Open Source: Der ganze Code liegt hier auf GitHub.

---

## Schritt 5 · „Unbekannte Quellen“ in Android Auto einschalten

1. Öffne die Einstellungen von **Android Auto**:
   - auf vielen Handys: Einstellungen › **Verbundene Geräte** › **Verbindungseinstellungen** › **Android Auto**;
   - auf Samsung: Einstellungen › **Verbundene Geräte** › **Android Auto**;
   - oder suche in den Einstellungen nach „Android Auto“.
2. Scrolle ganz nach unten und tippe **10-mal** hintereinander auf **Version**. Bestätige mit **OK**, wenn gefragt wird, ob die Entwicklereinstellungen eingeschaltet werden sollen.
3. Tippe oben rechts auf **⋮** › **Entwicklereinstellungen**.
4. Schalte **Unbekannte Quellen** ein.

---

## Schritt 6 · Layby im Auto anzeigen

1. Tippe in den Android-Auto-Einstellungen auf **Launcher anpassen**.
2. Setze den Haken bei **Layby** und schiebe sie, wenn du willst, nach oben.
3. Verbinde das Handy mit dem Auto (oder verbinde es neu, wenn es schon verbunden war).

---

## Schritt 7 · Erste Einrichtung auf dem Handy

Öffne **Layby auf dem Handy**. Es ist auf Deutsch, wenn dein Handy auf Deutsch ist; die Sprache änderst du unter **Hilfe & Einstellungen** › **Sprache**. Ab Layby 3.2.1 stehen die technischen Einstellungen (VPN, Tonsynchronisierung, Werbeblocker, Einfache Bedienung), die Einrichtungsprüfung sowie Fragen und Antworten unter **Hilfe & Einstellungen** › **Erweiterte Einstellungen und Hilfe**; in älteren Versionen direkt unter **Hilfe & Einstellungen**.

1. **Streamingdienste:** Beim ersten Start zeigt Layby die Dienste für dein Land. Tippe bei denen, die du nutzt, auf **Hinzufügen** (später: **Streamingdienste bearbeiten**).
2. **Melde dich einmal** auf dem Handy bei jedem Dienst an: Das Auto nutzt dieselben Anmeldungen.
3. Optional:
   - **Musik im Auto:** Schalte unter **Hilfe & Einstellungen** **Musik im Auto** ein und erlaube den „Zugriff auf Benachrichtigungen“.
   - **Handyvideos im Auto:** Tippe auf **Erlauben**, um die auf dem Handy gespeicherten Videos im Auto zu sehen.
   - **Meine Teams:** Wähle Teams oder Wettbewerbe (Fußball, F1, NBA…), um ihre nächsten Spiele im Auto zu sehen.
   - **Ton und Bild synchron:** Wenn im Auto der Ton vor dem Bild kommt, stelle unter **Hilfe & Einstellungen** › **Erweiterte Einstellungen und Hilfe** eine kleine Verzögerung ein.

Fertig! Öffne im Auto, im Stand, **Layby** im App-Menü von Android Auto.

---

## Automatische Updates mit Obtainium (optional)

[Obtainium](https://github.com/ImranR98/Obtainium) installiert Layby direkt von GitHub und aktualisiert es selbst. Android Auto zeigt Layby nur, wenn es wie von Google Play installiert aussieht. Obtainium muss daher über **Shizuku** installieren, mit eingeschalteter Option **als Google Play installieren** (Obtainium › Einstellungen). Ohne sie blendet Android Auto Layby aus.

1. Installiere Obtainium und [Shizuku](https://shizuku.rikka.app) und starte Shizuku.
2. Wähle in Obtainium › Einstellungen Shizuku als Installationsmethode und schalte das Installieren als Google Play ein.
3. Öffne auf dem Handy [diesen Link](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) (oder füge `https://github.com/macchinina/layby` in Obtainium hinzu) und installiere.

Hat Obtainium Layby installiert, überlässt Layby ihm die Update-Hinweise.
## Mit Shizuku reparieren (ab 4.1.0-beta6)

Auf Pixel-, Xiaomi-, Motorola-, OPPO-, OnePlus-, Nothing-, Nubia-, realme- und Oukitel-Handys ignoriert Android **Jetzt beheben** meistens, daher zeigt Layby zuerst **Mit Shizuku reparieren**. Installiere die kostenlose App [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) und starte sie mit **Kabellosem Debugging** (Shizuku zeigt die Schritte; die Entwickleroptionen schaltest du unter Einstellungen › Über das Telefon › 7-mal auf **Build-Nummer** tippen frei). Tippe dann in Layby auf **Mit Shizuku reparieren** und erlaube Layby in Shizuku: Layby installiert sich so neu, wie Android Auto es erwartet, und deine Einstellungen bleiben. Bei Xiaomi schalte auch die Einstellungen im nächsten Abschnitt ein.

## Xiaomi-, Redmi- und POCO-Handys

Xiaomi versteckt einige Einstellungen, die Installer brauchen. Versuche zuerst **Jetzt beheben** in Layby (das klappt auf den meisten Xiaomi-Handys); wenn Layby dann immer noch nicht im Auto erscheint, nimm eine dieser Methoden.

**Mit einem Installer, der Shizuku nutzt (UnknownAuto, KingInstaller, Obtainium)**

1. Schalte die Entwickleroptionen ein: Einstellungen › Über das Telefon › tippe 7-mal auf **OS-Version** (oder **MIUI-Version**).
2. Schalte unter Einstellungen › Weitere Einstellungen › **Entwickleroptionen** **USB-Debugging**, **Drahtloses Debugging** und **USB-Debugging (Sicherheitseinstellungen)** ein. Letzteres ist der Xiaomi-Schritt: ohne ihn kann Shizuku nicht installieren. Xiaomi verlangt dafür die Anmeldung mit einem **Xiaomi-Konto** und manchmal eine SIM-Karte im Handy.
3. Auf älterem MIUI: Wenn unten in den Entwickleroptionen **MIUI-Optimierung aktivieren** steht, schalte es aus.
4. Folge dann Schritt 4 mit dem Installer und wähle die Installation als Google Play.

**Vom Computer (ADB), ohne Installer-App**

1. Schalte auf dem Handy unter **Entwickleroptionen** **USB-Debugging**, **Über USB installieren** und **USB-Debugging (Sicherheitseinstellungen)** ein (ohne die letzten beiden lehnt Xiaomi mit `INSTALL_FAILED_USER_RESTRICTED` ab).
2. Lade auf dem Computer die [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) von Google herunter und entpacke sie, und lade **Layby.apk** herunter (Schritt 3).
3. Verbinde das Handy per USB-Kabel und tippe bei „USB-Debugging zulassen?“ auf **Zulassen**. In einem Terminal im Ordner platform-tools muss `./adb devices` dein Handy als `device` zeigen (unter Windows `adb` statt `./adb`).
4. Installiere Layby, als käme es von Google Play (mit dem Pfad, unter dem du die APK gespeichert hast), und bestätige auf dem Handy, wenn Xiaomi fragt:

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. Die Antwort muss `Success` sein. Starte Android Auto neu (oder verbinde das Auto neu), und Layby ist da. Wird der Befehl abgelehnt, kopiere die APK aufs Handy und installiere sie von dort:

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

Verschwindet Layby nach einem späteren Update aus Android Auto, führe den Installationsbefehl erneut aus. Danach kannst du USB-Debugging wieder ausschalten.

**Danach:** Xiaomi schließt Hintergrund-Apps sehr streng. Schalte unter Einstellungen › Apps › Layby **Autostart** ein und stelle **Energiesparen** auf **Keine Einschränkungen**, damit Layby im Auto nicht geschlossen wird und geplante TV-Aufnahmen starten.

## Gerootete Handys: LSPosed oder Vector (ab 4.1.0-beta1)

Hat dein Handy Root mit LSPosed oder Vector, brauchst du die Installer-App nicht:

1. Installiere Layby wie jede App (aus der APK).
2. Schalte in LSPosed (oder Vector) › Module **Layby** ein und hake im Bereich **Android Auto** an.
3. Beende Android Auto erzwungen (Einstellungen › Apps › Android Auto › Stopp erzwingen) und verbinde dann das Auto.

Android Auto zeigt Layby dann an, egal wie es installiert wurde, und Updates installieren sich wie bei jeder App. Nur in Android Auto und nur für Layby lautet die Antwort auf „wer hat es installiert“ dann Google Play. Die *Einrichtungsprüfung* in Layby zeigt, wann das Modul aktiv ist.

## Updates

- Layby sagt dir Bescheid, wenn eine neue Version erscheint.
- In Layby kannst du auch im Update-Hinweis auf **Installieren** tippen: Das Update wird wie bei **Jetzt beheben** installiert, sodass Android Auto Layby weiter zeigt (auf Handys, auf denen die Korrektur funktioniert).
- Installiere das Update **mit demselben Installer** (AA Enabler, UnknownAuto oder KingInstaller) über die vorhandene Version.
- **Nicht vorher deinstallieren**, sonst verlierst du Anmeldungen und Einstellungen. Alle Versionen sind mit demselben Schlüssel signiert, deshalb lassen sie sich übereinander installieren.
- Benutze keine Apps wie Obtainium zum Aktualisieren: Android Auto würde Layby dann ausblenden.
- Öffne die heruntergeladene Datei **mit dem Installer**. Tippe sie nicht in der Benachrichtigung, in Chrome oder in Dateien an: Android Auto würde Layby dann ausblenden. Passiert das, sagt Layby es dir auf dem Handy (**Android Auto blendet Layby aus**, ab 3.1.4).
- Neuheiten zuerst ausprobieren? Schalte **Hilfe & Einstellungen** › **Beta-Versionen** ein.

---

## Häufige Probleme

**Layby erscheint nicht in Android Auto**
- Prüfe, ob sie unter *Launcher anpassen* angehakt ist (Schritt 6).
- Schau in Layby › **Hilfe & Einstellungen** › **Erweiterte Einstellungen und Hilfe** unter **Einrichtungsprüfung**: Steht dort **Android Auto blendet Layby eventuell aus**, wurde sie nicht richtig installiert.
- Installiere zuerst dieselbe Layby-Datei noch einmal **mit dem Installer, über die vorhandene Version**: nicht deinstallieren, es geht nichts verloren. Das reicht meistens.
- Nur wenn sie dann immer noch fehlt: Layby deinstallieren, unter Einstellungen › Apps › Android Auto › Speicher auf **Cache leeren** tippen und mit dem Installer neu installieren (Schritt 4). Erscheint sie immer noch nicht, versuch **KingInstaller**.

**„Fehler beim Parsen des Pakets“ / „Android konnte diese APK nicht parsen“**
Die Datei ist unvollständig. Lade sie neu herunter, warte, bis sie fertig ist (etwa 25 MB), und öffne sie aus dem Ordner Download.

**Ton, aber schwarzer Bildschirm**
Öffne Layby einmal auf dem Handy und verbinde das Auto neu.

**Das Bild verschwindet, wenn ich losfahre**
Das ist Absicht: Das Bild ist nur im Stand zu sehen. Ton und Lenkradtasten funktionieren weiter.

**Ein Dienst spielt nicht oder nur in schlechter Qualität**
Manche Dienste schränken die Wiedergabe in Apps ein. Das liegt nicht an Layby.

**Mein Auto hat keinen Touchscreen (nur Dreh-Drück-Steller oder Touchpad)**
Schalte in Layby auf dem Handy **Hilfe & Einstellungen** › **Erweiterte Einstellungen und Hilfe** › **Einfache Bedienung** ein (ab Layby 3.1) und öffne Layby im Auto neu. Eine blaue Markierung bewegt sich über Laybys Tasten und innerhalb von Websites: **▲ ▼** bewegen sie eine Zeile, **◀ ▶** zur Seite, **✓** öffnet das Markierte, und die Listentaste zeigt die Listen von Android Auto (Live-TV, Handy-Videos). Um sie einfach durch Drehen des Stellers zu bewegen, wähle zuerst die Verschiebe-Taste (vier Pfeile) und drücke sie. Spiele und der Raumschiff-Modus brauchen weiterhin einen Touchscreen.

**Layby hat sich von selbst geschlossen**
Öffne sie auf dem Handy: Sie zeigt den Fehler mit der Schaltfläche **Fehler kopieren**. Füge ihn in ein [GitHub-Issue](https://github.com/macchinina/layby/issues) ein, oder nutze **Hilfe & Einstellungen** › **Problem melden**, das die Daten deines Handys für dich ausfüllt.

**Webseiten im Auto schwarz, Laybys Tasten funktionieren**
Auf manchen Handys nimmt das Display hinter dem Lenkrad der Webseite Leistung weg. Stelle in Layby › **Hilfe & Einstellungen** das **Display hinter dem Lenkrad** auf *Auto fragen: aus*, schalte den animierten Hintergrund aus und verbinde das Auto neu.

**Die Weiter-Taste am Lenkrad springt im Video statt zum nächsten**
Wähle unter **Hilfe & Einstellungen** › **Vor/Zurück-Tasten bei Videos** *Nächstes Video*. Das funktioniert auf YouTube; andere Seiten springen weiter 30 Sekunden.

---

## Datenschutz

Layby ist kostenlos, ohne Werbung und ohne Konto. Es sendet **anonyme** Nutzungsstatistiken (kein Name, keine E-Mail, keine IP-Adresse), die du unter **Hilfe & Einstellungen** abschalten kannst. Details stehen auf der [Datenschutzseite](PRIVACY.md) (auf Englisch).

Gefällt dir Layby? Du kannst mir auf [Ko-fi](https://ko-fi.com/macchinina) einen Kaffee spendieren, kostenlos bleibt es so oder so.
