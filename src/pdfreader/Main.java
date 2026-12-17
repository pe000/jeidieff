package pdfreader;

import java.io.File;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Entry point del lettore PDF.
 * Uso: java pdfreader.Main [file.pdf]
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
