package pdfreader.core;

import java.awt.image.BufferedImage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/**
 * Servizio di render asincrono ed efficiente: un solo thread di background
 * (niente thread per ogni richiesta), cache LRU delle pagine,/errori gestiti
 * senza uccidere l'EDT. Ogni nuova richiesta annulla la precedente.
 */
public class RenderService {

    private final PageCache cache;
    private final ExecutorService executor;
    private volatile Future<?> current;

    public RenderService(PageCache cache) {
        this.cache = cache;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "render-pagina");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Renderizza una pagina in background (con cache). onSuccess/onError vengono
     * chiamati sull'EDT; ogni Throwable è catturato e girato a onError.
     */
    public void render(PdfDocumentModel model, int pageIndex, float scale,
                       Consumer<BufferedImage> onSuccess, Consumer<Throwable> onError) {
        if (current != null) {
            current.cancel(true);
        }
        current = executor.submit(() -> {
            try {
                String key = pageIndex + "@" + scale;
                BufferedImage img = cache.get(key);
                if (img == null) {
                    img = model.renderPage(pageIndex, scale);
                    cache.put(key, img);
                }
                final BufferedImage result = img;
                SwingUtilities.invokeLater(() -> {
                    try {
                        onSuccess.accept(result);
                    } catch (Throwable t) {
                        onError.accept(t);
                    }
                });
            } catch (Throwable t) {
                SwingUtilities.invokeLater(() -> onError.accept(t));
            }
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
