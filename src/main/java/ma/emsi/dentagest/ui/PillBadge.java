package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Pastille sémantique arrondie (rounded-full) avec fond doux et indicateur visuel optionnel
 * respectant les contrastes WCAG AA+ et la loi de similarité.
 */
public class PillBadge extends JLabel {

    public enum Tone {
        PRIMARY(Theme.PRIMARY_SOFT, Theme.PRIMARY),
        SUCCESS(Theme.BADGE_SUCCESS_BG, Theme.BADGE_SUCCESS_FG),
        WARNING(Theme.BADGE_WARNING_BG, Theme.BADGE_WARNING_FG),
        DANGER(Theme.BADGE_DANGER_BG, Theme.BADGE_DANGER_FG),
        NEUTRAL(Theme.BADGE_NEUTRAL_BG, Theme.BADGE_NEUTRAL_FG);

        final Color bg;
        final Color fg;

        Tone(Color bg, Color fg) {
            this.bg = bg;
            this.fg = fg;
        }
    }

    private Tone tone;
    private final boolean showDot;

    public PillBadge(String text, Tone tone) {
        this(text, tone, false);
    }

    public PillBadge(String text, Tone tone, boolean showDot) {
        super(text);
        this.tone = tone != null ? tone : Tone.NEUTRAL;
        this.showDot = showDot;
        setOpaque(false);
        setFont(Theme.FONT_SMALL_MEDIUM);
        setForeground(this.tone.fg);
        setHorizontalAlignment(SwingConstants.CENTER);
        setBorder(BorderFactory.createEmptyBorder(3, showDot ? 18 : 10, 3, 10));
    }

    public void setTone(Tone tone) {
        this.tone = tone != null ? tone : Tone.NEUTRAL;
        setForeground(this.tone.fg);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);
        int w = getWidth();
        int h = getHeight();
        g2.setColor(tone.bg);
        g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
        if (showDot) {
            g2.setColor(tone.fg);
            g2.fillOval(8, (h - 6) / 2, 6, 6);
        }
        g2.dispose();
        super.paintComponent(g);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(d.width + 4, Math.max(d.height, 22));
    }
}
