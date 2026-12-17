package pdfreader.core;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.io.File;
import java.io.IOException;
import javax.swing.AbstractAction;
import javax.swing.Action;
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
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * nucleo dell'applicazione: finestra, toolbar di navigazione/zoom, pannello
 * laterale dinamico, barra di stato, event bus.
 *
 * Non conosce le singole funzionalità: le carica dal FeatureRegistry
 * (ServiceLoader) e collega toolbar/scorciatoie/eventi tramite l'interfaccia
 * Feature. Nuove funzioni = nuove classi Feature, zero modifiche qui (OCP/DIP).
 */
public class PdfReaderFrame extends JFrame implements AppContext {

    private static final String ZOOM_FIT_WIDTH = "Adatta larghezza";

    private final PdfDocumentModel model = new PdfDocumentModel();
    private final EventBus eventBus = new EventBus();
    private final RenderService renderService = new RenderService();
    private final PageViewer viewer = new PageViewer();
    private final JScrollPane viewerScroll = new JScrollPane(viewer);

    private final JButton openBtn = new JButton("Apri...");
    private final JButton prevBtn = new JButton("< Indietro");
    private final JButton nextBtn = new JButton("Avanti >");
    private final JTextField pageField = new JTextField(4);
    private final JLabel pageCountLabel = new JLabel("di 0");
    private final JComboBox<String> zoomBox = new JComboBox<>(new String[]{
            ZOOM_FIT_WIDTH, "50%", "75%", "100%", "125%", "150%", "200%"});
    private final JToggleButton sidebarToggle = new JToggleButton("Pannello", true);
    private final JLabel statusLabel = new JLabel("Pronto");

    private JSplitPane splitPane;
    private int currentPage = 0;
    private boolean bookmarksDirty = false;

    public PdfReaderFrame() {
        super("Lettore PDF");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setLocationRelativeTo(null);

        FeatureRegistry registry = new FeatureRegistry(this);
        registry.loadDefaults();

        buildToolbar(registry);
        buildContent(registry);
        buildStatusBar();
        wireListeners();
        installWheelScrolling();

        eventBus.subscribe(BookmarksChangedEvent.class, e -> {
            bookmarksDirty = e.dirty();
            updateUiState();
        });
        updateUiState();
    }

    // ------------------------------------------------------------------
    // AppContext: accesso delle feature al nucleo
    // ------------------------------------------------------------------

    @Override
    public PdfDocumentModel getModel() {
        return model;
    }

    @Override
    public EventBus getEventBus() {
        return eventBus;
    }

    @Override
    public void goToPage(int pageIndex) {
        int count = model.getPageCount();
        if (!model.isOpen() || count == 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(pageIndex, count - 1));
        if (clamped != currentPage) {
            currentPage = clamped;
            renderCurrentPage();
        }
        eventBus.publish(new PageChangedEvent(currentPage, count));
        updateUiState();
    }

    @Override
    public int getCurrentPage() {
        return currentPage;
    }

    @Override
    public File getCurrentFile() {
        return model.getFile();
    }

    @Override
    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    // ------------------------------------------------------------------
    // Costruzione UI
    // ------------------------------------------------------------------

    private void buildToolbar(FeatureRegistry registry) {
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
        bar.add(sidebarToggle);

        // contributi delle feature (azioni e scorciatoie), senza toccare il nucleo
        boolean first = true;
        for (Feature feature : registry.getFeatures()) {
            if (!feature.toolbarActions().isEmpty()) {
                bar.addSeparator();
            }
            for (Action action : feature.toolbarActions()) {
                bar.add(new JButton(action));
            }
            for (Feature.KeyBinding kb : feature.keyBindings()) {
                getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(kb.keyStroke(), kb.name());
                getRootPane().getActionMap().put(kb.name(), kb.action());
            }
        }
        getContentPane().add(bar, BorderLayout.NORTH);
    }

    private void buildContent(FeatureRegistry registry) {
        SidePanel sidePanel = new SidePanel(registry.getFeatures(), this);
        splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sidePanel, viewerScroll);
        splitPane.setDividerLocation(240);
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
        sidebarToggle.addActionListener(e -> setSidebarVisible(sidebarToggle.isSelected()));

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK), "open");
        getRootPane().getActionMap().put("open", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                chooseAndOpen();
            }
        });
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0), "next");
        getRootPane().getActionMap().put("next", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                goToPage(currentPage + 1);
            }
        });
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0), "prev");
        getRootPane().getActionMap().put("prev", new AbstractAction() {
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
        viewerScroll.setWheelScrollingEnabled(false); // gestiamo noi la rotella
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
                zoomBox.setSelectedIndex(next); // scatena renderCurrentPage()
            }
            e.consume();
            return;
        }
        // Shift + rotella: orizzontale, altrimenti verticale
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
            eventBus.publish(new DocumentOpenedEvent(model, file));
            renderCurrentPage();
            eventBus.publish(new PageChangedEvent(currentPage, model.getPageCount()));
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

    // ------------------------------------------------------------------
    // Navigazione e render
    // ------------------------------------------------------------------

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
        setStatus("Render pagina " + (currentPage + 1) + "...");
        renderService.render(model, currentPage, currentScale(),
                img -> {
                    viewer.setImage(img);
                    updateUiState();
                },
                err -> viewer.showMessage("Errore di render: " + err.getMessage()));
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
        zoomBox.setEnabled(open);
        statusLabel.setText(describeStatus());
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

    @Override
    public void dispose() {
        eventBus.publish(new DocumentClosedEvent());
        model.close();
        super.dispose();
    }
}
