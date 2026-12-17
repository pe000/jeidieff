package pdfreader.core;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

/**
 * Servizio di render asincrono delle pagine: ogni nuova richiesta annulla
 * quella precedente, così l'UI resta reattiva durante la navigazione.
 */
public class RenderService {

    private SwingWorker<BufferedImage, Void> current;

    /**
     * Renderizza una pagina in background.
     * onSuccess/onError vengono chiamati sull'EDT.
     */
    public void render(PdfDocumentModel model, int pageIndex, float scale,
                       Consumer<BufferedImage> onSuccess, Consumer<Throwable> onError) {
        if (current != null) {
            current.cancel(true);
        }
        current = new SwingWorker<>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                return model.renderPage(pageIndex, scale);
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }
                try {
                    onSuccess.accept(get());
                } catch (Exception ex) {
                    onError.accept(ex);
                }
            }
        };
        current.execute();
    }
}
