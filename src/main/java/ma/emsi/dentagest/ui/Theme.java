package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.io.File;
import java.io.InputStream;

/**
 * Système de design centralisé ("Clinical Editorial" / UNSLOP) pour DentaGest.
 * Définit la palette chromatique, l'échelle typographique stricte à 3 paliers
 * (Instrument Serif + Plus Jakarta Sans) et les constantes d'espacement réutilisables.
 */
public final class Theme {

    // =========================================================================
    // 1. PALETTE CHROMATIQUE ÉDITORIALE
    // =========================================================================
    public static final Color PRIMARY = new Color(29, 91, 78);            // #1D5B4E
    public static final Color PRIMARY_HOVER = new Color(23, 75, 64);      // #174B40
    public static final Color PRIMARY_PRESSED = new Color(16, 55, 47);    // #10372F
    public static final Color PRIMARY_DARK = new Color(15, 35, 30);       // #0F231E
    public static final Color ACCENT = new Color(199, 139, 89);           // #C78B59
    public static final Color SUCCESS = new Color(47, 125, 104);          // #2F7D68
    public static final Color WARNING = new Color(196, 139, 55);          // #C48B37
    public static final Color DANGER = new Color(179, 74, 74);            // #B34A4A
    public static final Color DANGER_BG = new Color(254, 242, 242);       // #FEF2F2
    public static final Color DANGER_HOVER = new Color(254, 226, 226);    // #FEE2E2
    public static final Color DANGER_BORDER = new Color(252, 165, 165);   // #FCA5A5

    public static final Color BG_LIGHT = new Color(246, 247, 243);        // #F6F7F3
    public static final Color CARD_BG = Color.WHITE;                      // #FFFFFF
    public static final Color CARD_FOOTER_BG = new Color(250, 251, 249);  // #FAFBF9
    public static final Color SUBTLE_BG = new Color(238, 242, 235);       // #EEF2EB
    public static final Color SUBTLE_HOVER = new Color(228, 234, 224);    // #E4EAE0
    public static final Color ROW_SELECTION_BG = new Color(232, 240, 235);// #E8F0EB
    public static final Color TABLE_GRID = new Color(241, 244, 239);      // #F1F4EF

    public static final Color TEXT_DARK = new Color(24, 43, 38);          // #182B26
    public static final Color TEXT_SECONDARY = new Color(55, 72, 66);     // #374842
    public static final Color TEXT_MUTED = new Color(101, 119, 112);      // #657770
    public static final Color BORDER_COLOR = new Color(220, 226, 218);    // #DCE2DA
    public static final Color INPUT_BORDER = new Color(196, 205, 197);    // #C4CDC5

    // Scrims éditoriaux (photo plein cadre Login)
    public static final Color SCRIM_BOTTOM = new Color(15, 35, 30, 184);  // rgba(15, 35, 30, 0.72)
    public static final Color SCRIM_TOP = new Color(15, 35, 30, 112);     // rgba(15, 35, 30, 0.44)
    public static final Color SCRIM_TRANSPARENT = new Color(15, 35, 30, 0);

    // Pastilles de statut (StatusBadgeRenderer)
    public static final Color BADGE_SUCCESS_BG = new Color(233, 247, 240);
    public static final Color BADGE_SUCCESS_FG = new Color(21, 108, 82);
    public static final Color BADGE_WARNING_BG = new Color(254, 246, 231);
    public static final Color BADGE_WARNING_FG = new Color(161, 92, 18);
    public static final Color BADGE_DANGER_BG = new Color(253, 238, 238);
    public static final Color BADGE_DANGER_FG = new Color(168, 42, 42);
    public static final Color BADGE_NEUTRAL_BG = new Color(238, 242, 235);
    public static final Color BADGE_NEUTRAL_FG = new Color(68, 84, 78);

    // =========================================================================
    // 2. CONSTANTES D'ESPACEMENT ET DE RAYONS
    // =========================================================================
    public static final int SPACE_XS = 4;
    public static final int SPACE_SM = 8;
    public static final int SPACE_MD = 12;
    public static final int SPACE_LG = 16;
    public static final int SPACE_XL = 20;
    public static final int SPACE_2XL = 24;
    public static final int SPACE_3XL = 32;

    public static final int RADIUS_SM = 6;
    public static final int RADIUS_MD = 8;
    public static final int RADIUS_LG = 10;

