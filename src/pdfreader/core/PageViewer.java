package pdfreader.core;

import java.awt.GridBagLayout;
import java.awt.image.BufferedImage;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * Area di visualizzazione della pagina corrente (centrata in uno scroll pane).
 */
public class PageViewer extends JPanel {

    private final JLabel imageLabel;

    public PageViewer() {
        super(new GridBagLayout());
        imageLabel = new JLabel("Apri un file PDF (Ctrl+O)", SwingConstants.CENTER);
        add(imageLabel);
    }

    public void setImage(BufferedImage image) {
        imageLabel.setText(null);
        imageLabel.setIcon(new ImageIcon(image));
        revalidate();
        repaint();
    }

    public void showMessage(String message) {
        imageLabel.setIcon(null);
        imageLabel.setText(message);
        revalidate();
        repaint();
    }
}
