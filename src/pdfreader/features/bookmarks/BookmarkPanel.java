package pdfreader.features.bookmarks;
import pdfreader.core.BookmarkNode;
import pdfreader.core.PdfDocumentModel;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

/**
 * Pannello dei segnalibri: albero dei segnalibri del PDF con bottoni per
 * crearli (alla pagina corrente), rinominarli, eliminarli, riordinarli
 * e saltare alla pagina collegata.
 */
public class BookmarkPanel extends JPanel {

    public interface BookmarkListener {
        void onGoToPage(int pageIndex);

        void onBookmarksChanged();
    }

    private final JTree tree;
    private final DefaultTreeModel treeModel;
    private final DefaultMutableTreeNode treeRoot;
    private BookmarkListener listener;
    private PdfDocumentModel model;
    private int currentPage = 0;

    public BookmarkPanel() {
        super(new BorderLayout());
        treeRoot = new DefaultMutableTreeNode("Segnalibri");
        treeModel = new DefaultTreeModel(treeRoot);
        tree = new JTree(treeModel);
        tree.setRootVisible(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    goToSelected();
                }
            }
        });
        add(new JScrollPane(tree), BorderLayout.CENTER);
        add(buildToolbar(), BorderLayout.SOUTH);
    }

    private JToolBar buildToolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        JButton add = new JButton("Aggiungi");
        add.setToolTipText("Crea un segnalibro alla pagina corrente");
        add.addActionListener(e -> addBookmark());
        JButton rename = new JButton("Rinomina");
        rename.addActionListener(e -> renameSelected());
        JButton delete = new JButton("Elimina");
        delete.addActionListener(e -> deleteSelected());
        JButton up = new JButton("Su");
        up.setToolTipText("Sposta il segnalibro prima del precedente");
        up.addActionListener(e -> moveSelected(-1));
        JButton down = new JButton("Gi\u00F9");
        down.setToolTipText("Sposta il segnalibro dopo il successivo");
        down.addActionListener(e -> moveSelected(+1));
        JButton go = new JButton("Vai a");
        go.setToolTipText("Vai alla pagina del segnalibro (doppio click sull'elemento)");
        go.addActionListener(e -> goToSelected());
        bar.add(add);
        bar.add(rename);
        bar.add(delete);
        bar.addSeparator();
        bar.add(up);
        bar.add(down);
        bar.addSeparator();
        bar.add(go);
        return bar;
    }

    public void setBookmarkListener(BookmarkListener listener) {
        this.listener = listener;
    }

    public void setModel(PdfDocumentModel model, int currentPage) {
        this.model = model;
        this.currentPage = currentPage;
        reloadTree();
    }

    public void setCurrentPage(int currentPage) {
        this.currentPage = currentPage;
    }

    /** Ricarica l'albero dal modello del documento. */
    public final void reloadTree() {
        treeRoot.removeAllChildren();
        if (model != null && model.isOpen()) {
            BookmarkNode root = model.getBookmarkRoot();
            treeRoot.setUserObject(root.getTitle());
            for (BookmarkNode child : root.children()) {
                treeRoot.add(toTreeNode(child));
            }
        } else {
            treeRoot.setUserObject("Nessun documento aperto");
        }
        treeModel.reload();
        for (int i = 0; i < tree.getRowCount(); i++) {
            tree.expandRow(i);
        }
    }

    private DefaultMutableTreeNode toTreeNode(BookmarkNode node) {
        DefaultMutableTreeNode tn = new DefaultMutableTreeNode(node);
        for (BookmarkNode child : node.children()) {
            tn.add(toTreeNode(child));
        }
        return tn;
    }

    private DefaultMutableTreeNode selectedNode() {
        TreePath path = tree.getSelectionPath();
        if (path == null) {
            return null;
        }
        return (DefaultMutableTreeNode) path.getLastPathComponent();
    }

    private BookmarkNode selectedBookmark() {
        DefaultMutableTreeNode node = selectedNode();
        if (node == null || node == treeRoot) {
            return null;
        }
        return (BookmarkNode) node.getUserObject();
    }

    private DefaultMutableTreeNode parentOf(DefaultMutableTreeNode node) {
        return (DefaultMutableTreeNode) node.getParent();
    }

    private void addBookmark() {
        if (model == null || !model.isOpen()) {
            return;
        }
        String title = JOptionPane.showInputDialog(this,
                "Titolo del segnalibro (pagina " + (currentPage + 1) + "):",
                "Nuovo segnalibro", JOptionPane.PLAIN_MESSAGE);
        if (title == null || title.isBlank()) {
            return;
        }
        BookmarkNode parent;
        DefaultMutableTreeNode selected = selectedNode();
        if (selected == null || selected == treeRoot) {
            parent = model.getBookmarkRoot();
        } else {
            parent = (BookmarkNode) selected.getUserObject();
        }
        BookmarkNode node = new BookmarkNode(title.trim(), currentPage);
        parent.addChild(node);
        reloadTree();
        selectBookmark(node);
        fireChanged();
    }

    private void renameSelected() {
        BookmarkNode bm = selectedBookmark();
        if (bm == null) {
            return;
        }
        String title = JOptionPane.showInputDialog(this, "Nuovo titolo:", bm.getTitle());
        if (title == null || title.isBlank()) {
            return;
        }
        bm.setTitle(title.trim());
        treeModel.nodeChanged(selectedNode());
        fireChanged();
    }

    private void deleteSelected() {
        DefaultMutableTreeNode node = selectedNode();
        BookmarkNode bm = selectedBookmark();
        if (bm == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Eliminare il segnalibro \"" + bm.getTitle() + "\"?",
                "Conferma eliminazione", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        BookmarkNode parent = findParent(model.getBookmarkRoot(), bm);
        if (parent != null) {
            parent.removeChild(bm);
        }
        reloadTree();
        fireChanged();
    }

    private BookmarkNode findParent(BookmarkNode root, BookmarkNode target) {
        for (BookmarkNode child : root.children()) {
            if (child == target) {
                return root;
            }
            BookmarkNode found = findParent(child, target);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private void moveSelected(int direction) {
        DefaultMutableTreeNode node = selectedNode();
        BookmarkNode bm = selectedBookmark();
        if (bm == null) {
            return;
        }
        BookmarkNode parent = findParent(model.getBookmarkRoot(), bm);
        if (parent == null) {
            return;
        }
        int from = parent.indexOf(bm);
        int to = from + direction;
        if (to < 0 || to >= parent.children().size()) {
            return;
        }
        parent.moveChild(from, to);
        reloadTree();
        selectBookmark(bm);
        fireChanged();
    }

    private void goToSelected() {
        BookmarkNode bm = selectedBookmark();
        if (bm == null || bm.getPageIndex() < 0 || listener == null) {
            return;
        }
        listener.onGoToPage(bm.getPageIndex());
    }

    private void selectBookmark(BookmarkNode target) {
        TreePath path = pathTo(treeRoot, target);
        if (path != null) {
            tree.setSelectionPath(path);
            tree.scrollPathToVisible(path);
        }
    }

    private TreePath pathTo(DefaultMutableTreeNode node, BookmarkNode target) {
        if (node != treeRoot && node.getUserObject() == target) {
            return new TreePath(node.getPath());
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            TreePath p = pathTo((DefaultMutableTreeNode) node.getChildAt(i), target);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    private void fireChanged() {
        if (listener != null) {
            listener.onBookmarksChanged();
        }
    }
}
