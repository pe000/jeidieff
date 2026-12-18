package pdfreader;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import pdfreader.core.Command;
import pdfreader.core.CommandRegistry;
import pdfreader.core.Settings;

/**
 * Test di TUTTE le impostazioni: ogni chiave viene modificata, salvata nel
 * TOML, ricaricata e verificata; verifica clamp, mapping qualità, shortcut,
 * e la semantica "operative solo dopo il salvataggio".
 */
public class SettingsApplyTest {

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("settings-apply-test");
        Path file = tmp.resolve(Settings.FILE_NAME);

        // --- 1) "non salvato = non operativo": cambio in memoria senza save ---
        Settings s = new Settings(file);
        s.setWheelSpeed(9);
        s.setContinuousScroll(false);
        s.setCachePagineMb(256);
        s.setQualitaRender("alta");
        check(new Settings(file).getWheelSpeed() == Settings.DEFAULT_WHEEL_SPEED,
                "senza save il file resta ai default (non operativo)");
        // --- 2) save -> TOML scritto e ricaricato ---
        s.save();
        check(Files.isRegularFile(file), "save crea impostazioni.toml");
        String toml = Files.readString(file);
        check(toml.contains("velocita_rotella = 9"), "TOML: velocita_rotella");
        check(toml.contains("scorrimento_continuo = false"), "TOML: scorrimento_continuo");
        check(toml.contains("cache_pagine_mb = 256"), "TOML: cache_pagine_mb");
        check(toml.contains("qualita_render = \"alta\""), "TOML: qualita_render quotata");
        check(!toml.contains("tema"), "TOML: niente chiave tema");
        Settings r = new Settings(file);
        check(r.getWheelSpeed() == 9, "wheel speed ricaricata = 9");
        check(!r.isContinuousScroll(), "scorrimento continuo ricaricato = false");
        check(r.getCachePagineMb() == 256, "cache ricaricata = 256 MB");
        check(r.getQualitaRender().equals("alta"), "qualita ricaricata = alta");
        check(r.maxRenderScale() == 4.0f, "qualita alta -> scala max 4.0");

        // --- 3) tutte le velocità rotella 1..10: clamp e roundtrip ---
        for (int w = 1; w <= 10; w++) {
            s.setWheelSpeed(w);
            s.save();
            check(new Settings(file).getWheelSpeed() == w, "wheel speed " + w + " persistita");
        }
        s.setWheelSpeed(0);
        check(s.getWheelSpeed() == Settings.MIN_WHEEL_SPEED, "clamp wheel min = 1");
        s.setWheelSpeed(999);
        check(s.getWheelSpeed() == Settings.MAX_WHEEL_SPEED, "clamp wheel max = 10");

        // --- 4) cache MB: clamp 16..512 e roundtrip ---
        s.setCachePagineMb(1);
        check(s.getCachePagineMb() == Settings.MIN_CACHE_MB, "clamp cache min = 16");
        s.setCachePagineMb(99999);
        check(s.getCachePagineMb() == Settings.MAX_CACHE_MB, "clamp cache max = 512");
        for (int mb : new int[]{16, 64, 128, 512}) {
            s.setCachePagineMb(mb);
            s.save();
            check(new Settings(file).getCachePagineMb() == mb, "cache " + mb + " MB persistita");
        }

        // --- 5) qualità render: mapping scala per ogni valore ---
        check(scaleFor(s, "bassa") == 1.5f, "qualita bassa -> 1.5");
        check(scaleFor(s, "media") == 2.5f, "qualita media -> 2.5");
        check(scaleFor(s, "alta") == 4.0f, "qualita alta -> 4.0");
        check(scaleFor(s, "sconosciuta") == 2.5f, "qualita ignota -> default media 2.5");
        for (String q : new String[]{"bassa", "media", "alta"}) {
            s.setQualitaRender(q);
            s.save();
            check(new Settings(file).getQualitaRender().equals(q), "qualita '" + q + "' persistita");
        }

        // --- 6) scorrimento continuo: true/false roundtrip ---
        for (boolean b : new boolean[]{true, false}) {
            s.setContinuousScroll(b);
            s.save();
            check(new Settings(file).isContinuousScroll() == b, "scorrimento_continuo=" + b + " persistito");
        }

        // --- 7) shortcut: persistono nel TOML in [shortcut], reset le rimuove ---
        CommandRegistry reg = new CommandRegistry(new Settings(file));
        Command open = cmd("open", KeyEvent.VK_O);
        Command exit = cmd("exit", KeyEvent.VK_Q);
        Command zoom = cmd("zoomIn", KeyEvent.VK_EQUALS);
        reg.register(open);
        reg.register(exit);
        reg.register(zoom);
        KeyStroke k1 = KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0);
        KeyStroke k2 = KeyStroke.getKeyStroke(KeyEvent.VK_F3, InputEvent.CTRL_DOWN_MASK);
        check(reg.setShortcut("open", k1), "setShortcut open ok");
        check(reg.setShortcut("exit", k2), "setShortcut exit ok");
        // il registro scrive su settings e salva: verifica subito sul file
        String afterSet = Files.readString(file);
        check(afterSet.contains("[shortcut]"), "TOML ha la sezione [shortcut]");
        check(afterSet.contains("open = "), "TOML contiene shortcut open");
        Settings rs = new Settings(file);
        check(rs.getShortcut("open") != null && rs.getShortcut("open").equals(k1.toString()), "shortcut open letta da TOML");
        check(rs.getShortcut("exit") != null, "shortcut exit letta da TOML");
        check(open.getKeyStroke().equals(k1), "shortcut operativa sul comando (dopo save)");
        // conflitto: F2 già su open
        check(!reg.setShortcut("zoomIn", k1), "conflitto rifiutato (F2 su open)");
        // reset rimuove e persiste
        reg.resetShortcut("open");
        check(new Settings(file).getShortcut("open") == null, "dopo reset la shortcut non c'è più nel TOML");
        check(open.getKeyStroke().equals(open.getDefaultKeyStroke()), "reset -> shortcut di default operativa");

        System.out.println("TUTTI I TEST IMPOSTAZIONI-APPLY SUPERATI");
    }

    private static float scaleFor(Settings s, String q) {
        s.setQualitaRender(q);
        return s.maxRenderScale();
    }

    private static Command cmd(String id, int keyCode) {
        return new Command(id, id, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
            }
        }, KeyStroke.getKeyStroke(keyCode, InputEvent.CTRL_DOWN_MASK));
    }

    private static void check(boolean cond, String what) {
        if (!cond) {
            throw new AssertionError("FALLITO: " + what);
        }
        System.out.println("OK: " + what);
    }
}
