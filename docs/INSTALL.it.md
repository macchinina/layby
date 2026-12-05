# Come installare Layby (guida in italiano)

*[English version](INSTALL.md)*

Questa guida ti accompagna passo per passo: dal preparare il telefono a installare app che non arrivano dal Play Store, fino a vedere Layby sullo schermo dell'auto. Servono circa 10 minuti.

> **Solo ad auto ferma.** Layby nasconde video e pagine web appena l'auto si muove (l'audio continua). Non c'è un modo per disattivarlo: è voluto.

---

## Cosa ti serve

- Un telefono **Android 8.0 o più recente** con **Android Auto** (cablato o wireless).
- Una connessione internet per scaricare il file (circa 8 MB).
- Un'app "installer" che faccia vedere Layby ad Android Auto (vedi passo 2). Le più usate sono **AA Enabler**, **UnknownAuto** e **KingInstaller**.

### Perché serve un installer speciale?

Android Auto mostra solo le app che sembrano installate dal Play Store. Layby non è sul Play Store (al momento Google non accetta app di video e web per Android Auto sui telefoni). Se installi il file toccandolo e basta, l'app funziona sul telefono, ma **in auto non compare**. Gli installer qui sopra installano Layby in modo che Android Auto la accetti.

---

## Passo 1 · Permetti al telefono di installare app scaricate

Android, per sicurezza, blocca le app che non arrivano dal Play Store. Va dato il permesso solo all'app con cui apri il file (di solito l'installer del passo 2, oppure Chrome o l'app File).

**Su quasi tutti i telefoni:**
1. Apri **Impostazioni**.
2. Vai su **App** (o **Applicazioni**) › **Accesso speciale alle app** (su alcuni telefoni è nel menu **⋮** in alto a destra).
3. Tocca **Installa app sconosciute**.
4. Scegli l'app che userai per installare (per esempio *UnknownAuto*, *Chrome* o *File*) e attiva **Consenti da questa fonte**.

**Su Samsung:** Impostazioni › **Applicazioni** › **⋮** › **Accesso speciale** › **Installa app sconosciute**.

> Non preoccuparti di trovarlo subito: quando provi a installare, Android stesso ti mostra un avviso con il pulsante **Impostazioni**, che porta dritto al punto giusto.

---

## Passo 2 · Installa l'app installer

Scegline **una**:

| Installer | Costo | Note |
|---|---|---|
| **AA Enabler** | a pagamento | molto usato, semplice |
| **UnknownAuto** | gratuito | funziona bene sulla maggior parte dei telefoni |
| **KingInstaller** | gratuito | alternativa se gli altri non vanno |

Cercalo sul Play Store o sul sito del suo sviluppatore e installalo come una normale app.

---

## Passo 3 · Scarica Layby

