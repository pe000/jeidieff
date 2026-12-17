package pdfreader.features.pages;

import javax.swing.JComponent;
import pdfreader.core.AppContext;
import pdfreader.core.DocumentOpenedEvent;
import pdfreader.core.Feature;
import pdfreader.core.PageChangedEvent;

/**
 * Feature "Pagine": miniatura di tutte le pagine nel pannello laterale,
 * con selezione della pagina corrente. Si attiva solo con questa classe:
 * il nucleo non la conoce direttamente.
 */
public class ThumbnailFeature implements Feature {

    private ThumbnailPanel panel;

    @Override
    public String id() {
        return "pages";
    }

    @Override
    public String title() {
        return "Pagine";
    }

    @Override
    public JComponent createComponent(AppContext context) {
        panel = new ThumbnailPanel();
        panel.setPageSelectionListener(context::goToPage);
        panel.rebuild(context.getModel());
        panel.setSelectedPage(context.getCurrentPage());
        context.getEventBus().subscribe(DocumentOpenedEvent.class,
                e -> panel.rebuild(e.model()));
        context.getEventBus().subscribe(PageChangedEvent.class,
                e -> panel.setSelectedPage(e.pageIndex()));
        context.getEventBus().subscribe(pdfreader.core.DocumentClosedEvent.class,
                e -> panel.shutdown());
        return panel;
    }

    // Gli eventi utili (DocumentOpenedEvent, PageChangedEvent) sono gestiti
    // tramite subscribe() in createComponent: onEvent resta il default no-op.
}
