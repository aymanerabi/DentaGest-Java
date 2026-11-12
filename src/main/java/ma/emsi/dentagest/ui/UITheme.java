package ma.emsi.dentagest.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Thème graphique médical centralisé pour l'interface Swing de DentaGest.
 * Assure une ergonomie moderne, lisible et homogène en français.
 */
public final class UITheme {

    public static final Color PRIMARY = new Color(13, 110, 138);
    public static final Color PRIMARY_DARK = new Color(8, 76, 97);
    public static final Color ACCENT = new Color(26, 163, 148);
    public static final Color SUCCESS = new Color(25, 135, 84);
    public static final Color WARNING = new Color(230, 140, 15);
    public static final Color DANGER = new Color(210, 45, 55);
    public static final Color BG_LIGHT = new Color(244, 247, 250);
    public static final Color CARD_BG = Color.WHITE;
    public static final Color TEXT_DARK = new Color(33, 37, 41);
    public static final Color TEXT_MUTED = new Color(108, 117, 125);
    public static final Color BORDER_COLOR = new Color(218, 224, 233);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 20);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_REGULAR = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);

    private UITheme() {
    }

    public static void initialiserLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
            UIManager.put("OptionPane.yesButtonText", "Oui");
            UIManager.put("OptionPane.noButtonText", "Non");
            UIManager.put("OptionPane.cancelButtonText", "Annuler");
            UIManager.put("OptionPane.okButtonText", "OK");
        } catch (Exception ignored) {
        }
    }

    public static JButton creerBouton(String texte, Color couleurFond) {
        JButton btn = new JButton(texte);
        btn.setFont(FONT_BOLD);
        btn.setBackground(couleurFond);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        return btn;
    }

    public static JLabel creerLabelObligatoire(String texte) {
        JLabel lbl = new JLabel("<html>" + texte + " <font color='#D22D37'>*</font></html>");
        lbl.setFont(FONT_BOLD);
        lbl.setForeground(TEXT_DARK);
        return lbl;
    }

    public static Border bordureChampNormal() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)
        );
    }

    public static Border bordureChampErreur() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DANGER, 2),
                BorderFactory.createEmptyBorder(4, 7, 4, 7)
        );
    }

    public static void styliserTable(JTable table) {
        table.setFont(FONT_REGULAR);
        table.setRowHeight(28);
        table.setSelectionBackground(new Color(212, 236, 244));
        table.setSelectionForeground(TEXT_DARK);
        table.setGridColor(new Color(235, 238, 242));
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(PRIMARY);
        header.setForeground(Color.WHITE);
        header.setPreferredSize(new Dimension(header.getWidth(), 34));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.LEFT);
        table.setDefaultRenderer(Object.class, centerRenderer);
    }

    public static JPanel creerCarteKpi(String titre, JLabel valeurLabel, String sousTitre, Color couleurBarre) {
        JPanel card = new JPanel(new BorderLayout(6, 6));
        card.setBackground(CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 5, 0, 0, couleurBarre),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER_COLOR, 1),
                        BorderFactory.createEmptyBorder(12, 16, 12, 16)
                )
        ));

        JLabel lblTitre = new JLabel(titre);
        lblTitre.setFont(FONT_BOLD);
        lblTitre.setForeground(TEXT_MUTED);

        valeurLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        valeurLabel.setForeground(TEXT_DARK);

        JLabel lblSous = new JLabel(sousTitre);
        lblSous.setFont(FONT_SMALL);
        lblSous.setForeground(couleurBarre);

        card.add(lblTitre, BorderLayout.NORTH);
        card.add(valeurLabel, BorderLayout.CENTER);
        card.add(lblSous, BorderLayout.SOUTH);
        return card;
    }
}
