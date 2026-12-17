package pdfreader.core;

import javax.swing.Action;
import javax.swing.KeyStroke;

/**
 * Un comando dell'applicazione con shortcut configurabile:
 * id univoco, descrizione, azione e combinazione tasti (modificabile
 * dalle impostazioni e persistita in Settings).
 */
public class Command {

    private final String id;
    private final String description;
    private final Action action;
    private final KeyStroke defaultKeyStroke;
    private KeyStroke keyStroke;

    public Command(String id, String description, Action action, KeyStroke defaultKeyStroke) {
        this.id = id;
        this.description = description;
        this.action = action;
        this.defaultKeyStroke = defaultKeyStroke;
        this.keyStroke = defaultKeyStroke;
    }

    public String getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public Action getAction() {
        return action;
    }

    public KeyStroke getDefaultKeyStroke() {
        return defaultKeyStroke;
    }

    public KeyStroke getKeyStroke() {
        return keyStroke;
    }

    public void setKeyStroke(KeyStroke keyStroke) {
        this.keyStroke = keyStroke;
    }
}
