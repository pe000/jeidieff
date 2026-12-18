# Lettore PDF (Java + Swing + Apache PDFBox)

Lettore PDF con interfaccia Swing semplice e pannello laterale a toggle con:

- **Pagine** — miniature di tutte le pagine (renderizzate lazy solo quando visibili); click su una miniatura per saltare alla pagina, con evidenziazione della pagina corrente.
- **Segnalibri** (indice) — albero dei segnalibri del PDF con possibility di:
  - **creare** un segnalibro alla pagina corrente (`Aggiungi`, annidabile sotto il nodo selezionato)
  - **rinominarlo**, **eliminarlo**, **riordinarlo** (Su/Giù)
  - **saltare alla pagina** collegata (doppio click o pulsante `Vai a`)
  - **salvare** i segnalibri nel file PDF originale (`Salva segnalibri` o `Ctrl+S`, con conferma)

Altro: apertura file (`Apri...` o `Ctrl+O`, oppure passandolo da riga di comando), navigazione pagine (`< Indietro` / `Avanti >`, campo pagina, `Pag`/`Ins pag`), zoom (`Adatta larghezza`, 50%–200%), toggle per nascondere/mostrare il pannello laterale, barra di stato con pagina corrente e stato delle modifiche ai segnalibri.

Scorrimento pagina con la **rotella del mouse**: rotella = scroll verticale, `Shift+rotella` = scroll orizzontale, `Ctrl+rotella` = zoom avanti/indietro (velocità regolabile dalle impostazioni).

**Scorrimento continuo di default**: le pagine scorrono in una colonna unica e vengono renderizzate in modo lazy solo quando entrano nel viewport (cache LRU con budget di RAM). I bottoni **< Indietro / Avanti >** stanno **in fondo alla finestra di lettura** (barra inferiore), non in alto.

**Menu bar e impostazioni**: menu `File` (Apri…, Esci) e menu **`Impostazioni` → `Preferenze…`** (unico punto di accesso alle impostazioni, solo da menu a tendina — il pannello laterale resta dedicato a Pagine e Segnalibri). La finestra delle preferenze è divisa in sezioni con bottoni laterali:
- **Comandi** — tabella di tutti i comandi con le shortcut attuali, pannello di modifica con **registrazione da tastiera** (tasto "Registra…", poi premi la combinazione; `ESC` annulla), controllo dei conflitti, ripristino dei default; e **velocità di scorrimento della rotella** (1–10).
- **Performance** — RAM massima della cache pagine (16–512 MB), qualità di render (bassa/media/alta → limita la risoluzione massima), scorrimento continuo on/off.

