package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Contrôle segmenté moderne en pilules (remplace les cases à cocher et onglets Swing lourds).
 */
public class SegmentedControl extends JPanel {

    private final List<SegmentButton> buttons = new ArrayList<>();
    private final List<IntConsumer> listeners = new ArrayList<>();
    private int selectedIndex = 0;

    public SegmentedControl(String... options) {
        setLayout(new GridLayout(1, options.length, 3, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));

        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            SegmentButton btn = new SegmentButton(options[i], i == 0);
            btn.addActionListener(e -> setSelectedIndex(idx, true));
            buttons.add(btn);
            add(btn);
        }
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public void setSelectedIndex(int index) {
        setSelectedIndex(index, false);
    }

    public void setSelectedIndex(int index, boolean notify) {
        if (index < 0 || index >= buttons.size()) return;
        boolean changed = this.selectedIndex != index;
        this.selectedIndex = index;
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setActive(i == index);
        }
        repaint();
        if (notify && changed) {
            for (IntConsumer l : listeners) {
                l.accept(index);
            }
        }
    }

    public void addSelectionListener(IntConsumer listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);
        g2.setColor(Theme.SUBTLE_BG);
        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD + 2, Theme.RADIUS_MD + 2));
        g2.setColor(Theme.BORDER_COLOR);
        g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, Theme.RADIUS_MD + 2, Theme.RADIUS_MD + 2));
        g2.dispose();
        super.paintComponent(g);
    }

    private static final class SegmentButton extends JButton {
        private boolean active;
        private boolean hovered;

        SegmentButton(String text, boolean active) {
            super(text);
            this.active = active;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(5, 13, 5, 13));
            applyState();

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        void setActive(boolean active) {
            this.active = active;
            applyState();
            repaint();
        }

        private void applyState() {
            setFont(active ? Theme.FONT_META_SEMIBOLD : Theme.FONT_META);
            setForeground(active ? Theme.TEXT_DARK : Theme.TEXT_MUTED);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);
            if (active) {
                g2.setColor(Color.WHITE);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_SM + 1, Theme.RADIUS_SM + 1));
                g2.setColor(new Color(203, 213, 225, 160));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, Theme.RADIUS_SM + 1, Theme.RADIUS_SM + 1));
            } else if (hovered) {
                g2.setColor(new Color(255, 255, 255, 110));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_SM + 1, Theme.RADIUS_SM + 1));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
