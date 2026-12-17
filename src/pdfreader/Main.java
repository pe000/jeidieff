package pdfreader;

import java.io.File;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import pdfreader.core.PdfReaderFrame;

/**
 * Entry point del lettore PDF.
 * Uso: java pdfreader.Main [file.pdf]
 *
 * Le funzionalità (pagine, segnalibri, ...) vengono caricate via ServiceLoader
 * da META-INF/services/pdfreader.core.Feature: per aggiungerne una basta una
 * nuova classe Feature e una riga in quel file.
 */
public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // look & feel di fallback
            }
            PdfReaderFrame frame = new PdfReaderFrame();
            frame.setVisible(true);
            if (args.length > 0) {
                frame.openFile(new File(args[0]));
            }
        });
    }
}
