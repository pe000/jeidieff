package pdfreader.features.settings;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import pdfreader.core.AppContext;
import pdfreader.core.Feature;

/**
 * Feature "Impostazioni": aggiunge il menu a tendina "Impostazioni" nella menu
 * bar (e una card nel pannello laterale) che apre la finestra delle
 * impostazioni divisa in sezioni con bottoni laterali:
 *  - Aspetto: tema dell'interfaccia (classica / scura / bianca)
 *  - Comandi: shortcut dei comandi (con registrazione) e velocità della rotella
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
    public JComponent createComponent(AppContext context) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.add(new JLabel("<html><body style='width:180px'>Apri la finestra delle impostazioni "
                + "(tema dell'interfaccia, shortcut dei comandi, velocità della rotella).</body></html>"),
                BorderLayout.NORTH);
        JButton open = new JButton(openSettingsAction);
        panel.add(open, BorderLayout.CENTER);
        return panel;
    }

    @Override
    public List<JMenu> menus() {
        JMenu menu = new JMenu("Impostazioni");
        menu.setMnemonic(java.awt.event.KeyEvent.VK_I);
        menu.add(new JMenuItem(openSettingsAction));
        return List.of(menu);
    }
}
