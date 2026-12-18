package pdfreader.features.settings;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import pdfreader.core.AppContext;
import pdfreader.core.Feature;

/**
 * Feature "Impostazioni": vive SOLO nel menu a tendina "Impostazioni" della
 * menu bar (Preferenze…): nessuna card nel pannello laterale, che resta
 * dedicato a Pagine (thumbnail) e Segnalibri (indice).
 */
public class SettingsFeature implements Feature {

    private AppContext context;
    private Action openSettingsAction;

    @Override
    public String id() {
        return "settings";
    }

    @Override
    public String title() {
        return "Impostazioni";
    }

    /** Nessuna card laterale: le impostazioni si aprono solo dal menu. */
    @Override
    public boolean hasSideCard() {
        return false;
    }

    @Override
    public void onRegister(AppContext context) {
        this.context = context;
        openSettingsAction = new AbstractAction("Preferenze…") {
            @Override
            public void actionPerformed(ActionEvent e) {
                new SettingsDialog(context).setVisible(true);
            }
        };
    }

    @Override
    public List<JMenu> menus() {
        JMenu menu = new JMenu("Impostazioni");
        menu.setMnemonic(KeyEvent.VK_I);
        menu.add(new JMenuItem(openSettingsAction));
        return List.of(menu);
    }
}
