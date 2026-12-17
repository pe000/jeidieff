# Lettore PDF (Java + Swing + Apache PDFBox)

Lettore PDF con interfaccia Swing semplice e pannello laterale a toggle con:

- **Pagine** — miniature di tutte le pagine (renderizzate in background); click su una miniatura per saltare alla pagina, con evidenziazione della pagina corrente.
- **Segnalibri** — albero dei segnalibri del PDF con possibility di:
  - **creare** un segnalibro alla pagina corrente (`Aggiungi`, annidabile sotto il nodo selezionato)
  - **rinominarlo**, **eliminarlo**, **riordinarlo** (Su/Giù)
  - **saltare alla pagina** collegata (doppio click o pulsante `Vai a`)
  - **salvare** i segnalibri nel file PDF originale (`Salva segnalibri` o `Ctrl+S`, con conferma)

Altro: apertura file (`Apri...` o `Ctrl+O`, oppure passandolo da riga di comando), navigazione pagine (`< Indietro` / `Avanti >`, campo pagina, `Pag`/`Ins pag`), zoom (`Adatta larghezza`, 50%–200%), toggle per nascondere/mostrare il pannello laterale, barra di stato con pagina corrente e stato delle modifiche ai segnalibri.

Scorrimento pagina con la **rotella del mouse**: rotella = scroll verticale, `Shift+rotella` = scroll orizzontale, `Ctrl+rotella` = zoom avanti/indietro.

## Struttura

```
pdf-reader/
├── lib/                  # dipendenze (vedi Requisiti)
├── src/
│   ├── META-INF/services/pdfreader.core.Feature   # registro delle feature (ServiceLoader)
│   └── pdfreader/
│       ├── Main.java                     # entry point
│       ├── core/                         # NUCLEO (stabile, non modificato dalle feature)
│       │   ├── PdfReaderFrame.java        #   finestra: toolbar, split pane, navigazione, zoom, rotella, status bar
│       │   ├── AppContext.java           #   interfaccia che le feature usano per parlare col nucleo (DIP)
│       │   ├── Feature.java              #   contratto di una funzionalità (plugin)
│       │   ├── FeatureRegistry.java      #   carica le feature via ServiceLoader e le iscrive al bus
│       │   ├── EventBus.java             #   bus eventi type-safe (AppEvent e sottotipi)
│       │   ├── SidePanel.java            #   pannello laterale dinamico: una card per feature
│       │   ├── RenderService.java        #   render asincrono delle pagine (cancella il task precedente)
│       │   ├── PdfDocumentModel.java     #   wrapper PDFBox: render pagine, lettura/scrittura outline
│       │   ├── BookmarkNode.java         #   nodo del modello dei segnalibri
│       │   ├── PageViewer.java           #   area di visualizzazione pagina
│       │   └── AppEvent/DocumentOpenedEvent/DocumentClosedEvent/PageChangedEvent/BookmarksChangedEvent
│       └── features/                     # FEATURE (aggiunte senza toccare il nucleo)
│           ├── pages/ThumbnailFeature.java + ThumbnailPanel.java       # card "Pagine"
│           └── bookmarks/BookmarkFeature.java + BookmarkPanel.java       # card "Segnalibri" + toolbar + Ctrl+S
├── test/pdfreader/       # ModelTest (modello PDF) + FeatureLoaderTest (plugin/ServiceLoader)
├── build.sh / run.sh / test.sh
└── README.md
```

## Architettura estensibile (OOP)

Il nucleo (`core`) non conosce le singole funzionalità: comunica con loro solo
tramite le interfacce `AppContext`, `Feature` e l'`EventBus` (Dependency Inversion).
 Ogni funzionalità è una classe che implementa `Feature` e viene caricata
automaticamente da `FeatureRegistry` tramite `ServiceLoader`
(`META-INF/services/pdfreader.core.Feature`).

**Per aggiungere una nuova funzionalità** (es. una card "Note" nel pannello
laterale con un'azione in toolbar): basta creare `MiaFeature implements Feature`
in `features/...` e aggiungere una riga nel file `META-INF/services`.
Nessuna modifica al nucleo: Open/Closed Principle. La stessa feature può
contribuire `toolbarActions()` e `keyBindings()` e reagire agli eventi
(`DocumentOpenedEvent`, `PageChangedEvent`, ...) senza che il frame la conosca.

## Requisiti

- JDK 17+ (sviluppato e testato con OpenJDK 21)
- Nessun Maven/Gradle e **nessuna rete necessaria**: le dipendenze (Apache PDFBox 3.0.3 + fontbox + pdfbox-io + commons-logging) sono committate in `lib/jars/` in base64 (file intero o parti in `lib/jars/parts/`); `lib/install-deps.sh` le decodifica in `lib/*.jar` verificando lo sha256 (gli script lo eseguono automaticamente se i jar mancano). Con `lib/*.jar` in `.gitignore` i binari decodificati restano locali; se mancano, lo script scarica i jar da Maven Central come fallback

## Compilazione e avvio

```bash
chmod +x build.sh run.sh test.sh lib/*.sh   # solo la prima volta (git non conserva il bit +x)
./build.sh                 # compila in out/ (installa le dipendenze se mancano)
./run.sh                   # avvia senza file
./run.sh documento.pdf     # avvia aprendo un PDF
# oppure manualmente:
java -cp "out:lib/*" pdfreader.Main documento.pdf
```

Se i permessi non sono impostati, usa `bash build.sh`, `bash run.sh`, `bash test.sh`.

## Test

```bash
./test.sh
```

Genera un PDF di prova di 10 pagine e verifica (in modalità headless): apertura, render delle pagine a scale diverse, creazione/rinominazione/riordino dei segnalibri, salvataggio su file e ricaricamento dell'outline con pagine e gerarchia intatte.
