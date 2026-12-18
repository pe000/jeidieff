package pdfreader;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JScrollPane;
import pdfreader.core.ContinuousScrollPanel;
import pdfreader.core.DocumentOpenedEvent;
import pdfreader.core.PdfDocumentModel;
import pdfreader.core.Settings;
import pdfreader.features.pages.ThumbnailPanel;

/**
 * Test headless del comportamento di scroll: le miniature NON vengono
 * reistanziate allo scroll (stessi JButton), vengono popolate solo quelle
 * visibili e quelle lontane vengono scaricate; la vista continua crea le celle
 * una volta sola e renderizza solo il viewport. Plus: TOML legacy con chiave
 * "tema" ignorata senza errori.
 */
public class ScrollBehaviorTest {

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("scroll-test");
        File pdf = tmp.resolve("40pagine.pdf").toFile();
        createPdf(pdf, 40);

        // --- 1) pannello miniature: istanze stabili, popolamento lazy ---
        FeatureLoaderTest.StubContext ctx = new FeatureLoaderTest.StubContext();
        ctx.model.open(pdf);
        ThumbnailPanel thumbs = new ThumbnailPanel();
        thumbs.setSize(220, 500);
        thumbs.rebuild(ctx.model);
        layoutRec(thumbs);
        check(thumbs.buttonCount() == 40, "create 40 bottoni miniatura (una volta sola)");
        List<JButton> prima = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            prima.add(thumbs.buttonAt(i));
        }
        Thread.sleep(1200); // debounce 120ms + render
        int loadedInizio = thumbs.loadedCount();
        check(loadedInizio >= 1 && loadedInizio < 40,
                "solo le miniature visibili (+margine) sono popolate: " + loadedInizio + "/40");
        check(thumbs.isThumbnailLoaded(0), "miniatura 0 caricata all'inizio");

        // scorro in fondo: gli stessi bottoni, niente reistanze; le lontane vengono evict
        thumbs.viewport().setViewPosition(new java.awt.Point(0, Integer.MAX_VALUE / 2));
        Thread.sleep(1500);
        for (int i = 0; i < 40; i++) {
            check(thumbs.buttonAt(i) == prima.get(i), "bottone " + i + " e' la stessa istanza dopo lo scroll");
        }
        check(thumbs.buttonCount() == 40, "numero bottoni invariato dopo scroll");
        check(thumbs.isThumbnailLoaded(39), "miniatura 39 caricata dopo scroll in fondo");
        check(!thumbs.isThumbnailLoaded(0), "miniatura 0 evictata (lontana >6 pagine)");
        check(thumbs.loadedCount() < 40, "dopo lo scroll non tutte popolate: " + thumbs.loadedCount());

        // --- 2) vista a scorrimento continuo: celle create una volta, render lazy ---
        ContinuousScrollPanel cont = new ContinuousScrollPanel(ctx);
        JScrollPane sp = new JScrollPane(cont);
        sp.setSize(800, 600);
        layoutRec(sp);
        cont.setScale(0.5f);
        ctx.getEventBus().publish(new DocumentOpenedEvent(ctx.model, pdf));
        layoutRec(sp);
        check(cont.cellCount() == 40, "40 celle create (una volta sola)");
        Thread.sleep(2000);
        int conImmagine = 0;
        for (int i = 0; i < 40; i++) {
            if (cont.cellHasImage(i)) {
                conImmagine++;
            }
        }
        check(conImmagine >= 1 && conImmagine <= 10, "renderizzate solo le pagine visibili: " + conImmagine);
        // in headless scrollRectToVisible non sposta il viewport: lo sposto direttamente
        sp.getViewport().setViewPosition(new java.awt.Point(0, Math.max(0, cont.cellY(15))));
        Thread.sleep(2000);
        check(cont.cellHasImage(15), "pagina 15 renderizzata dopo scrollToPage(15)");
        check(cont.cellCount() == 40, "celle non ricreate dopo scrollToPage");
        cont.setScale(1.0f);
        check(cont.cellCount() == 40, "celle non ricreate dopo cambio scala");

        // --- 3) TOML legacy con chiave "tema": ignorata, nessun errore ---
        Path legacy = tmp.resolve("impostazioni.toml");
        Files.writeString(legacy, "tema = \"scura\"\nvelocita_rotella = 9\n");
        Settings s = new Settings(legacy);
        check(s.getWheelSpeed() == 9, "chiave legacy 'tema' ignorata, resto del file letto");
        check(s.isContinuousScroll(), "default scrolling continuo attivo");

        cont.shutdown();
        System.out.println("TUTTI I TEST SCROLL SUPERATI");
    }

    /** doLayout ricorsivo (in headless validate() non propaga). */
    private static void layoutRec(java.awt.Container c) {
        c.doLayout();
        for (java.awt.Component ch : c.getComponents()) {
            if (ch instanceof java.awt.Container cc) {
                layoutRec(cc);
            }
        }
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
