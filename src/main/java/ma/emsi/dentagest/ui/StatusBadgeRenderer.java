package ma.emsi.dentagest.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Cell renderer réutilisable pour les tableaux DentaGest.
 * Dessine les cellules standard avec marge respirante et les colonnes "Statut"
 * sous forme de pastille arrondie (pill badge) sans aucune troncature latérale.
 */
public class StatusBadgeRenderer extends DefaultTableCellRenderer {

    private boolean badgeColumn = false;
    private Color badgeBg = Theme.BADGE_NEUTRAL_BG;
    private Color badgeFg = Theme.BADGE_NEUTRAL_FG;

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value,
                                                   boolean isSelected, boolean hasFocus,
                                                   int row, int column) {
        JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        lbl.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));

        String text = value != null ? value.toString() : "";
        lbl.setToolTipText(text.isBlank() ? null : text);

        if (isSelected) {
            lbl.setBackground(Theme.ROW_SELECTION_BG);
            lbl.setForeground(Theme.TEXT_DARK);
        } else {
            lbl.setBackground(Color.WHITE);
            lbl.setForeground(Theme.TEXT_DARK);
        }

        String colName = table.getColumnName(column).toLowerCase();
        badgeColumn = colName.contains("statut");

        if (badgeColumn) {
            lbl.setFont(Theme.FONT_META_SEMIBOLD);
            resolveBadgeColors(text);
            lbl.setForeground(badgeFg);
        } else {
            lbl.setFont(Theme.FONT_UI_REGULAR);
        }
        return lbl;
    }

    private void resolveBadgeColors(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("payée") && !lower.contains("non") && !lower.contains("partiellement")
                || lower.contains("confirmé")
                || lower.contains("terminé")
                || lower.equals("actif")) {
            badgeBg = Theme.BADGE_SUCCESS_BG;
            badgeFg = Theme.BADGE_SUCCESS_FG;
        } else if (lower.contains("partiellement")
                || lower.contains("planifié")
                || lower.contains("en cours")) {
            badgeBg = Theme.BADGE_WARNING_BG;
            badgeFg = Theme.BADGE_WARNING_FG;
        } else if (lower.contains("annulé")
                || lower.contains("non payée")
                || lower.contains("désactivé")) {
            badgeBg = Theme.BADGE_DANGER_BG;
            badgeFg = Theme.BADGE_DANGER_FG;
        } else {
            badgeBg = Theme.BADGE_NEUTRAL_BG;
            badgeFg = Theme.BADGE_NEUTRAL_FG;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        if (!badgeColumn) {
            super.paintComponent(g2);
            g2.dispose();
            return;
        }

        g2.setColor(getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());

        Font font = getFont();
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        String text = getText() != null ? getText().trim() : "";

        int padX = 11;
        int pillW = fm.stringWidth(text) + padX * 2;
        int pillH = 23;
        int x = 10;
        int y = (getHeight() - pillH) / 2;

        g2.setColor(badgeBg);
        g2.fill(new RoundRectangle2D.Float(x, y, pillW, pillH, pillH, pillH));

        g2.setColor(badgeFg);
        int textY = y + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
        g2.drawString(text, x + padX, textY);

        g2.dispose();
    }
}
