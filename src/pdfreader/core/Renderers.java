package pdfreader.core;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Unico executor di render condiviso da tutta l'app (pagine, miniature,
 * vista continua): un solo thread daemon → al massimo un render (e un solo
 * decode di immagini grandi) in corso, così la RAM resta sotto controllo.
 */
public final class Renderers {

    private static final ExecutorService SHARED = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "render-condiviso");
        t.setDaemon(true);
        return t;
    });

    private Renderers() {
    }

    public static ExecutorService shared() {
        return SHARED;
    }

    public static void shutdown() {
        SHARED.shutdownNow();
    }

    /**
     * Renderizza una pagina; in caso di OutOfMemoryError (immagini molto grandi)
     * svuota la memoria e riprova a metà risoluzione invece di fallire.
     */
    public static java.awt.image.BufferedImage renderWithFallback(PdfDocumentModel model, int page, float scale)
            throws java.io.IOException {
        try {
            return model.renderPage(page, scale);
        } catch (OutOfMemoryError oom) {
            System.gc();
            float half = scale * 0.5f;
            if (half < 0.05f) {
                throw oom;
            }
            System.err.println("OOM su pagina " + (page + 1) + " a scala " + scale + ": riprovo a " + half);
            return model.renderPage(page, half);
        }
    }
}
