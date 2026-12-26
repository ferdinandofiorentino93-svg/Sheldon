# Sheldon — Android Image Organizer

Sheldon è un gestore locale delle immagini per Android. Non crea una galleria separata: legge la libreria indicizzata da Android e sposta i file nelle cartelle reali del dispositivo.

## Funzioni iniziali

- Scansione delle immagini locali tramite MediaStore.
- Classificazione per fotocamera, screenshot, download, creazioni digitali, immagini modificate, social/messaggistica e immagini da verificare.
- Analisi locale di nome, cartella, applicazione proprietaria e metadati EXIF quando disponibili.
- Indicazione della confidenza e della motivazione della classificazione.
- Correzione manuale della categoria; le correzioni vengono ricordate localmente per le immagini interessate.
- Ricerca, filtri per categoria e selezione multipla.
- Spostamento reale in `Pictures/Sheldon/<raccolta>/`, con aggiornamento del percorso MediaStore: le immagini restano visibili nelle gallerie Android.
- Eliminazione tramite la richiesta di conferma di Android.

## Privacy e permessi

L'elaborazione avviene sul dispositivo. Sheldon non invia immagini a servizi cloud e non richiede un account.

Android controlla l'accesso alle immagini. Su Android 14 e successivi è possibile concedere l'accesso completo oppure soltanto alle immagini selezionate. Per organizzare tutta la libreria occorre scegliere l'accesso completo. Prima di spostare o eliminare file, Android mostra la propria richiesta di autorizzazione.

## Requisiti

- Android 11 (API 30) o superiore.
- JDK 17.
- Gradle 8.9.
- Android SDK Platform 35.

## Build locale

```bash
gradle assembleDebug
```

APK generato in:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions esegue automaticamente la build a ogni push su `main` e pubblica l'APK come artifact del workflow.

## Limiti della classificazione

La provenienza non è sempre ricostruibile con certezza: alcune app rimuovono i metadati, rinominano i file o salvano immagini in cartelle generiche. In questi casi Sheldon usa la categoria **Da verificare** invece di presentare un'ipotesi come certa. La classificazione è basata su regole locali e non su un modello IA remoto.
