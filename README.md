# GymLog

App Android per tenere traccia degli allenamenti: esercizi, gruppi, allenamenti, diario, statistiche, peso corporeo e timer di riposo. Funziona **senza internet**: i dati restano sul telefono (internet serve solo al backup su Google Drive, se lo accendi). Tutto in italiano.

## Installare l'app (APK)

1. Apri la pagina delle **[Release](../../releases/latest)** di questa repo dal telefono.
2. Scarica il file **`GymLog-vX.Y.Z.apk`** (l'ultima versione).
3. Aprilo: Android chiede di consentire l'installazione da questa fonte (**«Consenti da questa fonte»** / «Origini sconosciute») — attivalo solo per il browser o l'app che hai usato per scaricare.
4. Tocca **Installa**. Per aggiornare, installa la versione nuova sopra quella vecchia: i dati restano.

L'APK è firmato sempre con la stessa chiave, quindi gli aggiornamenti si installano senza disinstallare.

## Cosa c'è

- **Diario**: calendario o elenco, ultimi 3 allenamenti, attività (es. Corsa), stelline.
- **Allenamenti**: gruppi di esercizi con valori condivisi, riscaldamento facoltativo, «Cosa allenare oggi», esecuzione con spunte, peso con − e + e timer di riposo. Il peso è in kg oppure in un'unità creata da te (es. «PS», il numero del peso sulla macchina): si sceglie per ogni esercizio toccando la sigla accanto al numero.
- **Esercizi**: scheda con gruppi muscolari, attrezzo, efficacia, istruzioni; cestino.
- **Statistiche** e **Peso corporeo** (con grafico della media settimanale).
- **Backup**: automatico su **Google Drive** una volta a settimana (con il Wi-Fi, cartella «GymLog backup», restano gli ultimi 3), oppure su file JSON quando lo chiedi tu (e CSV per Excel). Ripristino con copia di sicurezza automatica. Ti ricorda il backup dopo 30 giorni e il peso dopo 15.

## Batteria e privacy

Nessuna pubblicità, nessun tracciamento. L'unico lavoro in background è il controllo giornaliero del backup su Drive, solo se lo accendi e solo con il Wi-Fi; l'app vede su Drive solo i file che crea lei (permesso `drive.file`). Il timer di riposo conta sull'orario di fine; se esci dall'app con il timer attivo compare una notifica silenziosa con il conto alla rovescia. Lo schermo resta acceso solo durante un allenamento in corso.

## Per chi sviluppa

Kotlin, Jetpack Compose (Material 3), Room, Navigation Compose. `minSdk 31`.

```
./gradlew testDebugUnitTest assembleDebug
```

- Ad ogni push su `main` GitHub Actions compila e controlla l'app (`.github/workflows/build.yml`).
- **Release automatica**: quando su `main` arriva un `appVersionName` (in `app/build.gradle.kts`) che non ha ancora la sua Release, GitHub crea da solo il tag `vX.Y.Z` e la Release con l'APK firmato `GymLog-vX.Y.Z.apk` (`.github/workflows/release.yml`). Per pubblicare basta unire la PR che cambia la versione. Funziona ancora anche creando a mano un tag o una Release dal sito (la versione deve essere uguale al tag).
- La chiave di firma è nei *secrets* della repo (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`): **non** va mai messa nel codice e **non** va cambiata, altrimenti gli aggiornamenti non si installano più sopra la versione precedente.

### Backup su Google Drive (configurazione una tantum)

Il backup usa l'autorizzazione di Google Play Services con il permesso `drive.file`, come FilmShelf e ABK Player. Nel progetto Google Cloud già usato per quelle app:

1. **API e servizi → Libreria**: la *Google Drive API* deve essere attiva.
2. **Credenziali → Crea credenziali → ID client OAuth → Android**: nome pacchetto `it.clubaudiolibro.gymlog` e impronta **SHA-1** della chiave di firma della release (`keytool -list -v -keystore <file.jks> -alias <alias>`). Per provare una build di debug serve un secondo client con lo SHA-1 della chiave di debug.
3. Se la *schermata consenso OAuth* è in modalità «Test», l'account Google che usi deve essere tra gli utenti di test.

Nel codice non c'è nessuna chiave: Google riconosce l'app da pacchetto + SHA-1. Se manca il client, l'app mostra «Google non riconosce l'app (errore 10)».

## Crediti

Font **Barlow** e **Barlow Condensed** (Jeremy Tribby), licenza SIL Open Font License 1.1 — vedi `app/licenses/Barlow-OFL.txt`.
