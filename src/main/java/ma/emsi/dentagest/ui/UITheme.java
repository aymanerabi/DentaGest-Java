package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Thème graphique médical moderne basé sur FlatLaf et Java2D.
 * Fournit des cartes arrondies, des boutons avec effets de survol, des badges de statut
 * colorés dans les tableaux et une palette clinique contemporaine.
 */
public final class UITheme {

    // Palette médicale moderne (Teal / Slate / Emerald)
    public static final Color PRIMARY = new Color(14, 116, 144);        // Cyan-700
    public static final Color PRIMARY_DARK = new Color(15, 23, 42);    // Slate-900 (Sidebar & Header)
    public static final Color PRIMARY_SIDEBAR = new Color(17, 34, 51); // Deep Medical Navy
    public static final Color ACCENT = new Color(13, 148, 136);         // Teal-600
    public static final Color SUCCESS = new Color(16, 185, 129);        // Emerald-500
    public static final Color WARNING = new Color(245, 158, 11);        // Amber-500
    public static final Color DANGER = new Color(239, 68, 68);          // Rose-500
    public static final Color BG_LIGHT = new Color(241, 245, 249);      // Slate-100
    public static final Color CARD_BG = Color.WHITE;
    public static final Color TEXT_DARK = new Color(15, 23, 42);        // Slate-900
    public static final Color TEXT_MUTED = new Color(100, 116, 139);    // Slate-500
    public static final Color BORDER_COLOR = new Color(226, 232, 240);  // Slate-200

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 21);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_REGULAR = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);

    private UITheme() {
    }

    /**
     * Configure FlatLaf avec des coins arrondis et des contrôles modernes.
     */
    public static void initialiserLookAndFeel() {
        try {
            FlatLightLaf.setup();
            UIManager.put("Button.arc", 12);
            UIManager.put("Component.arc", 10);
            UIManager.put("ProgressBar.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.innerFocusWidth", 0);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
            UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
            UIManager.put("OptionPane.yesButtonText", "Oui");
            UIManager.put("OptionPane.noButtonText", "Non");
            UIManager.put("OptionPane.cancelButtonText", "Annuler");
            UIManager.put("OptionPane.okButtonText", "OK");
        } catch (Exception ignored) {
        }
    }

    /**
     * Crée un bouton moderne arrondi avec animation de couleur au survol.
     */
    public static JButton creerBouton(String texte, Color couleurFond) {
        JButton btn = new JButton(texte) {
            private boolean survol = false;

            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        survol = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        survol = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color base = isEnabled() ? (survol ? eclaircir(couleurFond, 0.12f) : couleurFond) : new Color(180, 190, 200);
                g2.setColor(base);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(FONT_BOLD);
        btn.setForeground(Color.WHITE);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        return btn;
    }

    private static Color eclaircir(Color c, float factor) {
        int r = Math.min(255, (int) (c.getRed() + (255 - c.getRed()) * factor));
        int g = Math.min(255, (int) (c.getGreen() + (255 - c.getGreen()) * factor));
        int b = Math.min(255, (int) (c.getBlue() + (255 - c.getBlue()) * factor));
        return new Color(r, g, b);
    }

    public static JLabel creerLabelObligatoire(String texte) {
        JLabel lbl = new JLabel("<html>" + texte + " <font color='#EF4444'><b>*</b></font></html>");
        lbl.setFont(FONT_BOLD);
        lbl.setForeground(TEXT_DARK);
        return lbl;
    }

    public static Border bordureChampNormal() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(203, 213, 225), 1, true),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)
        );
    }

    public static Border bordureChampErreur() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DANGER, 2, true),
                BorderFactory.createEmptyBorder(6, 9, 6, 9)
        );
    }

    /**
     * Applique un style moderne aux JTable avec en-têtes ardoise et badges colorés automatiques.
     */
    public static void styliserTable(JTable table) {
        table.setFont(FONT_REGULAR);
        table.setRowHeight(34);
        table.setSelectionBackground(new Color(224, 242, 254));
        table.setSelectionForeground(TEXT_DARK);
        table.setGridColor(new Color(241, 245, 249));
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(new Color(248, 250, 252));
        header.setForeground(new Color(51, 65, 85));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, BORDER_COLOR));
        header.setPreferredSize(new Dimension(header.getWidth(), 38));

        DefaultTableCellRenderer modernRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                lbl.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                String txt = value != null ? value.toString() : "";

                if (!isSelected) {
                    lbl.setBackground(row % 2 == 0 ? Color.WHITE : new Color(250, 252, 254));
                    lbl.setForeground(TEXT_DARK);
                }

                // Coloration intelligente des colonnes de statut ou montants
                String colName = tbl.getColumnName(column).toLowerCase();
                if (colName.contains("statut")) {
                    lbl.setFont(FONT_BOLD);
                    if (txt.contains("Payée") || txt.contains("Confirmé") || txt.contains("Terminé") || txt.contains("Actif")) {
                        lbl.setForeground(new Color(5, 150, 105));
                    } else if (txt.contains("Partiellement") || txt.contains("Planifié") || txt.contains("En cours")) {
                        lbl.setForeground(new Color(217, 119, 6));
                    } else if (txt.contains("Non payée") || txt.contains("Annulé") || txt.contains("Désactivé")) {
                        lbl.setForeground(new Color(220, 38, 38));
                    }
                } else {
                    lbl.setFont(FONT_REGULAR);
                }
                return lbl;
            }
        };
        table.setDefaultRenderer(Object.class, modernRenderer);
    }

    /**
     * Crée une carte KPI moderne avec coins arrondis, barre d'accentuation et typographie soignée.
     */
    public static JPanel creerCarteKpi(String titre, JLabel valeurLabel, String sousTitre, Color couleurAccent) {
        JPanel card = new JPanel(new BorderLayout(8, 6)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(CARD_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g2.setColor(BORDER_COLOR);
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 16, 16));
                // Bande latérale colorée
                g2.setColor(couleurAccent);
                g2.fill(new RoundRectangle2D.Float(0, 0, 6, getHeight(), 6, 6));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 16));

        JLabel lblTitre = new JLabel(titre.toUpperCase());
        lblTitre.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblTitre.setForeground(TEXT_MUTED);

        valeurLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        valeurLabel.setForeground(TEXT_DARK);

        JLabel lblSous = new JLabel(sousTitre);
        lblSous.setFont(FONT_SMALL);
        lblSous.setForeground(couleurAccent);

        card.add(lblTitre, BorderLayout.NORTH);
        card.add(valeurLabel, BorderLayout.CENTER);
        card.add(lblSous, BorderLayout.SOUTH);
        return card;
    }

    public static void appliquerPlaceholder(JTextField champ, String placeholder) {
        champ.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
    }
}
