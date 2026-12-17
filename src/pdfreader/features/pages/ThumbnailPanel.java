package pdfreader.features.pages;
import pdfreader.core.PdfDocumentModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Pannello con le miniature delle pagine: click su una miniatura porta a quella pagina.
 * Le miniature vengono renderizzate in background.
 */
public class ThumbnailPanel extends JPanel {

    public interface PageSelectionListener {
        void onPageSelected(int pageIndex);
    }

    private static final int THUMB_WIDTH = 120;

    private final JPanel listPanel;
    private final JLabel hint;
    private final List<JButton> thumbButtons = new ArrayList<>();
    private PageSelectionListener listener;
    private int selectedPage = -1;
    private SwingWorker<Void, Void> loader;

    public ThumbnailPanel() {
        super(new BorderLayout());
        hint = new JLabel("Nessun documento aperto");
        hint.setHorizontalAlignment(JLabel.CENTER);
        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBackground(Color.WHITE);
        JScrollPane scroll = new JScrollPane(listPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(hint, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    public void setPageSelectionListener(PageSelectionListener listener) {
        this.listener = listener;
    }

    /** Ricostruisce le miniature per il documento corrente. */
    public void rebuild(PdfDocumentModel model) {
        cancelLoading();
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
        int count = model.getPageCount();
        for (int i = 0; i < count; i++) {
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
        startLoading(model);
    }

    private void startLoading(PdfDocumentModel model) {
        cancelLoading();
        loader = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws Exception {
                for (int i = 0; i < model.getPageCount(); i++) {
                    if (isCancelled()) {
                        return null;
                    }
                    float pageWidth = model.getPageSize(i).getWidth();
                    float scale = pageWidth > 0 ? THUMB_WIDTH / pageWidth : 0.15f;
                    BufferedImage img = model.renderPage(i, scale);
                    final int index = i;
                    final BufferedImage image = img;
                    SwingUtilities.invokeLater(() -> applyThumbnail(index, image));
                }
                return null;
            }
        };
        loader.execute();
    }

    private void applyThumbnail(int index, BufferedImage image) {
        if (index < thumbButtons.size()) {
            JButton btn = thumbButtons.get(index);
            btn.setIcon(new javax.swing.ImageIcon(image));
            btn.setText(null);
            btn.setPreferredSize(new Dimension(THUMB_WIDTH + 24, image.getHeight() + 8));
            btn.setMaximumSize(btn.getPreferredSize());
            listPanel.revalidate();
        }
    }

    private void cancelLoading() {
        if (loader != null) {
            loader.cancel(true);
            loader = null;
        }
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
}
