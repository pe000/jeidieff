package pdfreader.core;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

/**
 * Pannello laterale generico: costruisce il toggle e le card a partire dalle
 * feature registrate. I componenti delle card vengono istanziati in modo
 * lazy: solo quando la card viene mostrata per la prima volta (ogni classe
 * viene creata solo quando serve davvero).
 */
public class SidePanel extends JPanel {

    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final Map<String, JToggleButton> toggles = new LinkedHashMap<>();
    private final Map<String, Feature> features = new LinkedHashMap<>();
    private final Map<String, JComponent> placeholders = new LinkedHashMap<>();
    private final Map<String, JComponent> created = new LinkedHashMap<>();
    private final AppContext context;

    public SidePanel(List<Feature> featureList, AppContext context) {
        super(new BorderLayout());
        this.context = context;
        JPanel toggleBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4));
        ButtonGroup group = new ButtonGroup();
        for (Feature feature : featureList) {
            if (!feature.hasSideCard()) {
                continue; // niente card/toggle nel pannello laterale (es. impostazioni: solo menu)
            }
            features.put(feature.id(), feature);
            JToggleButton toggle = new JToggleButton(feature.title());
            toggle.addActionListener(e -> showCard(feature.id()));
            group.add(toggle);
            toggleBar.add(toggle);
            toggles.put(feature.id(), toggle);
            JPanel placeholder = new JPanel(); // la card vera viene creata lazy
            placeholders.put(feature.id(), placeholder);
            cardPanel.add(placeholder, feature.id());
        }
        if (!toggles.isEmpty()) {
            String first = toggles.keySet().iterator().next();
            toggles.get(first).setSelected(true);
            showCard(first);
        }
        add(toggleBar, BorderLayout.NORTH);
        add(cardPanel, BorderLayout.CENTER);
    }

    /** Id delle card presenti nel pannello laterale (solo feature con hasSideCard). */
    public java.util.Set<String> getCardIds() {
        return java.util.Set.copyOf(features.keySet());
    }

    /** Quante card sono state istanziate finora (lazy: cresce solo quando serve). */
    public int createdCardCount() {
        return created.size();
    }

    public void showCard(String featureId) {
        // lazy: istanzia il componente della feature solo alla prima apertura
        if (!created.containsKey(featureId) && features.containsKey(featureId)) {
            JComponent component = features.get(featureId).createComponent(context);
            cardPanel.remove(placeholders.get(featureId));
            cardPanel.add(component, featureId);
            created.put(featureId, component);
        }
        cards.show(cardPanel, featureId);
        JToggleButton toggle = toggles.get(featureId);
        if (toggle != null) {
            toggle.setSelected(true);
        }
    }
}
