package pdfreader.core;

import java.awt.image.BufferedImage;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/**
 * Servizio di render della pagina corrente: usa l'executor condiviso
 * (Renderers.shared, un solo thread) e la cache LRU. Ogni nuova richiesta
 * annulla la precedente. Gli errori (anche OutOfMemoryError) vengono girati
 * a onError senza uccidere l'EDT; in caso di OOM la cache viene svuotata.
 */
public class RenderService {

    private final PageCache cache;
    private volatile Future<?> current;

    public RenderService(PageCache cache) {
        this.cache = cache;
    }

    /**
     * Renderizza una pagina in background (con cache). onSuccess/onError vengono
     * chiamati sull'EDT.
     */
    public void render(PdfDocumentModel model, int pageIndex, float scale,
                       Consumer<BufferedImage> onSuccess, Consumer<Throwable> onError) {
        if (current != null) {
            current.cancel(true);
        }
        current = Renderers.shared().submit(() -> {
            try {
                String key = pageIndex + "@" + scale;
                BufferedImage img = cache.get(key);
                if (img == null) {
                    img = Renderers.renderWithFallback(model, pageIndex, scale);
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
            } catch (OutOfMemoryError oom) {
                cache.clear();
                System.gc();
                SwingUtilities.invokeLater(() -> onError.accept(oom));
            } catch (Throwable t) {
                SwingUtilities.invokeLater(() -> onError.accept(t));
            }
        });
    }

    public void shutdown() {
        // l'executor è condiviso (Renderers): non lo chiudiamo qui
    }
}
