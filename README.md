# GymLog

App Android per tenere traccia degli allenamenti: esercizi, gruppi, allenamenti, diario, statistiche, peso corporeo e timer di riposo. Funziona **senza internet**: i dati restano sul telefono. Tutto in italiano.

## Installare l'app (APK)

1. Apri la pagina delle **[Release](../../releases/latest)** di questa repo dal telefono.
2. Scarica il file **`GymLog-vX.Y.Z.apk`** (l'ultima versione).
3. Aprilo: Android chiede di consentire l'installazione da questa fonte (**«Consenti da questa fonte»** / «Origini sconosciute») — attivalo solo per il browser o l'app che hai usato per scaricare.
4. Tocca **Installa**. Per aggiornare, installa la versione nuova sopra quella vecchia: i dati restano.

L'APK è firmato sempre con la stessa chiave, quindi gli aggiornamenti si installano senza disinstallare.

## Cosa c'è

- **Diario**: calendario o elenco, ultimi 3 allenamenti, attività (es. Corsa), stelline.
- **Allenamenti**: gruppi di esercizi con valori condivisi, riscaldamento facoltativo, «Cosa allenare oggi», esecuzione con spunte, peso −/+ 2,5 kg e timer di riposo.
- **Esercizi**: scheda con gruppi muscolari, attrezzo, efficacia, istruzioni; cestino.
- **Statistiche** e **Peso corporeo** (con grafico della media settimanale).
- **Backup**: file JSON con tutti i dati (e CSV per Excel), ripristino con copia di sicurezza automatica. Ti ricorda il backup dopo 30 giorni e il peso dopo 15.

## Batteria e privacy

Nessuna pubblicità, nessun tracciamento, nessun servizio in background. Il timer di riposo conta sull'orario di fine; se esci dall'app con il timer attivo compare una notifica silenziosa con il conto alla rovescia. Lo schermo resta acceso solo durante un allenamento in corso.

## Per chi sviluppa

Kotlin, Jetpack Compose (Material 3), Room, Navigation Compose. `minSdk 31`.

```
./gradlew testDebugUnitTest assembleDebug
```

- Ad ogni push su `main` GitHub Actions compila e controlla l'app (`.github/workflows/build.yml`).
- Ogni tag `vX.Y.Z` crea una Release con l'APK firmato `GymLog-vX.Y.Z.apk` (`.github/workflows/release.yml`). La versione nel tag deve essere uguale a `appVersionName` in `app/build.gradle.kts`.
- La chiave di firma è nei *secrets* della repo (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`): **non** va mai messa nel codice e **non** va cambiata, altrimenti gli aggiornamenti non si installano più sopra la versione precedente.

## Crediti

Font **Barlow** e **Barlow Condensed** (Jeremy Tribby), licenza SIL Open Font License 1.1 — vedi `app/licenses/Barlow-OFL.txt`.
