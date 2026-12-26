package ma.emsi.dentagest.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.geom.Ellipse2D;

/**
 * Cell renderer sobre et éditorial pour les tableaux DentaGest :
 * - Typographie sémantique nette pour les statuts, rôles et allergies (aucune pastille pastel/point)
 * - Survol doux par ligne
 * - Cellules enrichies avec monogramme sobre ({@link AvatarCell})
 * - Alignement droit tabulaire pour les montants financiers (MAD).
 */
public class StatusBadgeRenderer extends DefaultTableCellRenderer {

    /**
     * Valeur de cellule enrichie (Monogramme + Titre principal + Sous-titre discret).
     */
    public record AvatarCell(String title, String subtitle) {
        @Override
        public String toString() {
            return title != null ? title : "";
        }
    }

    private AvatarCell avatarCell = null;

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value,
                                                   boolean isSelected, boolean hasFocus,
                                                   int row, int column) {
        JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        lbl.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
        lbl.setHorizontalAlignment(SwingConstants.LEFT);

        Integer hoverRow = (Integer) table.getClientProperty("dentagest.hoverRow");
        boolean isHovered = !isSelected && hoverRow != null && hoverRow == row;

        if (isSelected) {
            lbl.setBackground(Theme.ROW_SELECTION_BG);
            lbl.setForeground(Theme.TEXT_DARK);
        } else if (isHovered) {
            lbl.setBackground(Theme.ROW_HOVER_BG);
            lbl.setForeground(Theme.TEXT_DARK);
        } else {
            lbl.setBackground(Color.WHITE);
            lbl.setForeground(Theme.TEXT_DARK);
        }

        avatarCell = null;
        if (value instanceof AvatarCell ac) {
            avatarCell = ac;
            lbl.setText(ac.title());
            lbl.setToolTipText(ac.subtitle() != null && !ac.subtitle().isBlank()
                    ? ac.title() + " · " + ac.subtitle() : ac.title());
            return lbl;
        }

        String text = value != null ? value.toString() : "";
        lbl.setToolTipText(text.isBlank() ? null : text);
        String colName = table.getColumnName(column).toLowerCase();

        if (colName.contains("statut")) {
            lbl.setFont(Theme.FONT_META_SEMIBOLD);
            lbl.setForeground(resolveStatusColor(text));
        } else if (colName.contains("rôle") || colName.contains("role")) {
            lbl.setFont(Theme.FONT_UI_MEDIUM);
            lbl.setForeground(Theme.TEXT_SECONDARY);
        } else if (colName.contains("allergie")) {
            String lower = text.trim().toLowerCase();
            if (!lower.isEmpty() && !lower.equals("aucune") && !lower.equals("aucun") && !lower.equals("ras") && !lower.equals("-")) {
                lbl.setFont(Theme.FONT_META_SEMIBOLD);
                lbl.setForeground(Theme.BADGE_DANGER_FG);
            } else {
                lbl.setFont(Theme.FONT_UI_REGULAR);
                lbl.setForeground(Theme.TEXT_MUTED);
            }
        } else if (colName.contains("assurance") || colName.contains("mode")) {
            String lower = text.trim().toLowerCase();
            if (!lower.isEmpty() && !lower.equals("aucune") && !lower.equals("-")) {
                lbl.setFont(Theme.FONT_UI_MEDIUM);
                lbl.setForeground(Theme.TEXT_SECONDARY);
            } else {
                lbl.setFont(Theme.FONT_UI_REGULAR);
                lbl.setForeground(Theme.TEXT_MUTED);
            }
        } else if (colName.contains("montant") || colName.contains("total") || colName.contains("payé")
                || colName.contains("reste") || colName.contains("prix")) {
            lbl.setHorizontalAlignment(SwingConstants.RIGHT);
            lbl.setFont(Theme.FONT_UI_SEMIBOLD);
            if (colName.contains("reste") && !text.startsWith("0.00") && !text.startsWith("0,00") && !text.equals("0 MAD")) {
                lbl.setForeground(Theme.WARNING);
            }
        } else if (colName.contains("dossier") || colName.contains("cin") || colName.contains("facture")
                || colName.contains("horaire") || colName.contains("créneau") || colName.contains("code")) {
            lbl.setFont(Theme.FONT_UI_MEDIUM);
            lbl.setForeground(Theme.TEXT_SECONDARY);
        } else {
            lbl.setFont(Theme.FONT_UI_REGULAR);
        }

        return lbl;
    }

    private Color resolveStatusColor(String text) {
        String lower = text.toLowerCase();
        if ((lower.contains("payée") && !lower.contains("non") && !lower.contains("partiellement"))
                || lower.contains("confirmé")
                || lower.contains("terminé")
                || lower.equals("actif")
                || lower.contains("facturée")) {
            return Theme.BADGE_SUCCESS_FG;
        } else if (lower.contains("partiellement")
                || lower.contains("planifié")
                || lower.contains("en cours")
                || lower.contains("attente")) {
            return Theme.BADGE_WARNING_FG;
        } else if (lower.contains("annulé")
                || lower.contains("non payée")
                || lower.contains("désactivé")) {
            return Theme.BADGE_DANGER_FG;
        }
        return Theme.TEXT_SECONDARY;
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (avatarCell == null) {
            super.paintComponent(g);
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        g2.setColor(getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());

        int h = getHeight();
        int avSize = 30;
        int avX = 12;
        int avY = (h - avSize) / 2;

        String title = avatarCell.title() != null ? avatarCell.title() : "";
        String sub = avatarCell.subtitle() != null ? avatarCell.subtitle() : "";
        String initials = AvatarCircle.extractInitials(title);

        g2.setColor(AvatarCircle.backgroundFor(title));
        g2.fill(new Ellipse2D.Float(avX, avY, avSize, avSize));
        g2.setColor(AvatarCircle.borderFor(title));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(new Ellipse2D.Float(avX + 0.5f, avY + 0.5f, avSize - 1f, avSize - 1f));

        g2.setFont(Theme.FONT_SMALL_MEDIUM);
        g2.setColor(AvatarCircle.foregroundFor(title));
        FontMetrics fmAv = g2.getFontMetrics();
        g2.drawString(initials, avX + (avSize - fmAv.stringWidth(initials)) / 2,
                avY + ((avSize - fmAv.getHeight()) / 2) + fmAv.getAscent());

        int textX = avX + avSize + 10;
        int maxTextW = Math.max(40, getWidth() - textX - 10);

        g2.setFont(Theme.FONT_UI_SEMIBOLD);
        g2.setColor(Theme.TEXT_DARK);
        FontMetrics fmT = g2.getFontMetrics();
        String drawTitle = ellipsize(title, fmT, maxTextW);

        if (!sub.isBlank()) {
            g2.drawString(drawTitle, textX, h / 2 - 2);
            g2.setFont(Theme.FONT_SMALL);
            g2.setColor(Theme.TEXT_MUTED);
            FontMetrics fmS = g2.getFontMetrics();
            g2.drawString(ellipsize(sub, fmS, maxTextW), textX, h / 2 + fmS.getAscent() + 1);
        } else {
            g2.drawString(drawTitle, textX, ((h - fmT.getHeight()) / 2) + fmT.getAscent());
        }

        g2.dispose();
    }

    private static String ellipsize(String s, FontMetrics fm, int maxWidth) {
        if (s == null || fm.stringWidth(s) <= maxWidth) return s != null ? s : "";
        String ell = "…";
        int ellW = fm.stringWidth(ell);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (fm.stringWidth(sb.toString() + s.charAt(i)) + ellW > maxWidth) break;
            sb.append(s.charAt(i));
        }
        return sb + ell;
    }
}
