package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;

/**
 * Monogramme circulaire sobre (palette ardoise clinique uniforme, sans pastilles multicolores).
 */
public class AvatarCircle extends JComponent {

    private static final Color BG = new Color(241, 245, 249);     // #F1F5F9
    private static final Color BORDER = new Color(226, 232, 240); // #E2E8F0
    private static final Color FG = new Color(51, 65, 85);        // #334155

    private String initials;

    public AvatarCircle(String fullName, int diameter) {
        setPreferredSize(new Dimension(diameter, diameter));
        setMinimumSize(new Dimension(diameter, diameter));
        setMaximumSize(new Dimension(diameter, diameter));
        setOpaque(false);
        setNameText(fullName);
    }

    public void setNameText(String fullName) {
        this.initials = extractInitials(fullName);
        repaint();
    }

    public static Color backgroundFor(String seed) {
        return BG;
    }

    public static Color borderFor(String seed) {
        return BORDER;
    }

    public static Color foregroundFor(String seed) {
        return FG;
    }

    public static String extractInitials(String text) {
        if (text == null || text.isBlank()) return "DG";
        String[] parts = text.trim().split("\\s+");
        if (parts.length >= 2) {
            return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
        }
        String clean = text.replaceAll("[^\\p{L}\\p{N}]", "");
        return clean.length() >= 2 ? clean.substring(0, 2).toUpperCase() : clean.toUpperCase();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int size = Math.min(getWidth(), getHeight());
        g2.setColor(BG);
        g2.fill(new Ellipse2D.Float(0.5f, 0.5f, size - 1f, size - 1f));
        g2.setColor(BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(new Ellipse2D.Float(0.5f, 0.5f, size - 1f, size - 1f));

        float fontSize = Math.max(10f, size * 0.35f);
        g2.setFont(Theme.FONT_UI_SEMIBOLD.deriveFont(fontSize));
        g2.setColor(FG);
        FontMetrics fm = g2.getFontMetrics();
        int tx = (size - fm.stringWidth(initials)) / 2;
        int ty = ((size - fm.getHeight()) / 2) + fm.getAscent();
        g2.drawString(initials, tx, ty);

        g2.dispose();
    }
}
