package pdfreader.features.settings;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.List;
import javax.swing.AbstractAction;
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
import pdfreader.core.Theme;

/**
 * Finestra delle impostazioni divisa in sezioni con bottoni laterali
 * (CardLayout): "Aspetto" e "Comandi".
 */
public class SettingsDialog extends JDialog {

    private static final String CARD_ASPECT = "aspetto";
    private static final String CARD_COMMANDS = "comandi";
    private static final String CARD_PERFORMANCE = "performance";

    private final AppContext context;
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);

    public SettingsDialog(AppContext context) {
        super(context.getRootWindow(), "Impostazioni", ModalityType.MODELESS);
        this.context = context;
        setLayout(new BorderLayout(8, 8));

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        ButtonGroup group = new ButtonGroup();
        addSectionButton(side, group, "Aspetto", CARD_ASPECT, true);
        addSectionButton(side, group, "Comandi", CARD_COMMANDS, false);
        addSectionButton(side, group, "Performance", CARD_PERFORMANCE, false);

        cardPanel.add(new AspectPanel(context), CARD_ASPECT);
        cardPanel.add(new CommandsPanel(context), CARD_COMMANDS);
        cardPanel.add(new PerformancePanel(context), CARD_PERFORMANCE);

        add(side, BorderLayout.WEST);
        add(cardPanel, BorderLayout.CENTER);

        setSize(700, 500);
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

    // ------------------------------------------------------------------
    // Sezione Aspetto
    // ------------------------------------------------------------------

    static class AspectPanel extends JPanel {
        AspectPanel(AppContext context) {
            super(new BorderLayout(8, 8));
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            Settings settings = context.getSettings();

            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
            top.add(new JLabel("Tema dell'interfaccia:"));
            JComboBox<Theme> combo = new JComboBox<>(Theme.values());
            combo.setSelectedItem(Theme.byId(settings.getTheme()));
            combo.addActionListener(e -> {
                Theme theme = (Theme) combo.getSelectedItem();
                settings.setTheme(theme.id());
                settings.save();
                theme.apply(context.getRootWindow()); // applique subito a tutta l'app
            });
            top.add(combo);
            add(top, BorderLayout.NORTH);

            // anteprima: i componenti cambiano colore applicando il tema
            JPanel preview = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
            preview.setBorder(BorderFactory.createTitledBorder("Anteprima"));
            preview.add(new JLabel("Testo di esempio"));
            preview.add(new javax.swing.JTextField("campo di testo", 14));
            preview.add(new JButton("Pulsante"));
            preview.add(new javax.swing.JCheckBox("opzione"));
            add(preview, BorderLayout.CENTER);
        }
    }

    // ------------------------------------------------------------------
    // Sezione Performance
    // ------------------------------------------------------------------

    static class PerformancePanel extends JPanel {
        PerformancePanel(AppContext context) {
            super(new BorderLayout(8, 8));
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            Settings settings = context.getSettings();

            JPanel form = new JPanel(new java.awt.GridLayout(0, 2, 8, 8));

            // RAM massima per la cache delle pagine renderizzate
            form.add(new JLabel("RAM max cache pagine (MB):"));
            JSpinner cache = new JSpinner(new SpinnerNumberModel(
                    settings.getCachePagineMb(), Settings.MIN_CACHE_MB, Settings.MAX_CACHE_MB, 16));
            cache.addChangeListener(e -> {
                settings.setCachePagineMb((Integer) cache.getValue());
                settings.save();
                context.getEventBus().publish(new pdfreader.core.SettingsChangedEvent());
            });
            form.add(cache);

            // qualità di render (cap della scala: aiuta CPU/RAM deboli)
            form.add(new JLabel("Qualità di render:"));
            JComboBox<String> quality = new JComboBox<>(new String[]{"bassa", "media", "alta"});
            quality.setSelectedItem(settings.getQualitaRender());
            quality.addActionListener(e -> {
                settings.setQualitaRender((String) quality.getSelectedItem());
                settings.save();
                context.getEventBus().publish(new pdfreader.core.SettingsChangedEvent());
            });
            form.add(quality);

            // modalità scorrimento continuo (default) o pagina singola
            form.add(new JLabel("Scorrimento continuo (di default):"));
            javax.swing.JCheckBox continuous = new javax.swing.JCheckBox();
            continuous.setSelected(settings.isContinuousScroll());
            continuous.addActionListener(e -> {
                settings.setContinuousScroll(continuous.isSelected());
                settings.save();
                context.getEventBus().publish(new pdfreader.core.SettingsChangedEvent());
            });
            form.add(continuous);

            add(form, BorderLayout.NORTH);
            add(new JLabel("<html><body style='width:420px'>Queste impostazioni riducono l'uso di CPU e RAM: "
                    + "la cache limita la memoria per le pagine renderizzate, la qualità di render limita la "
                    + "risoluzione massima, lo scorrimento continuo renderizza solo le pagine visibili.</body></html>"),
                    BorderLayout.CENTER);
        }
    }

    // ------------------------------------------------------------------
    // Sezione Comandi
    // ------------------------------------------------------------------

    static class CommandsPanel extends JPanel {
        private final AppContext context;
        private final ShortcutTableModel tableModel;

        CommandsPanel(AppContext context) {
            super(new BorderLayout(8, 8));
            this.context = context;
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

            // velocità di scorrimento della rotella
            JPanel wheel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            wheel.add(new JLabel("Velocità di scorrimento della rotella:"));
            Settings settings = context.getSettings();
            JSpinner speed = new JSpinner(new SpinnerNumberModel(
                    settings.getWheelSpeed(), Settings.MIN_WHEEL_SPEED, Settings.MAX_WHEEL_SPEED, 1));
            speed.addChangeListener(e -> {
                settings.setWheelSpeed((Integer) speed.getValue());
                settings.save();
            });
            wheel.add(speed);
            add(wheel, BorderLayout.NORTH);

            // tabella dei comandi con shortcut
            tableModel = new ShortcutTableModel(context.getCommandRegistry());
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
                    context.getCommandRegistry().resetShortcut(c.getId());
                }
                context.getCommandRegistry().applyBindings(
                        (javax.swing.JRootPane) SwingUtilities.getRootPane(context.getRootWindow()));
                tableModel.refresh();
            });
            buttons.add(edit);
            buttons.add(reset);
            add(buttons, BorderLayout.SOUTH);
        }

        private void editSelected(JTable table) {
            int row = table.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Seleziona prima un comando dalla tabella.",
                        "Nessuna selezione", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            Command command = tableModel.commandAt(row);
            ShortcutEditorDialog editor = new ShortcutEditorDialog(this, context, command);
            editor.setVisible(true);
            if (editor.applied()) {
                context.getCommandRegistry().applyBindings(
                        (javax.swing.JRootPane) SwingUtilities.getRootPane(context.getRootWindow()));
                tableModel.refresh();
            }
        }
    }

    /** Modello della tabella comandi: descrizione + shortcut corrente. */
    static class ShortcutTableModel extends AbstractTableModel {
        private final CommandRegistry registry;
        private List<Command> commands;

        ShortcutTableModel(CommandRegistry registry) {
            this.registry = registry;
            refresh();
        }

        void refresh() {
            commands = List.copyOf(registry.all());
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
            KeyStroke ks = c.getKeyStroke();
            return ks == null ? "—" : ks.toString();
        }
    }

    // ------------------------------------------------------------------
    // Editor di una singola shortcut, con registrazione da tastiera
    // ------------------------------------------------------------------

    static class ShortcutEditorDialog extends JDialog {
        private final AppContext context;
        private final Command command;
        private KeyStroke captured;
        private boolean applied = false;
        private boolean recording = false;
        private final JLabel capturedLabel;
        private KeyEventDispatcher dispatcher;

        ShortcutEditorDialog(JPanel owner, AppContext context, Command command) {
            super((java.awt.Window) SwingUtilities.getWindowAncestor(owner),
                    "Shortcut per: " + command.getDescription(), ModalityType.APPLICATION_MODAL);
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
            JButton apply = new JButton("Applica");
            apply.addActionListener(e -> apply());
            JButton remove = new JButton("Rimuovi");
            remove.addActionListener(e -> {
                if (context.getCommandRegistry().setShortcut(command.getId(), null)) {
                    applied = true;
                    dispose();
                }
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

        boolean applied() {
            return applied;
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
            if (captured == null) {
                dispose();
                return;
            }
            Command conflict = context.getCommandRegistry().conflict(captured, command.getId());
            if (conflict != null) {
                JOptionPane.showMessageDialog(this,
                        "Combinazione già assegnata a: " + conflict.getDescription(),
                        "Conflitto di shortcut", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (context.getCommandRegistry().setShortcut(command.getId(), captured)) {
                applied = true;
                dispose();
            }
        }

        @Override
        public void dispose() {
            stopRecording();
            super.dispose();
        }
    }
}
