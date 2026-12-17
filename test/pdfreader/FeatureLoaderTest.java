package pdfreader;

import java.io.File;
import java.util.HashSet;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JComponent;
import pdfreader.core.AppContext;
import pdfreader.core.AppEvent;
import pdfreader.core.BookmarkNode;
import pdfreader.core.EventBus;
import pdfreader.core.Feature;
import pdfreader.core.PageChangedEvent;
import pdfreader.core.PdfDocumentModel;

/**
 * Test headless dell'architettura a plugin: verifica che le feature siano
 * caricabili via ServiceLoader (senza toccare il nucleo), che gli id siano
 * univoci, che il componente venga creato e che l'event bus consegni gli eventi.
 */
public class FeatureLoaderTest {

    /** AppContext fittizio per testare le feature fuori dalla GUI. */
    static class StubContext implements AppContext {
        final EventBus bus = new EventBus();
        final PdfDocumentModel model = new PdfDocumentModel();
        int page = 0;

        @Override public PdfDocumentModel getModel() { return model; }
        @Override public EventBus getEventBus() { return bus; }
        @Override public void goToPage(int pageIndex) { this.page = pageIndex; }
        @Override public int getCurrentPage() { return page; }
        @Override public File getCurrentFile() { return null; }
        @Override public void setStatus(String text) { }
    }

    public static void main(String[] args) {
        // 1) le feature si caricano via ServiceLoader tramite il registro,
        //    che chiama onRegister PRIMA di toolbarActions/createComponent
        //    (stesso ordine del costruttore di PdfReaderFrame)
        StubContext ctx = new StubContext();
        pdfreader.core.FeatureRegistry reg = new pdfreader.core.FeatureRegistry(ctx);
        reg.loadDefaults();
        java.util.List<Feature> features = reg.getFeatures();
        check(features.size() == 2, "caricate 2 feature via ServiceLoader, trovate " + features.size());
        Set<String> ids = new HashSet<>();
        for (Feature f : features) {
            check(ids.add(f.id()), "id univoco: " + f.id());
            check(f.title() != null && !f.title().isBlank(), "titolo non vuoto: " + f.id());
            // regression NPE: azioni e scorciatoie devono essere non nulle QUI,
            // prima di createComponent (come fa buildToolbar nel frame)
            for (javax.swing.Action a : f.toolbarActions()) {
                check(a != null, "toolbar action non nulla prima di createComponent: " + f.id());
            }
            for (Feature.KeyBinding kb : f.keyBindings()) {
                check(kb.action() != null, "keybinding non nulla prima di createComponent: " + f.id());
            }
        }
        check(ids.contains("pages") && ids.contains("bookmarks"), "presenti feature pages e bookmarks");

        // 2) il bookmark feature contribuisce toolbar + scorciatoia
        for (Feature f : features) {
            if (f.id().equals("bookmarks")) {
                check(f.toolbarActions().size() == 1, "bookmarks: 1 azione in toolbar");
                check(f.keyBindings().size() == 1, "bookmarks: 1 scorciatoia (Ctrl+S)");
            }
        }

        // 3) i componenti si creano dopo (ordine del frame)
        for (Feature f : features) {
            JComponent c = f.createComponent(ctx);
            check(c != null, "componente creato per feature " + f.id());
        }

        // 3) EventBus: listener su AppEvent riceve tutto, listener tipizzato solo il suo tipo
        EventBus bus = new EventBus();
        AtomicInteger all = new AtomicInteger();
        AtomicInteger pages = new AtomicInteger();
        bus.subscribe(AppEvent.class, e -> all.incrementAndGet());
        bus.subscribe(PageChangedEvent.class, e -> pages.incrementAndGet());
        bus.publish(new PageChangedEvent(2, 10));
        check(all.get() == 1 && pages.get() == 1, "bus: evento PageChanged recapitato");
        bus.publish(new pdfreader.core.BookmarksChangedEvent(true));
        check(all.get() == 2 && pages.get() == 1, "bus: solo AppEvent riceve BookmarksChangedEvent");

        // 4) modello segnalibri fonctionne (come prima, ma dal nuovo package core)
        BookmarkNode root = new BookmarkNode("root", -1);
        root.addChild(new BookmarkNode("figlio", 3));
        check(root.children().get(0).getPageIndex() == 3, "BookmarkNode core ok");

        System.out.println("TUTTI I TEST FEATURE SUPERATI");
    }

    private static void check(boolean cond, String what) {
        if (!cond) {
            throw new AssertionError("FALLITO: " + what);
        }
        System.out.println("OK: " + what);
    }
}
