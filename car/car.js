// Layby Web: Layby for car browsers (Tesla, Volvo, Polestar and every car or tablet with a browser). MIT licence.
// Radio (Radio Browser), podcasts (Apple directory + the podcast's own feed), Live TV from the user's M3U playlists,
// Free TV links, the app's cockpits fed by the browser's location, and "send to car" by QR code.
// Driving lock: the app's rule (see the speed section). When the car moves, TV and podcast video stop; a radio
// station with a picture goes on as sound only.
// Nothing is sent to Layby: favourites and settings stay in this browser (localStorage).
(() => {
  'use strict';
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const el = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; };

  // ---------- storage ----------
  const store = {
    get(k, d) { try { const v = localStorage.getItem('layby.' + k); return v == null ? d : JSON.parse(v); } catch (_) { return d; } },
    set(k, v) { try { localStorage.setItem('layby.' + k, JSON.stringify(v)); return true; } catch (_) { return false; } },
    wipe() { try { Object.keys(localStorage).filter(k => k.startsWith('layby.')).forEach(k => localStorage.removeItem(k)); } catch (_) {} },
  };
  const navLang = (navigator.language || 'en');
  let lang = store.get('lang', navLang.toLowerCase().startsWith('it') ? 'it' : 'en');
  let unit = store.get('unit', /^en-(US|GB)$/.test(navLang) ? 'mph' : 'kmh');
  let country = store.get('country', (navLang.split('-')[1] || (lang === 'it' ? 'IT' : 'GB')).toUpperCase());
  let look = store.get('look', 'night');
  let wakeOn = store.get('wake', true);
  let motion = store.get('motion', 'system');

  // ---------- words ----------
  const IT = {
    'Home': 'Home', 'Radio': 'Radio', 'Podcasts': 'Podcast', 'Live TV': 'TV in diretta', 'Free TV': 'TV gratis', 'Cockpit': 'Cockpit',
    'Send to car': 'Invia all\'auto', 'Settings': 'Impostazioni', 'Now playing': 'In riproduzione', 'Nothing yet': 'Ancora niente',
    'Allow location to see your speed and lock video while driving.': 'Consenti la posizione per vedere la velocità e bloccare i video durante la guida.',
    'Allow location': 'Consenti la posizione', 'Thousands of stations': 'Migliaia di stazioni', 'Audio and video': 'Audio e video',
    'Your M3U playlists': 'Le tue playlist M3U', 'Broadcasters\' live pages': 'Le dirette delle emittenti', '17 looks, live speed': '17 stili, velocità dal vivo',
    'From phone to car, no account': 'Dal telefono all\'auto, senza account', 'Only on Layby Web': 'Solo su Layby Web',
    'For cars without Android Auto: Tesla, Volvo, Polestar, Rivian and any car with a browser.':
      'Per le auto senza Android Auto: Tesla, Volvo, Polestar, Rivian e ogni auto con un browser.',
    'Nothing to install. Add it to the home screen to use it like an app.':
      'Niente da installare. Aggiungila alla schermata Home per usarla come un\'app.',
    'Connect Layby on your phone with a code: your lists come across, no account needed.':
      'Collega Layby sul telefono con un codice: arrivano le tue liste, senza account.',
    'Steering-wheel buttons, rotary knobs and arrow keys work, where the car passes them on.':
      'Tasti al volante, manopole e frecce funzionano, dove l\'auto li passa al browser.',
    'Add to home screen': 'Aggiungi alla schermata Home', 'Search a station': 'Cerca una stazione', 'Search': 'Cerca',
    'Only stations with video': 'Solo stazioni con video', 'Top in my country': 'Le più ascoltate nel mio paese', 'Favourites': 'Preferiti',
    'Stations come from Radio Browser, a free directory made by listeners; the sound comes from each station\'s own website. Layby includes no stations. Only your searches and your country go to Radio Browser.':
      'Le stazioni arrivano da Radio Browser, un elenco gratuito fatto dagli ascoltatori; l\'audio arriva dal sito di ogni stazione. Layby non include stazioni. A Radio Browser vanno solo le tue ricerche e il tuo paese.',
    'Search a podcast or paste its RSS link': 'Cerca un podcast o incolla il suo link RSS', 'Back': 'Indietro',
    'Searches go to Apple\'s podcast directory; episodes come from each podcast\'s own feed. Some podcast sites don\'t let browsers read their feed: those can\'t open here.':
      'Le ricerche vanno all\'elenco podcast di Apple; gli episodi arrivano dal feed di ogni podcast. Alcuni siti non lasciano leggere il feed ai browser: quelli qui non si aprono.',
    'Your playlists': 'Le tue playlist', 'Add an M3U playlist from your TV provider or a public list. Layby includes no channels.':
      'Aggiungi una playlist M3U del tuo fornitore TV o una lista pubblica. Layby non include canali.',
    'Playlist link (https://…/playlist.m3u)': 'Link della playlist (https://…/playlist.m3u)', 'Add': 'Aggiungi', 'Open a file': 'Apri un file',
    'Free public playlists ↗': 'Playlist pubbliche gratuite ↗', 'Find a channel': 'Cerca un canale',
    'Channels play only when the car is stopped and stop when it moves. Streams that start with http:// can\'t play on a secure page; ask your provider for https links.':
      'I canali si vedono solo con l\'auto ferma e si fermano quando riparte. I flussi che iniziano con http:// non funzionano su una pagina sicura; chiedi al fornitore i link https.',
    'The official live pages of broadcasters. They open only when the car is stopped.': 'Le pagine ufficiali in diretta delle emittenti. Si aprono solo con l\'auto ferma.',
    'Next look': 'Stile successivo', 'Full screen': 'Schermo intero',
    'Speed and heading come from the browser\'s location; the other gauges are for show. Tap the cockpit to pick a look.':
      'Velocità e direzione arrivano dalla posizione del browser; gli altri strumenti sono scenografici. Tocca il cockpit per scegliere uno stile.',
    'Send this setup to the car': 'Manda questa configurazione all\'auto',
    'Your favourite stations, followed podcasts, playlist links and settings go into the code. Scan it with the car, or open the link in the car\'s browser.':
      'Stazioni preferite, podcast seguiti, link delle playlist e impostazioni finiscono nel codice. Inquadralo con l\'auto o apri il link nel browser dell\'auto.',
    'Copy link': 'Copia il link', 'Share': 'Condividi', 'How it stays private': 'Come resta privato',
    'Everything is in the part of the link after #, which browsers never send to a server. Layby never sees it. Playlist links can contain your provider login: share the code only with your own car.':
      'Tutto sta nella parte del link dopo #, che i browser non mandano mai a un server. Layby non la vede mai. I link delle playlist possono contenere i dati d\'accesso del fornitore: usa il codice solo con la tua auto.',
    'Speed in': 'Velocità in', 'Language': 'Lingua', 'Look': 'Aspetto', 'Night': 'Notte', 'Day': 'Giorno',
    'Country for radio and Free TV': 'Paese per radio e TV gratis', 'Keep the screen on while playing': 'Schermo acceso durante la riproduzione',
    'On': 'Sì', 'Off': 'No', 'Delete everything saved in this browser': 'Cancella tutto ciò che è salvato in questo browser', 'Delete': 'Cancella',
    'Tap again to delete': 'Tocca di nuovo per cancellare', 'Deleted': 'Cancellato',
    'Layby Web keeps your favourites and settings only in this browser. It sends nothing to Layby: no account, no statistics. Only when you pair with a code, your setup passes through Layby\'s server locked, for at most 10 minutes; a Premium code is checked with Layby\'s server together with a random number for this browser. Your location stays in the car\'s browser and is used only for the speed and the driving lock.':
      'Layby Web tiene preferiti e impostazioni solo in questo browser. Non manda nulla a Layby: niente account, niente statistiche. Solo quando abbini con un codice, la configurazione passa dal server di Layby cifrata, per al massimo 10 minuti; un codice Premium viene verificato dal server di Layby insieme a un numero casuale di questo browser. La posizione resta nel browser dell\'auto e serve solo per la velocità e il blocco di guida.',
    'Receive from your phone': 'Ricevi dal telefono', 'Layby Premium': 'Layby Premium', 'Premium': 'Premium', 'Premium code': 'Codice Premium', 'Activate': 'Attiva',
    'On · thank you!': 'Attivo · grazie!', 'On until %s · thank you!': 'Attivo fino al %s · grazie!',
    'Free: radio, podcasts, Live TV, Free TV, 3 streaming services and the cockpit while driving. Premium adds every streaming service and the parked cockpit.':
      'Gratis: radio, podcast, TV in diretta, TV gratis, 3 servizi di streaming e il cockpit mentre guidi. Premium aggiunge tutti i servizi di streaming e il cockpit da fermi.',
    'Thank you! Premium is on in this browser.': 'Grazie! Premium è attivo in questo browser.', 'This code has already ended.': 'Questo codice è già scaduto.',
    'This code has been cancelled.': 'Questo codice è stato annullato.', 'This code is already used on the maximum number of phones.': 'Questo codice è già usato sul numero massimo di telefoni.',
    'That code isn\'t valid. Check it and try again.': 'Codice non valido. Controllalo e riprova.', 'Couldn\'t check the code. Check the connection and try again.': 'Impossibile verificare il codice. Controlla la connessione e riprova.',
    '%s is one of your %s free services (%s left).': '%s è uno dei tuoi %s servizi gratis (ne restano %s).',
    'Your 3 free services are %s. Premium opens every service: Settings › Layby Premium.': 'I tuoi 3 servizi gratis sono %s. Premium apre tutti i servizi: Impostazioni › Layby Premium.',
    'Choose the free services again': 'Scegli di nuovo i servizi gratis', 'Pick your 3 free services again in Streaming.': 'Scegli di nuovo i tuoi 3 servizi gratis in Streaming.',
    'Premium from your phone: pair it with a code (Send to car). Premium on Ko-fi:': 'Premium dal telefono: abbinalo con un codice (Invia all\'auto). Premium su Ko-fi:',
    'The parked cockpit is part of Layby Premium. The drive view while moving stays free.': 'Il cockpit da fermi fa parte di Layby Premium. La vista di guida in movimento resta gratis.',
    'Go to Premium': 'Vai a Premium', 'Streaming': 'Streaming',
    'Shortcuts to the services\' own web players: sign in with your account. They open only when the car is stopped. Layby isn\'t affiliated with them; some services don\'t play in every car browser.':
      'Scorciatoie ai player web dei servizi: accedi con il tuo account. Si aprono solo ad auto ferma. Layby non è legata a questi servizi; alcuni non funzionano in tutti i browser delle auto.',
    'Available in many countries': 'Disponibili in molti paesi', 'United States': 'Stati Uniti', 'United Kingdom': 'Regno Unito',
    'Italy': 'Italia', 'France': 'Francia', 'Germany & Austria': 'Germania e Austria', 'Spain': 'Spagna', 'Netherlands & Belgium': 'Paesi Bassi e Belgio', 'Imported: %s stations, %s podcasts, %s playlists': 'Importati: %s stazioni, %s podcast, %s playlist',
    'Show a code here and scan it in Layby on your phone (Settings › Advanced › Send to Layby Web), or type it there. Your stations, podcasts, playlists and settings come across.':
      'Mostra un codice qui e inquadralo in Layby sul telefono (Impostazioni › Avanzate › Invia a Layby Web), oppure scrivilo lì. Arrivano stazioni, podcast, playlist e impostazioni.',
    'Connect your phone first': 'Prima collega il telefono',
    'Scan this code in Layby on your phone (Settings › Advanced › Send to Layby Web): your stations, podcasts, playlists and settings arrive here, so the car and the phone stay in step.':
      'Inquadra questo codice in Layby sul telefono (Impostazioni › Avanzate › Invia a Layby Web): stazioni, podcast, playlist e impostazioni arrivano qui, così auto e telefono restano allineati.',
    'Start without the phone': 'Inizia senza il telefono',
    'Show a code': 'Mostra un codice', 'Send to a car showing a code': 'Invia a un\'auto che mostra un codice',
    'Type the code the car shows (Send to car › Show a code).': 'Scrivi il codice che mostra l\'auto (Invia all\'auto › Mostra un codice).',
    'Send': 'Invia', 'Waiting for your phone…': 'In attesa del telefono…', 'The code has expired. Show a new one.': 'Il codice è scaduto. Mostrane uno nuovo.',
    'Sent to the car': 'Inviato all\'auto', 'That code isn\'t valid.': 'Questo codice non è valido.',
    'Couldn\'t reach Layby\'s server. Try again.': 'Server di Layby non raggiungibile. Riprova.',
    'Send this phone\'s setup to the car?': 'Mandare all\'auto la configurazione di questo telefono?',
    'With a code shown by the car, your setup is locked on the phone with that code and passes through Layby\'s server for at most 10 minutes, then it\'s gone. The server never gets the code, so it can\'t read it.':
      'Con un codice mostrato dall\'auto, la configurazione viene cifrata sul telefono con quel codice e passa dal server di Layby per al massimo 10 minuti, poi sparisce. Il server non riceve mai il codice, quindi non può leggerla.',
    'About Layby': 'Cos\'è Layby', 'Privacy': 'Privacy', 'Open source, MIT licence.': 'Open source, licenza MIT.', 'Close': 'Chiudi',
    'Stopped': 'Fermo', 'Driving': 'In marcia', 'Speed not available': 'Velocità non disponibile', 'Speed not available — watch only when parked': 'Velocità non disponibile: guarda solo da fermo',
    'Top in %s': 'Le più ascoltate in %s', 'Results for “%s”': 'Risultati per “%s”', 'Loading…': 'Carico…',
    'No station found. Try fewer words or another spelling.': 'Nessuna stazione trovata. Prova con meno parole o un\'altra grafia.',
    'Radio Browser can\'t be reached right now.': 'Radio Browser non risponde in questo momento.',
    'This can\'t play here.': 'Qui non si può riprodurre.', 'Video': 'Video', 'Free account': 'Account gratuito', 'For everyone': 'Per tutti',
    'Only when the car is stopped': 'Solo con l\'auto ferma', 'None of these stations has video.': 'Nessuna di queste stazioni ha il video.',
    'The car is moving: the picture stopped. Sound goes on where it can.': 'L\'auto è in marcia: l\'immagine si è fermata. L\'audio continua dove può.',
    'Follow': 'Segui', 'Following': 'Seguito', 'Followed podcasts': 'Podcast seguiti', 'Play': 'Ascolta', 'Pause': 'Pausa', 'Watch': 'Guarda', 'YouTube ↗': 'YouTube ↗',
    'No podcast found.': 'Nessun podcast trovato.', 'This podcast\'s site doesn\'t let browsers read its feed.': 'Il sito di questo podcast non lascia leggere il feed ai browser.',
    'Apple\'s directory can\'t be reached right now.': 'L\'elenco di Apple non risponde in questo momento.',
    '%s channels': '%s canali', 'All': 'Tutti', 'Remove': 'Rimuovi', 'Showing %s of %s: search to narrow the list.': 'Ne vedi %s su %s: cerca per restringere.',
    'This playlist can\'t be read here (the provider doesn\'t allow browsers, or the link is wrong).': 'Questa playlist qui non si legge (il fornitore non lo permette ai browser, o il link è sbagliato).',
    'No playlist yet.': 'Ancora nessuna playlist.', 'Too big to keep: it works until you close the page.': 'Troppo grande da salvare: funziona finché non chiudi la pagina.',
    'Import the setup from your phone?': 'Importare la configurazione dal telefono?', 'Import': 'Importa', 'Cancel': 'Annulla',
    '%s stations, %s podcasts, %s playlists': '%s stazioni, %s podcast, %s playlist', 'Imported': 'Importato', 'Link copied': 'Link copiato',
    'The code is long: if the car can\'t read it, open the link instead.': 'Il codice è lungo: se l\'auto non lo legge, apri il link.',
    'Picture stopped while driving': 'Immagine ferma durante la guida',
    'More': 'Altro', 'Nothing playing': 'Niente in riproduzione', 'Choose radio or a podcast': 'Scegli una radio o un podcast',
    'No favourites yet': 'Ancora nessun preferito', 'Save stations using the heart.': 'Salva le stazioni con il cuore.',
    'Video is paused': 'Il video è in pausa', 'Available when safely parked.': 'Disponibile quando sei fermo in sicurezza.',
    'Audio is still playing.': 'L\'audio continua.', 'Reduce motion': 'Riduci le animazioni', 'System': 'Come il sistema',
    'Delete everything?': 'Cancellare tutto?', 'Favourites, podcasts, playlists and settings saved in this browser will be removed.': 'Preferiti, podcast, playlist e impostazioni salvati in questo browser verranno rimossi.',
    'Set up here. Open on your car.': 'Prepara qui. Apri sull\'auto.',
  };
  const t = (s, ...a) => { let r = lang === 'it' && IT[s] ? IT[s] : s; a.forEach(x => { r = r.replace('%s', x); }); return r; };
  function translate() {
    document.documentElement.lang = lang;
    $$('[data-t]').forEach(e => { e.textContent = t(e.dataset.t); });
    $$('[data-tp]').forEach(e => { e.placeholder = t(e.dataset.tp); });
  }
  const countryName = cc => { try { return new Intl.DisplayNames([lang], { type: 'region' }).of(cc) || cc; } catch (_) { return cc; } };
  // Loading: three still placeholder rows plus the words for screen readers (no shimmer).
  function loading(box) { box.textContent = ''; box.appendChild(el('span', 'sr', t('Loading…'))); for (let i = 0; i < 3; i++) box.appendChild(el('div', 'skeleton')); }
  function toast(msg, ms) { const e = $('#toast'); e.textContent = msg; e.hidden = false; clearTimeout(toast.t); toast.t = setTimeout(() => { e.hidden = true; }, ms || 3800); }
  const safeImg = (img, src) => { img.src = src && /^https:/i.test(src) ? src : '../favicon.svg'; img.onerror = () => { img.onerror = null; img.src = '../favicon.svg'; }; };

  // ---------- views ----------
  let view = 'home';
  function go(v) {
    view = v;
    $$('.view').forEach(e => { e.hidden = e.id !== v; });
    $$('.rail [data-go], .bottom [data-go]').forEach(b => { if (b.dataset.go === v) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current'); });
    const inMore = ['tv', 'stream', 'cockpit', 'send', 'settings'].includes(v);
    if (inMore) $('#moreBtn').setAttribute('aria-current', 'page'); else $('#moreBtn').removeAttribute('aria-current');
    closeMore();
    $('#main').scrollTop = 0;
    if (v === 'radio') { renderStations(); resolvePendingFavs(); if (!radioLoaded) loadTop(); }
    if (v === 'tv') renderTv();
    if (v === 'stream') renderStream();
    if (v === 'podcasts') renderFollows();
    if (v === 'livetv') loadPlaylists();
    if (v === 'cockpit') openCockpit();
    if (v === 'send') renderSend();
    wake();
  }
  $$('[data-go]').forEach(b => b.addEventListener('click', e => { e.preventDefault(); go(b.dataset.go); }));
  // "More" on portrait and phone: Free TV, Cockpit, Send to car, Settings
  function openMore() { $('#more').hidden = false; $('#more [data-go]').focus(); }
  function closeMore() { if ($('#more').hidden) return; $('#more').hidden = true; }
  $('#moreBtn').addEventListener('click', openMore);
  $('#moreClose').addEventListener('click', () => { closeMore(); $('#moreBtn').focus(); });
  $('#more').addEventListener('click', e => { if (e.target.id === 'more') closeMore(); });

  // ---------- clock ----------
  function tick() {
    const n = new Date();
    $('#time').textContent = n.toLocaleTimeString(lang, { hour: '2-digit', minute: '2-digit' });
    $('#date').textContent = n.toLocaleDateString(lang, { weekday: 'long', day: 'numeric', month: 'long' });
  }
  setInterval(tick, 5000);

  // ---------- speed and the driving rule ----------
  // The app's rule (CarSafety, same thresholds): moving above ~9 km/h, stopped below ~2 km/h, in between the last
  // state is kept, and with no fresh reading too (a tunnel keeps "driving"). With no speed at all (no location,
  // or the browser gives none) the page works like the app for a car that doesn't share its speed: video is
  // allowed, with the note "Speed not available — watch only when parked".
  let speedMs = null, fixAt = 0, last = null, heading = 0, alt = null, watching = false, driving = false, noteShown = false;
  const GPS_MOVING = 2.5, GPS_STOPPED = 0.5, FRESH = 15000;
  const known = () => speedMs != null && Date.now() - fixAt < FRESH;
  const unknownSpeed = () => !known() && !driving;
  const parked = () => !driving;
  const shown = () => speedMs == null ? null : Math.round(speedMs * (unit === 'mph' ? 2.236936 : 3.6));
  function onFix(p) {
    let s = p.coords.speed;
    if (s == null || isNaN(s)) { // some browsers give no speed: work it out from two fixes
      if (last) { const dt = (p.timestamp - last.timestamp) / 1000; if (dt > 0) s = dist(last.coords, p.coords) / dt; }
    }
    if (p.coords.heading != null && !isNaN(p.coords.heading)) heading = p.coords.heading;
    if (p.coords.altitude != null) alt = Math.round(p.coords.altitude);
    last = p;
    if (s != null && !isNaN(s)) {
      speedMs = Math.max(0, s); fixAt = Date.now();
      if (speedMs > GPS_MOVING) driving = true; else if (speedMs < GPS_STOPPED) driving = false;
    }
    $('#locHint').hidden = true; $('#locBtn').hidden = true;
    driveChanged();
  }
  function dist(a, b) {
    const R = 6371000, r = x => x * Math.PI / 180;
    const dLat = r(b.latitude - a.latitude), dLon = r(b.longitude - a.longitude);
    const h = Math.sin(dLat / 2) ** 2 + Math.cos(r(a.latitude)) * Math.cos(r(b.latitude)) * Math.sin(dLon / 2) ** 2;
    return 2 * R * Math.asin(Math.sqrt(h));
  }
  function startLocation() {
    if (!navigator.geolocation || watching) return;
    watching = true;
    navigator.geolocation.watchPosition(onFix, () => { watching = false; driveChanged(); }, { enableHighAccuracy: true, maximumAge: 2000, timeout: 20000 });
  }
  $('#locBtn').addEventListener('click', startLocation);
  try { navigator.permissions.query({ name: 'geolocation' }).then(r => { if (r.state === 'granted') startLocation(); }); } catch (_) {}

  let wasParked = null;
  function driveChanged() {
    const st = $('#state'), p = parked();
    const state = driving ? 'driving' : unknownSpeed() ? 'unknown' : 'stopped';
    st.dataset.state = state;
    $('span', st).textContent = t({ driving: 'Driving', unknown: 'Speed not available', stopped: 'Stopped' }[state]);
    $('use', st).setAttribute('href', { driving: '#i-lock', unknown: '#i-nosignal', stopped: '#i-check' }[state]);
    document.documentElement.classList.toggle('driving', driving);
    $('#speed').textContent = known() ? shown() : '—';
    $('#unit').textContent = unit === 'mph' ? 'mph' : 'km/h';
    if (wasParked !== false && !p) leaveParked();
    if (wasParked !== p && view === 'tv') renderTv();
    if (wasParked !== p && view === 'stream') renderStream();
    if (wasParked !== p && view === 'cockpit') openCockpit();
    if (wasParked !== p && view === 'livetv') renderChannels();
    wasParked = p;
    feedCockpit();
  }
  // Like the app's banner: once, for 8 seconds, when a picture opens and the speed isn't known.
  function speedNote() { if (unknownSpeed() && !noteShown) { noteShown = true; toast(t('Speed not available — watch only when parked'), 8000); } }
  setInterval(driveChanged, 3000);
  // The car is no longer stopped (or its speed is unknown): every picture stops.
  function leaveParked() {
    if ($('#video').hidden) return;
    const v = $('#vid');
    if (current && current.kind === 'radio') { // a radio with a picture goes on as sound only
      v.pause(); closeVideo(); playAudio(current.url);
    } else { v.pause(); closeVideo(); }
    $('#lockText').textContent = t(current && current.kind === 'radio' ? 'Audio is still playing.' : 'Available when safely parked.');
    $('#lock').hidden = false; setTimeout(() => { $('#lock').hidden = true; }, 4000);
  }

  // ---------- one player for everything ----------
  // current: {kind:'radio'|'podcast'|'tv', id, name, info, logo, url, video}
  let current = null, hls = null;
  const audio = $('#audio'), vid = $('#vid');
  function attach(media, url) {
    if (hls) { hls.destroy(); hls = null; }
    const isHls = /\.m3u8(\?|$)/i.test(url);
    if (isHls && !media.canPlayType('application/vnd.apple.mpegurl') && window.Hls && window.Hls.isSupported()) {
      hls = new window.Hls(); hls.loadSource(url); hls.attachMedia(media);
      return media.play();
    }
    media.src = url; return media.play();
  }
  const playAudio = url => attach(audio, url).catch(() => toast(t('This can\'t play here.')));
  function play(item) {
    if (item.video && !parked()) { toast(t('Only when the car is stopped')); if (item.kind !== 'radio') return; }
    current = item;
    audio.pause(); vid.pause();
    if (item.video && parked()) {
      speedNote();
      $('#vName').textContent = item.name; $('#video').hidden = false;
      attach(vid, item.url).catch(() => { toast(t('This can\'t play here.')); closeVideo(); });
    } else playAudio(item.url);
    showNow(); wake();
    if (item.kind === 'radio') renderStations();
  }
  function closeVideo() { if (hls && hls.media === vid) { hls.destroy(); hls = null; } vid.removeAttribute('src'); $('#video').hidden = true; }
  $('#vClose').addEventListener('click', () => { vid.pause(); closeVideo(); updateToggle(); });
  const playing = () => !audio.paused || !vid.paused;
  function toggle() {
    if (playing()) { audio.pause(); vid.pause(); }
    else if (!$('#video').hidden) vid.play().catch(() => {});
    else if (current) (audio.src ? audio.play() : playAudio(current.url)).catch?.(() => {});
    updateToggle();
  }
  function updateToggle() {
    const on = playing();
    $('#nowToggle use').setAttribute('href', on ? '#i-pause' : '#i-play');
    $('#nowToggle').setAttribute('aria-label', t(on ? 'Pause' : 'Play'));
    wake();
  }
  ['play', 'pause', 'ended'].forEach(ev => { audio.addEventListener(ev, updateToggle); vid.addEventListener(ev, updateToggle); });
  $('#nowToggle').addEventListener('click', toggle);
  // next/previous walk through the radio list in use: favourites first, then the last results
  function step(d) {
    const list = store.get('favs', []).concat(results.filter(r => !store.get('favs', []).some(f => f.id === r.id)));
    if (!list.length) return;
    const i = current && current.kind === 'radio' ? list.findIndex(s => s.id === current.id) : -1;
    playStation(list[(i + d + list.length) % list.length]);
  }
  $('#nextBtn').addEventListener('click', () => step(1));
  $('#prevBtn').addEventListener('click', () => step(-1));
  function showNow() {
    $('#nowName').textContent = current ? current.name : t('Nothing playing');
    $('#nowInfo').textContent = current ? current.info || '' : t('Choose radio or a podcast');
    safeImg($('#nowLogo'), current && current.logo);
    if ('mediaSession' in navigator && current) {
      try {
        navigator.mediaSession.metadata = new MediaMetadata({ title: current.name, artist: current.info || 'Layby',
          artwork: current.logo && /^https:/.test(current.logo) ? [{ src: current.logo, sizes: '512x512' }] : [{ src: '../icon-512.png', sizes: '512x512', type: 'image/png' }] });
      } catch (_) {}
    }
  }
  // Steering-wheel and media keys, where the car passes them to the browser.
  if ('mediaSession' in navigator) {
    const h = (a, f) => { try { navigator.mediaSession.setActionHandler(a, f); } catch (_) {} };
    h('play', () => { if (!playing()) toggle(); }); h('pause', () => { if (playing()) toggle(); });
    h('nexttrack', () => step(1)); h('previoustrack', () => step(-1));
  }

  // ---------- screen stays on ----------
  let lock = null;
  async function wake() {
    const want = wakeOn && (playing() || view === 'cockpit') && document.visibilityState === 'visible';
    try {
      if (want && !lock && navigator.wakeLock) { lock = await navigator.wakeLock.request('screen'); lock.addEventListener('release', () => { lock = null; }); }
      else if (!want && lock) { await lock.release(); lock = null; }
    } catch (_) { lock = null; }
  }
  document.addEventListener('visibilitychange', wake);

  // ---------- radio ----------
  const SERVERS = ['de1', 'fi1', 'at1', 'nl1'];
  const VIDEO = /H\.?26[45]|HEVC|\bAVC\b|VP[89]|AV1|THEORA|MPEG-?4 ?VIDEO/i;
  let radioLoaded = false, results = [], onlyVideo = false;
  async function rb(path) {
    for (const s of SERVERS) {
      try { const r = await fetch(`https://${s}.api.radio-browser.info${path}`, { headers: { Accept: 'application/json' } }); if (r.ok) return await r.json(); } catch (_) {}
    }
    throw new Error('rb');
  }
  const station = o => ({ id: o.stationuuid, name: (o.name || '').trim(), url: o.url_resolved || o.url, logo: o.favicon || '',
    country: o.country || '', codec: o.codec || '', br: o.bitrate || 0 });
  const playable = s => /^https:/i.test(s.url); // a secure page can't play http streams
  const hasVideo = s => VIDEO.test(s.codec);
  async function loadTop() {
    radioLoaded = true;
    $('#listTitle').textContent = t('Top in %s', countryName(country));
    await showStations(`/json/stations/search?countrycode=${encodeURIComponent(country)}&hidebroken=true&order=clickcount&reverse=true&limit=150`);
  }
  async function searchStations(q) {
    $('#listTitle').textContent = t('Results for “%s”', q);
    await showStations(`/json/stations/search?name=${encodeURIComponent(q)}&hidebroken=true&order=clickcount&reverse=true&limit=150`);
  }
  async function showStations(path) {
    const box = $('#stations'); loading(box);
    try { results = (await rb(path)).map(station).filter(s => s.name && playable(s)); }
    catch (_) { box.textContent = t('Radio Browser can\'t be reached right now.'); return; }
    renderStations();
  }
  function renderStations() {
    const box = $('#stations'); box.textContent = '';
    const list = onlyVideo ? results.filter(hasVideo) : results;
    if (radioLoaded && !list.length) box.textContent = onlyVideo && results.length ? t('None of these stations has video.') : t('No station found. Try fewer words or another spelling.');
    list.forEach(s => box.appendChild(stationRow(s)));
    const favs = store.get('favs', []);
    $('#favEmpty').hidden = !!favs.length;
    const fb = $('#favs'); fb.textContent = '';
    favs.forEach(s => fb.appendChild(stationRow(s)));
  }
  function stationRow(s) {
    const b = el('div', 'st' + (current && current.id === s.id ? ' on' : ''));
    b.setAttribute('role', 'button'); b.tabIndex = 0;
    const img = el('img'); img.alt = ''; img.loading = 'lazy'; safeImg(img, s.logo);
    const tx = el('div', 't'), d = el('small');
    if (hasVideo(s)) { d.appendChild(el('span', 'vid', '▶ ' + t('Video'))); d.append(' · '); }
    d.append([s.country, s.br ? s.br + ' kbps' : '', s.codec].filter(Boolean).join(' · '));
    tx.append(el('b', null, s.name), d);
    const isFav = store.get('favs', []).some(f => f.id === s.id);
    const fav = el('button', 'fav', isFav ? '♥' : '♡'); fav.setAttribute('aria-label', t('Favourites')); fav.setAttribute('aria-pressed', String(isFav));
    fav.addEventListener('click', e => { e.stopPropagation(); toggleFav(s); });
    b.append(img, tx, fav);
    b.addEventListener('click', () => playStation(s)); b.addEventListener('keydown', e => { if (e.key === 'Enter') playStation(s); });
    return b;
  }
  function playStation(s) {
    play({ kind: 'radio', id: s.id, name: s.name, info: s.country, logo: s.logo, url: s.url, video: hasVideo(s) && parked() });
  }
  function toggleFav(s) {
    let f = store.get('favs', []);
    f = f.some(x => x.id === s.id) ? f.filter(x => x.id !== s.id) : [s, ...f].slice(0, 500);
    store.set('favs', f); renderStations();
  }
  $('#search').addEventListener('submit', e => { e.preventDefault(); const q = $('#q').value.trim(); q ? searchStations(q) : loadTop(); $('#q').blur(); });
  $('#onlyVideo').addEventListener('click', e => { onlyVideo = !onlyVideo; e.currentTarget.setAttribute('aria-pressed', String(onlyVideo)); renderStations(); });
  $('#topBtn').addEventListener('click', () => { $('#q').value = ''; loadTop(); });

  // ---------- podcasts ----------
  const YT = /(?:youtube\.com\/(?:watch\?v=|live\/|shorts\/)|youtu\.be\/)([\w-]{11})/;
  let show = null;
  const isVideoEp = e => /^video\//i.test(e.type || '') || /\.(mp4|m4v|mov|webm)(\?|$)/i.test(e.url || '');
  function renderFollows() {
    const box = $('#pfollow'); box.textContent = '';
    const f = store.get('follows', []);
    if (!f.length || !$('#pshow').hidden) return;
    box.appendChild(el('h2', null, t('Followed podcasts')));
    const l = el('div', 'list'); f.forEach(p => l.appendChild(podRow(p))); box.appendChild(l);
  }
  function podRow(p) {
    const b = el('div', 'st'); b.setAttribute('role', 'button'); b.tabIndex = 0;
    const img = el('img'); img.alt = ''; img.loading = 'lazy'; safeImg(img, p.img);
    const tx = el('div', 't'); tx.append(el('b', null, p.title), el('small', null, p.author || ''));
    b.append(img, tx);
    const open = () => openShow(p);
    b.addEventListener('click', open); b.addEventListener('keydown', e => { if (e.key === 'Enter') open(); });
    return b;
  }
  async function searchPods(q) {
    if (/^https?:\/\//i.test(q)) return openShow({ feed: q, title: q, img: '', author: '' });
    const box = $('#presults'); loading(box); $('#pshow').hidden = true;
    try {
      const r = await fetch(`https://itunes.apple.com/search?media=podcast&limit=40&country=${encodeURIComponent(country)}&term=${encodeURIComponent(q)}`);
      const d = await r.json();
      const list = (d.results || []).filter(x => x.feedUrl).map(x => ({ feed: x.feedUrl, title: x.collectionName, img: x.artworkUrl600 || x.artworkUrl100, author: x.artistName }));
      box.textContent = list.length ? '' : t('No podcast found.');
      list.forEach(p => box.appendChild(podRow(p)));
    } catch (_) { box.textContent = t('Apple\'s directory can\'t be reached right now.'); }
  }
  async function openShow(p) {
    show = p; $('#presults').textContent = ''; $('#pfollow').textContent = ''; $('#pshow').hidden = false;
    $('#pTitle').textContent = p.title; $('#pAuthor').textContent = p.author || ''; safeImg($('#pImg'), p.img);
    followBtn();
    const box = $('#peps'); loading(box);
    let xml;
    try { const r = await fetch(p.feed); if (!r.ok) throw 0; xml = new DOMParser().parseFromString(await r.text(), 'text/xml'); }
    catch (_) { box.textContent = t('This podcast\'s site doesn\'t let browsers read its feed.'); return; }
    const ch = xml.querySelector('channel');
    if (ch) {
      const title = ch.querySelector(':scope > title')?.textContent;
      const img = ch.querySelector(':scope > image > url')?.textContent || [...ch.children].find(n => n.localName === 'image' && n.getAttribute('href'))?.getAttribute('href');
      if (title && show.title === show.feed) { show.title = title; $('#pTitle').textContent = title; }
      if (img && !show.img) { show.img = img; safeImg($('#pImg'), img); }
    }
    const eps = [...xml.querySelectorAll('item')].slice(0, 80).map(it => {
      const enc = it.querySelector('enclosure');
      const desc = (it.querySelector('description')?.textContent || '') + ' ' + (it.querySelector('link')?.textContent || '');
      const yt = desc.match(YT);
      return { title: it.querySelector('title')?.textContent || '', url: enc?.getAttribute('url') || '', type: enc?.getAttribute('type') || '',
        date: it.querySelector('pubDate')?.textContent || '', yt: yt ? 'https://www.youtube.com/watch?v=' + yt[1] : '' };
    }).filter(e => e.url || e.yt);
    box.textContent = '';
    eps.forEach(e => box.appendChild(epRow(e)));
  }
  function epRow(e) {
    const r = el('div', 'ep'), tx = el('div', 't');
    let d = ''; try { d = e.date ? new Date(e.date).toLocaleDateString(lang, { day: 'numeric', month: 'short', year: 'numeric' }) : ''; } catch (_) {}
    tx.append(el('b', null, e.title), el('small', null, d));
    const acts = el('div', 'acts');
    if (e.url) {
      const v = isVideoEp(e);
      const b = el('button', 'action ' + (v ? 'primary c-radio' : 'control'), v ? '▶ ' + t('Video') : '▶ ' + t('Play'));
      b.addEventListener('click', () => play({ kind: 'podcast', id: e.url, name: e.title, info: show.title, logo: show.img, url: e.url, video: v }));
      acts.appendChild(b);
    }
    if (e.yt) {
      const y = el('a', 'action control', t('YouTube ↗')); y.href = e.yt; y.target = '_blank'; y.rel = 'noopener';
      y.addEventListener('click', ev => { if (!parked()) { ev.preventDefault(); toast(t('Only when the car is stopped')); } });
      acts.appendChild(y);
    }
    r.append(tx, acts); return r;
  }
  const following = () => show && store.get('follows', []).some(f => f.feed === show.feed);
  function followBtn() { $('#pFollowBtn').textContent = following() ? '✓ ' + t('Following') : '+ ' + t('Follow'); }
  $('#pFollowBtn').addEventListener('click', () => {
    let f = store.get('follows', []);
    f = following() ? f.filter(x => x.feed !== show.feed) : [{ feed: show.feed, title: show.title, img: show.img, author: show.author }, ...f].slice(0, 60);
    store.set('follows', f); followBtn();
  });
  $('#pBack').addEventListener('click', () => { $('#pshow').hidden = true; show = null; renderFollows(); });
  $('#psearch').addEventListener('submit', e => { e.preventDefault(); const q = $('#pq').value.trim(); if (q) searchPods(q); $('#pq').blur(); });

  // ---------- Live TV: the user's own M3U playlists ----------
  let channels = [], group = '', fileText = null, tvLoadedKey = '';
  function parseM3u(text, src) {
    const out = []; let cur = null;
    text.split(/\r?\n/).forEach(line => {
      line = line.trim(); if (!line) return;
      if (line.startsWith('#EXTINF')) {
        const attr = k => (line.match(new RegExp(k + '="([^"]*)"')) || [])[1] || '';
        cur = { name: line.slice(line.lastIndexOf(',') + 1).trim() || attr('tvg-name'), logo: attr('tvg-logo'), group: attr('group-title') || '—', src };
      } else if (!line.startsWith('#') && cur) { cur.url = line; out.push(cur); cur = null; }
    });
    return out;
  }
  async function loadPlaylists(force) {
    const srcs = store.get('m3u', []);
    const file = store.get('m3uFile', null) || (fileText ? { name: fileText.name, text: fileText.text } : null);
    const key = JSON.stringify(srcs) + (file ? file.name + file.text.length : '');
    renderSources(srcs, file);
    if (!force && key === tvLoadedKey) return renderChannels();
    tvLoadedKey = key; channels = [];
    $('#channels').textContent = srcs.length || file ? t('Loading…') : t('No playlist yet.');
    if (file) channels = channels.concat(parseM3u(file.text, file.name));
    for (const s of srcs) {
      try { const r = await fetch(s.u); if (!r.ok) throw 0; channels = channels.concat(parseM3u(await r.text(), s.n)); s.err = false; }
      catch (_) { s.err = true; }
    }
    renderSources(srcs, file); renderGroups(); renderChannels();
  }
  function renderSources(srcs, file) {
    const box = $('#m3uList'); box.textContent = '';
    const row = (name, sub, onRemove) => {
      const r = el('div', 'src'); r.append(el('span', null, name));
      if (sub) r.appendChild(el('small', null, sub));
      const x = el('button', 'action control', t('Remove')); x.addEventListener('click', onRemove); r.appendChild(x); box.appendChild(r);
    };
    srcs.forEach((s, i) => row(s.n, s.err ? '⚠ ' + t('This playlist can\'t be read here (the provider doesn\'t allow browsers, or the link is wrong).') : t('%s channels', channels.filter(c => c.src === s.n).length),
      () => { const l = store.get('m3u', []); l.splice(i, 1); store.set('m3u', l); loadPlaylists(true); }));
    if (file) row(file.name, t('%s channels', channels.filter(c => c.src === file.name).length), () => { store.set('m3uFile', null); fileText = null; loadPlaylists(true); });
  }
  function renderGroups() {
    const box = $('#groups'); box.textContent = '';
    const counts = {}; channels.forEach(c => { counts[c.group] = (counts[c.group] || 0) + 1; });
    const top = Object.entries(counts).sort((a, b) => b[1] - a[1]).slice(0, 40);
    if (!top.length) return;
    [['', channels.length], ...top].forEach(([g, n]) => {
      const b = el('button', 'control', (g || t('All')) + ' · ' + n); b.setAttribute('aria-pressed', String(g === group));
      b.addEventListener('click', () => { group = g; renderGroups(); renderChannels(); }); box.appendChild(b);
    });
  }
  function renderChannels() {
    const box = $('#channels'); if (!channels.length) return;
    box.textContent = '';
    const q = $('#chq').value.trim().toLowerCase(), p = parked();
    const list = channels.filter(c => (!group || c.group === group) && (!q || c.name.toLowerCase().includes(q)));
    list.slice(0, 300).forEach(c => {
      const ok = /^https:/i.test(c.url);
      const b = el('div', 'st' + (p && ok ? '' : ' locked')); b.setAttribute('role', 'button'); b.tabIndex = 0;
      const img = el('img'); img.alt = ''; img.loading = 'lazy'; safeImg(img, c.logo);
      const tx = el('div', 't'); tx.append(el('b', null, c.name), el('small', null, !ok ? 'http:// · ' + t('This can\'t play here.') : !p ? t('Only when the car is stopped') : c.group));
      b.append(img, tx);
      const go = () => { if (!ok) return toast(t('This can\'t play here.')); play({ kind: 'tv', id: c.url, name: c.name, info: c.group, logo: c.logo, url: c.url, video: true }); };
      b.addEventListener('click', go); b.addEventListener('keydown', e => { if (e.key === 'Enter') go(); });
      box.appendChild(b);
    });
    if (list.length > 300) box.appendChild(el('p', 'note', t('Showing %s of %s: search to narrow the list.', 300, list.length)));
  }
  $('#chq').addEventListener('input', () => renderChannels());
  $('#m3uForm').addEventListener('submit', e => {
    e.preventDefault(); const u = $('#m3uUrl').value.trim(); if (!/^https?:\/\//i.test(u)) return;
    let n; try { n = new URL(u).hostname; } catch (_) { n = u; }
    const l = store.get('m3u', []); if (!l.some(s => s.u === u)) l.push({ n, u }); store.set('m3u', l);
    $('#m3uUrl').value = ''; loadPlaylists(true);
  });
  $('#m3uFile').addEventListener('change', async e => {
    const f = e.target.files[0]; if (!f) return;
    const text = await f.text();
    fileText = { name: f.name, text };
    if (!store.set('m3uFile', fileText)) { store.set('m3uFile', null); toast(t('Too big to keep: it works until you close the page.')); }
    loadPlaylists(true);
  });

  // ---------- Free TV ----------
  let tv = null;
  fetch('freetv.json').then(r => r.json()).then(d => { tv = d.channels || []; if (view === 'tv') renderTv(); }).catch(() => {});
  function renderTv() {
    const box = $('#tvList'); if (!tv) return;
    box.textContent = '';
    const p = parked(), seen = new Set();
    const order = [country, ...[...new Set(tv.flatMap(c => c.countries))].filter(c => c !== '*' && c !== country).sort((a, b) => countryName(a).localeCompare(countryName(b)))];
    const grp = (title, list) => {
      if (!list.length) return;
      const g = el('div', 'tvgroup'); g.appendChild(el('h2', null, title));
      const l = el('div', 'list');
      list.forEach(c => {
        seen.add(c);
        const a = el('a', 'tv' + (p ? '' : ' locked')); a.href = c.url; a.target = '_blank'; a.rel = 'noopener';
        a.append(el('span', null, c.name), el('small', null, !p ? t('Only when the car is stopped') : c.account ? t('Free account') : '↗'));
        a.addEventListener('click', e => { if (!parked()) { e.preventDefault(); toast(t('Only when the car is stopped')); } else speedNote(); });
        l.appendChild(a);
      });
      g.appendChild(l); box.appendChild(g);
    };
    order.forEach(cc => grp(countryName(cc), tv.filter(c => c.countries.includes(cc) && !seen.has(c))));
    grp(t('For everyone'), tv.filter(c => c.countries.includes('*') && !seen.has(c)));
  }

  // ---------- streaming: the services' own web players, like bookmarks (same list as the app) ----------
  let streaming = null;
  fetch('streaming.json').then(r => r.json()).then(d => { streaming = d.groups || []; if (view === 'stream') renderStream(); }).catch(() => {});
  function renderStream() {
    const box = $('#streamList'); if (!streaming) return;
    box.textContent = '';
    const p = parked();
    const mine = streaming.filter(g => g.countries.includes(country)), all = streaming.filter(g => g.countries.includes('*'));
    const rest = streaming.filter(g => !mine.includes(g) && !all.includes(g));
    [...mine, ...all, ...rest].forEach(g => {
      const grp = el('div', 'tvgroup'); grp.appendChild(el('h2', null, t(g.title)));
      const l = el('div', 'list');
      g.sites.forEach(s => {
        const picks = store.get('freeStreams', []), full = !premiumOn() && !picks.includes(s.u) && picks.length >= PREM_FREE_STREAMING;
        const a = el('a', 'tv' + (p && !full ? '' : ' locked')); a.href = s.u; a.target = '_blank'; a.rel = 'noopener';
        a.append(el('span', null, s.n), el('small', null, !p ? t('Only when the car is stopped') : full ? t('Premium') : '↗'));
        a.addEventListener('click', e => {
          if (!parked()) { e.preventDefault(); toast(t('Only when the car is stopped')); return; }
          if (!streamAllowed(s)) { e.preventDefault(); toast(t('Your 3 free services are %s. Premium opens every service: Settings › Layby Premium.', store.get('freeStreams', []).map(u => (streaming.flatMap(g => g.sites).find(x => x.u === u) || { n: u }).n).join(', ')), 7000); return; }
          speedNote(); setTimeout(renderStream, 300);
        });
        l.appendChild(a);
      });
      grp.appendChild(l); box.appendChild(grp);
    });
  }

  // ---------- cockpit: the app's own cockpit engine, fed by the browser's location ----------
  const ck = $('#ck');
  function openCockpit() {
    if (cockpitGate()) return; // parked without Premium
    if (!ck.src) {
      ck.addEventListener('load', () => {
        try { ck.contentWindow.LaybyCockpit = { setTheme: id => store.set('ckTheme', id) }; } catch (_) {}
        feedCockpit();
      }, { once: true });
      ck.src = 'cockpit/cockpit.html?theme=' + encodeURIComponent(store.get('ckTheme', 'ship'));
    }
    if (!watching) startLocation();
  }
  function feedCockpit() {
    const C = ck.src && (() => { try { return ck.contentWindow.C; } catch (_) { return null; } })();
    if (!C) return;
    C.update({ speed: known() ? shown() : null, src: known() ? 'gps' : 'none', hasLoc: known(), heading, alt, units: unit,
      driving: !parked(), np: current ? { label: current.name, time: '' } : null });
  }
  setInterval(() => { if (view === 'cockpit') feedCockpit(); }, 1000);
  $('#ckNext').addEventListener('click', () => { try { ck.contentWindow.C.nextTheme(); } catch (_) {} });
  $('#ckFull').addEventListener('click', () => { const w = $('.cockwrap'); (w.requestFullscreen || w.webkitRequestFullscreen || (() => {})).call(w); });

  // ---------- send to car: everything after #, never sent to a server ----------
  const b64 = s => btoa(unescape(encodeURIComponent(s))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  const unb64 = s => decodeURIComponent(escape(atob(s.replace(/-/g, '+').replace(/_/g, '/'))));
  // full: with names and pictures, for pairing (the link in a QR code has to stay short).
  function setupData(full) {
    const favs = store.get('favs', []), fl = store.get('follows', []), ml = store.get('m3u', []);
    const d = { v: 1, r: favs.map(s => s.id), p: fl.map(f => f.feed), m: ml.map(s => s.u), s: { unit, lang, country, look } };
    if (full) { d.rs = favs.map(s => ({ id: s.id, n: s.name, u: s.url, l: s.logo, c: s.codec })); d.pt = fl.map(f => ({ f: f.feed, t: f.title, i: f.img, a: f.author })); d.mn = ml.map(s => s.n); }
    return d;
  }
  function setupLink() { return location.origin + location.pathname + '#import=' + b64(JSON.stringify(setupData())); }
  // ---------- pairing with a code (6.2): the car shows a code, the phone sends; only locked data reaches the server ----------
  const SB = 'https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/rpc/', SB_KEY = 'sb_publishable_zKf-Ah1pA7b2AJJQQk-iZw_IglNZfkS';
  const CODE_CHARS = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  const enc = new TextEncoder();
  const hex = b => [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, '0')).join('');
  const normCode = s => String(s || '').toUpperCase().replace(/[^A-Z0-9]/g, '');
  const showCode = c => c.slice(0, 4) + '-' + c.slice(4);
  function newCode() { const a = crypto.getRandomValues(new Uint8Array(8)); return [...a].map(x => CODE_CHARS[x % CODE_CHARS.length]).join(''); }
  async function boxId(code) { return hex(await crypto.subtle.digest('SHA-256', enc.encode('layby-pair-id|' + code))); }
  async function boxKey(code) {
    const base = await crypto.subtle.importKey('raw', enc.encode(code), 'PBKDF2', false, ['deriveKey']);
    return crypto.subtle.deriveKey({ name: 'PBKDF2', salt: enc.encode('layby-pair-key'), iterations: 150000, hash: 'SHA-256' }, base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
  }
  async function rpc(fn, body) {
    const r = await fetch(SB + fn, { method: 'POST', headers: { apikey: SB_KEY, 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
    if (!r.ok) throw new Error('rpc ' + r.status);
    return r.json();
  }
  async function pairSend(code) {
    const key = await boxKey(code), iv = crypto.getRandomValues(new Uint8Array(12));
    const data = enc.encode(JSON.stringify(setupData(true)));
    const ct = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, data));
    const all = new Uint8Array(12 + ct.length); all.set(iv); all.set(ct, 12);
    let s = ''; all.forEach(x => { s += String.fromCharCode(x); });
    return rpc('pair_put', { p_id: await boxId(code), p_data: btoa(s) });
  }
  async function pairOpen(code, b64s) {
    const all = Uint8Array.from(atob(b64s), ch => ch.charCodeAt(0));
    const plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: all.slice(0, 12) }, await boxKey(code), all.slice(12));
    return JSON.parse(new TextDecoder().decode(plain));
  }
  let pairTimer = 0;
  async function pairStart() {
    clearTimeout(pairTimer);
    const code = newCode(), id = await boxId(code), until = Date.now() + 10 * 60000;
    $('#pairBox').hidden = false; $('#pairCode').textContent = showCode(code); $('#pairState').textContent = t('Waiting for your phone…');
    const box = $('#pairQr'); box.textContent = '';
    try { new window.QRCode(box, { text: location.origin + location.pathname.replace(/[^/]*$/, '') + 'send/#' + code, width: 600, height: 600, correctLevel: window.QRCode.CorrectLevel.M }); } catch (_) {}
    const poll = async () => {
      if (view !== 'send' || $('#pairCode').textContent !== showCode(code)) return;
      if (Date.now() > until) { $('#pairState').textContent = t('The code has expired. Show a new one.'); $('#pairQr').textContent = ''; return; }
      try { const d = await rpc('pair_take', { p_id: id }); if (d) { $('#pairBox').hidden = true; askImport(await pairOpen(code, d)); return; } } catch (_) {}
      pairTimer = setTimeout(poll, 3000);
    };
    pairTimer = setTimeout(poll, 3000);
  }
  async function pairFromPhone(raw) {
    const code = normCode(raw);
    if (code.length !== 8) { toast(t('That code isn\'t valid.')); return; }
    try { await pairSend(code); toast(t('Sent to the car')); } catch (_) { toast(t('Couldn\'t reach Layby\'s server. Try again.')); }
  }
  $('#pairStart').addEventListener('click', () => { pairStart(); });
  $('#pairSend').addEventListener('click', () => { pairFromPhone($('#pairInput').value); });
  function sendFromHash() {
    const m = location.hash.match(/^#send=([A-Za-z0-9-]{8,9})$/); if (!m) return;
    history.replaceState(null, '', location.pathname);
    const dlg = el('div', 'dialog'), card = el('div', 'dialog-card');
    card.append(el('h2', null, t('Send this phone\'s setup to the car?')), el('p', null, showCode(normCode(m[1]))));
    const row = el('div', 'chips'), yes = el('button', 'action primary c-send', t('Send')), no = el('button', 'action control', t('Cancel'));
    row.append(yes, no); card.appendChild(row); dlg.appendChild(card); document.body.appendChild(dlg); yes.focus();
    no.addEventListener('click', () => dlg.remove());
    yes.addEventListener('click', () => { dlg.remove(); pairFromPhone(m[1]); });
  }

  // First visit with nothing saved yet: open on the phone code, so the car starts with the phone's setup.
  function firstRun() {
    if (store.get('welcomed', false)) return;
    if (store.get('favs', []).length || store.get('follows', []).length || store.get('m3u', []).length) { store.set('welcomed', true); return; }
    go('send'); $('#pairWelcome').hidden = false; $('#send').classList.add('first');
    $('#pairWelcome').insertBefore($('#pairBox'), $('#pairWelcome .chips')); pairStart();
  }
  // Back to the normal Send page: the code goes back to its panel.
  function endFirstRun() {
    store.set('welcomed', true); $('#pairWelcome').hidden = true; $('#send').classList.remove('first');
    $('#pairStart').parentNode.after($('#pairBox'));
  }
  $('#pairSkip').addEventListener('click', () => { endFirstRun(); clearTimeout(pairTimer); $('#pairBox').hidden = true; go('home'); });

  function renderSend() {
    const link = setupLink(), box = $('#qr'); box.textContent = '';
    try { new window.QRCode(box, { text: link, width: 600, height: 600, correctLevel: window.QRCode.CorrectLevel.L }); } catch (_) { box.textContent = '…'; }
    $('#sendSize').textContent = link.length > 1800 ? t('The code is long: if the car can\'t read it, open the link instead.') : '';
    $('#shareLink').hidden = !navigator.share;
  }
  $('#copyLink').addEventListener('click', async () => { try { await navigator.clipboard.writeText(setupLink()); toast(t('Link copied')); } catch (_) {} });
  $('#shareLink').addEventListener('click', () => { navigator.share({ title: 'Layby Web', url: setupLink() }).catch(() => {}); });
  async function importFromHash() {
    const m = location.hash.match(/^#import=([\w-]+)/); if (!m) return;
    let d; try { d = JSON.parse(unb64(m[1])); } catch (_) { return; }
    history.replaceState(null, '', location.pathname);
    askImport(d);
  }
  const str = (x, n) => typeof x === 'string' ? x.slice(0, n || 500) : '';
  const https = x => typeof x === 'string' && /^https?:\/\//i.test(x) && x.length < 4000;
  async function askImport(d) {
    if (!d || typeof d !== 'object') return;
    const arr = (x, n) => Array.isArray(x) ? x.slice(0, n) : [];
    const r = arr(d.r, 500).filter(x => typeof x === 'string' && /^[\w-]{8,64}$/.test(x)), p = arr(d.p, 500).filter(https);
    // each playlist with its own name, before anything is left out
    const mp = arr(d.m, 50).map((u, k) => [u, (Array.isArray(d.mn) ? d.mn : [])[k]]).filter(x => https(x[0])), pl = mp.map(x => x[0]);
    // 6.2.1: the phone also sends names and pictures, so the lists show at once without asking Radio Browser.
    const rs = arr(d.rs, 500).filter(x => x && typeof x.id === 'string' && https(x.u))
      .map(x => ({ id: str(x.id, 64), name: str(x.n, 200) || x.u, url: x.u, logo: https(x.l) ? x.l : '', country: '', codec: str(x.c, 40), br: 0 }));
    const pt = arr(d.pt, 500).filter(x => x && https(x.f)).map(x => ({ feed: x.f, title: str(x.t, 300) || x.f, img: https(x.i) ? x.i : '', author: str(x.a, 200) }));
    const nr = Math.max(r.length, rs.length), np = Math.max(p.length, pt.length);
    const dlg = el('div', 'dialog'), card = el('div', 'dialog-card');
    card.append(el('h2', null, t('Import the setup from your phone?')), el('p', null, t('%s stations, %s podcasts, %s playlists', nr, np, pl.length)));
    const row = el('div', 'chips'), yes = el('button', 'action primary c-radio', t('Import')), no = el('button', 'action control', t('Cancel'));
    row.append(yes, no); card.appendChild(row); dlg.appendChild(card); document.body.appendChild(dlg); yes.focus();
    no.addEventListener('click', () => dlg.remove());
    yes.addEventListener('click', async () => {
      dlg.remove();
      if (d.s && typeof d.s === 'object') { const x = d.s; if (x.unit === 'kmh' || x.unit === 'mph') unit = x.unit; if (x.lang === 'en' || x.lang === 'it') lang = x.lang;
        if (x.look === 'night' || x.look === 'day') look = x.look; if (typeof x.country === 'string' && /^[A-Z]{2}$/.test(x.country)) country = x.country; ['unit', 'lang', 'country', 'look'].forEach(k => store.set(k, { unit, lang, country, look }[k])); applyLook(); translate(); renderSettings(); }
      // Added to what's already here, in the phone's order; nothing is removed.
      const favs = store.get('favs', []);
      const addFav = s => { if (!favs.some(f => f.id === s.id)) favs.push(s); };
      rs.forEach(addFav);
      const missing = r.filter(id => !favs.some(f => f.id === id));
      store.set('favs', favs);
      if (missing.length) store.set('favsPending', [...new Set(store.get('favsPending', []).concat(missing))]);
      const fl = store.get('follows', []);
      pt.forEach(x => { if (!fl.some(f => f.feed === x.feed)) fl.push(x); });
      p.forEach(feed => { if (!fl.some(f => f.feed === feed)) fl.push({ feed, title: feed, img: '', author: '' }); });
      store.set('follows', fl);
      const ml = store.get('m3u', []);
      mp.forEach(([u, nm]) => { if (!ml.some(s => s.u === u)) { let n = str(nm, 80); if (!n) { try { n = new URL(u).hostname; } catch (_) { n = u; } } ml.push({ n, u }); } });
      store.set('m3u', ml);
      if (d.pd) premFromPhone(d.pd);
      endFirstRun(); await resolvePendingFavs();
      toast(t('Imported: %s stations, %s podcasts, %s playlists', nr, np, pl.length), 6000); radioLoaded = false; go('home');
    });
  }
  // Stations that came as ids only (or when Radio Browser didn't answer): looked up later, kept until found.
  async function resolvePendingFavs() {
    const ids = store.get('favsPending', []); if (!ids.length) return;
    try {
      const st = (await rb('/json/stations/byuuid?uuids=' + ids.slice(0, 200).map(encodeURIComponent).join(','))).map(station);
      const favs = store.get('favs', []); ids.forEach(id => { const s = st.find(x => x.id === id); if (s && !favs.some(f => f.id === id)) favs.push(s); });
      store.set('favs', favs); store.set('favsPending', ids.filter(id => !st.some(x => x.id === id)));
      if (view === 'radio') renderStations();
    } catch (_) {}
  }

  // ---------- Layby Premium on Layby Web (6.2.1): the same limits as the app ----------
  // Free: radio, podcasts, Live TV, Free TV, 3 streaming services of your choice and the cockpit's drive view while
  // moving. With Premium: every streaming service and the parked cockpit. Premium comes from a code (checked by
  // Layby's server for this browser, like a phone) or from the phone, when it's paired and has Premium.
  const PREM_FREE_STREAMING = 3;
  function premiumOn() { const p = store.get('premium', {}); return !!(p.forever || p.member || (p.until && p.until > Date.now())); }
  function webDevice() {
    let d = store.get('premDev', '');
    if (!/^[0-9a-f]{32}$/.test(d)) { d = hex(crypto.getRandomValues(new Uint8Array(16))); store.set('premDev', d); }
    return d;
  }
  const premTime = x => { if (!x) return 0; const v = Date.parse(String(x).replace(' ', 'T').replace(/([+-]\d\d)$/, '$1:00')); return isNaN(v) ? 0 : v; };
  function premKeep(j, dev) {
    const p = store.get('premium', {}), per = p.per || {};
    per[dev] = { forever: !!j.forever, until: premTime(j.until), member: !!j.member };
    const all = Object.values(per);
    store.set('premium', { per, forever: all.some(x => x.forever), member: all.some(x => x.member), until: Math.max(0, ...all.map(x => x.until || 0)), at: Date.now() });
  }
  async function premRedeem(raw) {
    let c = String(raw || '').trim().toUpperCase().replace(/[.,;)\]]+$/, '');
    const m = c.match(/([0-9A-Z]{4})[\s-]*([0-9A-Z]{4})[\s-]*([0-9A-Z]{4})$/); if (m) c = `LAYBY-${m[1]}-${m[2]}-${m[3]}`;
    try {
      const j = await rpc('redeem_premium2', { p_code: c, p_device: webDevice() });
      if (j && j.ok) { premKeep(j, webDevice()); return premiumOn() ? [true, t('Thank you! Premium is on in this browser.')] : [false, t('This code has already ended.')]; }
      if (j && j.reason === 'revoked') return [false, t('This code has been cancelled.')];
      if (j && j.reason === 'used') return [false, t('This code is already used on the maximum number of phones.')];
      return [false, t('That code isn\'t valid. Check it and try again.')];
    } catch (_) { return [false, t('Couldn\'t check the code. Check the connection and try again.')]; }
  }
  // Twice a day: what the server says about this browser's code and about the paired phone.
  async function premRefresh(force) {
    const p = store.get('premium', {}), devs = Object.keys(p.per || {});
    if (!devs.length || (!force && Date.now() - (p.at || 0) < 10 * 3600000)) return;
    for (const d of devs) { try { const j = await rpc('premium_status', { p_device: d }); if (j && j.ok) premKeep(j, d); } catch (_) {} }
    renderPremium(); if (view === 'stream') renderStream(); if (view === 'cockpit') cockpitGate();
  }
  function premFromPhone(dev) { if (typeof dev === 'string' && /^[0-9a-f]{32}$/.test(dev)) { const p = store.get('premium', {}); p.per = p.per || {}; if (!p.per[dev]) p.per[dev] = {}; store.set('premium', p); premRefresh(true); } }
  function renderPremium() {
    const on = premiumOn(), p = store.get('premium', {});
    $('#premState').textContent = on ? (p.forever || p.member ? t('On · thank you!') : t('On until %s · thank you!', new Date(p.until).toLocaleDateString(lang === 'it' ? 'it-IT' : 'en-GB'))) :
      t('Free: radio, podcasts, Live TV, Free TV, 3 streaming services and the cockpit while driving. Premium adds every streaming service and the parked cockpit.');
    $('#premForm').hidden = on;
    // as in the app: at the top of Settings until it's on, then last
    const row = $('.row.prem'), box = row.parentNode;
    if (on) box.appendChild(row); else box.insertBefore(row, box.firstChild);
  }
  $('#premGo').addEventListener('click', async () => { const [ok, msg] = await premRedeem($('#premCode').value); toast(msg, 6000); if (ok) { $('#premCode').value = ''; renderPremium(); } });
  // The free streaming services: the first 3 you open (change them with Choose again).
  function streamAllowed(s) {
    if (premiumOn()) return true;
    const picks = store.get('freeStreams', []);
    if (picks.includes(s.u)) return true;
    if (picks.length < PREM_FREE_STREAMING) { picks.push(s.u); store.set('freeStreams', picks); toast(t('%s is one of your %s free services (%s left).', s.n, PREM_FREE_STREAMING, PREM_FREE_STREAMING - picks.length), 5000); return true; }
    return false;
  }
  $('#premReset').addEventListener('click', () => { store.set('freeStreams', []); toast(t('Pick your 3 free services again in Streaming.')); if (view === 'stream') renderStream(); });
  // Parked cockpit: Premium. The drive view while moving stays free.
  function cockpitGate() {
    const lock = !premiumOn() && parked();
    $('#ckLock').hidden = !lock; $('.cockwrap').hidden = lock; $('#ckNext').parentNode.hidden = lock;
    return lock;
  }
  renderPremium(); premRefresh(false);

  // ---------- rotary knobs and arrow keys ----------
  document.addEventListener('keydown', e => {
    if (!['ArrowDown', 'ArrowUp', 'ArrowLeft', 'ArrowRight'].includes(e.key)) return;
    const a = document.activeElement;
    if (a && (a.tagName === 'INPUT' || a.tagName === 'SELECT')) return;
    const scope = $('.dialog') || (!$('#more').hidden && $('#more')) || (!$('#video').hidden && $('#video')) || document;
    const items = $$('button,a[href],input,select,[tabindex="0"]', scope).filter(x => x.offsetParent !== null && !x.closest('[hidden]'));
    if (!items.length) return;
    const i = items.indexOf(a), d = e.key === 'ArrowDown' || e.key === 'ArrowRight' ? 1 : -1;
    items[(i + d + items.length) % items.length].focus(); e.preventDefault();
  });

  // ---------- settings ----------
  const applyLook = () => { document.documentElement.classList.toggle('day', look === 'day'); document.documentElement.classList.toggle('reduced', motion === 'reduced'); };
  function renderSettings() {
    $$('[data-unit]').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.unit === unit)));
    $$('[data-lang]').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.lang === lang)));
    $$('[data-look]').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.look === look)));
    $$('[data-wake]').forEach(b => b.setAttribute('aria-pressed', String((b.dataset.wake === '1') === wakeOn)));
    $$('[data-motion]').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.motion === motion)));
    const sel = $('#country'); sel.textContent = '';
    const codes = ['AT', 'BE', 'CH', 'DE', 'ES', 'FR', 'GB', 'IE', 'IT', 'MC', 'NL', 'PL', 'PT', 'TR', 'US', 'CA', 'AU', 'BR', 'MX', 'AR', 'SE', 'NO', 'DK', 'FI', 'GR', 'RO', 'CZ', 'HU', 'CN', 'SA', 'AE'];
    if (!codes.includes(country)) codes.push(country);
    codes.map(c => [c, countryName(c)]).sort((a, b) => a[1].localeCompare(b[1])).forEach(([c, n]) => {
      const o = el('option', null, n); o.value = c; o.selected = c === country; sel.appendChild(o);
    });
  }
  $$('[data-unit]').forEach(b => b.addEventListener('click', () => { unit = b.dataset.unit; store.set('unit', unit); renderSettings(); driveChanged(); }));
  $$('[data-lang]').forEach(b => b.addEventListener('click', () => { lang = b.dataset.lang; store.set('lang', lang); translate(); renderSettings(); tick(); driveChanged(); showNow(); radioLoaded = false; }));
  $$('[data-look]').forEach(b => b.addEventListener('click', () => { look = b.dataset.look; store.set('look', look); applyLook(); renderSettings(); }));
  $$('[data-motion]').forEach(b => b.addEventListener('click', () => { motion = b.dataset.motion; store.set('motion', motion); applyLook(); renderSettings(); }));
  $$('[data-wake]').forEach(b => b.addEventListener('click', () => { wakeOn = b.dataset.wake === '1'; store.set('wake', wakeOn); renderSettings(); wake(); }));
  $('#country').addEventListener('change', e => { country = e.target.value; store.set('country', country); radioLoaded = false; });
  $('#wipe').addEventListener('click', () => {
    const dlg = el('div', 'dialog'), card = el('div', 'dialog-card'); dlg.setAttribute('role', 'dialog'); dlg.setAttribute('aria-modal', 'true');
    card.append(el('h2', null, t('Delete everything?')), el('p', null, t('Favourites, podcasts, playlists and settings saved in this browser will be removed.')));
    const row = el('div', 'chips'), no = el('button', 'action control', t('Cancel')), yes = el('button', 'action control danger', t('Delete'));
    row.append(no, yes); card.appendChild(row); dlg.appendChild(card); document.body.appendChild(dlg); no.focus(); // safe default
    no.addEventListener('click', () => { dlg.remove(); $('#wipe').focus(); });
    yes.addEventListener('click', () => { store.wipe(); fileText = null; dlg.remove(); toast(t('Deleted')); setTimeout(() => location.reload(), 800); });
  });

  // ---------- add to home screen, offline shell ----------
  let installEvt = null;
  window.addEventListener('beforeinstallprompt', e => { e.preventDefault(); installEvt = e; $('#installBtn').hidden = false; });
  $('#installBtn').addEventListener('click', () => { if (installEvt) { installEvt.prompt(); installEvt = null; $('#installBtn').hidden = true; } });
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});

  applyLook(); translate(); renderSettings(); tick(); driveChanged(); go('home'); const openedWithLink = !!location.hash; importFromHash(); sendFromHash(); if (!openedWithLink) firstRun();
})();
