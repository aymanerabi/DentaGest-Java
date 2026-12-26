package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;

/**
 * Étiquette sémantique typographique épurée (sans bulle pastel ni point décoratif).
 */
public class PillBadge extends JLabel {

    public enum Tone {
        PRIMARY(Theme.PRIMARY),
        SUCCESS(Theme.BADGE_SUCCESS_FG),
        WARNING(Theme.BADGE_WARNING_FG),
        DANGER(Theme.BADGE_DANGER_FG),
        NEUTRAL(Theme.TEXT_MUTED);

        final Color fg;

        Tone(Color fg) {
            this.fg = fg;
        }
    }

    private Tone tone;

    public PillBadge(String text, Tone tone) {
        this(text, tone, false);
    }

    public PillBadge(String text, Tone tone, boolean ignoredDot) {
        super(text);
        this.tone = tone != null ? tone : Tone.NEUTRAL;
        setOpaque(false);
        setFont(Theme.FONT_META_SEMIBOLD);
        setForeground(this.tone.fg);
        setHorizontalAlignment(SwingConstants.LEFT);
        setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
    }

    public void setTone(Tone tone) {
        this.tone = tone != null ? tone : Tone.NEUTRAL;
        setForeground(this.tone.fg);
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(d.width + 8, Math.max(d.height, 20));
    }
}
