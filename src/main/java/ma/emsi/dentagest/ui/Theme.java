package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Système de design moderne "Clinical Slate & Deep Teal" pour DentaGest.
 * Typographie unifiée Plus Jakarta Sans, surfaces arrondies anti-crénelées,
 * hiérarchie respirante et helpers réutilisables.
 */
public final class Theme {

    // =========================================================================
    // 1. PALETTE CHROMATIQUE — NORDIC DENTAL TEAL & MIDNIGHT SLATE (60-30-10)
    // =========================================================================
    public static final Color PRIMARY = new Color(13, 110, 110);          // #0D6E6E (AAA contrast)
    public static final Color PRIMARY_HOVER = new Color(10, 86, 86);      // #0A5656
    public static final Color PRIMARY_PRESSED = new Color(7, 62, 62);     // #073E3E
    public static final Color PRIMARY_DARK = new Color(9, 32, 34);        // #092022
    public static final Color PRIMARY_SOFT = new Color(230, 244, 243);    // #E6F4F3
    public static final Color PRIMARY_TINT = new Color(178, 223, 221);    // #B2DFDD

    public static final Color ACCENT = new Color(2, 132, 199);            // #0284C7 (Clinical Sky)
    public static final Color SUCCESS = new Color(5, 136, 94);            // #05885E
    public static final Color WARNING = new Color(202, 112, 8);           // #CA7008
    public static final Color DANGER = new Color(205, 34, 46);            // #CD222E
    public static final Color DANGER_BG = new Color(254, 242, 242);       // #FEF2F2
    public static final Color DANGER_HOVER = new Color(254, 226, 226);    // #FEE2E2
    public static final Color DANGER_BORDER = new Color(248, 178, 180);   // #F8B2B4

    // 60% Canvas (noticeable figure-ground separation from crisp white cards)
    public static final Color BG_LIGHT = new Color(241, 245, 249);        // #F1F5F9
    public static final Color CARD_BG = Color.WHITE;                      // #FFFFFF (30%)
    public static final Color CARD_FOOTER_BG = new Color(248, 250, 252);  // #F8FAFC
    public static final Color SUBTLE_BG = new Color(234, 240, 246);       // #EAF0F6
    public static final Color SUBTLE_HOVER = new Color(221, 229, 238);    // #DDE5EE
    public static final Color ROW_HOVER_BG = new Color(245, 249, 252);    // #F5F9FC
    public static final Color ROW_SELECTION_BG = new Color(230, 244, 243);// #E6F4F3
    public static final Color TABLE_GRID = new Color(232, 238, 244);      // #E8EEF4

    public static final Color TEXT_DARK = new Color(15, 23, 42);          // #0F172A
    public static final Color TEXT_SECONDARY = new Color(51, 65, 85);     // #334155
    public static final Color TEXT_MUTED = new Color(100, 116, 139);      // #64748B
    public static final Color BORDER_COLOR = new Color(222, 229, 237);    // #DEE5ED
    public static final Color INPUT_BORDER = new Color(196, 208, 222);    // #C4D0DE

    // Pastilles de statut sémantiques (contraste WCAG AA+)
    public static final Color BADGE_SUCCESS_BG = new Color(229, 248, 241);
    public static final Color BADGE_SUCCESS_FG = new Color(4, 108, 78);
    public static final Color BADGE_WARNING_BG = new Color(254, 244, 222);
    public static final Color BADGE_WARNING_FG = new Color(161, 80, 7);
    public static final Color BADGE_DANGER_BG = new Color(254, 235, 236);
    public static final Color BADGE_DANGER_FG = new Color(171, 24, 34);
    public static final Color BADGE_NEUTRAL_BG = new Color(236, 241, 246);
    public static final Color BADGE_NEUTRAL_FG = new Color(51, 65, 85);

    // =========================================================================
    // 2. ESPACEMENTS ET RAYONS
    // =========================================================================
    public static final int SPACE_XS = 4;
    public static final int SPACE_SM = 8;
    public static final int SPACE_MD = 12;
    public static final int SPACE_LG = 16;
    public static final int SPACE_XL = 20;
    public static final int SPACE_2XL = 24;
    public static final int SPACE_3XL = 32;

    public static final int RADIUS_SM = 7;
    public static final int RADIUS_MD = 10;
    public static final int RADIUS_LG = 14;

