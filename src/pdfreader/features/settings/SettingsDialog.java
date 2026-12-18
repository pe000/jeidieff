package pdfreader.features.settings;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import pdfreader.core.AppContext;
import pdfreader.core.Command;
import pdfreader.core.CommandRegistry;
import pdfreader.core.Settings;
import pdfreader.core.SettingsChangedEvent;

/**
 * Finestra delle impostazioni divisa in sezioni con bottoni laterali
 * (CardLayout): "Comandi" e "Performance".
 *
 * Le modifiche sono in STAGING: diventano operative e vengono salvate nel
 * file TOML solo quando si preme "Salva" (apply + settings.save() + evento
 * SettingsChangedEvent). "Annulla" ricarica il file e scarta le modifiche.
 */
public class SettingsDialog extends JDialog {

    private static final String CARD_COMMANDS = "comandi";
    private static final String CARD_PERFORMANCE = "performance";

    private final AppContext context;
    private final Settings settings;
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final Map<String, KeyStroke> pendingShortcuts = new LinkedHashMap<>(); // null = rimuovi
    private final JLabel statusLabel = new JLabel(" ");
    private CommandsPanel commandsPanel;
    private PerformancePanel performancePanel;

    public SettingsDialog(AppContext context) {
        super(context.getRootWindow(), "Impostazioni", ModalityType.MODELESS);
        this.context = context;
        this.settings = context.getSettings();
        setLayout(new BorderLayout(8, 8));

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        ButtonGroup group = new ButtonGroup();
        addSectionButton(side, group, "Comandi", CARD_COMMANDS, true);
        addSectionButton(side, group, "Performance", CARD_PERFORMANCE, false);

        commandsPanel = new CommandsPanel();
        performancePanel = new PerformancePanel();
        cardPanel.add(commandsPanel, CARD_COMMANDS);
        cardPanel.add(performancePanel, CARD_PERFORMANCE);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(statusLabel, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton save = new JButton("Salva");
        save.setToolTipText("Rende operative le impostazioni e le salva in impostazioni.toml");
        save.addActionListener(e -> saveAll());
        JButton cancel = new JButton("Annulla");
        cancel.setToolTipText("Scarta le modifiche non salvate");
        cancel.addActionListener(e -> cancelAll());
        buttons.add(save);
        buttons.add(cancel);
        bottom.add(buttons, BorderLayout.EAST);

        add(side, BorderLayout.WEST);
        add(cardPanel, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        setSize(700, 520);
        setLocationRelativeTo(getOwner());
    }

    private void addSectionButton(JPanel side, ButtonGroup group, String label, String card, boolean selected) {
        JToggleButton b = new JToggleButton(label);
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setMaximumSize(new java.awt.Dimension(160, 32));
        b.setSelected(selected);
        b.addActionListener(e -> cards.show(cardPanel, card));
        group.add(b);
        side.add(b);
        side.add(Box.createVerticalStrut(6));
    }

    /** Staging di uno shortcut modificato (applicato solo su Salva). */
    void stageShortcut(String commandId, KeyStroke ksOrNull) {
        pendingShortcuts.put(commandId, ksOrNull);
        commandsPanel.refreshTable();
        statusLabel.setText("Modifiche in attesa di salvataggio (" + pendingShortcuts.size() + " shortcut)");
    }

    boolean hasPendingChanges() {
        return !pendingShortcuts.isEmpty()
                || commandsPanel.wheelValue() != settings.getWheelSpeed()
                || performancePanel.differsFrom(settings);
    }

    /** Salva: applica le modifiche, scrive il TOML, publica l'evento. */
    private void saveAll() {
        settings.setWheelSpeed(commandsPanel.wheelValue());
        performancePanel.applyTo(settings);
        CommandRegistry registry = context.getCommandRegistry();
        for (Map.Entry<String, KeyStroke> e : pendingShortcuts.entrySet()) {
            registry.setShortcut(e.getKey(), e.getValue()); // persiste su settings
        }
        JRootPane root = (JRootPane) SwingUtilities.getRootPane(context.getRootWindow());
        if (root != null) {
            registry.applyBindings(root);
        }
        settings.save(); // -> impostazioni.toml nella radice del programma
        context.getEventBus().publish(new SettingsChangedEvent());
        pendingShortcuts.clear();
        commandsPanel.refreshTable();
        statusLabel.setText("Impostazioni salvate in " + settings.getFile().getFileName());
    }

    /** Annulla: ricarica dal TOML e scarta lo staging. */
    private void cancelAll() {
        settings.load();
        pendingShortcuts.clear();
        commandsPanel.resetFrom(settings, context.getCommandRegistry());
        performancePanel.resetFrom(settings);
        statusLabel.setText("Modifiche annullate (ricaricate da " + settings.getFile().getFileName() + ")");
    }

    // ------------------------------------------------------------------
    // Sezione Comandi: velocità rotella (staging) + shortcut (staging)
    // ------------------------------------------------------------------

    class CommandsPanel extends JPanel {
        private final JSpinner wheelSpinner;
        private final ShortcutTableModel tableModel;

        CommandsPanel() {
            super(new BorderLayout(8, 8));
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

            JPanel wheel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            wheel.add(new JLabel("Velocità di scorrimento della rotella:"));
            wheelSpinner = new JSpinner(new SpinnerNumberModel(
                    settings.getWheelSpeed(), Settings.MIN_WHEEL_SPEED, Settings.MAX_WHEEL_SPEED, 1));
            wheel.add(wheelSpinner);
            add(wheel, BorderLayout.NORTH);

            tableModel = new ShortcutTableModel();
            JTable table = new JTable(tableModel);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setFillsViewportHeight(true);
            add(new JScrollPane(table), BorderLayout.CENTER);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JButton edit = new JButton("Modifica shortcut…");
            edit.addActionListener(e -> editSelected(table));
            JButton reset = new JButton("Ripristina predefinite");
            reset.addActionListener(e -> {
                for (Command c : context.getCommandRegistry().all()) {
                    stageShortcut(c.getId(), c.getDefaultKeyStroke());
                }
                statusLabel.setText("Shortcut ripristinate (in attesa di salvataggio)");
            });
            buttons.add(edit);
            buttons.add(reset);
            add(buttons, BorderLayout.SOUTH);
        }

        int wheelValue() {
            return (Integer) wheelSpinner.getValue();
        }

        void refreshTable() {
            tableModel.refresh();
        }

        void resetFrom(Settings s, CommandRegistry registry) {
            wheelSpinner.setValue(s.getWheelSpeed());
            tableModel.refresh();
        }

        private void editSelected(JTable table) {
            int row = table.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Seleziona prima un comando dalla tabella.",
                        "Nessuna selezione", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            Command command = tableModel.commandAt(row);
            ShortcutEditorDialog editor = new ShortcutEditorDialog(SettingsDialog.this, context, command);
            editor.setVisible(true);
        }
    }

    /** Modello tabella comandi con overlay delle modifiche in staging. */
    class ShortcutTableModel extends AbstractTableModel {
        private List<Command> commands = List.of();

        ShortcutTableModel() {
            refresh();
        }

        void refresh() {
            commands = List.copyOf(context.getCommandRegistry().all());
            fireTableDataChanged();
        }

        Command commandAt(int row) {
            return commands.get(row);
        }

        @Override
        public int getRowCount() {
            return commands.size();
        }

        @Override
        public int getColumnCount() {
            return 2;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? "Comando" : "Shortcut";
        }

        @Override
        public Object getValueAt(int row, int column) {
            Command c = commands.get(row);
            if (column == 0) {
                return c.getDescription();
            }
            if (pendingShortcuts.containsKey(c.getId())) {
                KeyStroke ks = pendingShortcuts.get(c.getId());
                return (ks == null ? "—" : ks.toString()) + "  (non salvato)";
            }
            KeyStroke ks = c.getKeyStroke();
            return ks == null ? "—" : ks.toString();
        }
    }

    // ------------------------------------------------------------------
    // Sezione Performance (staging: applyTo solo su Salva)
    // ------------------------------------------------------------------

    class PerformancePanel extends JPanel {
        private final JSpinner cacheSpinner;
        private final JComboBox<String> qualityCombo;
        private final javax.swing.JCheckBox continuousBox;

        PerformancePanel() {
            super(new BorderLayout(8, 8));
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            JPanel form = new JPanel(new java.awt.GridLayout(0, 2, 8, 8));

            form.add(new JLabel("RAM max cache pagine (MB):"));
            cacheSpinner = new JSpinner(new SpinnerNumberModel(
                    settings.getCachePagineMb(), Settings.MIN_CACHE_MB, Settings.MAX_CACHE_MB, 16));
            form.add(cacheSpinner);

            form.add(new JLabel("Qualità di render:"));
            qualityCombo = new JComboBox<>(new String[]{"bassa", "media", "alta"});
            qualityCombo.setSelectedItem(settings.getQualitaRender());
            form.add(qualityCombo);

            form.add(new JLabel("Scorrimento continuo (di default):"));
            continuousBox = new javax.swing.JCheckBox();
            continuousBox.setSelected(settings.isContinuousScroll());
            form.add(continuousBox);

            add(form, BorderLayout.NORTH);
            add(new JLabel("<html><body style='width:420px'>Queste impostazioni riducono l'uso di CPU e RAM: "
                    + "la cache limita la memoria per le pagine renderizzate, la qualità di render limita la "
                    + "risoluzione massima, lo scorrimento continuo renderizza solo le pagine visibili. "
                    + "Diventa/no operative solo dopo <b>Salva</b>.</body></html>"),
                    BorderLayout.CENTER);
        }

        boolean differsFrom(Settings s) {
            return (Integer) cacheSpinner.getValue() != s.getCachePagineMb()
                    || !qualityCombo.getSelectedItem().equals(s.getQualitaRender())
                    || continuousBox.isSelected() != s.isContinuousScroll();
        }

        void applyTo(Settings s) {
            s.setCachePagineMb((Integer) cacheSpinner.getValue());
            s.setQualitaRender((String) qualityCombo.getSelectedItem());
            s.setContinuousScroll(continuousBox.isSelected());
        }

        void resetFrom(Settings s) {
            cacheSpinner.setValue(s.getCachePagineMb());
            qualityCombo.setSelectedItem(s.getQualitaRender());
            continuousBox.setSelected(s.isContinuousScroll());
        }
    }

    // ------------------------------------------------------------------
    // Editor di una singola shortcut, con registrazione da tastiera (staging)
    // ------------------------------------------------------------------

    static class ShortcutEditorDialog extends JDialog {
        private final SettingsDialog owner;
        private final AppContext context;
        private final Command command;
        private KeyStroke captured;
        private boolean removeRequested = false;
        private boolean recording = false;
        private final JLabel capturedLabel;
        private KeyEventDispatcher dispatcher;

        ShortcutEditorDialog(SettingsDialog owner, AppContext context, Command command) {
            super(owner, "Shortcut per: " + command.getDescription(), ModalityType.APPLICATION_MODAL);
            this.owner = owner;
            this.context = context;
            this.command = command;
            setLayout(new BorderLayout(8, 8));
            ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

            KeyStroke current = command.getKeyStroke();
            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
            top.add(new JLabel("Attuale:"));
            top.add(new JLabel(current == null ? "—" : current.toString()));
            add(top, BorderLayout.NORTH);

            capturedLabel = new JLabel("Nuova: —");
            JPanel center = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JButton record = new JButton("Registra…");
            record.addActionListener(e -> toggleRecording(record));
            center.add(record);
            center.add(capturedLabel);
            add(center, BorderLayout.CENTER);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            JButton apply = new JButton("Usa questa");
            apply.addActionListener(e -> apply());
            JButton remove = new JButton("Rimuovi");
            remove.addActionListener(e -> {
                removeRequested = true;
                dispose();
            });
            JButton cancel = new JButton("Annulla");
            cancel.addActionListener(e -> dispose());
            buttons.add(apply);
            buttons.add(remove);
            buttons.add(cancel);
            add(buttons, BorderLayout.SOUTH);

            pack();
            setLocationRelativeTo(getOwner());
        }

        private void toggleRecording(JButton record) {
            if (recording) {
                stopRecording();
                record.setText("Registra…");
            } else {
                recording = true;
                record.setText("Registrazione in corso… (ESC annulla)");
                capturedLabel.setText("Nuova: premi una combinazione…");
                dispatcher = new KeyEventDispatcher() {
                    @Override
                    public boolean dispatchKeyEvent(KeyEvent e) {
                        if (e.getID() != KeyEvent.KEY_PRESSED) {
                            return false;
                        }
                        int code = e.getKeyCode();
                        if (code == KeyEvent.VK_ESCAPE) {
                            stopRecording();
                            capturedLabel.setText("Nuova: — (annullato)");
                            record.setText("Registra…");
                            return true;
                        }
                        if (code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL
                                || code == KeyEvent.VK_ALT || code == KeyEvent.VK_META) {
                            return true; // ignora i soli modificatori
                        }
                        captured = KeyStroke.getKeyStroke(code, e.getModifiersEx());
                        stopRecording();
                        record.setText("Registra…");
                        capturedLabel.setText("Nuova: " + captured);
                        return true;
                    }
                };
                KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(dispatcher);
            }
        }

        private void stopRecording() {
            recording = false;
            if (dispatcher != null) {
                KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(dispatcher);
                dispatcher = null;
            }
        }

        private void apply() {
            KeyStroke ks = removeRequested ? null : captured;
            if (ks == null && !removeRequested) {
                dispose();
                return;
            }
            Command conflict = context.getCommandRegistry().conflict(ks, command.getId());
            if (conflict != null) {
                JOptionPane.showMessageDialog(this,
                        "Combinazione già assegnata a: " + conflict.getDescription(),
                        "Conflitto di shortcut", JOptionPane.WARNING_MESSAGE);
                return;
            }
            owner.stageShortcut(command.getId(), ks); // staging: operativa solo su Salva
            dispose();
        }

        @Override
        public void dispose() {
            stopRecording();
            super.dispose();
        }
    }
}
