# Layby installieren

**Andere Sprachen:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

Diese Anleitung führt dich Schritt für Schritt vom Vorbereiten des Handys bis zu Layby auf dem Bildschirm im Auto. Das dauert etwa 10 Minuten.

> **Nur im Stand.** Layby blendet Videos und Webseiten aus, sobald das Auto fährt (der Ton läuft weiter). Das lässt sich nicht abschalten, mit Absicht.

---

## Was du brauchst

- Ein Handy mit **Android 8.0 oder neuer** und **Android Auto** (per Kabel oder kabellos).
- Eine Internetverbindung zum Herunterladen der Datei (etwa 25 MB).
- Eine „Installer“-App, damit Android Auto Layby akzeptiert (siehe Schritt 2). Üblich sind **AA Enabler**, **UnknownAuto** und **KingInstaller**.

### Warum ein besonderer Installer?

Android Auto zeigt nur Apps, die aussehen, als kämen sie aus dem Play Store. Layby ist nicht im Play Store (Google nimmt derzeit keine Video- und Web-Apps für Android Auto auf Handys an). Wenn du die Datei einfach antippst und installierst, läuft Layby auf dem Handy, **erscheint aber nicht im Auto**. Die Installer oben installieren Layby so, dass Android Auto sie akzeptiert.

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
| **AA Enabler** | kostenpflichtig | weit verbreitet, einfach |
| **UnknownAuto** | kostenlos | läuft auf den meisten Handys |
| **KingInstaller** | kostenlos | versuch ihn, wenn die anderen nicht gehen (sein Shizuku-Modus läuft auf mehr Handys) |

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

## Updates

- Layby sagt dir Bescheid, wenn eine neue Version erscheint.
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

---

## Datenschutz

Layby ist kostenlos, ohne Werbung und ohne Konto. Es sendet **anonyme** Nutzungsstatistiken (kein Name, keine E-Mail, keine IP-Adresse), die du unter **Hilfe & Einstellungen** abschalten kannst. Details stehen auf der [Datenschutzseite](PRIVACY.md) (auf Englisch).

Gefällt dir Layby? Du kannst mir auf [Ko-fi](https://ko-fi.com/macchinina) einen Kaffee spendieren, kostenlos bleibt es so oder so.
