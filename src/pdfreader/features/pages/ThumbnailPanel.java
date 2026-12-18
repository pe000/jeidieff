package pdfreader.features.pages;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import pdfreader.core.PdfDocumentModel;

/**
 * Pannello con le miniature delle pagine: click su una miniatura porta a
 * quella pagina. Le miniature vengono renderizzate in modo lazy, solo quando
 * entrano nel viewport (su un singolo thread), e quelle lontane vengono
 * scaricate dalla memoria: così gira bene anche con poca RAM.
 */
public class ThumbnailPanel extends JPanel {

    public interface PageSelectionListener {
        void onPageSelected(int pageIndex);
    }

    private static final int THUMB_WIDTH = 120;
    private static final int MARGIN = 3;   // miniature extra oltre il viewport
    private static final int EVICT_DIST = 6; // oltre questa distanza l'icona viene scaricata

    private final JPanel listPanel;
    private final JScrollPane scroll;
    private final JLabel hint;
    private final List<JButton> thumbButtons = new ArrayList<>();
    private final Set<Integer> loaded = new HashSet<>();
    private final Set<Integer> pending = new HashSet<>();
    private final AtomicInteger epoch = new AtomicInteger();
    private Timer debounce;
    private PageSelectionListener listener;
    private int selectedPage = -1;
    private PdfDocumentModel model;