    // =========================================================================
    // 3. ÉCHELLE TYPOGRAPHIQUE STRICTE À 3 PALIERS (UNSLOP RULE 3 & 4)
    //    - Palier 1 (Display / Large) : 28px – 34px
    //    - Palier 2 (UI / Medium)     : 13px – 14px
    //    - Palier 3 (Meta / Small)    : 11px – 12px
    // =========================================================================
    private static final Font BASE_DISPLAY = loadAndRegisterFont(
            "InstrumentSerif-Regular.ttf", "Georgia", Font.PLAIN);
    private static final Font BASE_SANS_REGULAR = loadAndRegisterFont(
            "PlusJakartaSans-Regular.ttf", "Segoe UI", Font.PLAIN);
    private static final Font BASE_SANS_MEDIUM = loadAndRegisterFont(
            "PlusJakartaSans-Medium.ttf", "Segoe UI", Font.PLAIN);
    private static final Font BASE_SANS_SEMIBOLD = loadAndRegisterFont(
            "PlusJakartaSans-SemiBold.ttf", "Segoe UI", Font.BOLD);
    private static final Font BASE_SANS_BOLD = loadAndRegisterFont(
            "PlusJakartaSans-Bold.ttf", "Segoe UI", Font.BOLD);

    // Palier 1 : Large / Display (28px – 34px)
    public static final Font FONT_DISPLAY_XL = BASE_DISPLAY.deriveFont(32f);
    public static final Font FONT_DISPLAY = BASE_DISPLAY.deriveFont(29f);
    public static final Font FONT_KPI_VALUE = BASE_SANS_BOLD.deriveFont(28f);

    // Palier 2 : Medium / UI, Formulaires, Tableaux, Boutons (13px – 14px)
    public static final Font FONT_CARD_TITLE = BASE_SANS_SEMIBOLD.deriveFont(14f);
    public static final Font FONT_UI_SEMIBOLD = BASE_SANS_SEMIBOLD.deriveFont(13f);
    public static final Font FONT_UI_MEDIUM = BASE_SANS_MEDIUM.deriveFont(13f);
    public static final Font FONT_UI_REGULAR = BASE_SANS_REGULAR.deriveFont(13f);

    // Palier 3 : Small / Meta, Dates, Ticks, Badges, Statut (11px – 12px)
    public static final Font FONT_META_SEMIBOLD = BASE_SANS_SEMIBOLD.deriveFont(12f);
    public static final Font FONT_META = BASE_SANS_REGULAR.deriveFont(12f);
    public static final Font FONT_SMALL_MEDIUM = BASE_SANS_MEDIUM.deriveFont(11f);
    public static final Font FONT_SMALL = BASE_SANS_REGULAR.deriveFont(11f);

    private Theme() {
    }

    private static Font loadAndRegisterFont(String fileName, String fallbackFamily, int fallbackStyle) {
        String[] classpathCandidates = {
                "/fonts/" + fileName,
                "/resources/fonts/" + fileName
        };
        for (String path : classpathCandidates) {
            try (InputStream is = Theme.class.getResourceAsStream(path)) {
                if (is != null) {
                    Font font = Font.createFont(Font.TRUETYPE_FONT, is);
                    GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
                    return font;
                }
            } catch (Exception ignored) {
            }
        }
        File localFile = new File("src/main/resources/fonts/" + fileName);
        if (localFile.isFile()) {
            try {
                Font font = Font.createFont(Font.TRUETYPE_FONT, localFile);
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
                return font;
            } catch (Exception ignored) {
            }
        }
        return new Font(fallbackFamily, fallbackStyle, 13);
    }

    /**
     * Active systématiquement le lissage géométrique et sous-pixel LCD sur tout contexte Java2D.
     */
    public static void enableAntialiasing(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
    }

    /**
     * Initialise FlatLaf avec la police éditoriale Plus Jakarta Sans et les réglages UI globaux.
     */
    public static void initLookAndFeel() {
        try {
            FlatLightLaf.setup();
            UIManager.put("defaultFont", FONT_UI_REGULAR);
            UIManager.put("Button.arc", RADIUS_MD);
            UIManager.put("Component.arc", RADIUS_MD);
            UIManager.put("TextComponent.arc", RADIUS_MD);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.innerFocusWidth", 0);
            UIManager.put("Component.focusColor", PRIMARY);
            UIManager.put("Component.borderColor", INPUT_BORDER);
            UIManager.put("TextField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("PasswordField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("Button.margin", new Insets(7, 14, 7, 14));
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
            UIManager.put("SplitPane.Divider.style", "plain");
            UIManager.put("SplitPaneDivider.gripDotCount", 0);
            UIManager.put("TabbedPane.tabHeight", 36);
            UIManager.put("TabbedPane.font", FONT_UI_SEMIBOLD);
            UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
            UIManager.put("OptionPane.yesButtonText", "Oui");
            UIManager.put("OptionPane.noButtonText", "Non");
            UIManager.put("OptionPane.cancelButtonText", "Annuler");
            UIManager.put("OptionPane.okButtonText", "OK");
        } catch (Exception ignored) {
        }
    }

    public static Border createPageBorder() {
        return BorderFactory.createEmptyBorder(SPACE_LG, SPACE_2XL, SPACE_LG, SPACE_2XL);
    }

    public static Border normalFieldBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(INPUT_BORDER, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        );
    }

