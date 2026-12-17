package pdfreader.core;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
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
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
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
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Nucleo dell'applicazione: menu bar, toolbar (zoom/pannello), barra di
 * navigazione IN FONDO alla finestra di lettura, area di lettura con doppia
 * modalità (pagina singola / scorrimento continuo di default), event bus,
 * registro comandi e impostazioni (impostazioni.toml nella radice programma).
 *
 * Le classi UI pesanti (pannello continuo, viewer singolo, card delle feature)
 * vengono istanziate in modo lazy, solo quando servono davvero.
 * Le feature vengono caricate dal FeatureRegistry (ServiceLoader): nessuna
 * modifica qui per aggiungerne di nuove (OCP/DIP).
 */
public class PdfReaderFrame extends JFrame implements AppContext {

    private static final String ZOOM_FIT_WIDTH = "Adatta larghezza";
    private static final int MAX_RENDER_PX = 3000; // cap per CPU/RAM deboli

    private final PdfDocumentModel model = new PdfDocumentModel();
    private final EventBus eventBus = new EventBus();
    private final Settings settings = new Settings();
    private final CommandRegistry commandRegistry = new CommandRegistry(settings);
    private final PageCache pageCache = new PageCache(() -> (long) settings.getCachePagineMb() * 1024L * 1024L);
    private final RenderService renderService = new RenderService(pageCache);
    private final JScrollPane viewerScroll = new JScrollPane();

    // istanziati lazy
    private PageViewer singleViewer;
    private ContinuousScrollPanel continuousPanel;

    private final JButton openBtn;
    private final JButton prevBtn = new JButton("< Indietro");
    private final JButton nextBtn = new JButton("Avanti >");
    private final JTextField pageField = new JTextField(4);
    private final JLabel pageCountLabel = new JLabel("di 0");
    private final JComboBox<String> zoomBox = new JComboBox<>(new String[]{
            ZOOM_FIT_WIDTH, "50%", "75%", "100%", "125%", "150%", "200%"});
    private final JToggleButton sidebarToggle = new JToggleButton("Pannello", true);
    private final JLabel statusLabel = new JLabel("Pronto");

    private JSplitPane splitPane;
    private JPanel readingArea;
    private int currentPage = 0;
    private boolean bookmarksDirty = false;
    private boolean continuousMode;

    public PdfReaderFrame() {
        super("Lettore PDF");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setLocationRelativeTo(null);

        FeatureRegistry registry = new FeatureRegistry(this);
        registry.loadDefaults();

        registerCoreCommands();
        for (Feature feature : registry.getFeatures()) {
            for (Command command : feature.commands()) {
                commandRegistry.register(command);
            }
        }
        openBtn = new JButton(commandRegistry.get("open").getAction());

        buildMenuBar(registry);
        buildToolbar(registry);
        buildContent(registry);
        buildStatusBar();
        wireListeners();
        installWheelScrolling();
        commandRegistry.applyBindings(getRootPane());

        eventBus.subscribe(BookmarksChangedEvent.class, e -> {
            bookmarksDirty = e.dirty();
            updateUiState();
        });
        eventBus.subscribe(SettingsChangedEvent.class, e -> setupView());

        continuousMode = settings.isContinuousScroll();
        setupView();
        Theme.byId(settings.getTheme()).apply(this);
        updateUiState();
    }

    // ------------------------------------------------------------------
    // Comandi del nucleo (shortcut configurabili dalle impostazioni)
    // ------------------------------------------------------------------

