package pdfreader.core;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

/**
 * Pannello laterale generico: costruisce il toggle e le card a partire dalle
 * feature registrate. Aggiungere una feature significa aggiungere una card,
 * senza modificare questa classe (OCP).
 */
public class SidePanel extends JPanel {

    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final Map<String, JToggleButton> toggles = new LinkedHashMap<>();

    public SidePanel(List<Feature> features, AppContext context) {
        super(new BorderLayout());
        JPanel toggleBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4));
        ButtonGroup group = new ButtonGroup();
        for (Feature feature : features) {
            JToggleButton toggle = new JToggleButton(feature.title());
            toggle.addActionListener(e -> showCard(feature.id()));
            group.add(toggle);
            toggleBar.add(toggle);
            toggles.put(feature.id(), toggle);
            cardPanel.add(feature.createComponent(context), feature.id());
        }
        if (!toggles.isEmpty()) {
            toggles.values().iterator().next().setSelected(true);
        }
        add(toggleBar, BorderLayout.NORTH);
        add(cardPanel, BorderLayout.CENTER);
    }

    public void showCard(String featureId) {
        cards.show(cardPanel, featureId);
        JToggleButton toggle = toggles.get(featureId);
        if (toggle != null) {
            toggle.setSelected(true);
        }
    }
}
