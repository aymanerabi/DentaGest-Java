package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Système de design sobre et éditorial pour DentaGest.
 * Utilise le moteur de rendu natif FlatLaf (compatible High-DPI Windows) sans HTML dans les labels
 * afin d'éviter toute coupure verticale de texte.
 */
public final class UITheme {

    // Palette architecturale sobre (Slate & Clinical Blue)
    public static final Color PRIMARY = new Color(15, 76, 129);         // #0F4C81 Bleu clinique profond
    public static final Color PRIMARY_DARK = new Color(15, 23, 42);     // #0F172A Encre principale / Sidebar
    public static final Color ACCENT = new Color(2, 132, 199);          // #0284C7 Bleu secondaire
    public static final Color SUCCESS = new Color(5, 150, 105);         // #059669 Vert médical sobre
    public static final Color WARNING = new Color(217, 119, 6);         // #D97706 Ambre sobre
    public static final Color DANGER = new Color(220, 38, 38);          // #DC2626 Rouge sobre

    public static final Color BG_LIGHT = new Color(248, 250, 252);      // #F8FAFC Fond général
    public static final Color CARD_BG = Color.WHITE;                    // #FFFFFF Surface carte
    public static final Color SUBTLE_BG = new Color(241, 245, 249);     // #F1F5F9 Surface secondaire
    public static final Color TEXT_DARK = new Color(15, 23, 42);        // #0F172A Texte principal
    public static final Color TEXT_MUTED = new Color(100, 116, 139);    // #64748B Texte secondaire
    public static final Color BORDER_COLOR = new Color(226, 232, 240);  // #E2E8F0 Bordure fine 1px
    public static final Color INPUT_BORDER = new Color(203, 213, 225);  // #CBD5E1 Bordure champ

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 19);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_REGULAR = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);

    private UITheme() {
    }

    public static void initialiserLookAndFeel() {
        try {
            FlatLightLaf.setup();
            UIManager.put("Button.arc", 8);
            UIManager.put("Component.arc", 8);
            UIManager.put("TextComponent.arc", 8);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.innerFocusWidth", 0);
            UIManager.put("Component.focusColor", PRIMARY);
            UIManager.put("Component.borderColor", INPUT_BORDER);
            UIManager.put("TextField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("PasswordField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("Button.margin", new Insets(6, 14, 6, 14));
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
            UIManager.put("SplitPane.Divider.style", "plain");
            UIManager.put("SplitPaneDivider.gripDotCount", 0);
            UIManager.put("TabbedPane.tabHeight", 38);
            UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
            UIManager.put("OptionPane.yesButtonText", "Oui");
            UIManager.put("OptionPane.noButtonText", "Non");
            UIManager.put("OptionPane.cancelButtonText", "Annuler");
            UIManager.put("OptionPane.okButtonText", "OK");
        } catch (Exception ignored) {
        }
    }

    /**
     * Crée un bouton utilisant le rendu natif FlatLaf (texte parfaitement centré verticalement et horizontalement).
     */
    public static JButton creerBouton(String texte, Color couleurReference) {
        return creerBoutonAvecIcone(texte, null, couleurReference);
    }

    public static JButton creerBoutonAvecIcone(String texte, VectorIcons.Type iconType, Color couleurReference) {
        boolean estSecondaire = couleurReference.equals(TEXT_MUTED) || couleurReference.equals(ACCENT);
        boolean estDanger = couleurReference.equals(DANGER);

        JButton btn = new JButton(texte);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        Color fgColor;
        if (estSecondaire) {
            fgColor = new Color(51, 65, 85);
            btn.putClientProperty(FlatClientProperties.STYLE,
                    "arc: 8; background: #FFFFFF; foreground: #334155; "
                            + "hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; "
                            + "borderColor: #CBD5E1; borderWidth: 1; focusWidth: 0; margin: 7,14,7,14");
        } else if (estDanger) {
            fgColor = DANGER;
            btn.putClientProperty(FlatClientProperties.STYLE,
                    "arc: 8; background: #FEF2F2; foreground: #DC2626; "
                            + "hoverBackground: #FEE2E2; pressedBackground: #FECACA; "
                            + "borderColor: #FCA5A5; borderWidth: 1; focusWidth: 0; margin: 7,14,7,14");
        } else {
            fgColor = Color.WHITE;
            btn.putClientProperty(FlatClientProperties.STYLE,
                    "arc: 8; background: #0F4C81; foreground: #FFFFFF; "
                            + "hoverBackground: #0C3D69; pressedBackground: #092E50; "
                            + "borderWidth: 0; focusWidth: 0; margin: 7,16,7,16");
        }

        if (iconType != null) {
            btn.setIcon(VectorIcons.of(iconType, 15, fgColor));
            btn.setIconTextGap(8);
        }
        return btn;
    }

    /**
     * Crée un conteneur de section propre (carte blanche, en-tête typographique et séparateur fin 1px).
     */
    public static JPanel creerCarteSection(String titre, String sousTitre, JComponent contenuCentral, JComponent piedDePage) {
        JPanel card = new JPanel(new BorderLayout(0, 0));
        card.setBackground(CARD_BG);
        card.setBorder(BorderFactory.createLineBorder(BORDER_COLOR, 1));

        JPanel header = new JPanel(new BorderLayout(4, 2));
        header.setBackground(CARD_BG);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR),
                BorderFactory.createEmptyBorder(12, 16, 11, 16)
        ));

        JLabel lblTitre = new JLabel(titre);
        lblTitre.setFont(FONT_SUBTITLE);
        lblTitre.setForeground(TEXT_DARK);
        header.add(lblTitre, BorderLayout.NORTH);

        if (sousTitre != null && !sousTitre.isBlank()) {
            JLabel lblSub = new JLabel(sousTitre);
            lblSub.setFont(FONT_SMALL);
            lblSub.setForeground(TEXT_MUTED);
            header.add(lblSub, BorderLayout.SOUTH);
        }

        card.add(header, BorderLayout.NORTH);

        JPanel bodyWrapper = new JPanel(new BorderLayout());
        bodyWrapper.setBackground(CARD_BG);
        bodyWrapper.add(contenuCentral, BorderLayout.CENTER);
        card.add(bodyWrapper, BorderLayout.CENTER);

        if (piedDePage != null) {
            piedDePage.setBackground(new Color(250, 251, 252));
            piedDePage.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)
            ));
            card.add(piedDePage, BorderLayout.SOUTH);
        }
        return card;
    }

    /**
     * Crée un label de champ obligatoire SANS utiliser de balises HTML (évite le bug Swing High-DPI qui coupe le haut du texte).
     */
    public static JLabel creerLabelObligatoire(String texte) {
        String clean = texte.endsWith(":") ? texte.substring(0, texte.length() - 1).trim() : texte;
        JLabel lbl = new JLabel(clean) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int x = fm.stringWidth(getText()) + 5;
                int y = ((getHeight() - fm.getHeight()) / 2) + fm.getAscent();
                g2.setColor(DANGER);
                g2.drawString("*", x, y);
                g2.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width + 28, Math.max(d.height + 2, 20));
            }

            @Override
            public Dimension getMinimumSize() {
                return getPreferredSize();
            }

            @Override
            public Dimension getMaximumSize() {
                Dimension d = getPreferredSize();
                return new Dimension(Math.max(d.width, 372), d.height);
            }
        };
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lbl.setForeground(new Color(51, 65, 85));
        return lbl;
    }

    public static JLabel creerLabelChamp(String texte) {
        String clean = texte.endsWith(":") ? texte.substring(0, texte.length() - 1).trim() : texte;
        JLabel lbl = new JLabel(clean) {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width + 12, Math.max(d.height + 2, 20));
            }
        };
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lbl.setForeground(new Color(71, 85, 105));
        return lbl;
    }

    public static Border bordureChampNormal() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(INPUT_BORDER, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        );
    }

    public static Border bordureChampErreur() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DANGER, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        );
    }

    /**
     * Applique un style de table éditorial avec pastilles de statut dessinées en Java2D.
     */
    public static void styliserTable(JTable table) {
        table.setFont(FONT_REGULAR);
        table.setRowHeight(36);
        table.setSelectionBackground(new Color(239, 246, 255));
        table.setSelectionForeground(TEXT_DARK);
        table.setGridColor(new Color(241, 245, 249));
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 12));
        header.setBackground(new Color(248, 250, 252));
        header.setForeground(new Color(71, 85, 105));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR));
        header.setPreferredSize(new Dimension(header.getWidth(), 36));
        header.setReorderingAllowed(false);

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            private boolean isBadgeCol = false;
            private Color badgeBg = SUBTLE_BG;
            private Color badgeFg = TEXT_DARK;

            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                lbl.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                String txt = value != null ? value.toString() : "";

                if (!isSelected) {
                    lbl.setBackground(Color.WHITE);
                    lbl.setForeground(TEXT_DARK);
                }

                String colName = tbl.getColumnName(column).toLowerCase();
                isBadgeCol = colName.contains("statut");

                if (isBadgeCol) {
                    lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    if (txt.contains("Payée") || txt.contains("Confirmé") || txt.contains("Terminé") || txt.contains("Actif")) {
                        badgeBg = new Color(236, 253, 245);
                        badgeFg = new Color(4, 120, 87);
                    } else if (txt.contains("Partiellement") || txt.contains("Planifié") || txt.contains("En cours")) {
                        badgeBg = new Color(255, 251, 235);
                        badgeFg = new Color(180, 83, 9);
                    } else {
                        badgeBg = new Color(254, 242, 242);
                        badgeFg = new Color(185, 28, 28);
                    }
                    lbl.setForeground(badgeFg);
                } else {
                    lbl.setFont(FONT_REGULAR);
                }
                return lbl;
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (!isBadgeCol) {
                    super.paintComponent(g);
                    return;
                }
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRect(0, 0, getWidth(), getHeight());

                FontMetrics fm = g2.getFontMetrics(getFont());
                String text = getText();
                int pillW = fm.stringWidth(text) + 18;
                int pillH = 22;
                int x = 10;
                int y = (getHeight() - pillH) / 2;

                g2.setColor(badgeBg);
                g2.fill(new RoundRectangle2D.Float(x, y, pillW, pillH, 11, 11));
                g2.setColor(badgeFg);
                g2.setFont(getFont());
                g2.drawString(text, x + 9, y + ((pillH - fm.getHeight()) / 2) + fm.getAscent());
                g2.dispose();
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);
    }

    public static JPanel creerCarteKpi(String titre, JLabel valeurLabel, String sousTitre, Color couleurIndicateur) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR, 1),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)
        ));

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);
        JLabel lblTitre = new JLabel(titre);
        lblTitre.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblTitre.setForeground(TEXT_MUTED);
        topRow.add(lblTitre, BorderLayout.WEST);

        JPanel dot = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(couleurIndicateur);
                g2.fillOval(0, 2, 8, 8);
                g2.dispose();
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(10, 12));
        topRow.add(dot, BorderLayout.EAST);

        valeurLabel.setFont(new Font("Segoe UI", Font.BOLD, 23));
        valeurLabel.setForeground(TEXT_DARK);

        JLabel lblSous = new JLabel(sousTitre);
        lblSous.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblSous.setForeground(TEXT_MUTED);

        card.add(topRow, BorderLayout.NORTH);
        card.add(valeurLabel, BorderLayout.CENTER);
        card.add(lblSous, BorderLayout.SOUTH);
        return card;
    }

    public static void appliquerPlaceholder(JTextField champ, String placeholder) {
        champ.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
    }
}