    public static Border errorFieldBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DANGER, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        );
    }

    /**
     * Crée un libellé de formulaire épuré sans astérisque rouge parasite (UNSLOP Rule 1).
     */
    public static JLabel createFormLabel(String text) {
        String clean = text != null && text.endsWith(":")
                ? text.substring(0, text.length() - 1).trim()
                : (text != null ? text : "");
        JLabel lbl = new JLabel(clean) {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width + 8, Math.max(d.height + 2, 20));
            }
        };
        lbl.setFont(FONT_UI_MEDIUM);
        lbl.setForeground(TEXT_SECONDARY);
        return lbl;
    }

    /**
     * Crée une carte de section éditoriale épurée (sans sous-titre redondant si null/vide).
     */
    public static JPanel createSectionCard(String title, String subtitle,
                                           JComponent content, JComponent footer) {
        return createSectionCard(title, subtitle, null, content, footer);
    }

    public static JPanel createSectionCard(String title, String subtitle, JComponent headerAction,
                                           JComponent content, JComponent footer) {
        JPanel card = new JPanel(new BorderLayout(0, 0));
        card.setBackground(CARD_BG);
        card.setBorder(BorderFactory.createLineBorder(BORDER_COLOR, 1));

        if (title != null && !title.isBlank()) {
            JPanel header = new JPanel(new BorderLayout(SPACE_SM, 2));
            header.setBackground(CARD_BG);
            header.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR),
                    BorderFactory.createEmptyBorder(10, 16, 10, 16)
            ));

            JPanel textStack = new JPanel(new BorderLayout(0, 2));
            textStack.setOpaque(false);

            JLabel lblTitle = new JLabel(title);
            lblTitle.setFont(FONT_CARD_TITLE);
            lblTitle.setForeground(TEXT_DARK);
            textStack.add(lblTitle, BorderLayout.NORTH);

            if (subtitle != null && !subtitle.isBlank()) {
                JLabel lblSub = new JLabel(subtitle);
                lblSub.setFont(FONT_SMALL);
                lblSub.setForeground(TEXT_MUTED);
                textStack.add(lblSub, BorderLayout.SOUTH);
            }

            header.add(textStack, BorderLayout.CENTER);
            if (headerAction != null) {
                header.add(headerAction, BorderLayout.EAST);
            }
            card.add(header, BorderLayout.NORTH);
        }

        JPanel bodyWrapper = new JPanel(new BorderLayout());
        bodyWrapper.setBackground(CARD_BG);
        bodyWrapper.add(content, BorderLayout.CENTER);
        card.add(bodyWrapper, BorderLayout.CENTER);

        if (footer != null) {
            footer.setBackground(CARD_FOOTER_BG);
            footer.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR),
                    BorderFactory.createEmptyBorder(9, 14, 9, 14)
            ));
            card.add(footer, BorderLayout.SOUTH);
        }
        return card;
    }

    /**
     * Crée une carte KPI compacte sans pastille décorative superflue (sauf état d'alerte réel).
     */
    public static JPanel createKpiCard(String title, JLabel valueLabel, String metaHint) {
        return createKpiCard(title, valueLabel, metaHint, null);
    }

    public static JPanel createKpiCard(String title, JLabel valueLabel, String metaHint, JComponent alertDot) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR, 1),
                BorderFactory.createEmptyBorder(11, 16, 11, 16)
        ));

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);
        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(FONT_SMALL_MEDIUM);
        lblTitle.setForeground(TEXT_MUTED);
        topRow.add(lblTitle, BorderLayout.WEST);

        if (alertDot != null) {
            topRow.add(alertDot, BorderLayout.EAST);
        }

        valueLabel.setFont(FONT_KPI_VALUE);
        valueLabel.setForeground(TEXT_DARK);

        card.add(topRow, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);

        if (metaHint != null && !metaHint.isBlank()) {
            JLabel lblMeta = new JLabel(metaHint);
            lblMeta.setFont(FONT_SMALL);
            lblMeta.setForeground(TEXT_MUTED);
            card.add(lblMeta, BorderLayout.SOUTH);
        }
        return card;
    }

    /**
     * Applique le style éditorial aux tableaux Swing avec {@link StatusBadgeRenderer} sur les colonnes de statut.
     */
    public static void styleTable(JTable table) {
        table.setFont(FONT_UI_REGULAR);
        table.setRowHeight(36);
        table.setSelectionBackground(ROW_SELECTION_BG);
        table.setSelectionForeground(TEXT_DARK);
        table.setGridColor(TABLE_GRID);
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_META_SEMIBOLD);
        header.setBackground(BG_LIGHT);
        header.setForeground(TEXT_SECONDARY);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR));
        header.setPreferredSize(new Dimension(header.getWidth(), 34));
        header.setReorderingAllowed(false);

        DefaultTableCellRenderer baseRenderer = new StatusBadgeRenderer();
        table.setDefaultRenderer(Object.class, baseRenderer);
    }

    public static void applyPlaceholder(JTextField field, String placeholder) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
    }
}
