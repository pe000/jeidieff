package pdfreader.core;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Vista a scorrimento continuo: tutte le pagine in una colonna verticale,
 * renderizzate in modo lazy solo quando entrano nel viewport (±2 pagine di
 * margine) su un singolo thread, con cache LRU. Ogni cella è un placeholder
 * a dimensione fissa; l'immagine viene caricata solo quando serve.
 */
public class ContinuousScrollPanel extends JPanel {

    private static final int MARGIN_PAGES = 2;

    private final AppContext context;
    private final PageCache cache;
    private final Map<Integer, PageCell> cells = new LinkedHashMap<>();
    private final Set<Integer> pending = new HashSet<>();
    private final AtomicInteger epoch = new AtomicInteger();
    private volatile float scale = 1.0f;
    private Timer debounce;

    public ContinuousScrollPanel(AppContext context) {
        this.context = context;
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
        setBackground(new Color(0x80, 0x80, 0x80));
        this.cache = new PageCache(() -> (long) context.getSettings().getCachePagineMb() * 1024L * 1024L);
        context.getEventBus().subscribe(DocumentOpenedEvent.class, e -> rebuild());
        context.getEventBus().subscribe(DocumentClosedEvent.class, e -> shutdown());
        // il listener sul viewport viene attaccato lazy: quando il pannello
        // e' davvero dentro uno JScrollPane (non fidarsi di ancestorAdded)

        // quando il pannello viene ridimensionato dal viewport, ricarica le pagine visibili
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                scheduleVisible();
            }
        });
        rebuild();
    }

    public void setScale(float newScale) {
        if (newScale != scale) {
            scale = newScale;
            rebuild();
        }
    }

    public float getScale() {
        return scale;
    }

    /** Ricrea tutte le celle (pagina per pagina) alla scala corrente. */
    public final void rebuild() {
        int ep = epoch.incrementAndGet();
        cells.clear();
        pending.clear();
        removeAll();
        PdfDocumentModel model = context.getModel();
        if (!model.isOpen()) {
            JLabel hint = new JLabel("Apri un file PDF (Ctrl+O)");
            add(hint);
            revalidate();
            repaint();
            return;
        }
        for (int i = 0; i < model.getPageCount(); i++) {
            int w = Math.max(50, (int) (model.getPageSize(i).getWidth() * scale));
            int h = Math.max(50, (int) (model.getPageSize(i).getHeight() * scale));
            PageCell cell = new PageCell(i, w, h);
            cells.put(i, cell);
            add(cell);
            add(Box.createVerticalStrut(8));
        }
        revalidate();
        repaint();
        ensureViewportListener();
        SwingUtilities.invokeLater(() -> loadVisible(ep));
    }

    /** Porta la pagina idx in vista (navigazione Avanti/Indietro). */
    public void scrollToPage(int pageIndex) {
        PageCell cell = cells.get(pageIndex);
        if (cell != null) {
            cell.scrollRectToVisible(new Rectangle(0, 0, Math.max(1, cell.getWidth()), Math.max(1, cell.getHeight())));
        }
    }

    private boolean viewportListenerAttached = false;

    private void ensureViewportListener() {
        if (viewportListenerAttached) {
            return;
        }
        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
        if (sp != null) {
            sp.getViewport().addChangeListener(ev -> scheduleVisible());
            viewportListenerAttached = true;
        }
    }

    private void scheduleVisible() {
        ensureViewportListener();
        if (debounce == null) {
            debounce = new Timer(120, (ActionEvent e) -> loadVisible(epoch.get()));
            debounce.setRepeats(false);
        }
        debounce.restart();
    }

    /** Renderizza (in background) le pagine visibili + margine, se non in cache. */
    private void loadVisible(int ep) {
        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
        if (sp == null) {
            return;
        }
        JViewport vp = sp.getViewport();
        Rectangle view = vp.getViewRect();
        int first = -1;
        int last = -1;
        for (PageCell cell : cells.values()) {
            Rectangle b = cell.getBounds();
            if (b.height <= 0) {
                continue; // cella non ancora layout: non considerarla visibile
            }
            if (b.y + b.height < view.y - 200) {
                continue;
            }
            if (b.y > view.y + view.height + 200) {
                break;
            }
            if (first < 0) {
                first = cell.pageIndex;
            }
            last = cell.pageIndex;
        }
        if (first < 0) {
            return;
        }
        int from = Math.max(0, first - MARGIN_PAGES);
        int to = Math.min(cells.size() - 1, last + MARGIN_PAGES);
        for (int i = from; i <= to; i++) {
            if (pending.add(i)) {
                submitRender(i, ep);
            }
        }
    }

    private void submitRender(int page, int ep) {
        PageCell cell = cells.get(page);
        if (cell == null || cell.hasImage()) {
            return;
        }
        Renderers.shared().submit(() -> {
            try {
                PdfDocumentModel model = context.getModel();
                String key = page + "@" + scale;
                BufferedImage img = cache.get(key);
                if (img == null) {
                    img = Renderers.renderWithFallback(model, page, scale);
                    cache.put(key, img);
                }
                final BufferedImage result = img;
                SwingUtilities.invokeLater(() -> {
                                if (ep == epoch.get() && cells.get(page) == cell) {
                        cell.setImage(result);
                    }
                });
            } catch (OutOfMemoryError oom) {
                cache.clear();
                System.gc();
                System.err.println("OOM su pagina " + (page + 1) + ": cache svuotata");
            } catch (Throwable t) {
                System.err.println("Render pagina " + (page + 1) + " fallito: " + t);
            } finally {
                pending.remove(page);
            }
        });
    }

    public void shutdown() {
        Renderers.shutdown();
    }

    // --- accessor di sola lettura (test/monitoraggio) ---

    public int cellCount() {
        return cells.size();
    }

    public int cellY(int pageIndex) {
        PageCell c = cells.get(pageIndex);
        return c == null ? -1 : c.getBounds().y;
    }

    public boolean cellHasImage(int pageIndex) {
        PageCell c = cells.get(pageIndex);
        return c != null && c.hasImage();
    }

    /** Cella di una pagina: placeholder con dimensione fissa + immagine lazy. */
    static class PageCell extends JPanel {
        final int pageIndex;
        private final JLabel label;

        PageCell(int pageIndex, int w, int h) {
            this.pageIndex = pageIndex;
            setLayout(new GridBagLayout());
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(w, h));
            setMaximumSize(new Dimension(w, h));
            setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
            label = new JLabel("Pagina " + (pageIndex + 1));
            add(label);
        }

        boolean hasImage() {
            return label.getIcon() != null;
        }

        void setImage(BufferedImage img) {
            label.setText(null);
            label.setIcon(new ImageIcon(img));
        }
    }
}