    // =========================================================================
    // 3. TYPOGRAPHIE UNIFIÉE PLUS JAKARTA SANS
    // =========================================================================
    private static final Font BASE_SANS_REGULAR = loadAndRegisterFont(
            "PlusJakartaSans-Regular.ttf", "Segoe UI", Font.PLAIN);
    private static final Font BASE_SANS_MEDIUM = loadAndRegisterFont(
            "PlusJakartaSans-Medium.ttf", "Segoe UI", Font.PLAIN);
    private static final Font BASE_SANS_SEMIBOLD = loadAndRegisterFont(
            "PlusJakartaSans-SemiBold.ttf", "Segoe UI", Font.BOLD);
    private static final Font BASE_SANS_BOLD = loadAndRegisterFont(
            "PlusJakartaSans-Bold.ttf", "Segoe UI", Font.BOLD);

    public static final Font FONT_DISPLAY_XL = BASE_SANS_BOLD.deriveFont(26f);
    public static final Font FONT_DISPLAY = BASE_SANS_BOLD.deriveFont(21f);
    public static final Font FONT_KPI_VALUE = BASE_SANS_BOLD.deriveFont(24f);
    public static final Font FONT_SECTION_TITLE = BASE_SANS_SEMIBOLD.deriveFont(14.5f);
    public static final Font FONT_CARD_TITLE = FONT_SECTION_TITLE;

    public static final Font FONT_UI_SEMIBOLD = BASE_SANS_SEMIBOLD.deriveFont(13f);
    public static final Font FONT_UI_MEDIUM = BASE_SANS_MEDIUM.deriveFont(13f);
    public static final Font FONT_UI_REGULAR = BASE_SANS_REGULAR.deriveFont(13f);

    public static final Font FONT_META_SEMIBOLD = BASE_SANS_SEMIBOLD.deriveFont(12f);
    public static final Font FONT_META = BASE_SANS_REGULAR.deriveFont(12f);
    public static final Font FONT_SMALL_MEDIUM = BASE_SANS_MEDIUM.deriveFont(11.5f);
    public static final Font FONT_SMALL = BASE_SANS_REGULAR.deriveFont(11.5f);
    public static final Font FONT_TABLE_HEADER = BASE_SANS_SEMIBOLD.deriveFont(11.5f);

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

    public static void enableAntialiasing(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
    }

    public static void initLookAndFeel() {
        try {
            FlatLightLaf.setup();
            UIManager.put("defaultFont", FONT_UI_REGULAR);
            UIManager.put("Button.arc", RADIUS_MD);
            UIManager.put("Component.arc", RADIUS_MD);
            UIManager.put("TextComponent.arc", RADIUS_MD);
            UIManager.put("ComboBox.arc", RADIUS_MD);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 9);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("ScrollBar.track", Color.WHITE);
            UIManager.put("ScrollBar.thumb", new Color(203, 213, 225));
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.innerFocusWidth", 0);
            UIManager.put("Component.focusColor", PRIMARY);
            UIManager.put("Component.borderColor", INPUT_BORDER);
            UIManager.put("ComboBox.background", Color.WHITE);
            UIManager.put("ComboBox.padding", new Insets(5, 8, 5, 8));
            UIManager.put("TextField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("PasswordField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("Spinner.padding", new Insets(5, 8, 5, 8));
            UIManager.put("Button.margin", new Insets(7, 14, 7, 14));
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
            UIManager.put("OptionPane.yesButtonText", "Oui");
            UIManager.put("OptionPane.noButtonText", "Non");
            UIManager.put("OptionPane.cancelButtonText", "Annuler");
            UIManager.put("OptionPane.okButtonText", "OK");
        } catch (Exception ignored) {
        }
    }

    public static Border createPageBorder() {
        return BorderFactory.createEmptyBorder(SPACE_XL, 28, SPACE_XL, 28);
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

    public static JLabel createFormLabel(String text) {
        String clean = text != null && text.endsWith(":")
                ? text.substring(0, text.length() - 1).trim()
                : (text != null ? text : "");
        JLabel lbl = new JLabel(clean);
        lbl.setFont(FONT_META_SEMIBOLD);
        lbl.setForeground(TEXT_SECONDARY);
        return lbl;
    }

    public static JScrollPane createScrollPane(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Color.WHITE);
        sp.setBackground(Color.WHITE);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getHorizontalScrollBar().setUnitIncrement(16);
        return sp;
    }

