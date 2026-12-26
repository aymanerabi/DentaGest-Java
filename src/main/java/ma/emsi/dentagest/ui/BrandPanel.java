package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Panneau de marque moderne peint en Java2D pour l'écran de connexion :
 * fond vert clinique profond, grille architecturale subtile, halo lumineux et signature DentaGest.
 */
public class BrandPanel extends JPanel {

    private final String brandName;
    private final String headline;
    private final String subtitle;

    public BrandPanel(String brandName, String headline) {
        this(brandName, headline, "Dossiers patients, agenda praticiens, consultations et caisse unifiés.");
    }

    public BrandPanel(String brandName, String headline, String subtitle) {
        this.brandName = brandName;
        this.headline = headline;
        this.subtitle = subtitle;
        setOpaque(true);
        setBackground(Theme.PRIMARY_DARK);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int w = getWidth();
        int h = getHeight();

        // Dégradé profond teal / ardoise
        g2.setPaint(new GradientPaint(0, 0, new Color(15, 76, 71), w, h, Theme.PRIMARY_DARK));
        g2.fillRect(0, 0, w, h);

        // Halo doux en haut à droite
        float glowR = w * 0.95f;
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Float(w * 0.88f, h * 0.10f), glowR,
                new float[]{0f, 1f},
                new Color[]{new Color(45, 212, 191, 46), new Color(45, 212, 191, 0)}));
        g2.fillRect(0, 0, w, h);

        // Grille architecturale discrète
        g2.setColor(new Color(255, 255, 255, 11));
        g2.setStroke(new BasicStroke(1f));
        int step = 36;
        for (int x = step; x < w; x += step) {
            g2.drawLine(x, 0, x, h);
        }
        for (int y = step; y < h; y += step) {
            g2.drawLine(0, y, w, y);
        }

        // Anneaux géométriques subtils
        float cx = w * 0.86f;
        float cy = h * 0.62f;
        for (int i = 1; i <= 4; i++) {
            float r = 56f * i;
            g2.setColor(new Color(255, 255, 255, Math.max(8, 28 - i * 5)));
            g2.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
        }

        int padX = 38;
        int padY = 38;

        // Logo marque "+ DentaGest"
        g2.setColor(new Color(20, 184, 166));
        g2.fill(new RoundRectangle2D.Float(padX, padY, 34, 34, 10, 10));
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Float(padX + 17, padY + 9, padX + 17, padY + 25));
        g2.draw(new Line2D.Float(padX + 9, padY + 17, padX + 25, padY + 17));

        if (brandName != null && !brandName.isBlank()) {
            g2.setFont(Theme.FONT_SECTION_TITLE.deriveFont(16f));
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(brandName, padX + 44, padY + (34 - fm.getHeight()) / 2 + fm.getAscent());
        }

        // Bloc éditorial minimaliste en bas (sans pastilles décoratives)
        int subY = h - 44;
        if (subtitle != null && !subtitle.isBlank()) {
            g2.setFont(Theme.FONT_UI_REGULAR);
            g2.setColor(new Color(203, 213, 225));
            drawWrappedText(g2, subtitle, padX, subY - 18, w - padX * 2, 19);
        }

        // Titre principal
        if (headline != null && !headline.isBlank()) {
            g2.setColor(new Color(45, 212, 191));
            g2.fill(new RoundRectangle2D.Float(padX, subY - 82, 34, 3, 3, 3));
            g2.setFont(Theme.FONT_DISPLAY_XL.deriveFont(24f));
            g2.setColor(Color.WHITE);
            g2.drawString(headline, padX, subY - 46);
        }

        g2.dispose();
    }

    private void drawWrappedText(Graphics2D g2, String text, int x, int y, int maxWidth, int lineHeight) {
        FontMetrics fm = g2.getFontMetrics();
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        int curY = y;
        for (String word : words) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(candidate) > maxWidth && !line.isEmpty()) {
                g2.drawString(line.toString(), x, curY);
                line = new StringBuilder(word);
                curY += lineHeight;
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            g2.drawString(line.toString(), x, curY);
        }
    }
}
