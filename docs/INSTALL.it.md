# Come installare Layby

**Altre lingue:** [English](INSTALL.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

> 🚘 **La tua auto non ha Android Auto** (Tesla, Volvo, Polestar…)? Non serve installare nulla: apri **[getlayby.com/car](https://getlayby.com/car)** nel browser dell'auto.

Questa guida ti accompagna passo per passo: dal preparare il telefono fino a vedere Layby sullo schermo dell'auto. Servono circa 10 minuti.

> **Solo ad auto ferma.** Layby nasconde video e pagine web appena l'auto si muove (l'audio continua). Non c'è un modo per disattivarlo: è voluto.

---

## Cosa ti serve

- Un telefono **Android 8.0 o più recente** con **Android Auto** (cablato o wireless).
- Una connessione internet per scaricare il file (circa 25 MB).
- Un'app "installer" che faccia accettare Layby ad Android Auto (vedi passo 2). Le più usate sono **AA Enabler**, **UnknownAuto** e **KingInstaller**.

### Perché serve un installer speciale?

Android Auto mostra solo le app che sembrano installate dal Play Store. Layby non è sul Play Store (al momento Google non accetta app di video e web per Android Auto sui telefoni). Se installi il file toccandolo e basta, Layby funziona sul telefono ma **in auto non compare**. Gli installer qui sopra la installano in modo che Android Auto la accetti.

> **La correzione di Layby (sperimentale).** Hai già installato Layby toccando il file? Aprila: se un avviso giallo dice **Android Auto sta nascondendo Layby**, tocca **Correggi ora**. Layby si reinstalla da sola nel modo che Android Auto accetta, mantenendo le impostazioni. È una strada nuova e alternativa, non quella più usata: funziona su molti telefoni ma non su tutti (alcuni Xiaomi, Honor e realme la ignorano). Se poi Layby dice che non ha funzionato, usa uno degli installer qui sotto. Le impostazioni restano in ogni caso.

---

## Passo 1 · Permetti al telefono di installare app scaricate

Android, per sicurezza, blocca le app che non arrivano dal Play Store. Va dato il permesso solo all'app con cui apri il file (di solito l'installer del passo 2, oppure Chrome o l'app File).

**Su quasi tutti i telefoni:**
1. Apri **Impostazioni**.
2. Vai su **App** › **Accesso speciale alle app** (su alcuni telefoni è nel menu **⋮** in alto a destra).
3. Tocca **Installa app sconosciute**.
4. Scegli l'app che userai per installare (per esempio *UnknownAuto*, *Chrome* o *File*) e attiva **Consenti da questa fonte**.

**Su Samsung:** Impostazioni › **Applicazioni** › **⋮** › **Accesso speciale** › **Installa app sconosciute**.

> Non preoccuparti se non lo trovi subito: quando provi a installare, Android stesso ti mostra un avviso con il pulsante **Impostazioni**, che porta dritto al punto giusto.

---

## Passo 2 · Installa l'app installer

Scegline **una**:

| Installer | Costo | Note |
|---|---|---|
| **AAAI** | gratis | consigliato: open source, ha Layby nel suo catalogo e ti avvisa degli aggiornamenti |
| **AA Enabler** | a pagamento | molto usato, semplice |
| **UnknownAuto** | gratuito | funziona sulla maggior parte dei telefoni |
| **KingInstaller** | gratuito | prova questo se gli altri non vanno (la modalità Shizuku funziona su più telefoni) |

> **Con AAAI puoi saltare il passo 3:** apri AAAI, cerca **Layby** nella lista (filtro **AA**) e tocca **Installa**. Quando esce una nuova versione di Layby, AAAI te lo dice e la aggiorna senza perdere nulla. Lo trovi nella sua [pagina delle release](https://github.com/pablosguajardo/AAAI/releases/latest).

Cercalo sul Play Store o sul sito del suo sviluppatore e installalo come una normale app.

---

## Passo 3 · Scarica Layby

Dal telefono apri questo link: **[Scarica l'ultima versione di Layby](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Oppure vai sulla pagina [Releases](https://github.com/macchinina/layby/releases/latest) e tocca **Layby.apk**.

- Aspetta che il download sia **finito** (circa 25 MB) prima di aprirlo.
- Se Chrome avvisa che il file "potrebbe essere dannoso", tocca **Scarica comunque**: è l'avviso standard per tutti i file APK.

---

## Passo 4 · Installa Layby con l'installer

1. Apri l'installer scelto (AA Enabler, UnknownAuto o KingInstaller).
2. Scegli il file **Layby.apk** dalla cartella **Download**.
3. Conferma l'installazione.

Se **Google Play Protect** dice "App non sicura" o "App sconosciuta", tocca **Altri dettagli** › **Installa comunque**. Succede con tutte le app che non arrivano dal Play Store. Layby è open source: il codice è tutto qui su GitHub.

---

## Passo 5 · Attiva le "Origini sconosciute" in Android Auto

1. Apri le impostazioni di **Android Auto**:
   - su molti telefoni: Impostazioni › **Dispositivi connessi** › **Preferenze di connessione** › **Android Auto**;
   - su Samsung: Impostazioni › **Dispositivi connessi** › **Android Auto**;
   - oppure cerca "Android Auto" nelle Impostazioni.
2. Scorri fino in fondo e tocca **Versione** **10 volte** di fila. Conferma con **OK** quando chiede di attivare le impostazioni sviluppatore.
3. Tocca **⋮** in alto a destra › **Impostazioni sviluppatore**.
4. Attiva **Origini sconosciute**.

---

## Passo 6 · Fai comparire Layby nell'auto

1. Sempre nelle impostazioni di Android Auto, tocca **Personalizza Avvio app** (o **Personalizza il launcher**).
2. Spunta **Layby** e, se vuoi, spostala in alto.
3. Collega il telefono all'auto (o ricollegalo se era già collegato).

---

## Passo 7 · Prima configurazione sul telefono

Apri **Layby sul telefono**. È in italiano se il telefono è in italiano; puoi cambiare lingua in **Aiuto e impostazioni** › **Lingua**. Da Layby 3.2.1 le impostazioni tecniche (VPN, sincronia audio, blocco pubblicità, Comandi semplici), il controllo configurazione e le domande e risposte sono in **Aiuto e impostazioni** › **Impostazioni avanzate e aiuto**; nelle versioni precedenti sono direttamente in **Aiuto e impostazioni**.

1. **Servizi di streaming:** la prima volta Layby mostra i servizi del tuo paese. Tocca **Aggiungi** accanto a quelli che usi (più avanti: **Modifica servizi di streaming**).
2. **Accedi una volta sola** a ciascun servizio dal telefono: l'auto usa gli stessi accessi.
3. Facoltativi:
   - **Musica sull'auto:** in **Aiuto e impostazioni** attiva **Musica sull'auto** e concedi l'"accesso alle notifiche".
   - **Video del telefono in auto:** tocca **Consenti** per vedere in auto i video salvati sul telefono.
   - **Le mie squadre:** scegli squadre o campionati (calcio, F1, NBA…) per vedere le prossime partite in auto.
   - **Audio e video sincronizzati:** se in auto l'audio arriva prima dell'immagine, imposta un piccolo ritardo in **Aiuto e impostazioni** › **Impostazioni avanzate e aiuto**.

Fatto! In auto, a veicolo fermo, apri **Layby** dal menu delle app di Android Auto.

---

## Aggiornamenti automatici con Obtainium (facoltativo)

[Obtainium](https://github.com/ImranR98/Obtainium) installa Layby direttamente da GitHub e lo aggiorna da solo. Android Auto mostra Layby solo se sembra installata dal Google Play, quindi Obtainium deve installare tramite **Shizuku** con l'opzione per **installare come Google Play** attiva (Obtainium › Impostazioni). Senza, Android Auto nasconde Layby.

1. Installa Obtainium e [Shizuku](https://shizuku.rikka.app), e avvia Shizuku.
2. In Obtainium › Impostazioni scegli Shizuku come metodo di installazione e attiva l'installazione come Google Play.
3. Dal telefono apri [questo link](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) (oppure aggiungi `https://github.com/macchinina/layby` in Obtainium), poi installa.

Quando Layby è installata da Obtainium, lascia gli avvisi di aggiornamento a Obtainium.
## Ripara con Shizuku (da 4.1.0-beta6)

Sui telefoni Pixel, Xiaomi, Motorola, OPPO, OnePlus, Nothing, Nubia, realme e Oukitel Android di solito ignora **Correggi ora**, quindi Layby mostra prima **Ripara con Shizuku**. Installa l'app gratuita [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) e avviala con **Debug wireless** (Shizuku mostra i passaggi; le Opzioni sviluppatore si attivano in Impostazioni › Info telefono › tocca 7 volte **Numero build**). Poi tocca **Ripara con Shizuku** in Layby e autorizza Layby in Shizuku: Layby si reinstalla come vuole Android Auto e le impostazioni restano. Su Xiaomi attiva anche le impostazioni della sezione qui sotto.

## Telefoni Xiaomi, Redmi e POCO

Xiaomi nasconde alcune impostazioni che servono agli installer. Prova prima **Correggi ora** in Layby (funziona sulla maggior parte degli Xiaomi); se Layby ancora non compare in auto, usa uno di questi metodi.

**Con un installer che usa Shizuku (UnknownAuto, KingInstaller, Obtainium)**

1. Attiva le opzioni sviluppatore: Impostazioni › Info sul telefono › tocca 7 volte **Versione OS** (o **Versione MIUI**).
2. In Impostazioni › Impostazioni aggiuntive › **Opzioni sviluppatore** attiva **Debug USB**, **Debug wireless** e **Debug USB (impostazioni di sicurezza)**. L'ultima è il passaggio tipico di Xiaomi: senza, Shizuku non riesce a installare. Per attivarla Xiaomi chiede di accedere con un **account Xiaomi** e, a volte, una SIM nel telefono.
3. Sui MIUI più vecchi, se in fondo alle opzioni sviluppatore c'è **Attiva ottimizzazione MIUI**, disattivala.
4. Poi segui il passo 4 con l'installer, scegliendo di installare come Google Play.

**Dal computer (ADB), senza app installer**

1. Sul telefono, in **Opzioni sviluppatore**, attiva **Debug USB**, **Installa tramite USB** e **Debug USB (impostazioni di sicurezza)** (senza le ultime due Xiaomi rifiuta con `INSTALL_FAILED_USER_RESTRICTED`).
2. Sul computer scarica gli [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) di Google ed estraili, e scarica **Layby.apk** (passo 3).
3. Collega il telefono con il cavo USB e tocca **Consenti** su "Consentire il debug USB?". In un terminale nella cartella platform-tools, `./adb devices` deve mostrare il telefono come `device` (su Windows scrivi `adb` invece di `./adb`).
4. Installa Layby come se arrivasse da Google Play (usa il percorso dove hai salvato l'APK) e conferma sul telefono se Xiaomi lo chiede:

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. Deve rispondere `Success`. Riavvia Android Auto (o ricollega l'auto) e Layby c'è. Se il comando viene rifiutato, copia l'APK sul telefono e installalo da lì:

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

Se dopo un aggiornamento Layby sparisce da Android Auto, ripeti il comando di installazione. Alla fine puoi spegnere il debug USB.

**Dopo:** Xiaomi chiude le app in background in modo aggressivo. In Impostazioni › App › Layby attiva **Avvio automatico** e imposta **Risparmio batteria** su **Nessuna restrizione**, così Layby non si chiude in auto e le registrazioni TV programmate partono.

## Telefoni con root: LSPosed o Vector (dalla 4.1.0-beta1)

Se il telefono ha il root con LSPosed o Vector, puoi fare a meno dell'app installer:

1. Installa Layby come una normale app (dall'APK).
2. In LSPosed (o Vector) › Moduli, attiva **Layby** e spunta **Android Auto** nel suo ambito.
3. Forza l'arresto di Android Auto (Impostazioni › App › Android Auto › Forza arresto), poi collega l'auto.

Da lì Android Auto mostra Layby comunque sia stato installato, e gli aggiornamenti si installano come per ogni app. Solo dentro Android Auto, e solo per Layby, alla domanda "chi l'ha installata" la risposta diventa Google Play. Il *Controllo configurazione* di Layby ti dice quando il modulo è attivo.

## Playlist pubbliche gratuite per la TV in diretta

Layby non include canali. Se vuoi provare la TV in diretta con canali gratuiti, queste liste pubbliche raccolgono i flussi che le emittenti stesse rendono gratuiti su internet. Aggiungine una in Layby › **TV in diretta** › **Playlist IPTV** › **+ Aggiungi una playlist** › **Playlist M3U**, e incolla il link:

| Lista | Cosa contiene | Link |
|---|---|---|
| **Free-TV** | Canali in chiaro di molti paesi, un link per canale, solo canali generalisti | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8` |
| **iptv-org, il tuo paese** | I canali pubblici di un paese (per l'Italia `it`; per altri paesi usa la sigla di due lettere, per esempio `de`, `fr`, `es`) | `https://iptv-org.github.io/iptv/countries/it.m3u` |
| **iptv-org, musica** | Canali TV musicali: videoclip e concerti | `https://iptv-org.github.io/iptv/categories/music.m3u` |

Da sapere: queste liste sono fatte da volontari, non da Layby, e Layby non le controlla. Alcuni canali possono smettere di funzionare o vedersi solo nel loro paese. In auto il video si vede solo da fermi; mentre guidi senti l'audio.

## Aggiornamenti

- Layby ti avvisa da sola quando esce una nuova versione.
- Dentro Layby puoi anche toccare **Installa** nell'avviso di aggiornamento: installa l'aggiornamento come **Correggi ora**, così Android Auto continua a mostrare Layby (sui telefoni dove la correzione funziona).
- Installa l'aggiornamento **con lo stesso installer** (AA Enabler, UnknownAuto o KingInstaller), sopra la versione che hai già.
- **Non disinstallare prima**, altrimenti perdi accessi e impostazioni. Tutte le versioni sono firmate con la stessa chiave, quindi si installano una sopra l'altra.
- Non usare app come Obtainium per aggiornare: Android Auto poi nasconderebbe Layby.
- Apri il file scaricato **con l'installer**. Non toccarlo dalla notifica, da Chrome o da File: Android Auto nasconderebbe Layby. Se succede, Layby te lo dice sul telefono (**Android Auto sta nascondendo Layby**, dalla 3.1.4).
- Vuoi provare le novità in anteprima? Attiva **Aiuto e impostazioni** › **Versioni beta**.

---

## Problemi frequenti

### In auto Layby si apre solo come app audio

Sullo schermo dell'auto vedi solo **"In riproduzione su Layby"** o un elenco di radio, e non la solita home di Layby? È la parte audio di Layby: Android Auto sta nascondendo il vero schermo di Layby perché non si fida di come è stata installata. Succede spesso dopo aver **aggiornato o reinstallato Layby toccando il file APK**.

Prova questi passaggi in ordine. **Non disinstallare Layby**: le tue impostazioni restano in ogni passaggio.

1. **Origini sconosciute in Android Auto.** Impostazioni del telefono › Dispositivi connessi › Android Auto (oppure cerca "Android Auto" nelle Impostazioni). Scorri in fondo e tocca **Versione** una decina di volte finché si attivano le impostazioni sviluppatore. Menu **⋮** in alto a destra › **Impostazioni sviluppatore** › attiva **Origini sconosciute**. Poi forza l'arresto di Android Auto (Impostazioni › App › Android Auto › Arresto forzato) e ricollega l'auto.
2. **La correzione di Layby.** Apri Layby sul telefono: se vedi il riquadro giallo **Android Auto sta nascondendo Layby**, tocca **Correggi ora** (o **Ripara con Shizuku**, se c'è). Ricollega l'auto.
3. **Svuota la cache di Android Auto.** Impostazioni › App › Android Auto › Spazio di archiviazione › **Svuota cache** (solo la cache, *non* lo spazio di archiviazione). In Android Auto › **Personalizza Avvio app** controlla che Layby sia spuntata, poi ricollega l'auto.
4. **Reinstalla Layby sopra sé stessa con un installer** (senza disinstallare). Scarica l'ultimo **Layby.apk** dalle [Releases](https://github.com/macchinina/layby/releases) e installalo con **AAAI** (apri, filtro **AA**, trova Layby, tocca Installa), **UnknownAuto**, **AA Enabler** o **KingInstaller**. ⚠️ Da quel momento installa **ogni aggiornamento allo stesso modo**: aggiornare toccando il file APK fa nascondere di nuovo Layby.
5. **Reinstalla con Shizuku** (funziona dove il passaggio 4 non basta). Installa **Shizuku** da Google Play e avvialo con il **Debug wireless** (Shizuku mostra i passaggi). Poi reinstalla Layby con **KingInstaller in modalità Shizuku**, **UnknownAuto** o **AAAI**. Svuota di nuovo la cache di Android Auto (passaggio 3) e ricollega l'auto.
6. **Solo Xiaomi, Redmi e POCO.** Segui prima [Telefoni Xiaomi, Redmi e POCO](#telefoni-xiaomi-redmi-e-poco), poi il passaggio 5.

**Ancora solo "In riproduzione su Layby"?** Collega l'auto, apri Layby sul telefono e, **mentre sei ancora collegato**, vai in Aiuto e impostazioni › Impostazioni avanzate e aiuto › **Invia configurazione completa** e mandala a support@getlayby.com. Il "diario dello schermo dell'auto" mostra esattamente cosa fa Android Auto.

**Layby non compare in Android Auto**
- Controlla di averla spuntata in *Personalizza Avvio app* (passo 6).
- In Layby › **Aiuto e impostazioni** › **Impostazioni avanzate e aiuto** guarda il **Controllo configurazione**: se c'è scritto **Android Auto potrebbe nascondere Layby**, non è stata installata nel modo giusto.
- Prima di tutto, installa di nuovo lo stesso file di Layby **con l'installer, sopra la versione che hai**: non serve disinstallare, non perdi nulla. Nella maggior parte dei casi basta questo.
- Solo se ancora non compare: disinstalla Layby, vai in Impostazioni › App › Android Auto › Spazio di archiviazione e tocca **Svuota cache**, poi reinstalla con l'installer (passo 4). Se ancora non compare, prova **KingInstaller**.

**"Impossibile analizzare il pacchetto" / "Android non riesce ad analizzare l'APK"**
Il file è incompleto. Scaricalo di nuovo, aspetta che finisca (circa 25 MB) e aprilo dalla cartella Download.

**Si sente l'audio ma lo schermo è nero**
Apri Layby una volta sul telefono, poi ricollega l'auto.

**L'immagine sparisce quando parto**
È voluto: l'immagine si vede solo da fermi. Audio e tasti al volante continuano a funzionare.

**Un servizio non parte o va in bassa qualità**
Alcuni servizi limitano la riproduzione dentro le app. Non dipende da Layby.

**La mia auto non ha il touchscreen (solo manopola o touchpad)**
Attiva **Aiuto e impostazioni** › **Impostazioni avanzate e aiuto** › **Comandi semplici** in Layby sul telefono (Layby 3.1 o successiva), poi riapri Layby in auto. Un riquadro azzurro si sposta sui pulsanti di Layby e dentro i siti: **▲ ▼** lo spostano di una riga, **◀ ▶** di lato, **✓** apre ciò che è evidenziato e il pulsante elenco mostra le liste di Android Auto (TV in diretta, Video del telefono). Per spostarlo semplicemente girando la manopola, scegli prima il pulsante sposta (quattro frecce) e premilo. Giochi e Modalità astronave richiedono ancora il touchscreen.

**Layby si è chiusa da sola**
Riaprila sul telefono: mostra l'errore con il pulsante **Copia l'errore**. Incollalo in una [segnalazione su GitHub](https://github.com/macchinina/layby/issues) (va bene anche in italiano), oppure usa **Aiuto e impostazioni** › **Segnala un problema**, che compila da solo i dati del telefono.

**Pagine web nere sull'auto, ma i pulsanti di Layby funzionano**
Su alcuni telefoni lo schermo dietro il volante toglie risorse alla pagina web. In Layby › **Aiuto e impostazioni** metti **Schermo dietro il volante** su *Chiedi all'auto: no*, spegni lo sfondo animato e ricollega l'auto.

**Il pulsante avanti del volante salta nel video invece di passare al successivo**
In **Aiuto e impostazioni** › **Pulsanti avanti/indietro nei video** scegli *Video successivo*. Funziona su YouTube; sugli altri siti continua a saltare di 30 secondi.

---

## Privacy

Layby è gratuita, senza pubblicità e senza account. Invia statistiche d'uso **anonime** (nessun nome, email o indirizzo IP), che puoi disattivare in **Aiuto e impostazioni**. I dettagli sono nella [pagina sulla privacy](PRIVACY.md) (in inglese).

Ti piace Layby? Puoi offrirmi un caffè su [Ko-fi](https://ko-fi.com/macchinina), ma resta gratis in ogni caso.