    public static JTextArea createTextArea(int rows, int cols) {
        JTextArea area = new JTextArea(rows, cols);
        area.setFont(FONT_UI_REGULAR);
        area.setForeground(TEXT_DARK);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        return area;
    }

    public static JScrollPane wrapTextArea(JTextArea area) {
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createLineBorder(INPUT_BORDER, 1, true));
        sp.getViewport().setBackground(Color.WHITE);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        int h = Math.max(76, area.getRows() * 22 + 22);
        sp.setPreferredSize(new Dimension(260, h));
        sp.setMinimumSize(new Dimension(160, Math.max(68, h - 8)));
        return sp;
    }

    public static ListCellRenderer<Object> createRdvComboRenderer() {
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                if (value == null) {
                    lbl.setText("Aucun rendez-vous lié");
                    if (!isSelected) lbl.setForeground(TEXT_MUTED);
                } else if (value instanceof ma.emsi.dentagest.model.RendezVous r) {
                    String dt = r.getDateHeureDebut() != null ? r.getDateHeureDebut().format(fmt) : "";
                    String pat = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
                    lbl.setText(dt + " · " + pat + " — " + r.getMotif());
                }
                return lbl;
            }
        };
    }

    public static ListCellRenderer<Object> createPatientComboRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                if (value instanceof ma.emsi.dentagest.model.Patient p) {
                    lbl.setText(p.getNomComplet() + "  (" + p.getNumeroDossier() + ")");
                }
                return lbl;
            }
        };
    }

    public static ListCellRenderer<Object> createDentisteComboRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                if (value instanceof ma.emsi.dentagest.model.Dentiste d) {
                    lbl.setText("Dr. " + d.getNomComplet());
                }
                return lbl;
            }
        };
    }

    public static ListCellRenderer<Object> createActeComboRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                if (value instanceof ma.emsi.dentagest.model.Acte a) {
                    lbl.setText(a.getCode() + " · " + a.getLibelle() + " (" + a.getTarifBase() + " MAD)");
                }
                return lbl;
            }
        };
    }

    /**
     * Crée une carte moderne arrondie (RoundedPanel) avec en-tête épuré et pied de page optionnel.
     */
    public static RoundedPanel createSectionCard(String title, String subtitle,
                                                 JComponent content, JComponent footer) {
        return createSectionCard(title, subtitle, null, content, footer);
    }

    public static RoundedPanel createSectionCard(String title, String subtitle, JComponent headerAction,
                                                 JComponent content, JComponent footer) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 0), RADIUS_LG, CARD_BG, BORDER_COLOR);

        if (title != null && !title.isBlank()) {
            JPanel header = new JPanel(new BorderLayout(SPACE_SM, 2));
            header.setOpaque(false);
            header.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR),
                    BorderFactory.createEmptyBorder(13, 18, 12, 18)
            ));

            JPanel textStack = new JPanel(new BorderLayout(0, 2));
            textStack.setOpaque(false);

            JLabel lblTitle = new JLabel(title);
            lblTitle.setFont(FONT_SECTION_TITLE);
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
        bodyWrapper.setOpaque(false);
        bodyWrapper.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        bodyWrapper.add(content, BorderLayout.CENTER);
        card.add(bodyWrapper, BorderLayout.CENTER);

        if (footer != null) {
            footer.setOpaque(false);
            footer.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR),
                    BorderFactory.createEmptyBorder(10, 16, 10, 16)
            ));
            card.add(footer, BorderLayout.SOUTH);
        }
        return card;
    }

    /**
     * Crée une carte KPI sobre et structurée (sans vignette icône décorative superflue).
     */
    public static RoundedPanel createKpiCard(String title, JLabel valueLabel, JLabel metaLabel,
                                             VectorIcons.Type iconType, Color accentColor) {
        Color accent = accentColor != null ? accentColor : PRIMARY;
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 8), RADIUS_LG, CARD_BG, BORDER_COLOR);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 185)),
                BorderFactory.createEmptyBorder(15, 20, 16, 20)
        ));

        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);
        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(FONT_META_SEMIBOLD);
        lblTitle.setForeground(TEXT_MUTED);
        topRow.add(lblTitle, BorderLayout.CENTER);

        if (iconType != null) {
            JLabel iconPill = new JLabel(VectorIcons.of(iconType, 16, accent));
            iconPill.setPreferredSize(new Dimension(28, 28));
            iconPill.setHorizontalAlignment(SwingConstants.CENTER);
            RoundedPanel iconBg = new RoundedPanel(new BorderLayout(), 8,
                    new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 22), null);
            iconBg.add(iconPill, BorderLayout.CENTER);
            topRow.add(iconBg, BorderLayout.EAST);
        }

        valueLabel.setFont(FONT_KPI_VALUE.deriveFont(25f));
        valueLabel.setForeground(TEXT_DARK);

        card.add(topRow, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);

        if (metaLabel != null) {
            metaLabel.setFont(FONT_SMALL);
            metaLabel.setForeground(TEXT_MUTED);
            card.add(metaLabel, BorderLayout.SOUTH);
        }
        return card;
    }

    public static RoundedPanel createKpiCard(String title, JLabel valueLabel, String metaHint) {
        JLabel meta = metaHint != null && !metaHint.isBlank() ? new JLabel(metaHint) : null;
        return createKpiCard(title, valueLabel, meta, null, null);
    }

    /**
     * Applique le style moderne aux tableaux Swing (hauteur 46px, survol doux, en-tête léger).
     */
    public static void styleTable(JTable table) {
        table.setFont(FONT_UI_REGULAR);
        table.setRowHeight(50);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(ROW_SELECTION_BG);
        table.setSelectionForeground(TEXT_DARK);
        table.setGridColor(TABLE_GRID);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_TABLE_HEADER);
        header.setBackground(BG_LIGHT);
        header.setForeground(TEXT_MUTED);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR));
        header.setPreferredSize(new Dimension(header.getWidth(), 38));
        header.setReorderingAllowed(false);

        DefaultTableCellRenderer headerRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean focus, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, focus, r, c);
                lbl.setBackground(BG_LIGHT);
                lbl.setForeground(TEXT_MUTED);
                lbl.setFont(FONT_TABLE_HEADER);
                String text = val != null ? val.toString() : "";
                String lower = text.toLowerCase();
                if (lower.contains("montant") || lower.contains("total") || lower.contains("payé")
                        || lower.contains("reste") || lower.contains("prix")) {
                    lbl.setHorizontalAlignment(SwingConstants.RIGHT);
                } else {
                    lbl.setHorizontalAlignment(SwingConstants.LEFT);
                }
                lbl.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_COLOR),
                        BorderFactory.createEmptyBorder(0, 14, 0, 14)
                ));
                return lbl;
            }
        };
        header.setDefaultRenderer(headerRenderer);

        table.setDefaultRenderer(Object.class, new StatusBadgeRenderer());

        // Row hover highlight
        MouseAdapter hoverAdapter = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int r = table.rowAtPoint(e.getPoint());
                Integer prev = (Integer) table.getClientProperty("dentagest.hoverRow");
                if (prev == null || prev != r) {
                    table.putClientProperty("dentagest.hoverRow", r);
                    table.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                table.putClientProperty("dentagest.hoverRow", -1);
                table.repaint();
            }
        };
        table.addMouseMotionListener(hoverAdapter);
        table.addMouseListener(hoverAdapter);
    }

    public static void applyPlaceholder(JTextField field, String placeholder) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
    }

    public static void onTextChanged(JTextField field, Runnable callback) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { callback.run(); }
            @Override
            public void removeUpdate(DocumentEvent e) { callback.run(); }
            @Override
            public void changedUpdate(DocumentEvent e) { callback.run(); }
        });
    }

    public static String formatMoney(BigDecimal amount) {
        BigDecimal safe = amount != null ? amount : BigDecimal.ZERO;
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.FRANCE);
        sym.setGroupingSeparator(' ');
        sym.setDecimalSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0.00", sym);
        return df.format(safe) + " MAD";
    }

    public static void openFileInViewer(Component parent, File file) {
        if (file == null || !file.exists()) {
            JOptionPane.showMessageDialog(parent,
                    "Le fichier PDF n'a pas été trouvé sur le disque :\n" + (file != null ? file.getPath() : ""),
                    "Fichier introuvable", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file);
            } else {
                JOptionPane.showMessageDialog(parent,
                        "PDF généré avec succès :\n" + file.getAbsolutePath(),
                        "Document PDF prêt", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent,
                    "Impossible d'ouvrir le lecteur PDF par défaut.\nFichier enregistré dans :\n" + file.getAbsolutePath(),
                    "Ouverture PDF", JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