L'interfaccia usa il **look & feel di sistema di Java Swing** (impostato in `Main`). Le impostazioni si modificano nella finestra delle preferenze e **diventano operative solo dopo il pulsante "Salva"**, che le scrive in **`impostazioni.toml` nella radice della cartella del programma** (la directory che contiene `classes/` o il jar — nell'installazione è la radice della cartella installata) e le riapplica subito; "Annulla" scarta le modifiche ricaricando il file. Chiavi: `velocita_rotella`, `scorrimento_continuo`, `cache_pagine_mb`, `qualita_render`, sezione `[shortcut]`. Le classi UI pesanti (pannello continuo, viewer, card delle feature, miniature) vengono **istanziate in modo lazy**, solo quando servono davvero; il render usa un thread singolo con cache LRU, così gira anche su PC con CPU poco potenti e poca RAM (`run.sh` avvia la JVM con `-Xmx512m`).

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
│       │   ├── Command.java + CommandRegistry.java  # comandi con shortcut configurabili (menu/tastiera)
│       │   ├── Settings.java + Toml.java  #   impostazioni persistenti in <root>/impostazioni.toml (TOML)
│       │   ├── PageCache.java            #   cache LRU pagine con budget RAM
│       │   └── ContinuousScrollPanel.java  # vista a scorrimento continuo (render lazy sul viewport)
│       │   ├── PdfDocumentModel.java     #   wrapper PDFBox: render pagine, lettura/scrittura outline
│       │   ├── BookmarkNode.java         #   nodo del modello dei segnalibri
│       │   ├── PageViewer.java           #   area di visualizzazione pagina
│       │   └── AppEvent/DocumentOpenedEvent/DocumentClosedEvent/PageChangedEvent/BookmarksChangedEvent
│       └── features/                     # FEATURE (aggiunte senza toccare il nucleo)
│           ├── pages/ThumbnailFeature.java + ThumbnailPanel.java       # card "Pagine"
│           ├── bookmarks/BookmarkFeature.java + BookmarkPanel.java     # card "Segnalibri" + toolbar + comando Ctrl+S
│           └── settings/SettingsFeature.java + SettingsDialog.java       # SOLO menu "Impostazioni" (niente card laterale) + finestra preferenze
├── test/pdfreader/       # ModelTest, FeatureLoaderTest, SettingsTest, SettingsApplyTest (ogni impostazione), PerformanceTest, ReliabilityTest, ScrollBehaviorTest
├── installer/            # INSTALLER JAVA autocontenuto e indipendente dal programma
│   ├── src/installer/     #   Main, Installer, Step, InstallContext, util/Io
│   ├── src/installer/steps/  # passi: ResolveDependencies, Compile, Assemble, Launcher (via ServiceLoader)
│   ├── src/META-INF/services/installer.Step   # registro degli step
│   ├── test/installer/InstallerTest.java       # test end-to-end dell'installazione
│   └── build.sh / run.sh / test.sh
├── build.sh / run.sh / test.sh
└── README.md
```

## Installer

L'installer è un programma Java **separato e indipendente** (package `installer.*`,
nessuna dipendenza dalle classi dell'applicazione): compila il progetto con il
compilatore della JVM (`javax.tools`), risolve/decodifica/verifica le dipendenze,
estrae tutte le cartelle del progetto in una directory di destinazione e genera
i launcher `run.sh`/`run.bat`.

```bash
installer/build.sh                                  # compila solo l'installer
installer/run.sh                                    # installa in dist/lettore-pdf/
installer/run.sh --dest /percorso/installazione     # destinazione diversa
installer/test.sh                                   # test end-to-end in dir temporanea
# oppure a mano:
java -cp installer/out installer.Main --project . --dest dist/lettore-pdf
```

### Distribuire l'installer (installare l'installer che installa il programma)

```bash
installer/package.sh        # compila l'installer e crea dist/pdf-installer/
                            # (+ dist/pdf-installer.zip se zip e' disponibile)
```

Il pacchetto `dist/pdf-installer/` è autocontenuto (jar eseguibile
`pdf-installer.jar` + sorgenti/dipendenze del programma + `install.sh`):
copialo dove vuoi e lancialo lì:

```bash
bash install.sh /percorso/installazione     # installa il programma in una directory a scelta
# poi: /percorso/installazione/run.sh [file.pdf]
```

È estensibile come il programma: gli **step** sono plugin caricati via
`ServiceLoader` da `installer/src/META-INF/services/installer.Step`; per aggiungere
un passo (es. "firma il pacchetto", "crea collegamento desktop") basta una nuova
classe `Step` + una riga nel file services, senza toccare `Installer`.
La classe main del launcher è configurabile con `--main-class`.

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
chmod +x build.sh run.sh test.sh lib/*.sh   # solo con git clone; con lo ZIP di GitHub basta "bash ..."
bash build.sh              # compila in out/ (installa le dipendenze se mancano)
bash run.sh                # avvia senza file
bash run.sh documento.pdf # avvia aprendo un PDF
# (./run.sh funziona solo se lo script ha il bit +x; gli script si chiamano tra loro
#  con "bash", quindi basta lanciare il primo con "bash")
# oppure manualmente:
java -cp "out:lib/*" pdfreader.Main documento.pdf
```

Se i permessi non sono impostati (es. dopo aver scaricato lo ZIP da GitHub), usa `bash build.sh`, `bash run.sh`, `bash test.sh`: gli script si chiamano tra loro con `bash`, quindi non serve il bit +x su nessuno.

## Test

```bash
bash test.sh
```

Genera un PDF di prova di 10 pagine e verifica (in modalità headless): apertura, render delle pagine a scale diverse, creazione/rinominazione/riordino dei segnalibri, salvataggio su file e ricaricamento dell'outline con pagine e gerarchia intatte.
