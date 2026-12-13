# Prove

## Automatiche
| Prova | Dove | Esito |
| --- | --- | --- |
| `AdClassifierTest` (8 casi: flag, ID `spotify:ad:`, titolo localizzato, brano chiamato "Advertisement", episodi) | JVM, locale e CI | ✅ 8/8 |
| Compilazione debug e release (R8, firma) | Locale (JDK 17, AGP 8.6.1) e CI | ✅ |

## Su dispositivo reale
Samsung Galaxy S21 (SM-G991B), Android 15, Spotify 9.2.6.2785, account Free,
Shizuku 13.6 avviato da ADB (come utente `shell`, senza root).

| Prova | Esito |
| --- | --- |
| Spotify pubblica l'annuncio nella sessione multimediale | ✅ titolo "Anuncio", sottotitolo "1 de 1" |
| `cmd media_session dispatch play` dopo `am force-stop` | ❌ la chiusura forzata annulla il PendingIntent di Spotify: serve il tasto PLAY diretto al ricevitore |
| Riavvio con "Prova un riavvio adesso" (Spotify chiuso) | ✅ musica ripresa in 2,8 s, in background, senza aprire Spotify |
| Prima pubblicità reale (25 s) | ✅ riconosciuta da flag `ADVERTISEMENT` e ID `spotify:ad:` · ❌ salto: due difetti, corretti (vedi sotto) |
| Riavvio di prova dopo le correzioni (Spotify in riproduzione) | ✅ musica ripresa in 1,4 s |
| Seconda pubblicità reale, con le correzioni (11/12/2026 02:09) | ✅ **saltata: musica ripresa in 1,5 s** ("Currulao"); dopo il salto volume non muto, `PLAY_AUDIO allow`, Spotify in riproduzione |
| Pubblicità reale con playlist italiana "New Music Friday Italia" (02:24) | ✅ **saltata in 1,4 s**. Prima: "TU RICORDATI" (Shablo), "CELL&CELL"; annuncio di 25 s; dopo: "C'ERA UNA VOLTA (feat. Vale Pain)" di Korbe. La notifica di Spotify conferma la stessa playlist (`android.subText` = "New Music Friday Italia") |

### Prova lunga: 3 ore di ascolto continuo (11/12/2026, 02:37 → 05:37)
Playlist "New Music Friday Italia" in riproduzione per tutto il tempo, telefono
collegato al PC (alimentato), schermo spento. Registro di Still (`logcat -s Still`)
e un campione ogni 5 minuti di stato del lettore, playlist (`android.subText`
della notifica di Spotify), muto, `PLAY_AUDIO`, Shizuku e CPU del processo.

| Misura | Esito |
| --- | --- |
| Pubblicità riconosciute | 24 (tutte dal flag `ADVERTISEMENT`): "Anuncio", "Android", "BVLGARI", "azar", "Paypal", "Crodino", "Euronics"… da 15 a 30 s |
| Pubblicità saltate | ✅ **24 su 24**, nessun tentativo fallito, nessun ripiego sul muto |
| Tempo per tornare alla musica | da 1,3 a 1,6 s (quasi sempre 1,4 s) |
| Stessa playlist dopo il salto | ✅ 36 campioni su 36 in "New Music Friday Italia" (l'unico campione vuoto, 04:17:28, è caduto durante un riavvio) |
| Volume lasciato muto | ✅ mai: `PLAY_AUDIO allow` e musica non muta in tutti i campioni fuori dai riavvii |
| Processo di Still | ✅ sempre lo stesso (pid 24524), mai chiuso dal sistema; Shizuku sempre attivo |
| CPU di Still | 7,1 s in 3 ore (712 tick a 100 Hz), cioè circa lo 0,07% |
| Pubblicità evitate | circa 8 min 50 s di annunci (somma delle durate dichiarate; un blocco può contenerne più di uno, quindi probabilmente di più) |

Durante la prova il volume della musica è stato portato a 0: non cambia
nulla per Still, che legge la sessione di Spotify e non l'audio.

### Debug wireless dentro Still, senza Shizuku (11/12/2026)
Stesso S21 (One UI, Android 15). Associazione fatta seguendo la guida dell'app.

| Prova | Esito |
| --- | --- |
| Guida: Still apre le Opzioni sviluppatore già posizionate su "Debug wireless" | ✅ (`:settings:fragment_args_key=toggle_adb_wireless`; la pagina interna non si apre direttamente) |
| Codice di 6 cifre scritto nella notifica di Still | ✅ associazione riuscita, notifica "Fatto!" |
| Prima connessione dopo l'associazione | ❌ poi ✅: il telefono non risponde alle ricerche mDNS di `_adb-tls-connect` (annuncia la porta solo all'accensione). Ora Still registra la porta mentre l'utente accende il debug wireless e, se non basta, prova le porte in ascolto su 127.0.0.1 |
| Ricezione del codice | ❌ poi ✅: il ricevitore bloccava oltre 10 s (ANR, processo chiuso). Ora lavora su un thread |
| Riavvio di prova con il debug wireless | ❌ 9,5 s poi ✅ **1,6 s**: la libreria a volte non segnala la chiusura del comando; ora Still si ferma alla riga con il codice di uscita |
| Pubblicità reale prima che Still fosse collegato | ✅ silenziata (ripiego), volume ripristinato a fine annuncio |
| `WRITE_SECURE_SETTINGS` concesso da Still a sé stesso | ✅ |
| **Riavvio del telefono** | ✅ debug wireless riacceso da Still senza tocchi, Still ricollegato (connessione 127.0.0.1 → adbd del processo di Still), riavvio di prova in 2,0 s |
| Versione release (R8, firmata): associazione con debug wireless già acceso | ✅ porta trovata cercando sul telefono; riavvio di prova in 1,8 s |