Dal telefono apri questo link: **[Scarica l'ultima versione di Layby](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Oppure vai sulla pagina [Releases](https://github.com/macchinina/layby/releases/latest) e tocca **Layby.apk**.

- Aspetta che il download sia **finito** (circa 8 MB) prima di aprirlo.
- Se Chrome avvisa che il file "potrebbe essere dannoso", tocca **Scarica comunque**: è l'avviso standard per tutti i file APK.

---

## Passo 4 · Installa Layby con l'installer

1. Apri l'installer scelto (AA Enabler, UnknownAuto o KingInstaller).
2. Scegli il file **Layby.apk** dalla cartella **Download**.
3. Conferma l'installazione.

Se compare **Google Play Protect** con "App non sicura" o "App sconosciuta", tocca **Altri dettagli** › **Installa comunque**. Succede con tutte le app che non arrivano dal Play Store. Layby è open source: il codice è tutto qui su GitHub.

---

## Passo 5 · Attiva le "Origini sconosciute" in Android Auto

1. Apri le impostazioni di **Android Auto**:
   - su molti telefoni: Impostazioni › **Dispositivi connessi** › **Preferenze di connessione** › **Android Auto**;
   - su Samsung: Impostazioni › **Dispositivi connessi** › **Android Auto**;
   - oppure cerca "Android Auto" nella barra di ricerca delle Impostazioni.
2. Scorri fino in fondo e tocca **Versione** **10 volte** di fila. Conferma con **OK** quando chiede di attivare le impostazioni sviluppatore.
3. Tocca **⋮** in alto a destra › **Impostazioni sviluppatore**.
4. Attiva **Origini sconosciute**.

---

## Passo 6 · Fai comparire Layby nell'auto

1. Sempre nelle impostazioni di Android Auto, tocca **Personalizza Avvio app** (o **Personalizza il launcher**).
2. Spunta **Layby** e, se vuoi, spostala in alto.
3. Collega il telefono all'auto (o riconnettilo se era già collegato).

---

## Passo 7 · Prima configurazione sul telefono

Apri **Layby sul telefono** (l'app è in inglese: qui trovi i nomi dei pulsanti come li vedi):

1. **Servizi di streaming:** tocca **Edit streaming services** e scegli quelli che usi.
2. **Accedi una volta sola** a ciascun servizio dal telefono: l'auto usa gli stessi accessi.
3. Facoltativi:
   - **Testi di Spotify in auto:** in **Help & settings** attiva **Spotify lyrics on the car** e concedi l'"accesso alle notifiche".
   - **Video del telefono:** nella riga **Phone videos on the car** tocca **Allow** per far vedere in auto i video salvati sul telefono.
   - **Squadre (My teams):** scegli squadre o campionati (calcio, F1, NBA…) per vedere le prossime partite in auto.

Fatto! In auto, a veicolo fermo, apri **Layby** dal menu delle app di Android Auto.

---

## Aggiornamenti

- Layby ti avvisa da sola quando esce una nuova versione.
- Installa l'aggiornamento **con lo stesso installer** (AA Enabler, UnknownAuto o KingInstaller), sopra la versione che hai già.
- **Non disinstallare prima**, altrimenti perdi accessi e impostazioni.
- Non usare app come Obtainium per aggiornare: Android Auto poi nasconderebbe Layby.

---

## Problemi frequenti

**Layby non compare in Android Auto**
- Controlla di averla spuntata in *Personalizza Avvio app* (passo 6).
- Verifica in Layby › **Help & settings** la voce in cima: deve dire che è installata nel modo giusto.
- Se no: disinstalla Layby, in Impostazioni › App › Android Auto › Spazio di archiviazione tocca **Svuota cache**, poi reinstalla con l'installer (passo 4).

**"Impossibile analizzare il pacchetto" / "Android non riesce ad analizzare l'APK"**
Il file è incompleto. Scaricalo di nuovo, aspetta che finisca (circa 8 MB) e aprilo dalla cartella Download.

**Si sente l'audio ma lo schermo è nero**
Apri Layby una volta sul telefono, poi ricollega l'auto.

**Le immagini spariscono quando parto**
È voluto: le immagini si vedono solo da fermi. Audio e tasti al volante continuano a funzionare.

**Un servizio non parte o va in bassa qualità**
Alcuni servizi limitano la riproduzione dentro le app. Non dipende da Layby.

**Layby si è chiusa da sola**
Riaprila sul telefono: mostra l'errore con un pulsante **Copy**. Incollalo in una [segnalazione su GitHub](https://github.com/macchinina/layby/issues) (va bene anche in italiano).

---

## Privacy

Layby è gratuita, senza pubblicità e senza account. Invia statistiche d'uso **anonime** (nessun nome, email o indirizzo IP), che puoi disattivare in **Help & settings**. I dettagli sono nella [pagina sulla privacy](PRIVACY.md) (in inglese).

Ti piace Layby? Puoi offrirmi un caffè su [Ko-fi](https://ko-fi.com/macchinina), ma resta gratis in ogni caso.