    private void registerCoreCommands() {
        commandRegistry.register(new Command("open", "Apri un file PDF…",
                new AbstractAction("Apri…") {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        chooseAndOpen();
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK)));
        commandRegistry.register(new Command("exit", "Esci dall'applicazione",
                new AbstractAction("Esci") {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        dispose();
                        System.exit(0);
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK)));
        commandRegistry.register(new Command("prevPage", "Pagina precedente",
                new AbstractAction("Pagina precedente") {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        goToPage(currentPage - 1);
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0)));
        commandRegistry.register(new Command("nextPage", "Pagina successiva",
                new AbstractAction("Pagina successiva") {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        goToPage(currentPage + 1);
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0)));
        commandRegistry.register(new Command("zoomIn", "Zoom avanti",
                new AbstractAction("Zoom avanti") {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        stepZoom(+1);
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, InputEvent.CTRL_DOWN_MASK)));
        commandRegistry.register(new Command("zoomOut", "Zoom indietro",
                new AbstractAction("Zoom indietro") {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        stepZoom(-1);
                    }
                },
                KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, InputEvent.CTRL_DOWN_MASK)));
    }

    private void stepZoom(int delta) {
        int idx = zoomBox.getSelectedIndex();
        int next = Math.max(0, Math.min(idx + delta, zoomBox.getItemCount() - 1));
        zoomBox.setSelectedIndex(next);
    }

    // ------------------------------------------------------------------
    // AppContext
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
            if (continuousMode && continuousPanel != null) {
                continuousPanel.scrollToPage(clamped);
            } else {
                renderCurrentPage();
            }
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

    @Override
    public Settings getSettings() {
        return settings;
    }

    @Override
    public CommandRegistry getCommandRegistry() {
        return commandRegistry;
    }

    @Override
    public java.awt.Window getRootWindow() {
        return this;
    }

    // ------------------------------------------------------------------
    // Costruzione UI
    // ------------------------------------------------------------------

    private void buildMenuBar(FeatureRegistry registry) {
        JMenuBar menuBar = new JMenuBar();
        JMenu file = new JMenu("File");
        file.setMnemonic(KeyEvent.VK_F);
        file.add(new JMenuItem(commandRegistry.get("open").getAction()));
        file.addSeparator();
        file.add(new JMenuItem(commandRegistry.get("exit").getAction()));
        menuBar.add(file);
        for (Feature feature : registry.getFeatures()) {
            for (JMenu menu : feature.menus()) {
                menuBar.add(menu);
            }
        }
        setJMenuBar(menuBar);
    }

    private void buildToolbar(FeatureRegistry registry) {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(openBtn);
        bar.addSeparator();
        bar.add(new JLabel("Zoom: "));
        bar.add(zoomBox);
        bar.addSeparator();
        bar.add(sidebarToggle);
        for (Feature feature : registry.getFeatures()) {
            if (!feature.toolbarActions().isEmpty()) {
                bar.addSeparator();
            }
            for (Action action : feature.toolbarActions()) {
                bar.add(new JButton(action));
            }
        }
        getContentPane().add(bar, BorderLayout.NORTH);
    }

    private void buildContent(FeatureRegistry registry) {
        SidePanel sidePanel = new SidePanel(registry.getFeatures(), this);
        splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sidePanel, viewerScroll);
        splitPane.setDividerLocation(240);

        // finestra di lettura: area centrale + barra di navigazione IN FONDO
        readingArea = new JPanel(new BorderLayout());
        readingArea.add(splitPane, BorderLayout.CENTER);
        readingArea.add(buildNavigationBar(), BorderLayout.SOUTH);

        getContentPane().add(readingArea, BorderLayout.CENTER);
    }

    /** Barra con Indietro / numero pagina / Avanti, in fondo alla finestra di lettura. */
    private JPanel buildNavigationBar() {
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        nav.add(prevBtn);
        nav.add(pageField);
        nav.add(pageCountLabel);
        nav.add(nextBtn);
        return nav;
    }

    private void buildStatusBar() {
        JPanel status = new JPanel(new BorderLayout());
        status.add(statusLabel, BorderLayout.WEST);
        getContentPane().add(status, BorderLayout.SOUTH);
    }

    private void wireListeners() {
        prevBtn.addActionListener(e -> goToPage(currentPage - 1));
        nextBtn.addActionListener(e -> goToPage(currentPage + 1));
        pageField.addActionListener(e -> {
            try {
                goToPage(Integer.parseInt(pageField.getText().trim()) - 1);
            } catch (NumberFormatException ignored) {
                updateUiState();
            }
        });
        zoomBox.addActionListener(e -> onZoomChanged());
        sidebarToggle.addActionListener(e -> setSidebarVisible(sidebarToggle.isSelected()));
        // ricalcola l'adatta-larghezza quando cambia la dimensione della vista
        viewerScroll.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (continuousMode && isFitWidth()) {
                    continuousPanel.setScale(currentScale());
                }
            }
        });
    }

    // ------------------------------------------------------------------
    // Vista: pagina singola o scorrimento continuo (lazy, da impostazioni)
    // ------------------------------------------------------------------

    private PageViewer getSingleViewer() {
        if (singleViewer == null) {
            singleViewer = new PageViewer();
            installWheelScrollingOn(singleViewer);
        }
        return singleViewer;
    }

    private void setupView() {
        boolean wantContinuous = settings.isContinuousScroll();
        if (wantContinuous && continuousPanel == null) {
            continuousPanel = new ContinuousScrollPanel(this); // istanziato solo se serve
        }
        if (!wantContinuous && singleViewer == null) {
            getSingleViewer(); // lazy
        }
        continuousMode = wantContinuous;
        if (continuousMode) {
            viewerScroll.setViewportView(continuousPanel);
            continuousPanel.setScale(currentScale());
        } else {
            viewerScroll.setViewportView(getSingleViewer());
            renderCurrentPage();
        }
    }

    // ------------------------------------------------------------------
    // Scorrimento con la rotella del mouse (velocità da impostazioni)
    // ------------------------------------------------------------------

    private void installWheelScrolling() {
        viewerScroll.setWheelScrollingEnabled(false); // gestiamo noi la rotella
        installWheelScrollingOn(viewerScroll);
    }

    private void installWheelScrollingOn(JComponent c) {
        MouseWheelListener wheel = this::handleWheel;
        c.addMouseWheelListener(wheel);
    }

    private void handleWheel(MouseWheelEvent e) {
        if (e.isControlDown()) {
            stepZoom(e.getWheelRotation() < 0 ? +1 : -1);
            e.consume();
            return;
        }
        // Shift + rotella: orizzontale, altrimenti verticale
        JScrollBar bar = e.isShiftDown()
                ? viewerScroll.getHorizontalScrollBar()
                : viewerScroll.getVerticalScrollBar();
        int amount = e.getWheelRotation() * bar.getUnitIncrement() * settings.getWheelSpeed();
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
            if (!continuousMode) {
                renderCurrentPage();
            }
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

    private boolean isFitWidth() {
        String zoom = (String) zoomBox.getSelectedItem();
        return zoom == null || ZOOM_FIT_WIDTH.equals(zoom);
    }

    private float currentScale() {
        String zoom = (String) zoomBox.getSelectedItem();
        float scale;
        if (zoom == null || ZOOM_FIT_WIDTH.equals(zoom)) {
            float pageWidth = model.isOpen() ? model.getPageSize(currentPage).getWidth() : 595f;
            int viewportWidth = Math.max(200, viewerScroll.getViewport().getWidth() - 40);
            scale = pageWidth > 0 ? viewportWidth / pageWidth : 1.0f;
        } else {
            try {
                scale = Float.parseFloat(zoom.replace("%", "")) / 100f;
            } catch (NumberFormatException e) {
                scale = 1.0f;
            }
        }
        // cap di qualità (impostazione performance) e cap pixel: protects CPU/RAM deboli
        scale = Math.min(scale, settings.maxRenderScale());
        if (model.isOpen()) {
            float pageWidth = model.getPageSize(currentPage).getWidth();
            if (pageWidth * scale > MAX_RENDER_PX) {
                scale = MAX_RENDER_PX / pageWidth;
            }
        }
        return scale;
    }

    private void onZoomChanged() {
        if (continuousMode && continuousPanel != null) {
            continuousPanel.setScale(currentScale());
        } else {
            renderCurrentPage();
        }
    }

    private void renderCurrentPage() {
        if (!model.isOpen()) {
            getSingleViewer().showMessage("Apri un file PDF (Ctrl+O)");
            return;
        }
        setStatus("Render pagina " + (currentPage + 1) + "...");
        renderService.render(model, currentPage, currentScale(),
                img -> {
                    getSingleViewer().setImage(img);
                    updateUiState();
                },
                err -> {
                    System.err.println("Errore render: " + err);
                    getSingleViewer().showMessage("Errore di render: " + err.getMessage());
                });
    }

    private void setSidebarVisible(boolean visible) {
        if (visible) {
            if (splitPane.getParent() == null) {
                readingArea.remove(viewerScroll);
                readingArea.add(splitPane, BorderLayout.CENTER);
                splitPane.setRightComponent(viewerScroll);
            }
        } else {
            if (splitPane.getParent() != null) {
                readingArea.remove(splitPane);
                readingArea.add(viewerScroll, BorderLayout.CENTER);
            }
        }
        readingArea.revalidate();
        readingArea.repaint();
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
        renderService.shutdown();
        model.close();
        super.dispose();
    }
}
