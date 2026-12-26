package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Bouton arrondi moderne peint en Java2D avec états fluides (repos, survol, pression, désactivation).
 */
public class RoundedButton extends JButton {

    public enum Variant {
        PRIMARY,
        SOFT_PRIMARY,
        SECONDARY,
        DANGER,
        SUBTLE,
        GHOST
    }

    private final Variant variant;
    private int cornerRadius = Theme.RADIUS_MD;
    private boolean hovered = false;
    private boolean pressed = false;

    public RoundedButton(String text) {
        this(text, null, Variant.PRIMARY);
    }

    public RoundedButton(String text, Variant variant) {
        this(text, null, variant);
    }

    public RoundedButton(String text, VectorIcons.Type iconType, Variant variant) {
        super(text);
        this.variant = variant != null ? variant : Variant.PRIMARY;

        setFont(Theme.FONT_UI_SEMIBOLD);
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));

        Color fg = resolveForeground();
        setForeground(fg);
        if (iconType != null) {
            setIcon(VectorIcons.of(iconType, 15, fg));
            setIconTextGap(7);
        }

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && isEnabled()) {
                    pressed = true;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressed = false;
                repaint();
            }
        });
    }

    public RoundedButton withCompactPadding(int vPad, int hPad) {
        setBorder(BorderFactory.createEmptyBorder(vPad, hPad, vPad, hPad));
        return this;
    }

    public RoundedButton withFont(Font font) {
        setFont(font);
        return this;
    }

    public RoundedButton withCornerRadius(int radius) {
        this.cornerRadius = radius;
        repaint();
        return this;
    }

    private Color resolveForeground() {
        return switch (variant) {
            case PRIMARY -> Color.WHITE;
            case SOFT_PRIMARY -> Theme.PRIMARY;
            case SECONDARY -> Theme.TEXT_DARK;
            case DANGER -> Theme.DANGER;
            case SUBTLE, GHOST -> Theme.TEXT_SECONDARY;
        };
    }

    private Color resolveBackground() {
        if (!isEnabled()) {
            return switch (variant) {
                case PRIMARY -> new Color(148, 189, 184);
                case GHOST -> new Color(0, 0, 0, 0);
                default -> Theme.SUBTLE_BG;
            };
        }
        return switch (variant) {
            case PRIMARY -> pressed ? Theme.PRIMARY_PRESSED : (hovered ? Theme.PRIMARY_HOVER : Theme.PRIMARY);
            case SOFT_PRIMARY -> pressed ? Theme.PRIMARY_TINT : (hovered ? new Color(204, 251, 241, 210) : Theme.PRIMARY_SOFT);
            case SECONDARY -> pressed ? Theme.SUBTLE_HOVER : (hovered ? Theme.BG_LIGHT : Color.WHITE);
            case DANGER -> pressed ? new Color(254, 202, 202) : (hovered ? Theme.DANGER_HOVER : Theme.DANGER_BG);
            case SUBTLE -> pressed ? Theme.SUBTLE_HOVER : (hovered ? Theme.SUBTLE_HOVER : Theme.SUBTLE_BG);
            case GHOST -> pressed ? Theme.SUBTLE_HOVER : (hovered ? Theme.SUBTLE_BG : new Color(0, 0, 0, 0));
        };
    }

    private Color resolveBorderColor() {
        return switch (variant) {
            case PRIMARY, GHOST -> null;
            case SOFT_PRIMARY -> new Color(153, 246, 228);
            case SECONDARY -> Theme.INPUT_BORDER;
            case DANGER -> Theme.DANGER_BORDER;
            case SUBTLE -> Theme.BORDER_COLOR;
        };
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int w = getWidth();
        int h = getHeight();

        Color bg = resolveBackground();
        if (bg.getAlpha() > 0) {
            g2.setColor(bg);
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h, cornerRadius, cornerRadius));
        }

        Color borderCol = resolveBorderColor();
        if (borderCol != null) {
            g2.setColor(borderCol);
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, cornerRadius, cornerRadius));
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
