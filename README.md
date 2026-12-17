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
├── lib/
│   ├── jars/               # jar in base64 (file intero o parti in parts/) + SHA256SUMS
│   ├── install-deps.sh     # decodifica i jar da lib/jars e verifica sha256 (fallback: download)
│   └── download-deps.sh    # fallback: scarica i jar da Maven Central
├── src/pdfreader/
│   ├── Main.java               # entry point
│   ├── PdfReaderFrame.java     # finestra principale: toolbar, split pane, navigazione, zoom
│   ├── SidePanel.java          # pannello laterale con toggle Pagine / Segnalibri (CardLayout)
│   ├── ThumbnailPanel.java     # miniature delle pagine
│   ├── BookmarkPanel.java      # albero segnalibri + bottoni aggiungi/rinomina/elimina/riordina/vai-a
│   ├── PageViewer.java         # area di visualizzazione pagina
│   ├── PdfDocumentModel.java   # wrapper PDFBox: render pagine, lettura/scrittura outline
│   └── BookmarkNode.java       # nodo del modello dei segnalibri
├── test/pdfreader/ModelTest.java  # test headless del modello
├── build.sh              # compila in out/
├── run.sh                # avvia l'app (run.sh [file.pdf])
└── test.sh               # compila ed esegue il test headless
```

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
