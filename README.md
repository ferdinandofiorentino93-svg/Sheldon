# Sheldon — Android Image Organizer

Sheldon è un gestore locale delle immagini per Android. Non crea una galleria separata: legge la libreria indicizzata da Android e sposta i file nelle cartelle reali del dispositivo.

## Funzioni iniziali

- Scansione delle immagini locali tramite MediaStore.
- Classificazione per foto, screenshot, download, creazioni digitali/IA, disegni, meme, scansioni, documenti, immagini modificate, social/messaggistica e immagini da verificare.
- Analisi locale con segnali pesati: nome, cartella, app proprietaria e metadati EXIF quando disponibili.
- Rilevamento prudente di screenshot, social/chat, download, fotoritocco, creazioni digitali/IA, disegni, meme, scansioni e documenti usando indizi locali; in caso di segnali contrastanti l'immagine viene lasciata in **Da verificare** invece di assegnare una categoria poco affidabile.
- Indicazione della confidenza e della motivazione della classificazione.
- Correzione manuale della categoria; le correzioni vengono ricordate localmente per le immagini interessate.
- Ricerca, filtri per categoria e selezione multipla.
- Ricerca semantica locale con EmbeddingGemma 2 Text–Vision: scrivi richieste come “fumetti”, “manga”, “Batman”, “animali” o “paesaggi” per trovare le immagini pertinenti in tutta la galleria autorizzata.
- Indicizzazione ottimizzata per telefoni: 70 token visivi per immagine, miniature da 256 px, lettura in blocco delle firme già indicizzate e salvataggio dei vettori in transazioni SQLite raggruppate.
- Risultati progressivi durante la prima scansione, con indicazione di GPU/CPU, media di secondi per immagine e stima del tempo rimanente.
- Primo utilizzo: download del modello multimodale (circa 388 MB), verificato tramite SHA-256; dopo il download, ricerca e indicizzazione funzionano offline.
- Indice semantico privato sul dispositivo: conserva vettori e ID MediaStore, non copie delle fotografie. Reindicizza le immagini quando cambiano dimensione, nome, percorso o data di modifica.
- Analisi locale dei duplicati: SHA-256 per identificare copie identiche anche con nome o cartella diversi.
- Rilevamento prudente di immagini visivamente simili tramite hash percettivo su miniature locali; i risultati sono suggerimenti da verificare, non duplicati certi.
- Raggruppamento dei risultati con anteprime selezionabili e stima dello spazio recuperabile calcolata soltanto sulle copie identiche, mantenendo almeno una copia per gruppo.
- La selezione non comporta alcuna azione automatica: prima dell'eliminazione viene mostrata una schermata di riepilogo con anteprime e dimensione complessiva; la cancellazione richiede poi la conferma di Android.
- Spostamento reale in `Pictures/Sheldon/<raccolta>/`, con aggiornamento del percorso MediaStore: le immagini restano visibili nelle gallerie Android.
- Eliminazione tramite la richiesta di conferma di Android.
- Modulo separato **ChatGPT** con collegamenti alle aree ufficiali Immagini e Libreria/Spazio, più istruzioni di rimozione assistita.

## Privacy e permessi

L'elaborazione delle immagini avviene sul dispositivo. Sheldon non invia fotografie, vettori o ricerche a servizi cloud e non richiede un account. La connessione Internet serve soltanto a scaricare il modello IA la prima volta; il modello e l'indice restano nella memoria privata dell'app.

Android controlla l'accesso alle immagini. Su Android 14 e successivi è possibile concedere l'accesso completo oppure soltanto alle immagini selezionate. Per organizzare tutta la libreria occorre scegliere l'accesso completo. Prima di spostare o eliminare file, Android mostra la propria richiesta di autorizzazione.

## Requisiti

- Android 11 (API 30) o superiore.
- JDK 17.
- Gradle 8.14.3.
- Android SDK Platform 35.

## Build locale

```bash
gradle assembleDebug
```

APK generato in:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions esegue automaticamente la build a ogni push su `main` e pubblica l'APK come artifact del workflow.

## Gestione assistita della Libreria ChatGPT

Il modulo ChatGPT apre le pagine ufficiali e mostra le istruzioni per rimuovere immagini e file. Non accede alle credenziali, cookie o token dell'account e non dichiara di poter leggere o cancellare in automatico i contenuti remoti: queste operazioni restano eseguite dall'utente nell'app o nel sito ChatGPT.

Riferimenti ufficiali:
- [Immagini in ChatGPT](https://help.openai.com/it-it/articles/11084440-images-in-chatgpt)
- [Usare la Libreria per gestire i file](https://help.openai.com/it-it/articles/20001052-using-library-to-manage-files-in-chatgpt)
- [Chat e conservazione dei file](https://help.openai.com/en/articles/8983778-chat-and-file-retention-in-chatgpt)

## Analisi dei duplicati

L'analisi viene avviata manualmente dalla sezione **Duplicati**. Le copie identiche vengono confrontate con SHA-256 dopo un primo raggruppamento per dimensione del file. Le immagini simili vengono individuate con una firma percettiva calcolata su miniature ottenute da MediaStore: il confronto è indicativo e può proporre immagini della stessa scena che non sono duplicati. I file non vengono caricati, spostati o eliminati durante la scansione. La stima dello spazio potenzialmente recuperabile considera esclusivamente le copie identiche e sottrae la dimensione della copia più grande di ogni gruppo; resta una stima da verificare prima di eliminare.

## Limiti della classificazione

La provenienza non è sempre ricostruibile con certezza: le categorie per meme, disegni, scansioni e documenti si basano su segnali riconoscibili in nome, cartella, app proprietaria o software EXIF, non su una comprensione visiva semantica. Alcune app rimuovono i metadati, rinominano i file o salvano immagini in cartelle generiche. Sheldon combina quindi più indizi e riduce la confidenza quando sono deboli o discordanti; in caso di dubbio usa **Da verificare**. La classificazione euristica resta basata su regole locali. La ricerca semantica usa invece un modello IA multimodale eseguito sul telefono, senza inviare le immagini a un server.
