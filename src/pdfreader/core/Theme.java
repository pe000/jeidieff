package pdfreader.core;

import java.awt.Color;
import java.awt.Window;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Temi di colorazione dell'interfaccia Swing. In ogni variante i colori del
 * testo sono accoppiati allo sfondo per garantirne la leggibilità.
 *
 *  - CLASSICA: look & feel Metal di default (Swing classico)
 *  - SCURA:    palette scura, testo chiaro
 *  - BIANCA:   palette chiara/bianca, testo scuro
 */
public enum Theme {

    CLASSICA("Swing default (classica)"),
    SCURA("Scura"),
    BIANCA("Bianca");

    private final String label;

    Theme(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static Theme byId(String id) {
        for (Theme t : values()) {
            if (t.id().equalsIgnoreCase(id)) {
                return t;
            }
        }
        return CLASSICA;
    }

    @Override
    public String toString() {
        return label;
    }

    /** Applica il tema a UIManager e aggiorna la gerarchia della finestra. */
    public void apply(Window window) {
        try {
            // base Metal "classica": i colori custom vengono (ri)impostati sotto
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // resta il LAF corrente
        }
        if (this == SCURA) {
            applyPalette(new Color(0x2E, 0x2E, 0x2E),   // sfondo pannelli
                    new Color(0x3C, 0x3F, 0x41),        // sfondo campi/bottoni
                    new Color(0xE6, 0xE6, 0xE6),        // testo
                    new Color(0x4E, 0x60, 0x79),        // selezione
                    Color.WHITE);                      // testo su selezione
        } else if (this == BIANCA) {
            applyPalette(new Color(0xFA, 0xFA, 0xFA),
                    new Color(0xFF, 0xFF, 0xFF),
                    new Color(0x1A, 0x1A, 0x1A),
                    new Color(0xBB, 0xD7, 0xFF),
                    new Color(0x00, 0x00, 0x00));
        }
        // CLASSICA: nessun override, resta il Metal di default
        if (window != null) {
            SwingUtilities.updateComponentTreeUI(window);
        }
    }

    private static void applyPalette(Color panelBg, Color fieldBg, Color textFg, Color selBg, Color selFg) {
        String[] bgs = {"control", "Panel.background", "MenuBar.background", "ToolBar.background",
                "ScrollPane.background", "Viewport.background", "ScrollBar.background",
                "Menu.background", "MenuItem.background", "OptionPane.background",
                "Separator.foreground", "ToolTip.background"};
        for (String k : bgs) {
            UIManager.put(k, panelBg);
        }
        String[] fieldBgs = {"TextComponent.background", "TextField.background", "TextArea.background",
                "EditorPane.background", "List.background", "Tree.background", "Table.background",
                "Button.background", "ToggleButton.background", "ComboBox.background",
                "info", "Menu.selectionBackground", "MenuItem.selectionBackground",
                "List.selectionBackground", "Tree.selectionBackground", "Table.selectionBackground",
                "ComboBox.selectionBackground", "textHighlight"};
        for (String k : fieldBgs) {
            UIManager.put(k, k.endsWith("selectionBackground") || k.equals("textHighlight") ? selBg : fieldBg);
        }
        String[] fgs = {"controlText", "Panel.foreground", "Label.foreground", "MenuBar.foreground",
                "ToolBar.foreground", "Menu.foreground", "MenuItem.foreground",
                "TextComponent.foreground", "TextField.foreground", "TextArea.foreground",
                "List.foreground", "Tree.foreground", "Table.foreground", "Button.foreground",
                "ToggleButton.foreground", "ComboBox.foreground", "OptionPane.messageForeground",
                "controlText", "text", "textText", "infoText", "ToolTip.foreground",
                "TitledBorder.titleColor"};
        for (String k : fgs) {
            UIManager.put(k, textFg);
        }
        UIManager.put("Menu.selectionForeground", selFg);
        UIManager.put("MenuItem.selectionForeground", selFg);
        UIManager.put("List.selectionForeground", selFg);
        UIManager.put("Tree.selectionForeground", selFg);
        UIManager.put("Table.selectionForeground", selFg);
        UIManager.put("ComboBox.selectionForeground", selFg);
        UIManager.put("textHighlightText", selFg);
    }
}