Da sapere: finché Still è collegato Android mostra la notifica di sistema
"Debug wireless connesso" (con "tocca per disattivare"). Risolto nella 0.3.0, sotto.

### Processo di supporto: niente più notifica "Debug wireless connesso" (0.3.0, 11/12/2026)
Still si collega solo per avviare `still_helper` (app_process dal suo APK), poi si scollega.

| Prova | Esito |
| --- | --- |
| Avvio del processo di supporto dopo l'aggiornamento | ❌ poi ✅: errore di sintassi nel comando (`& ;`) e segreto visibile nel registro di adbd. Ora il comando finisce con un a capo e il segreto passa dallo standard input (segreto rigenerato) |
| Notifica di sistema "Debug wireless connesso" | ✅ sparita: nessuna connessione di Still verso adbd dopo l'avvio |
| Riavvio di prova tramite il processo di supporto | ✅ **1,4 s** (con il collegamento diretto erano 1,6–1,8 s), nessun comando passato da adbd |
| Wi-Fi spento (debug USB acceso) | ✅ il processo di supporto resta attivo ed esegue i comandi; Spotify non ripartiva solo perché i dati mobili erano spenti (nessuna rete) |
| Riavvio del telefono (1ª prova) | ❌ dopo lo sblocco Still ha riacceso il debug wireless e si è collegato, ma il processo di supporto non partiva (notifica tornata). Causa: chiudendo la connessione subito dopo il comando, Android a volte chiudeva il processo prima che uscisse dalla sessione (`setsid`). Ora il comando aspetta che `still_helper` esista; il segreto passa da un file in `Android/data` di Still (cancellato subito) |
| Avvio del processo di supporto dopo la correzione | ✅ 5 su 5, circa 1 s, nessuna connessione di Still rimasta aperta |
| Riavvio del telefono (2ª prova) | ✅ dopo lo sblocco Still parte, riaccende il debug wireless, avvia `still_helper` in 3 s e si scollega. La notifica "Debug wireless connesso" vista subito dopo era del PC di prova (si ricollega da solo via mDNS): scollegato il PC, sparita |

### Altre versioni di Android, su emulatore (0.4.0, 11/12/2026)
Emulatori ufficiali Google APIs x86_64 (Pixel 6), configurazione fatta dall'app come farebbe un utente: 7 tocchi su "Numero build", **Inizia**, debug wireless acceso con "Consenti sempre su questa rete", codice di 6 cifre scritto nella notifica di Still. Spotify c'è solo su Android 11 (le immagini 13 e 16 non eseguono app ARM) e senza account, quindi niente musica né pubblicità vere: si verifica la configurazione e il processo di supporto.

