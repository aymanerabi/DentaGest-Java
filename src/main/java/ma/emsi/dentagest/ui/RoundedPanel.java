package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Conteneur arrondi moderne peint en Java2D anti-crénelé (remplace les bordures carrées Swing).
 */
public class RoundedPanel extends JPanel {

    private int cornerRadius;
    private Color fillColor;
    private Color strokeColor;
    private float strokeWidth = 1f;

    public RoundedPanel() {
        this(new BorderLayout(), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
    }

    public RoundedPanel(LayoutManager layout) {
        this(layout, Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
    }

    public RoundedPanel(LayoutManager layout, int cornerRadius, Color fillColor, Color strokeColor) {
        super(layout);
        this.cornerRadius = cornerRadius;
        this.fillColor = fillColor;
        this.strokeColor = strokeColor;
        setOpaque(false);
    }

    public RoundedPanel withFill(Color fillColor) {
        this.fillColor = fillColor;
        repaint();
        return this;
    }

    public RoundedPanel withStroke(Color strokeColor) {
        this.strokeColor = strokeColor;
        repaint();
        return this;
    }

    public RoundedPanel withRadius(int cornerRadius) {
        this.cornerRadius = cornerRadius;
        repaint();
        return this;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        float w = getWidth();
        float h = getHeight();
        float inset = strokeColor != null ? strokeWidth / 2f : 0f;

        // Soft ambient elevation shadow for crisp figure-ground hierarchy
        if (fillColor != null && Color.WHITE.equals(fillColor) && strokeColor != null) {
            g2.setColor(new Color(15, 23, 42, 10));
            g2.fill(new RoundRectangle2D.Float(1f, 2.5f, w - 2f, h - 2f, cornerRadius, cornerRadius));
            g2.setColor(new Color(15, 23, 42, 6));
            g2.fill(new RoundRectangle2D.Float(0.5f, 1f, w - 1f, h - 1f, cornerRadius, cornerRadius));
        }

        if (fillColor != null) {
            g2.setColor(fillColor);
            g2.fill(new RoundRectangle2D.Float(inset, inset, w - inset * 2, h - inset * 2 - 1f, cornerRadius, cornerRadius));
        }

        if (strokeColor != null) {
            g2.setColor(strokeColor);
            g2.setStroke(new BasicStroke(strokeWidth));
            g2.draw(new RoundRectangle2D.Float(inset, inset, w - inset * 2 - 0.5f, h - inset * 2 - 1.5f, cornerRadius, cornerRadius));
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
