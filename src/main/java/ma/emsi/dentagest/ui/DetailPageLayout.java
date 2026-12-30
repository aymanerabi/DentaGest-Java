package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;

/**
 * Mise en page pleine largeur dédiée aux pages de détail (Dossier patient, RDV, Facture, Compte).
 * En-tête horizontal avec bouton « ← Retour », suivi d'un corps structuré en deux colonnes équilibrées.
 */
public final class DetailPageLayout {

    private DetailPageLayout() {
    }

    public static JPanel buildPage(JPanel header, JComponent body) {
        JPanel page = new JPanel(new BorderLayout(0, 16));
        page.setOpaque(false);
        page.add(header, BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);
        return page;
    }

    public static RoundedPanel buildHeader(JComponent avatar,
                                           String title,
                                           String subtitle,
                                           JPanel badges,
                                           JPanel rightActions,
                                           Runnable onBack) {
        RoundedPanel header = new RoundedPanel(new BorderLayout(16, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);

        RoundedButton btnBack = new RoundedButton("← Retour", RoundedButton.Variant.GHOST)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(7, 10);
        btnBack.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        left.add(btnBack);

        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(1, 34));
        sep.setForeground(Theme.BORDER_COLOR);
        left.add(sep);

        if (avatar != null) {
            left.add(avatar);
        }

        JPanel titleStack = new JPanel();
        titleStack.setOpaque(false);
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_SECTION_TITLE.deriveFont(17.5f));
        lblTitle.setForeground(Theme.TEXT_DARK);
        titleRow.add(lblTitle);

        if (badges != null) {
            titleRow.add(badges);
        }
        titleStack.add(titleRow);

        if (subtitle != null && !subtitle.isBlank()) {
            JLabel lblSub = new JLabel(subtitle);
            lblSub.setFont(Theme.FONT_META);
            lblSub.setForeground(Theme.TEXT_MUTED);
            lblSub.setBorder(BorderFactory.createEmptyBorder(2, 8, 0, 0));
            lblSub.setAlignmentX(Component.LEFT_ALIGNMENT);
            titleStack.add(lblSub);
        }

        left.add(titleStack);
        header.add(left, BorderLayout.CENTER);

        if (rightActions != null && rightActions.getComponentCount() > 0) {
            JPanel rightWrap = new JPanel(new GridBagLayout());
            rightWrap.setOpaque(false);
            rightWrap.add(rightActions);
            header.add(rightWrap, BorderLayout.EAST);
        }

        return header;
    }

    public static JPanel buildTwoColumnBody(JComponent leftCard, JComponent rightCard) {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.62;
        gbc.insets = new Insets(0, 0, 0, 16);
        grid.add(leftCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.38;
        gbc.insets = new Insets(0, 0, 0, 0);
        grid.add(rightCard, gbc);

        return grid;
    }

    public static RoundedPanel createInfoCard(String title, String subtitle, JComponent content) {
        return Theme.createSectionCard(title, subtitle, content, null);
    }

    public static JPanel createKeyValueGrid(String[][] pairs) {
        JPanel grid = new JPanel(new GridLayout(0, 2, 18, 14));
        grid.setOpaque(false);
        grid.setBorder(BorderFactory.createEmptyBorder(16, 20, 18, 20));
        for (String[] pair : pairs) {
            grid.add(createFieldTile(pair[0], pair[1]));
        }
        return grid;
    }

    public static JPanel createFieldTile(String label, String value) {
        JPanel tile = new JPanel(new BorderLayout(0, 4));
        tile.setOpaque(false);
        tile.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                BorderFactory.createEmptyBorder(0, 0, 10, 0)
        ));
        JLabel lk = new JLabel(label);
        lk.setFont(Theme.FONT_SMALL_MEDIUM);
        lk.setForeground(Theme.TEXT_MUTED);
        JLabel lv = new JLabel("<html>" + escapeHtml(value != null && !value.isBlank() ? value : "—") + "</html>");
        lv.setFont(Theme.FONT_UI_SEMIBOLD);
        lv.setForeground(Theme.TEXT_DARK);
        tile.add(lk, BorderLayout.NORTH);
        tile.add(lv, BorderLayout.CENTER);
        return tile;
    }

    public static JPanel createBadgeRow(PillBadge... badges) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);
        for (PillBadge b : badges) {
            if (b != null) p.add(b);
        }
        return p;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
