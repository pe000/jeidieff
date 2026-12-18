package pdfreader.core;

import java.io.File;

/**
 * Punto di accesso delle feature al nucleo dell'applicazione.
 * Le feature dipendono solo da questa interfaccia, mai dal frame concreto (DIP):
 * così il nucleo resta chiuso alle modifiche e aperto alle estensioni.
 */
public interface AppContext {

    /** Modello del documento corrente (mai null; verificare isOpen()). */
    PdfDocumentModel getModel();

    /** Bus degli eventi applicativi. */
    EventBus getEventBus();

    /** Porta l'applicazione alla pagina richiesta (0-based). */
    void goToPage(int pageIndex);

    /** Pagina corrente (0-based). */
    int getCurrentPage();

    /** File del documento corrente, o null se non aperto. */
    File getCurrentFile();

    /** Imposta il testo della barra di stato. */
    void setStatus(String text);

    /** Impostazioni persistenti (rotella, scorrimento, performance, shortcut). */
    Settings getSettings();

    /** Registro dei comandi con shortcut configurabili. */
    CommandRegistry getCommandRegistry();

    /** Finestra principale (per applicare temi e modali). */
    java.awt.Window getRootWindow();
}
