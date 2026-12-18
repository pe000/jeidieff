package pdfreader.core;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.action.PDAction;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionGoTo;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/**
 * Modello del documento PDF: apertura, render pagine, lettura/scrittura
 * dei segnalibri (outline) nel file.
 */
public class PdfDocumentModel implements AutoCloseable {

    private PDDocument document;
    private PDFRenderer renderer;
    private File file;
    private final BookmarkNode root = new BookmarkNode("Segnalibri", -1);

    public boolean isOpen() {
        return document != null;
    }

    public File getFile() {
        return file;
    }

    /** Radice del modello dei segnalibri (modificabile). */
    public BookmarkNode getBookmarkRoot() {
        return root;
    }

    public void open(File f) throws IOException {
        close();
        this.file = f;
        // carica in memoria: permette poi di salvare sullo stesso file senza corromperlo
        byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
        this.document = Loader.loadPDF(bytes);
        this.renderer = new PDFRenderer(document);
        // subsampling: le immagini incorporate vengono decodificate a
        // risoluzione ridotta -> poca RAM anche con PDF pieni di foto
        this.renderer.setSubsamplingAllowed(true);
        root.mutableChildren().clear();
        loadOutline();
    }

    public int getPageCount() {
        return document == null ? 0 : document.getNumberOfPages();
    }

    public PDRectangle getPageSize(int pageIndex) {
        return document.getPage(pageIndex).getMediaBox();
    }

    /** Renderizza una pagina alla scala data (1.0 = 72 DPI). */
    public BufferedImage renderPage(int pageIndex, float scale) throws IOException {
        return renderer.renderImage(pageIndex, scale, ImageType.RGB);
    }

    // ------------------------------------------------------------------
    // Segnalibri: lettura dall'outline del PDF
    // ------------------------------------------------------------------

    private void loadOutline() throws IOException {
        PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
        if (outline == null) {
            return;
        }
        for (PDOutlineItem item : outline.children()) {
            root.addChild(fromOutlineItem(item));
        }
    }

    private BookmarkNode fromOutlineItem(PDOutlineItem item) throws IOException {
        BookmarkNode node = new BookmarkNode(item.getTitle(), pageIndexOf(item));
        for (PDOutlineItem child : item.children()) {
            node.addChild(fromOutlineItem(child));
        }
        return node;
    }

    private int pageIndexOf(PDOutlineItem item) {
        try {
            PDDestination dest = item.getDestination();
            if (dest == null) {
                PDAction action = item.getAction();
                if (action instanceof PDActionGoTo goTo) {
                    dest = goTo.getDestination();
                }
            }
            if (dest instanceof PDPageDestination pageDest) {
                int idx = document.getPages().indexOf(pageDest.getPage());
                return idx >= 0 ? idx : pageDest.getPageNumber();
            }
        } catch (IOException ignored) {
            // segnalibro senza destinazione valida: lo carichiamo senza pagina
        }
        return -1;
    }

    // ------------------------------------------------------------------
    // Segnalibri: scrittura nel file PDF (ricostruisce l'outline)
    // ------------------------------------------------------------------

    /** Riscrive l'outline del PDF a partire dal modello e salva il file. */
    public void saveBookmarks() throws IOException {
        if (document == null || file == null) {
            throw new IOException("Nessun documento aperto");
        }
        PDDocumentCatalog catalog = document.getDocumentCatalog();
        catalog.setDocumentOutline(null); // sostituisce quello esistente
        PDDocumentOutline outline = new PDDocumentOutline();
        for (BookmarkNode child : root.children()) {
            outline.addLast(toOutlineItem(child));
        }
        catalog.setDocumentOutline(outline);
        document.save(file);
    }

    private PDOutlineItem toOutlineItem(BookmarkNode node) throws IOException {
        PDOutlineItem item = new PDOutlineItem();
        item.setTitle(node.getTitle());
        int page = node.getPageIndex();
        if (page >= 0 && page < getPageCount()) {
            PDPageFitDestination dest = new PDPageFitDestination();
            PDPage pdPage = document.getPage(page);
            dest.setPage(pdPage);
            item.setDestination(dest);
        }
        for (BookmarkNode child : node.children()) {
            item.addLast(toOutlineItem(child));
        }
        return item;
    }

    @Override
    public void close() {
        if (document != null) {
            try {
                document.close();
            } catch (IOException ignored) {
            }
            document = null;
            renderer = null;
        }
    }
}
