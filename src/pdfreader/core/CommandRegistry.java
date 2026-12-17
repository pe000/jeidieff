package pdfreader.core;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;

/**
 * Registro dei comandi dell'applicazione: raccoglie i Command (del nucleo e
 * delle feature), applica gli shortcut personalizzati salvati in Settings e
 * installa i binding tastiera sul root pane. Le impostazioni modificano gli
 * shortcut tramite setShortcut()/resetShortcut() e poi riapplicano i binding.
 */
public class CommandRegistry {

    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Map<String, KeyStroke> applied = new HashMap<>();
    private final Settings settings;

    public CommandRegistry(Settings settings) {
        this.settings = settings;
    }

    /** Registra un comando; se esiste uno shortcut salvato, sovrascrive quello di default. */
    public void register(Command command) {
        String saved = settings.getShortcut(command.getId());
        if (saved != null) {
            KeyStroke ks = KeyStroke.getKeyStroke(saved);
            if (ks != null) {
                command.setKeyStroke(ks);
            }
        }
        commands.put(command.getId(), command);
    }

    public Collection<Command> all() {
        return List.copyOf(commands.values());
    }

    public Command get(String id) {
        return commands.get(id);
    }

    /** Comandi che usano già questa combinazione (escluso commandId). */
    public Command conflict(KeyStroke ks, String excludeId) {
        if (ks == null) {
            return null;
        }
        for (Command c : commands.values()) {
            if (!c.getId().equals(excludeId) && ks.equals(c.getKeyStroke())) {
                return c;
            }
        }
        return null;
    }

    /**
     * Imposta lo shortcut di un comando: controlla i conflitti, aggiorna il
     * comando, persiste su Settings e restituisce true se tutto ok.
     */
    public boolean setShortcut(String commandId, KeyStroke ks) {
        Command c = commands.get(commandId);
        if (c == null) {
            return false;
        }
        Command other = conflict(ks, commandId);
        if (other != null) {
            return false;
        }
        c.setKeyStroke(ks);
        settings.setShortcut(commandId, ks == null ? null : ks.toString());
        settings.save();
        return true;
    }

    /** Ripristina lo shortcut di default del comando e lo rimuove dalle impostazioni. */
    public void resetShortcut(String commandId) {
        Command c = commands.get(commandId);
        if (c == null) {
            return;
        }
        c.setKeyStroke(c.getDefaultKeyStroke());
        settings.setShortcut(commandId, null);
        settings.save();
    }

    /** Installa (o reinstalla) tutti i binding dei comandi sul root pane. */
    public void applyBindings(JRootPane root) {
        var input = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        var actions = root.getActionMap();
        for (Command c : commands.values()) {
            String mapKey = "cmd." + c.getId();
            KeyStroke old = applied.get(mapKey);
            if (old != null && !old.equals(c.getKeyStroke())) {
                input.remove(old);
            }
            if (c.getKeyStroke() != null) {
                input.put(c.getKeyStroke(), mapKey);
            }
            applied.put(mapKey, c.getKeyStroke());
            actions.put(mapKey, c.getAction());
        }
    }
}