| Prova | Android 11 | Android 13 | Android 16 |
| --- | --- | --- | --- |
| Opzioni sviluppatore aperte su "Debug wireless" | ✅ | ✅ (con la richiesta del permesso notifiche prima) | ✅ (la prima apertura di Impostazioni, ancora in caricamento, non scorre fino alla riga; la seconda sì) |
| Associazione con il codice nella notifica | ✅ | ✅ notifica "Fatto!" | ✅ notifica "Fatto!" |
| Processo di supporto avviato, Still scollegato, niente notifica "Debug wireless connesso" | ❌ poi ✅: su Android 11 la shell non legge `Android/data`, il segreto non arrivava. Ora il processo parte con una chiave usa e getta e Still la sostituisce subito | ✅ | ✅ |
| Comandi eseguiti dal processo di supporto (salto di prova) | ✅ nessun comando passa da adbd; Spotify non riparte solo perché non ha un account | - | - |
| Riavvio | ⚠️ Android ripropone "Consentire il debug wireless su questa rete?" a ogni riavvio (non ricorda "Consenti sempre"); dopo **Consenti** Still riparte da solo | ✅ 3 riavvii su 3, processo di supporto in 6-7 s | ✅ 2 riavvii su 2, in 9-10 s |

Corretti durante queste prove: un secondo processo di supporto rimasto attivo dopo due avvii ravvicinati (ora Still chiude quelli vecchi prima di avviarne uno); dopo un riavvio il primo tentativo arriva prima del Wi-Fi (ora riprova a 4, 10, 20 e 40 s oltre che al ritorno del Wi-Fi).

### Nuovo aspetto "poster a due inchiostri" (0.4.0)
Verificato sul S21 (release): in attesa (mezzatinta verde), musica (verde pieno), salto (il disco rosso attraversa il verde, sovrapposizione gialla), spento (solo contorni), testo grande di sistema 1,3 senza tagli. Revisione indipendente in due giri: tutte le correzioni applicate. Lo stato "pubblicità in corso" fermo (rosso sopra il verde) è verificato solo dal codice, non con una pubblicità vera.

### Ancora da verificare
- Android 11 su un telefono vero: se anche lì la rete va riconfermata a ogni riavvio.
- Debug USB spento e Wi-Fi che si stacca: Android probabilmente chiude il processo di supporto insieme ad adbd; Still lo riavvia quando torna il Wi-Fi e nel frattempo silenzia.
- Debug wireless su altre marche (Pixel, Xiaomi…) e su reti Wi-Fi nuove (Android chiede di nuovo il consenso per la rete).
- Cuffie Bluetooth e Android Auto durante il salto.
- Consumo di batteria in una giornata di ascolto.

### Difetti trovati con la prima pubblicità reale e corretti
1. Dopo `am force-stop` la vecchia sessione di Spotify invia ancora un ultimo
   stato "pubblicità": veniva scambiato per la nuova sessione. Ora conta solo
   una sessione con un token diverso.
2. Con Shizuku, `Process.waitFor(timeout)` fallisce ("process hasn't exited"):
   i comandi partivano ma risultavano falliti, e il muto ripiegava sul volume
   generale. Ora l'attesa usa `waitFor()` su un thread separato.
3. Il volume generale restava muto se Spotify non ripartiva. Ora il volume
   torna quando Spotify si chiude e comunque dopo la durata dell'annuncio + 10 s.

### Velocità del salto (13/12/2026, versione 0.4.0)
Samsung Galaxy S21, Android 15, account Free, debug wireless associato dentro Still.
Tempo misurato da Still: dall'annuncio rilevato alla musica che riprende.

| Versione | Pubblicità reali | Tempi | Media |
| --- | --- | --- | --- |
| Prima dell'ottimizzazione | 7 | 2,6 · 1,6 · 2,0 · 2,0 · 1,9 · 2,0 · 1,9 s | ~2,0 s |
| Dopo (Spotify chiuso prima del muto, play appena il brano è caricato) | 5 | 1,5 · 1,6 · 1,4 · 1,5 · 1,3 s | ~1,45 s |

Circa 1 s del tempo rimasto è Spotify che si avvia, si collega e carica il brano.
Senza Wi-Fi: l'assistente già avviato continua a funzionare; l'hotspot del telefono stesso
non basta per attivare il debug wireless (Android: "Not connected to any wireless network").

