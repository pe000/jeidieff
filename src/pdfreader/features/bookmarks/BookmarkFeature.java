package pdfreader.features.bookmarks;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import pdfreader.core.AppContext;
import pdfreader.core.AppEvent;
import pdfreader.core.BookmarksChangedEvent;
import pdfreader.core.Command;
import pdfreader.core.DocumentOpenedEvent;
import pdfreader.core.Feature;
import pdfreader.core.PageChangedEvent;

/**
 * Feature "Segnalibri": albero dei segnalibri nel pannello laterale con
 * creazione/rinominazione/eliminazione/riordino, salto alla pagina e
 * salvataggio nel PDF (azione in toolbar + Ctrl+S).
 */
public class BookmarkFeature implements Feature {

    private AppContext context;
    private BookmarkPanel panel;
    private AbstractAction saveAction;

    @Override
    public String id() {
        return "bookmarks";
    }

    @Override
    public String title() {
        return "Segnalibri";
    }

    /**
     * Chiamato dal registro PRIMA che il frame legga toolbarActions():
     * qui vanno creati azioni e sottoscrizioni che non dipendono dal pannello.
     */
    @Override
    public void onRegister(AppContext context) {
        this.context = context;
        saveAction = new AbstractAction("Salva segnalibri") {
            @Override
            public void actionPerformed(ActionEvent e) {
                save();
            }
        };
        saveAction.putValue(Action.SHORT_DESCRIPTION, "Salva i segnalibri nel file PDF (Ctrl+S)");
        saveAction.setEnabled(false);
        context.getEventBus().subscribe(BookmarksChangedEvent.class,
                e -> saveAction.setEnabled(e.dirty()));
    }

    @Override
    public JComponent createComponent(AppContext context) {
        panel = new BookmarkPanel();
        panel.setModel(context.getModel(), context.getCurrentPage());
        panel.setBookmarkListener(new BookmarkPanel.BookmarkListener() {
            @Override
            public void onGoToPage(int pageIndex) {
                context.goToPage(pageIndex);
            }

            @Override
            public void onBookmarksChanged() {
                context.getEventBus().publish(new BookmarksChangedEvent(true));
            }
        });
        return panel;
    }

    @Override
    public List<Action> toolbarActions() {
        return List.of(saveAction);
    }

    @Override
    public List<Command> commands() {
        return List.of(new Command("saveBookmarks", "Salva i segnalibri nel PDF",
                saveAction,
                KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK)));
    }

    @Override
    public void onEvent(AppEvent event) {
        if (panel == null) {
            return; // pannello lazy non ancora creato: createComponent fara' il sync iniziale
        }
        if (event instanceof DocumentOpenedEvent e) {
            panel.setModel(e.model(), 0);
        } else if (event instanceof PageChangedEvent e) {
            panel.setCurrentPage(e.pageIndex());
        }
    }

    private void save() {
        if (context == null || !context.getModel().isOpen()) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(panel,
                "Salvare i segnalibri nel file originale?\n" + context.getCurrentFile().getAbsolutePath(),
                "Salva segnalibri", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            context.getModel().saveBookmarks();
            context.getEventBus().publish(new BookmarksChangedEvent(false));
            context.setStatus("Segnalibri salvati in " + context.getCurrentFile().getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(panel, "Errore nel salvataggio:\n" + ex.getMessage(),
                    "Errore", JOptionPane.ERROR_MESSAGE);
        }
    }
}
