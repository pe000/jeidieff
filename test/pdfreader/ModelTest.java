package pdfreader;

import pdfreader.core.BookmarkNode;
import pdfreader.core.PdfDocumentModel;

import java.awt.image.BufferedImage;
import java.io.File;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Test headless del modello: genera un PDF di prova, verifica apertura,
 * manipolazione segnalibri, salvataggio/ricaricamento e render delle pagine.
 * Da eseguire con -Djava.awt.headless=true.
 */
public class ModelTest {

    public static void main(String[] args) throws Exception {
        File tmp = File.createTempFile("model-test", ".pdf");
        tmp.deleteOnExit();
        createSamplePdf(tmp, 10);

        try (PdfDocumentModel model = new PdfDocumentModel()) {
            model.open(tmp);
            check(model.getPageCount() == 10, "page count = 10");

            // render pagina 0 e 5
            BufferedImage img0 = model.renderPage(0, 1.0f);
            check(img0.getWidth() > 500 && img0.getHeight() > 700, "render pagina 0 dimensioni "
                    + img0.getWidth() + "x" + img0.getHeight());
            BufferedImage img5 = model.renderPage(5, 0.5f);
            check(img5.getWidth() == img0.getWidth() / 2, "render a meta scala");

            // nessun segnalibro all'inizio
            check(model.getBookmarkRoot().children().isEmpty(), "outline iniziale vuoto");

            // crea segnalibri: due al root, uno annidato
            BookmarkNode root = model.getBookmarkRoot();
            BookmarkNode a = new BookmarkNode("Capitolo 1", 0);
            BookmarkNode b = new BookmarkNode("Capitolo 2", 4);
            BookmarkNode b1 = new BookmarkNode("Sezione 2.1", 5);
            b.addChild(b1);
            root.addChild(a);
            root.addChild(b);

            // manipola: rinomina, riordina, elimina e ricrea
            a.setTitle("Introduzione");
            root.moveChild(0, 1); // scambia a e b
            check(root.children().get(0) == b && root.children().get(1) == a, "riordino ok");
            root.removeChild(a);
            root.addChild(new BookmarkNode("Introduzione", 0));

            // salva e ricarica
            model.saveBookmarks();
        }

        try (PdfDocumentModel reloaded = new PdfDocumentModel()) {
            reloaded.open(tmp);
            BookmarkNode root = reloaded.getBookmarkRoot();
            check(root.children().size() == 2, "2 segnalibri ricaricati, trovati " + root.children().size());
            check("Capitolo 2".equals(root.children().get(0).getTitle()), "ordine preservato");
            check(root.children().get(0).getPageIndex() == 4, "pagina segnalibro 1 = 4");
            check(root.children().get(0).children().size() == 1, "figlio annidato presente");
            check(root.children().get(0).children().get(0).getPageIndex() == 5, "pagina figlio = 5");
            check("Introduzione".equals(root.children().get(1).getTitle()), "rinomina persistita");
            check(reloaded.getPageCount() == 10, "pagine preservate dopo salvataggio");
        }

        System.out.println("TUTTI I TEST SUPERATI");
    }

    private static void createSamplePdf(File file, int pages) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            for (int i = 0; i < pages; i++) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 24);
                    cs.newLineAtOffset(72, 720);
                    cs.showText("Pagina di prova " + (i + 1));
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