    public ThumbnailPanel() {
        super(new BorderLayout());
        hint = new JLabel("Nessun documento aperto");
        hint.setHorizontalAlignment(JLabel.CENTER);
        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBackground(Color.WHITE);
        scroll = new JScrollPane(listPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getViewport().addChangeListener(e -> scheduleLoad());
        // quando la lista viene ridimensionata dal viewport, ricarica le miniature visibili
        listPanel.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                scheduleLoad();
            }
        });
        add(hint, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    public void setPageSelectionListener(PageSelectionListener listener) {
        this.listener = listener;
    }

    /** Ricostruisce l'elenco delle miniature (senza renderizzarle tutte subito). */
    public void rebuild(PdfDocumentModel model) {
        this.model = model;
        int ep = epoch.incrementAndGet();
        loaded.clear();
        pending.clear();
        thumbButtons.clear();
        listPanel.removeAll();
        if (model == null || !model.isOpen()) {
            hint.setText("Nessun documento aperto");
            hint.setVisible(true);
            revalidate();
            repaint();
            return;
        }
        hint.setVisible(false);
        for (int i = 0; i < model.getPageCount(); i++) {
            final int pageIndex = i;
            JButton btn = new JButton("Pagina " + (i + 1));
            btn.setFont(btn.getFont().deriveFont(Font.PLAIN, 11f));
            btn.setAlignmentX(CENTER_ALIGNMENT);
            btn.setMaximumSize(new Dimension(THUMB_WIDTH + 24, 200));
            btn.setPreferredSize(new Dimension(THUMB_WIDTH + 24, 40));
            btn.addActionListener(e -> {
                if (listener != null) {
                    listener.onPageSelected(pageIndex);
                }
            });
            thumbButtons.add(btn);
            listPanel.add(btn);
            listPanel.add(Box.createVerticalStrut(6));
        }
        revalidate();
        repaint();
        scheduleLoad();
    }

    private void scheduleLoad() {
        if (debounce == null) {
            debounce = new Timer(120, e -> loadVisible());
            debounce.setRepeats(false);
        }
        debounce.restart();
    }

    /** Renderizza solo le miniature visibili (+ margine); scarica quelle lontane. */
    private void loadVisible() {
        if (model == null || !model.isOpen() || thumbButtons.isEmpty()) {
            return;
        }
        int ep = epoch.get();
        Rectangle view = scroll.getViewport().getViewRect();
        int first = -1;
        int last = -1;
        for (int i = 0; i < thumbButtons.size(); i++) {
            Rectangle b = thumbButtons.get(i).getBounds();
            if (b.height <= 0) {
                continue; // non ancora layout: non considerarla visibile
            }
            if (b.y + b.height < view.y - 100) {
                continue;
            }
            if (b.y > view.y + view.height + 100) {
                break;
            }
            if (first < 0) {
                first = i;
            }
            last = i;
        }
        if (first < 0) {
            return;
        }
        int from = Math.max(0, first - MARGIN);
        int to = Math.min(thumbButtons.size() - 1, last + MARGIN);
        for (int i = from; i <= to; i++) {
            if (!loaded.contains(i) && pending.add(i)) {
                submitThumb(i, ep);
            }
        }
        // evict: miniature lontane -> torna il testo, libera RAM
        for (int i : new ArrayList<>(loaded)) {
            if (i < from - EVICT_DIST || i > to + EVICT_DIST) {
                loaded.remove(i);
                JButton btn = thumbButtons.get(i);
                btn.setIcon(null);
                btn.setText("Pagina " + (i + 1));
                btn.setPreferredSize(new Dimension(THUMB_WIDTH + 24, 40));
                btn.setMaximumSize(new Dimension(THUMB_WIDTH + 24, 200));
            }
        }
        listPanel.revalidate();
    }

    private void submitThumb(int pageIndex, int ep) {
        final PdfDocumentModel m = model;
        pdfreader.core.Renderers.shared().submit(() -> {
            try {
                float pageWidth = m.getPageSize(pageIndex).getWidth();
                float scale = pageWidth > 0 ? THUMB_WIDTH / pageWidth : 0.15f;
                BufferedImage img = pdfreader.core.Renderers.renderWithFallback(m, pageIndex, scale);
                SwingUtilities.invokeLater(() -> {
                    pending.remove(pageIndex);
                    if (ep != epoch.get() || pageIndex >= thumbButtons.size()) {
                        return;
                    }
                    JButton btn = thumbButtons.get(pageIndex);
                    btn.setIcon(new ImageIcon(img));
                    btn.setText(null);
                    btn.setPreferredSize(new Dimension(THUMB_WIDTH + 24, img.getHeight() + 8));
                    btn.setMaximumSize(btn.getPreferredSize());
                    loaded.add(pageIndex);
                    listPanel.revalidate();
                    setSelectedPage(selectedPage);
                });
            } catch (OutOfMemoryError oom) {
                System.gc();
                System.err.println("OOM su miniatura " + (pageIndex + 1));
            } catch (Throwable t) {
                System.err.println("Miniatura pagina " + (pageIndex + 1) + " fallita: " + t);
            } finally {
                pending.remove(pageIndex);
            }
        });
    }

    /** Evidenzia la miniatura della pagina corrente. */
    public void setSelectedPage(int pageIndex) {
        this.selectedPage = pageIndex;
        for (int i = 0; i < thumbButtons.size(); i++) {
            JButton btn = thumbButtons.get(i);
            if (i == pageIndex) {
                btn.setBorder(BorderFactory.createLineBorder(new Color(0x1E6FDB), 3));
            } else {
                btn.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
            }
        }
        if (pageIndex >= 0 && pageIndex < thumbButtons.size()) {
            SwingUtilities.invokeLater(() -> thumbButtons.get(pageIndex)
                    .scrollRectToVisible(thumbButtons.get(pageIndex).getBounds()));
        }
    }

    public int getSelectedPage() {
        return selectedPage;
    }

    // --- accessor di sola lettura (test/monitoraggio) ---

    public int buttonCount() {
        return thumbButtons.size();
    }

    public JButton buttonAt(int index) {
        return thumbButtons.get(index);
    }

    public int loadedCount() {
        return loaded.size();
    }

    public boolean isThumbnailLoaded(int index) {
        return loaded.contains(index);
    }

    public javax.swing.JViewport viewport() {
        return scroll.getViewport();
    }

    public void shutdown() {
        pdfreader.core.Renderers.shutdown();
    }
}
