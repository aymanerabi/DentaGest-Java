package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Champ de saisie arrondi moderne avec anneau de focus net, état d'erreur et bouton d'effacement.
 */
public class RoundedTextField extends JTextField {

    private boolean error = false;
    private int cornerRadius = Theme.RADIUS_MD;

    public RoundedTextField() {
        this("", 0);
    }

    public RoundedTextField(int columns) {
        this("", columns);
    }

    public RoundedTextField(String text) {
        this(text, 0);
    }

    public RoundedTextField(String text, int columns) {
        super(text, columns);
        initField();
    }

    private void initField() {
        setOpaque(false);
        setFont(Theme.FONT_UI_REGULAR);
        setForeground(Theme.TEXT_DARK);
        setCaretColor(Theme.PRIMARY);
        setBorder(BorderFactory.createEmptyBorder(7, 11, 7, 11));

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    public RoundedTextField withPlaceholder(String placeholder) {
        putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        return this;
    }

    public RoundedTextField withLeadingIcon(Icon icon) {
        putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, icon);
        return this;
    }

    public RoundedTextField withClearButton(boolean enabled) {
        putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, enabled);
        return this;
    }

    public void setError(boolean error) {
        this.error = error;
        repaint();
    }

    public boolean isError() {
        return error;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int w = getWidth();
        int h = getHeight();

        Color fill = isEditable() && isEnabled() ? Color.WHITE : Theme.SUBTLE_BG;
        g2.setColor(fill);
        g2.fill(new RoundRectangle2D.Float(0, 0, w, h, cornerRadius, cornerRadius));
        g2.dispose();

        Graphics2D gText = (Graphics2D) g;
        Theme.enableAntialiasing(gText);
        super.paintComponent(gText);
    }

    @Override
    protected void paintBorder(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int w = getWidth();
        int h = getHeight();

        if (error) {
            g2.setColor(Theme.DANGER);
            g2.setStroke(new BasicStroke(1.4f));
            g2.draw(new RoundRectangle2D.Float(0.7f, 0.7f, w - 1.4f, h - 1.4f, cornerRadius, cornerRadius));
        } else if (isFocusOwner()) {
            g2.setColor(new Color(15, 118, 110, 42));
            g2.setStroke(new BasicStroke(3f));
            g2.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3f, h - 3f, cornerRadius, cornerRadius));
            g2.setColor(Theme.PRIMARY);
            g2.setStroke(new BasicStroke(1.3f));
            g2.draw(new RoundRectangle2D.Float(0.65f, 0.65f, w - 1.3f, h - 1.3f, cornerRadius, cornerRadius));
        } else {
            g2.setColor(Theme.INPUT_BORDER);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, cornerRadius, cornerRadius));
        }

        g2.dispose();
    }
}
