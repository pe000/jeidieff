package pdfreader.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Nodo del modello dei segnalibri (struttura ad albero).
 * pageIndex = -1 significa "nessuna destinazione" (contenitore puro).
 */
public class BookmarkNode {

    private String title;
    private int pageIndex;
    private final List<BookmarkNode> children = new ArrayList<>();

    public BookmarkNode(String title, int pageIndex) {
        this.title = title;
        this.pageIndex = pageIndex;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getPageIndex() {
        return pageIndex;
    }

    public void setPageIndex(int pageIndex) {
        this.pageIndex = pageIndex;
    }

    public List<BookmarkNode> children() {
        return Collections.unmodifiableList(children);
    }

    public List<BookmarkNode> mutableChildren() {
        return children;
    }

    public void addChild(BookmarkNode child) {
        children.add(child);
    }

    public boolean removeChild(BookmarkNode child) {
        return children.remove(child);
    }

    public int indexOf(BookmarkNode child) {
        return children.indexOf(child);
    }

    public void moveChild(int from, int to) {
        if (from < 0 || from >= children.size() || to < 0 || to >= children.size() || from == to) {
            return;
        }
        BookmarkNode n = children.remove(from);
        children.add(to, n);
    }

    @Override
    public String toString() {
        return pageIndex >= 0 ? title + "  (pag. " + (pageIndex + 1) + ")" : title;
    }
}
