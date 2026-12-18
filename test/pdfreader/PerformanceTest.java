package pdfreader;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import pdfreader.core.PageCache;
import pdfreader.core.Toml;

/**
 * Test headless delle performance: cache LRU con budget di memoria e
 * parse/scrittura TOML.
 */
public class PerformanceTest {

    public static void main(String[] args) throws Exception {
        // 1) PageCache: eviction LRU quando si supera il budget
        long budget = 100_000; // ~100 KB
        PageCache cache = new PageCache(() -> budget);
        BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB); // 40_000 byte
        check(PageCache.sizeOf(img) == 40_000L, "stima RAM immagine 100x100 = 40000 byte");
        cache.put("0@1.0", img);
        cache.put("1@1.0", img);
        check(cache.bytes() == 80_000 && cache.size() == 2, "2 pagine in cache entro budget");
        cache.put("2@1.0", img); // 120_000 > 100_000 -> evict della piu' vecchia (0@1.0)
        check(cache.bytes() == 80_000, "dopo evict: bytes = 80000, trovato " + cache.bytes());
        check(cache.get("0@1.0") == null, "pagina 0 evacuata (LRU)");
        check(cache.get("2@1.0") != null, "pagina 2 presente");
        cache.put("3@1.0", img);
        check(cache.size() == 2, "cache sempre entro budget (size=2)");
        cache.clear();
        check(cache.bytes() == 0 && cache.size() == 0, "clear azzera la cache");

        // 2) budget dinamico (legge il supplier: come fa con l'impostazione cache_pagine_mb)
        long[] mb = {16};
        PageCache dyn = new PageCache(() -> mb[0] * 1024L * 1024L);
        BufferedImage big = new BufferedImage(2000, 2000, BufferedImage.TYPE_INT_RGB); // 16 MB
        dyn.put("a", big);
        check(dyn.size() == 1, "immagine nei limiti del budget resta");
        mb[0] = 8; // budget ridotto a 8 MB
        dyn.put("b", big);
        check(dyn.bytes() <= 8L * 1024 * 1024 + PageCache.sizeOf(big) - 1 || dyn.size() <= 1,
                "budget ridotto -> evict (size=" + dyn.size() + ")");

        // 3) TOML roundtrip con sezione
        Path tmp = Files.createTempDirectory("toml-test");
        Path f = tmp.resolve("impostazioni.toml");
        Map<String, String> flat = new LinkedHashMap<>();
                flat.put("velocita_rotella", "5");
        flat.put("qualita_render", "media");
        flat.put("scorrimento_continuo", "true");
        Map<String, String> shortcuts = new LinkedHashMap<>();
        shortcuts.put("open", "ctrl pressed O");
        Toml.write(f, flat, shortcuts);
        Map<String, String> parsed = Toml.parse(f);
        check(Toml.getString(parsed, "qualita_render", "x").equals("media"), "TOML string");
        check(Toml.getInt(parsed, "velocita_rotella", 0) == 5, "TOML int");
        check(Toml.getBool(parsed, "scorrimento_continuo", false), "TOML bool");
        check(Toml.getString(parsed, "shortcut.open", null).equals("ctrl pressed O"), "TOML sezione [shortcut]");

        // 4) PDF con immagine JPEG grande: il render con subsampling non deve OOM
        //    e deve rispettare il cap di risoluzione
        java.io.File pdf = java.io.File.createTempFile("big-img", ".pdf");
        pdf.deleteOnExit();
        java.awt.image.BufferedImage bigImg = new java.awt.image.BufferedImage(2500, 1800, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = bigImg.createGraphics();
        g.setColor(java.awt.Color.BLUE);
        g.fillRect(0, 0, 2500, 1800);
        g.dispose();
        try (var baos = new java.io.ByteArrayOutputStream()) {
            javax.imageio.ImageIO.write(bigImg, "jpg", baos);
            try (org.apache.pdfbox.pdmodel.PDDocument doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
                org.apache.pdfbox.pdmodel.PDPage page = new org.apache.pdfbox.pdmodel.PDPage(
                        org.apache.pdfbox.pdmodel.common.PDRectangle.A4);
                doc.addPage(page);
                var ximg = org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(
                        doc, baos.toByteArray(), "big");
                try (var cs = new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, page)) {
                    cs.drawImage(ximg, 0, 0, page.getMediaBox().getWidth(), page.getMediaBox().getHeight());
                }
                doc.save(pdf);
            }
        }
        try (pdfreader.core.PdfDocumentModel model = new pdfreader.core.PdfDocumentModel()) {
            model.open(pdf);
            java.awt.image.BufferedImage rendered = model.renderPage(0, 2.5f); // scala alta
            check(rendered.getWidth() <= 2048 || rendered.getWidth() == (int) (595 * 2.5f),
                    "render immagine grande ok, width=" + rendered.getWidth());
        }

        System.out.println("TUTTI I TEST PERFORMANCE SUPERATI");
    }

    private static void check(boolean cond, String what) {
        if (!cond) {
            throw new AssertionError("FALLITO: " + what);
        }
        System.out.println("OK: " + what);
    }
}
