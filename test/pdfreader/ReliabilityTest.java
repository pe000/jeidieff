package pdfreader;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JComponent;
import pdfreader.core.AppEvent;
import pdfreader.core.BookmarkNode;
import pdfreader.core.EventBus;
import pdfreader.core.Feature;
import pdfreader.core.FeatureRegistry;
import pdfreader.core.PageCache;
import pdfreader.core.PageChangedEvent;
import pdfreader.core.PdfDocumentModel;
import pdfreader.core.Settings;
import pdfreader.core.SidePanel;

/**
 * Test di affidabilità (headless): impostazioni corrotte/assenti, event bus
 * resiliente, cache entro budget, errori del modello gestiti, render multi-pagina,
 * pannello laterale solo Pagine+Segnalibri con card lazy.
 */
public class ReliabilityTest {

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("reliability-test");

        // 1) impostazioni: file corrotto o assente -> default, nessun crash
        Path corrupt = tmp.resolve("impostazioni.toml");
        Files.writeString(corrupt, "tema = [rotto\nvelocita_rotella = abc\n[[[\n");
        Settings s1 = new Settings(corrupt);
        check(s1.getTheme().equals("classica") && s1.getWheelSpeed() == Settings.DEFAULT_WHEEL_SPEED
                && s1.isContinuousScroll(), "file TOML corrotto -> default senza crash");
        Settings s2 = new Settings(tmp.resolve("manca.toml"));
        check(s2.getTheme().equals("classica") && s2.isContinuousScroll(), "file assente -> default");

        // 2) EventBus: un listener che lancia non blocca gli altri né il bus
        EventBus bus = new EventBus();
        AtomicInteger good = new AtomicInteger();
        bus.subscribe(AppEvent.class, e -> {
            throw new RuntimeException("boom");
        });
        bus.subscribe(AppEvent.class, e -> good.incrementAndGet());
        bus.publish(new PageChangedEvent(1, 10));
        check(good.get() == 1, "listener che lancia non blocca gli altri");

        // 3) PageCache: tante pagine -> resta entro budget byte e numero max
        PageCache cache = new PageCache(() -> 1_000_000L); // 1 MB
        BufferedImage img = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB); // 160 KB
        for (int i = 0; i < 50; i++) {
            cache.put(i + "@1.0", img);
        }
        check(cache.bytes() <= 1_000_000L + PageCache.sizeOf(img) && cache.size() <= 12,
                "cache entro budget: size=" + cache.size() + " bytes=" + cache.bytes());

        // 4) modello: errori gestiti (file inesistente, pagina fuori range)
        try (PdfDocumentModel m = new PdfDocumentModel()) {
            boolean thrown = false;
            try {
                m.open(new File(tmp.toFile(), "non-esiste.pdf"));
            } catch (java.io.IOException expected) {
                thrown = true;
            }
            check(thrown, "apertura file inesistente -> IOException (gestita)");
            check(!m.isOpen() && m.getPageCount() == 0, "modello chiuso dopo errore");
        }

        // 5) PDF multi-pagina: render a varie scale + segnalibri salvati e ricaricati
        File pdf = tmp.resolve("doc.pdf").toFile();
        createPdf(pdf, 6);
        try (PdfDocumentModel m = new PdfDocumentModel()) {
            m.open(pdf);
            check(m.getPageCount() == 6, "6 pagine aperte");
            for (float scale : new float[]{0.5f, 1.0f, 2.5f}) {
                BufferedImage r = m.renderPage(2, scale);
                check(Math.abs(r.getWidth() - 595f * scale) < 2, "render scala " + scale + " ok (" + r.getWidth() + "px)");
            }
            boolean oob = false;
            try {
                m.renderPage(99, 1.0f);
            } catch (Exception expected) {
                oob = true;
            }
            check(oob, "pagina fuori range -> eccezione gestita");
            BookmarkNode root = m.getBookmarkRoot();
            BookmarkNode a = new BookmarkNode("Cap 1", 0);
            BookmarkNode b = new BookmarkNode("Cap 2", 3);
            b.addChild(new BookmarkNode("2.1", 4));
            root.addChild(a);
            root.addChild(b);
            m.saveBookmarks();
        }
        try (PdfDocumentModel m2 = new PdfDocumentModel()) {
            m2.open(pdf);
            check(m2.getBookmarkRoot().children().size() == 2, "segnalibri ricaricati dopo save");
            check(m2.getBookmarkRoot().children().get(1).children().size() == 1, "gerarchia preservata");
            check(m2.getBookmarkRoot().children().get(1).children().get(0).getPageIndex() == 4, "pagina figlio ok");
        }

        // 6) pannello laterale: solo Pagine e Segnalibri, card lazy, settings solo menu
        FeatureLoaderTest.StubContext ctx = new FeatureLoaderTest.StubContext();
        FeatureRegistry reg = new FeatureRegistry(ctx);
        reg.loadDefaults();
        SidePanel panel = new SidePanel(reg.getFeatures(), ctx);
        check(panel.getCardIds().equals(java.util.Set.of("pages", "bookmarks")),
                "card laterali = solo pagine e segnalibri: " + panel.getCardIds());
        check(panel.createdCardCount() == 1, "lazy: 1 sola card creata all'avvio (" + panel.createdCardCount() + ")");
        panel.showCard("bookmarks");
        check(panel.createdCardCount() == 2, "seconda card creata solo quando aperta");
        panel.showCard("settings"); // non esiste come card: non deve crashare né crearla
        check(panel.createdCardCount() == 2, "showCard('settings') ignorata senza crash");
        for (Feature f : reg.getFeatures()) {
            if (!f.hasSideCard()) {
                check(f.menus().size() == 1, "feature senza card ha il menu: " + f.id());
            }
        }

        System.out.println("TUTTI I TEST RELIABILITY SUPERATI");
    }

    private static void createPdf(File file, int pages) throws Exception {
        try (org.apache.pdfbox.pdmodel.PDDocument doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
            for (int i = 0; i < pages; i++) {
                org.apache.pdfbox.pdmodel.PDPage page = new org.apache.pdfbox.pdmodel.PDPage(
                        org.apache.pdfbox.pdmodel.common.PDRectangle.A4);
                doc.addPage(page);
                try (org.apache.pdfbox.pdmodel.PDPageContentStream cs =
                             new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                            org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 18);
                    cs.newLineAtOffset(72, 720);
                    cs.showText("Pagina " + (i + 1));
                    cs.endText();
                }
            }
            doc.save(file);
        }
    }

    private static void check(boolean cond, String what) {
        if (!cond) {
            throw new AssertionError("FALLITO: " + what);
        }
        System.out.println("OK: " + what);
    }
}
