package pdfreader;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import pdfreader.core.Command;
import pdfreader.core.CommandRegistry;
import pdfreader.core.Settings;
import pdfreader.core.Theme;
import pdfreader.core.Toml;

/**
 * Test headless di impostazioni (TOML) e comandi: persistenza, default
 * scrolling continuo, override shortcut, conflitti, binding sul root pane.
 */
public class SettingsTest {

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("settings-test");
        Path file = tmp.resolve(Settings.FILE_NAME); // impostazioni.toml

        // 1) default: scorrimento continuo attivo, tema classico, file TOML
        Settings s = new Settings(file);
        check(s.getFile().getFileName().toString().equals("impostazioni.toml"), "file = impostazioni.toml");
        check(s.isContinuousScroll(), "scorrimento continuo di default = true");
        check(s.getTheme().equals("classica"), "tema di default = classical");
        check(s.getWheelSpeed() == Settings.DEFAULT_WHEEL_SPEED, "wheel speed di default");
        check(s.getCachePagineMb() == Settings.DEFAULT_CACHE_MB, "cache di default = 64 MB");
        check(s.getQualitaRender().equals("media"), "qualita di default = media");

        // 2) roundtrip persistenza TOML
        s.setTheme("scura");
        s.setWheelSpeed(7);
        s.setContinuousScroll(false);
        s.setCachePagineMb(128);
        s.setQualitaRender("bassa");
        s.setShortcut("open", KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK).toString());
        s.save();
        String content = Files.readString(file);
        check(content.contains("tema = \"scura\""), "TOML: tema quotato");
        check(content.contains("velocita_rotella = 7"), "TOML: intero senza virgolette");
        check(content.contains("scorrimento_continuo = false"), "TOML: booleano");
        check(content.contains("[shortcut]"), "TOML: sezione [shortcut]");
        Settings s2 = new Settings(file);
        check(s2.getTheme().equals("scura"), "tema persistito");
        check(s2.getWheelSpeed() == 7, "wheel speed persistita");
        check(!s2.isContinuousScroll(), "scorrimento continuo persistito");
        check(s2.getCachePagineMb() == 128, "cache MB persistita");
        check(s2.getQualitaRender().equals("bassa"), "qualita persistita");
        check(s2.getShortcut("open") != null, "shortcut persistita");
        check(Theme.byId("scura") == Theme.SCURA && Theme.byId("bianca") == Theme.BIANCA
                && Theme.byId("classica") == Theme.CLASSICA, "Theme.byId");
        check(Theme.byId("inesistente") == Theme.CLASSICA, "tema sconosciuto -> default");
        check(new Settings(file).maxRenderScale() == 1.5f, "qualita bassa -> scala max 1.5");

        // 3) CommandRegistry: default, override da settings, conflitti, binding
        Settings s3 = new Settings(file);
        CommandRegistry reg = new CommandRegistry(s3);
        Command open = new Command("open", "Apri", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
            }
        }, KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK));
        Command exit = new Command("exit", "Esci", open.getAction(),
                KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK));
        reg.register(open);
        reg.register(exit);
        check(open.getKeyStroke().equals(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK)),
                "shortcut da settings applicato");
        check(!reg.setShortcut("exit", KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK)),
                "conflitto di shortcut rifiutato");
        check(reg.conflict(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK), "exit") == open,
                "conflict() trova il comando");
        KeyStroke ks = KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK);
        check(reg.setShortcut("exit", ks), "setShortcut valida ok");
        check(exit.getKeyStroke().equals(ks), "shortcut aggiornata sul comando");
        check(new Settings(file).getShortcut("exit") != null, "shortcut persistita su file");
        JRootPane root = new JRootPane();
        reg.applyBindings(root);
        check(root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(ks) != null,
                "binding presente nel root pane");
        check(root.getActionMap().get("cmd.exit") != null, "azione registrata nel root pane");
        reg.resetShortcut("exit");
        check(exit.getKeyStroke().equals(exit.getDefaultKeyStroke()), "reset shortcut a default");

        // 4) i 3 temi sono applicabili (headless: solo UIManager)
        for (Theme t : Theme.values()) {
            t.apply(null);
            check(UIManager.getColor("controlText") != null, "tema applicato: " + t.id());
        }

        // 5) Toml.parse su file inesistente -> mappa vuota, nessun errore
        Map<String, String> empty = Toml.parse(tmp.resolve("non-esiste.toml"));
        check(empty.isEmpty(), "TOML: file mancante -> mappa vuota");

        System.out.println("TUTTI I TEST SETTINGS SUPERATI");
    }

    private static void check(boolean cond, String what) {
        if (!cond) {
            throw new AssertionError("FALLITO: " + what);
        }
        System.out.println("OK: " + what);
    }
}
