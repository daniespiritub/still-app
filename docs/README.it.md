# Still per Android

Still segue Spotify (l'app ufficiale, non modificata) e, quando parte una
pubblicità, la **salta**: chiude Spotify e lo fa ripartire in background, così
Spotify dimentica la pausa pubblicitaria che teneva in memoria e la musica
riprende da sola. Se il salto non è possibile, Still **silenzia solo Spotify**
finché l'annuncio non finisce e poi rimette il volume.

Nessuna modifica a Spotify, nessuna credenziale Spotify.

> Le condizioni d'uso di Spotify vietano di aggirare la pubblicità. Usare Still
> è a tuo rischio.

## Come funziona

| Parte | Come | Permesso |
| --- | --- | --- |
| Riconoscere l'annuncio | Legge la sessione multimediale di Spotify: flag `ADVERTISEMENT`, ID `spotify:ad:`, titolo localizzato ("Anuncio", "Advertisement"…) solo se l'ID non è un brano | Accesso alle notifiche |
| Saltare | `am force-stop` di Spotify, permesso temporaneo in background (`deviceidle tempwhitelist`), tasto PLAY inviato al ricevitore multimediale di Spotify, poi `cmd media_session dispatch play` finché la musica non riparte | **Debug wireless** del telefono (Android 11+, associato una volta dentro Still), oppure Shizuku o root |
| Silenziare (solo ripiego) | Non si sceglie: Still lo usa da solo quando il salto non è possibile (nessun permesso, in auto, tre salti falliti di fila). `appops PLAY_AUDIO ignore` solo per Spotify; senza permessi speciali, muto del volume musica | Debug wireless/Shizuku/root, oppure nessuno |
| Dopo un riavvio | Solo se attivi *Riattiva dopo un riavvio*: con `WRITE_SECURE_SETTINGS` (che Still si concede solo in quel momento e restituisce quando la disattivi o fermi l'assistente) riaccende il debug wireless quando c'è il Wi-Fi e riavvia il suo processo di supporto | - |
| Restare attivo | Il servizio di ascolto delle notifiche è tenuto in vita da Android e ricollegato dopo un riavvio; esenzione dall'ottimizzazione batteria | Batteria |
| In auto | Con Android Auto attivo usa il muto, perché il riavvio di Spotify può far ripartire lo schermo dell'auto | - |

Lavora solo quando Spotify cambia brano o stato: nessun controllo periodico.

## Installazione

1. Installa `Still.apk` (dalla pagina *Actions* › artefatto **Still-apk**, o da
   una *Release*).
2. Apri Still: la schermata **Configura Still** ha tre passi.
   1. **Consenti** l'accesso alle notifiche.
   2. **Attiva il salto delle pubblicità** › **Inizia**. Still apre le Opzioni
      sviluppatore già su *Debug wireless*: attivalo (spunta *Consenti sempre su
      questa rete*), tocca l'opzione per associare un dispositivo con un codice e
      scrivi le 6 cifre nella notifica di Still. Se le Opzioni sviluppatore sono
      nascoste, Still spiega come sbloccarle (7 tocchi su *Numero build*).
   3. **Consenti** l'uso senza limiti della batteria.
3. Fatto: Still è acceso e salta le pubblicità. Finché l'assistente è attivo lo vedi
   nell'app e in una notifica, con il pulsante *Ferma*. Android spegne il debug
   wireless a ogni riavvio: Still lo riaccende da solo solo se attivi *Riattiva dopo
   un riavvio* (serve il Wi-Fi acceso).

Chi ha già Shizuku o il root può usarli da *Usi già Shizuku o il root?*.

*Prova un riavvio adesso* e il *Registro attività* esistono solo nelle build di
debug: la versione pubblicata non li contiene.

### Come Still usa il debug wireless

Still si associa al debug wireless come farebbe un computer (chiave RSA generata
sul telefono, nella memoria privata dell'app), si collega a `127.0.0.1` e
esegue solo i suoi comandi: chiudere/riavviare Spotify, silenziarlo e, se lo
attivi tu, concedere o togliere a sé stesso il permesso `WRITE_SECURE_SETTINGS`. Il telefono annuncia la porta
via mDNS solo quando il debug wireless si accende; se Still non la riceve, prova
le porte in ascolto su `127.0.0.1`.

Still resta collegato solo il tempo di avviare il suo **processo di supporto**
(`still_helper`): un piccolo programma Java del suo stesso APK, avviato con
`app_process` e quindi con gli stessi permessi della shell. Poi si scollega, così
Android toglie la notifica di sistema *Debug wireless connesso*, e manda i
comandi al processo di supporto. Finché è attivo, Still lo mostra nell'app e in
una notifica con il pulsante *Ferma*:

- ascolta solo su `127.0.0.1`, su una porta scelta da Still;
- esegue solo le operazioni fisse di Still (elenco `Op` in `Shell.kt`), chiamate
  per nome: non accetta testo di comandi, quindi non è una shell generica;
- risponde solo se la richiesta è firmata con il segreto di Still
  (HMAC-SHA256 su una sfida casuale nuova a ogni richiesta), che resta nella
  memoria privata dell'app. Il processo parte con una chiave usa e getta (la
  riga di comando finisce nel registro di sistema di adbd) e Still la sostituisce
  subito con il segreto vero, attraverso il canale firmato;
- si chiude quando Still viene disinstallato o aggiornato (la nuova versione
  avvia il suo), quando tocchi *Ferma* e al riavvio del telefono.

Una volta avviato non serve più il Wi-Fi. Se il processo di supporto non parte,
Still esegue i comandi direttamente sul debug wireless e la notifica resta.

## Compilare

Serve il JDK 17 e l'Android SDK 35.

```bash
./gradlew testDebugUnitTest assembleRelease
```

La firma di release legge `signing.properties` (non versionato):

```properties
storeFile=C:/percorso/still-release.jks
storePassword=…
keyAlias=still
keyPassword=…
```

In CI la stessa chiave si passa con i secret `STILL_KEYSTORE_B64` (il file .jks
in base64), `STILL_KEYSTORE_PASSWORD`, `STILL_KEY_ALIAS`, `STILL_KEY_PASSWORD`.
Senza secret la CI produce l'APK di debug e quello di release non firmato.

## Licenza

Copyright (C) 2026 danivex

Still è software libero con licenza **GNU GPL v3.0 o successiva** ([LICENSE](../LICENSE)),
con tre **condizioni aggiuntive** consentite dalla sezione 7 della GPL
([ADDITIONAL_TERMS.md](../ADDITIONAL_TERMS.md)):

1. mantenere il credito *"Based on Still by danivex"*, anche nella schermata Info o crediti
   della propria versione, se ce l'ha;
2. indicare chiaramente che una versione modificata è modificata e non presentarla come
   l'originale;
3. nessun diritto sul nome "Still" né sulla sua icona: ogni versione deve avere nome e icona
   propri.

Se Still ti è utile o ne fai una tua versione, lascia una ⭐ al repository: è una richiesta,
non una condizione.

## Licenze di terze parti

Elenco completo, versioni e testi: [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) e la
cartella [LICENSES](../LICENSES).


| Libreria | Uso | Licenza |
| --- | --- | --- |
| [libadb-android](https://github.com/MuntashirAkon/libadb-android) 3.1.1 | Protocollo ADB e associazione | Apache-2.0 (doppia licenza, scelta Apache) |
| [spake2-java](https://github.com/MuntashirAkon/spake2-java) (dipendenza di libadb) | SPAKE2 per l'associazione, libreria nativa separata (`libspake2.so`, da spake2-c) | LGPL-3.0 (parti di spake2-c con altre licenze; vedi il repository) |
| [Bouncy Castle](https://www.bouncycastle.org/) 1.87 | Certificato della chiave di Still | Bouncy Castle Licence (tipo MIT) |
| [AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) | Accesso all'esportatore TLS di sistema per l'associazione | Apache-2.0 |
| [Shizuku API](https://github.com/RikkaApps/Shizuku-API) | Metodo alternativo | MIT |

## Prove

Vedi [TEST.md](TEST.md): misure reali su Samsung Galaxy S21
(Android 15, Spotify 9.2.6, account Free).
