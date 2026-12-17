package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Panneau de marque vectoriel (sans photo) pour l'écran de connexion :
 * dégradé vert profond, halo chaud, anneaux concentriques discrets,
 * signature "+ DentaGest" en haut et titre éditorial en bas.
 */
public class BrandPanel extends JPanel {

    private final String brandName;
    private final String headline;

    public BrandPanel(String brandName, String headline) {
        this.brandName = brandName;
        this.headline = headline;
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

        // Fond : dégradé diagonal
        g2.setPaint(new GradientPaint(0, 0, new Color(33, 96, 82), w, h, Theme.PRIMARY_DARK));
        g2.fillRect(0, 0, w, h);

        // Halo chaud en haut à droite
        float glowR = w * 0.9f;
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Float(w * 0.95f, h * 0.08f), glowR,
                new float[]{0f, 1f},
                new Color[]{new Color(199, 139, 89, 70), new Color(199, 139, 89, 0)}));
        g2.fillRect(0, 0, w, h);

        // Anneaux concentriques discrets (bas droite)
        g2.setStroke(new BasicStroke(1.2f));
        float cx = w * 0.88f;
        float cy = h * 0.80f;
        for (int i = 1; i <= 6; i++) {
            float r = 46f * i;
            g2.setColor(new Color(255, 255, 255, Math.max(8, 30 - i * 4)));
            g2.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
        }
        g2.setColor(new Color(255, 255, 255, 22));
        g2.fill(new Ellipse2D.Float(cx - 14, cy - 14, 28, 28));

        int padX = 40;
        int padY = 40;

        // Signature "+ DentaGest"
        g2.setColor(Theme.PRIMARY);
        g2.fill(new RoundRectangle2D.Float(padX, padY, 30, 30, 9, 9));
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Float(padX + 15, padY + 8, padX + 15, padY + 22));
        g2.draw(new Line2D.Float(padX + 8, padY + 15, padX + 22, padY + 15));

        if (brandName != null && !brandName.isBlank()) {
            g2.setFont(Theme.FONT_CARD_TITLE);
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(brandName, padX + 40, padY + (30 - fm.getHeight()) / 2 + fm.getAscent());
        }

        // Filet d'accent + titre éditorial
        if (headline != null && !headline.isBlank()) {
            g2.setColor(Theme.ACCENT);
            g2.fill(new RoundRectangle2D.Float(padX, h - padY - 58, 36, 3, 3, 3));
            g2.setFont(Theme.FONT_DISPLAY);
            g2.setColor(Color.WHITE);
            g2.drawString(headline, padX, h - padY);
        }

        g2.dispose();
    }

    private static final class Point2D {
        static final class Float extends java.awt.geom.Point2D.Float {
            Float(float x, float y) {
                super(x, y);
            }
        }
    }
}
