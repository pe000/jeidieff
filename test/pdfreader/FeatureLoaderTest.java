package pdfreader;

import java.io.File;
import java.util.HashSet;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JComponent;
import pdfreader.core.AppContext;
import pdfreader.core.AppEvent;
import pdfreader.core.BookmarkNode;
import pdfreader.core.CommandRegistry;
import pdfreader.core.EventBus;
import pdfreader.core.Feature;
import pdfreader.core.PageChangedEvent;
import pdfreader.core.PdfDocumentModel;
import pdfreader.core.Settings;

/**
 * Test headless dell'architettura a plugin: verifica che le feature siano
 * caricabili via ServiceLoader (senza toccare il nucleo), che gli id siano
 * univoci, che il componente venga creato e che l'event bus consegni gli eventi.
 */
public class FeatureLoaderTest {

    /** AppContext fittizio per testare le feature fuori dalla GUI. */
    public static class StubContext implements AppContext {
        final EventBus bus = new EventBus();
        public PdfDocumentModel model = new PdfDocumentModel();
        final Settings settings = new Settings(java.nio.file.Path.of(System.getProperty("java.io.tmpdir"), "stub-settings.properties"));
        final CommandRegistry commands = new CommandRegistry(settings);
        int page = 0;

        @Override public PdfDocumentModel getModel() { return model; }
        @Override public EventBus getEventBus() { return bus; }
        @Override public void goToPage(int pageIndex) { this.page = pageIndex; }
        @Override public int getCurrentPage() { return page; }
        @Override public File getCurrentFile() { return null; }
        @Override public void setStatus(String text) { }
        @Override public Settings getSettings() { return settings; }
        @Override public CommandRegistry getCommandRegistry() { return commands; }
        @Override public java.awt.Window getRootWindow() { return null; }
    }

    public static void main(String[] args) {
        // 1) le feature si caricano via ServiceLoader tramite il registro,
        //    che chiama onRegister PRIMA di toolbarActions/createComponent
        //    (stesso ordine del costruttore di PdfReaderFrame)
        StubContext ctx = new StubContext();
        pdfreader.core.FeatureRegistry reg = new pdfreader.core.FeatureRegistry(ctx);
        reg.loadDefaults();
        java.util.List<Feature> features = reg.getFeatures();
        check(features.size() == 3, "caricate 3 feature via ServiceLoader, trovate " + features.size());
        Set<String> ids = new HashSet<>();
        for (Feature f : features) {
            check(ids.add(f.id()), "id univoco: " + f.id());
            check(f.title() != null && !f.title().isBlank(), "titolo non vuoto: " + f.id());
            // regression NPE: azioni e scorciatoie devono essere non nulle QUI,
            // prima di createComponent (come fa buildToolbar nel frame)
            for (javax.swing.Action a : f.toolbarActions()) {
                check(a != null, "toolbar action non nulla prima di createComponent: " + f.id());
            }
            for (pdfreader.core.Command c : f.commands()) {
                check(c.getAction() != null, "comando non nullo prima di createComponent: " + f.id());
            }
        }
        check(ids.contains("pages") && ids.contains("bookmarks") && ids.contains("settings"),
                "presenti feature pages, bookmarks e settings");

        // 2) le feature contribuiscono toolbar / menu / comandi
        for (Feature f : features) {
            if (f.id().equals("bookmarks")) {
                check(f.toolbarActions().size() == 1, "bookmarks: 1 azione in toolbar");
                check(f.commands().size() == 1, "bookmarks: 1 comando (Ctrl+S)");
            }
            if (f.id().equals("settings")) {
                check(f.menus().size() == 1, "settings: 1 menu nella menu bar");
                check(!f.hasSideCard(), "settings: niente card nel pannello laterale");
            } else {
                check(f.hasSideCard(), "feature " + f.id() + " ha la card laterale");
            }
        }

        // 3) i componenti si creano dopo (ordine del frame), solo per le card laterali
        for (Feature f : features) {
            if (f.hasSideCard()) {
                JComponent c = f.createComponent(ctx);
                check(c != null, "componente creato per feature " + f.id());
            } else {
                check(f.createComponent(ctx) == null, "feature menu-only non crea componenti laterali: " + f.id());
            }
        }

        // 4) regressione NPE lazy: gli eventi possono arrivare PRIMA di createComponent
        StubContext ctx3 = new StubContext();
        pdfreader.core.FeatureRegistry reg3 = new pdfreader.core.FeatureRegistry(ctx3);
        reg3.loadDefaults();
        for (Feature f : reg3.getFeatures()) {
            f.onEvent(new pdfreader.core.DocumentOpenedEvent(ctx3.getModel(), null));
            f.onEvent(new PageChangedEvent(0, 0));
        }
        check(true, "onEvent prima di createComponent non lancia eccezioni (lazy safe)");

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
