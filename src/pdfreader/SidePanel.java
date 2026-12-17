package pdfreader;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

/**
 * Pannello laterale con toggle in alto: mostra alternativamente le miniature
 * delle pagine o l'albero dei segnalibri (CardLayout).
 */
public class SidePanel extends JPanel {

    public static final String CARD_PAGES = "PAGINE";
    public static final String CARD_BOOKMARKS = "SEGNALIBRI";

    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final JToggleButton pagesToggle = new JToggleButton("Pagine");
    private final JToggleButton bookmarksToggle = new JToggleButton("Segnalibri");

    public SidePanel(ThumbnailPanel thumbnails, BookmarkPanel bookmarks) {
        super(new BorderLayout());
        ButtonGroup group = new ButtonGroup();
        group.add(pagesToggle);
        group.add(bookmarksToggle);
        pagesToggle.setSelected(true);
        pagesToggle.addActionListener(e -> showCard(CARD_PAGES));
        bookmarksToggle.addActionListener(e -> showCard(CARD_BOOKMARKS));

        JPanel toggleBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4));
        toggleBar.add(pagesToggle);
        toggleBar.add(bookmarksToggle);
        add(toggleBar, BorderLayout.NORTH);

        cardPanel.add(thumbnails, CARD_PAGES);
        cardPanel.add(bookmarks, CARD_BOOKMARKS);
        add(cardPanel, BorderLayout.CENTER);
    }

    public void showCard(String card) {
        cards.show(cardPanel, card);
        if (CARD_PAGES.equals(card)) {
            pagesToggle.setSelected(true);
        } else {
            bookmarksToggle.setSelected(true);
        }
    }
}
