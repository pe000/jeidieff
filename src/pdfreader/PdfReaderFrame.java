package pdfreader;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Finestra principale del lettore PDF:
 *  - toolbar con apertura, navigazione pagine, zoom e salvataggio segnalibri
 *  - pannello laterale col toggle Pagine / Segnalibri (mostrato/nascosto)
 *  - area centrale con la pagina renderizzata
 */
public class PdfReaderFrame extends JFrame {

    private static final String ZOOM_FIT_WIDTH = "Adatta larghezza";

    private final PdfDocumentModel model = new PdfDocumentModel();
    private final PageViewer viewer = new PageViewer();
    private final JScrollPane viewerScroll = new JScrollPane(viewer);
    private final ThumbnailPanel thumbnails = new ThumbnailPanel();
    private final BookmarkPanel bookmarksPanel = new BookmarkPanel();
    private final SidePanel sidePanel = new SidePanel(thumbnails, bookmarksPanel);
    private final JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sidePanel, viewerScroll);

    private final JButton openBtn = new JButton("Apri...");
    private final JButton prevBtn = new JButton("< Indietro");
    private final JButton nextBtn = new JButton("Avanti >");
    private final JTextField pageField = new JTextField(4);
    private final JLabel pageCountLabel = new JLabel("di 0");
    private final JComboBox<String> zoomBox = new JComboBox<>(new String[]{
            ZOOM_FIT_WIDTH, "50%", "75%", "100%", "125%", "150%", "200%"});
    private final JButton saveBmBtn = new JButton("Salva segnalibri");
    private final JToggleButton sidebarToggle = new JToggleButton("Pannello", true);
    private final JLabel statusLabel = new JLabel("Pronto");

    private int currentPage = 0;
    private boolean bookmarksDirty = false;
    private SwingWorker<BufferedImage, Void> renderWorker;

    public PdfReaderFrame() {
        super("Lettore PDF");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setLocationRelativeTo(null);

        buildToolbar();
        buildContent();
        buildStatusBar();
        wireListeners();
        updateUiState();
    }

    // ------------------------------------------------------------------
    // Costruzione UI
    // ------------------------------------------------------------------

    private void buildToolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(openBtn);
        bar.addSeparator();
        bar.add(prevBtn);
        bar.add(pageField);
        bar.add(pageCountLabel);
        bar.add(nextBtn);
        bar.addSeparator();
        bar.add(new JLabel("Zoom: "));
        bar.add(zoomBox);
        bar.addSeparator();
        bar.add(saveBmBtn);
        bar.addSeparator();
        bar.add(sidebarToggle);
        setJMenuBar(null);
        getContentPane().add(bar, BorderLayout.NORTH);
    }

    private void buildContent() {
        splitPane.setDividerLocation(240);
        splitPane.setPreferredSize(new Dimension(240, 500));
        getContentPane().add(splitPane, BorderLayout.CENTER);
    }

    private void buildStatusBar() {
        JPanel status = new JPanel(new BorderLayout());
        status.add(statusLabel, BorderLayout.WEST);
        getContentPane().add(status, BorderLayout.SOUTH);
    }

    private void wireListeners() {
        openBtn.addActionListener(e -> chooseAndOpen());
        prevBtn.addActionListener(e -> goToPage(currentPage - 1));
        nextBtn.addActionListener(e -> goToPage(currentPage + 1));
        pageField.addActionListener(e -> {
            try {
                goToPage(Integer.parseInt(pageField.getText().trim()) - 1);
            } catch (NumberFormatException ignored) {
                updateUiState();
            }
        });
        zoomBox.addActionListener(e -> renderCurrentPage());
        saveBmBtn.addActionListener(e -> saveBookmarks());
        sidebarToggle.addActionListener(e -> setSidebarVisible(sidebarToggle.isSelected()));

        installWheelScrolling();
        thumbnails.setPageSelectionListener(this::goToPage);
        bookmarksPanel.setBookmarkListener(new BookmarkPanel.BookmarkListener() {
            @Override
            public void onGoToPage(int pageIndex) {
                goToPage(pageIndex);
            }

            @Override
            public void onBookmarksChanged() {
                bookmarksDirty = true;
                updateUiState();
            }
        });

        // scorciatoie da tastiera
        JComponent root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK), "open");
        root.getActionMap().put("open", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseAndOpen();
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), "saveBm");
        root.getActionMap().put("saveBm", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveBookmarks();
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0), "next");
        root.getActionMap().put("next", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                goToPage(currentPage + 1);
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0), "prev");
        root.getActionMap().put("prev", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                goToPage(currentPage - 1);
            }
        });
    }

    // ------------------------------------------------------------------
    // Scorrimento con la rotella del mouse
    // ------------------------------------------------------------------

    private void installWheelScrolling() {
        // disattivo lo scrolling di default dello scroll pane: lo gestiamo noi
        viewerScroll.setWheelScrollingEnabled(false);
        MouseWheelListener wheel = this::handleWheel;
        viewer.addMouseWheelListener(wheel);
        viewerScroll.addMouseWheelListener(wheel);
    }

    private void handleWheel(MouseWheelEvent e) {
        if (e.isControlDown()) {
            // Ctrl + rotella: zoom avanti / indietro nella combo
            int idx = zoomBox.getSelectedIndex();
            int next = idx + (e.getWheelRotation() < 0 ? 1 : -1);
            if (next >= 0 && next < zoomBox.getItemCount()) {
                zoomBox.setSelectedIndex(next); // triggers renderCurrentPage()
            }
            e.consume();
            return;
        }
        // Shift + rotella: scorrimento orizzontale, altrimenti verticale
        JScrollBar bar = e.isShiftDown()
                ? viewerScroll.getHorizontalScrollBar()
                : viewerScroll.getVerticalScrollBar();
        int amount = e.getWheelRotation() * bar.getUnitIncrement() * 3;
        int max = Math.max(bar.getMinimum(), bar.getMaximum() - bar.getVisibleAmount());
        bar.setValue(Math.max(bar.getMinimum(), Math.min(bar.getValue() + amount, max)));
        e.consume();
    }

    // ------------------------------------------------------------------
    // Gestione documento
    // ------------------------------------------------------------------

    public void openFile(File file) {
        try {
            model.open(file);
            currentPage = 0;
            bookmarksDirty = false;
            setTitle("Lettore PDF - " + file.getName());
            thumbnails.rebuild(model);
            bookmarksPanel.setModel(model, currentPage);
            sidePanel.showCard(SidePanel.CARD_PAGES);
            renderCurrentPage();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Impossibile aprire il file:\n" + ex.getMessage(),
                    "Errore", JOptionPane.ERROR_MESSAGE);
        }
        updateUiState();
    }

    private void chooseAndOpen() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Documenti PDF", "pdf"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            openFile(chooser.getSelectedFile());
        }
    }

    private void saveBookmarks() {
        if (!model.isOpen()) {
            return;
        }
        if (!bookmarksDirty) {
            statusLabel.setText("Nessuna modifica ai segnalibri da salvare");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Salvare i segnalibri nel file originale?\n" + model.getFile().getAbsolutePath(),
                "Salva segnalibri", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            model.saveBookmarks();
            bookmarksDirty = false;
            statusLabel.setText("Segnalibri salvati in " + model.getFile().getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Errore nel salvataggio:\n" + ex.getMessage(),
                    "Errore", JOptionPane.ERROR_MESSAGE);
        }
        updateUiState();
    }

    // ------------------------------------------------------------------
    // Navigazione e render
    // ------------------------------------------------------------------

    public void goToPage(int pageIndex) {
        int count = model.getPageCount();
        if (!model.isOpen() || count == 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(pageIndex, count - 1));
        if (clamped == currentPage && viewerHasImage()) {
            updateUiState();
            return;
        }
        currentPage = clamped;
        bookmarksPanel.setCurrentPage(currentPage);
        renderCurrentPage();
        updateUiState();
    }

    private boolean viewerHasImage() {
        return true; // il controllo reale avviene in renderCurrentPage
    }

    private float currentScale() {
        String zoom = (String) zoomBox.getSelectedItem();
        if (zoom == null || ZOOM_FIT_WIDTH.equals(zoom)) {
            float pageWidth = model.getPageSize(currentPage).getWidth();
            int viewportWidth = Math.max(200, viewerScroll.getViewport().getWidth() - 30);
            return pageWidth > 0 ? viewportWidth / pageWidth : 1.0f;
        }
        try {
            return Float.parseFloat(zoom.replace("%", "")) / 100f;
        } catch (NumberFormatException e) {
            return 1.0f;
        }
    }

    private void renderCurrentPage() {
        if (!model.isOpen()) {
            viewer.showMessage("Apri un file PDF (Ctrl+O)");
            return;
        }
        if (renderWorker != null) {
            renderWorker.cancel(true);
        }
        final int page = currentPage;
        final float scale = currentScale();
        statusLabel.setText("Render pagina " + (page + 1) + "...");
        renderWorker = new SwingWorker<>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                return model.renderPage(page, scale);
            }

            @Override
            protected void done() {
                try {
                    if (isCancelled()) {
                        return;
                    }
                    viewer.setImage(get());
                    statusLabel.setText(describeStatus());
                } catch (Exception ex) {
                    if (!isCancelled()) {
                        viewer.showMessage("Errore di render: " + ex.getMessage());
                    }
                }
            }
        };
        renderWorker.execute();
    }

    private String describeStatus() {
        StringBuilder sb = new StringBuilder();
        if (model.isOpen() && model.getFile() != null) {
            sb.append(model.getFile().getName()).append("  -  ");
        }
        sb.append("Pagina ").append(currentPage + 1).append(" di ").append(model.getPageCount());
        if (bookmarksDirty) {
            sb.append("  -  segnalibri modificati (Ctrl+S per salvare)");
        }
        return sb.toString();
    }

    private void setSidebarVisible(boolean visible) {
        if (visible) {
            if (splitPane.getParent() == null) {
                getContentPane().remove(viewerScroll);
                splitPane.setRightComponent(viewerScroll);
                getContentPane().add(splitPane, BorderLayout.CENTER);
            }
        } else {
            if (splitPane.getParent() != null) {
                getContentPane().remove(splitPane);
                getContentPane().add(viewerScroll, BorderLayout.CENTER);
            }
        }
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private void updateUiState() {
        boolean open = model.isOpen();
        int count = model.getPageCount();
        prevBtn.setEnabled(open && currentPage > 0);
        nextBtn.setEnabled(open && currentPage < count - 1);
        pageField.setEnabled(open);
        pageField.setText(open ? String.valueOf(currentPage + 1) : "");
        pageCountLabel.setText("di " + count);
        saveBmBtn.setEnabled(open && bookmarksDirty);
        zoomBox.setEnabled(open);
        thumbnails.setSelectedPage(open ? currentPage : -1);
        statusLabel.setText(describeStatus());
    }

    @Override
    public void dispose() {
        model.close();
        super.dispose();
    }
}
