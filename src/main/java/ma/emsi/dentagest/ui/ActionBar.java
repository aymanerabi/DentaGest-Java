package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Barre d'actions toujours visible, placée au-dessus d'un tableau.
 * <p>
 * Les boutons sont affichés en permanence : ils sont grisés tant qu'aucune ligne
 * n'est sélectionnée, puis s'activent dès que l'utilisateur clique sur une ligne.
 * Un texte à gauche indique quoi faire ou rappelle l'élément sélectionné.
 */
public class ActionBar extends JPanel {

    private final JLabel lblSelection = new JLabel();
    private final JPanel buttonsPanel = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
    private final List<RoundedButton> selectionButtons = new ArrayList<>();
    private final String emptyText;
    private boolean hasSelection = false;

    public ActionBar(String emptyText) {
        super(new BorderLayout(0, 2));
        this.emptyText = emptyText;
        setOpaque(true);
        setBackground(Theme.CARD_FOOTER_BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(9, 12, 6, 12)
        ));

        lblSelection.setFont(Theme.FONT_UI_SEMIBOLD);
        lblSelection.setIconTextGap(8);

        buttonsPanel.setOpaque(false);

        lblSelection.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        add(lblSelection, BorderLayout.NORTH);
        add(buttonsPanel, BorderLayout.CENTER);
        setSelection(null);
    }

    /**
     * Ajoute un bouton qui agit sur la ligne sélectionnée (grisé sans sélection).
     */
    public RoundedButton addAction(String label, VectorIcons.Type icon, RoundedButton.Variant variant, Runnable action) {
        RoundedButton btn = new RoundedButton(label, icon, variant)
                .withFont(Theme.FONT_UI_SEMIBOLD)
                .withCompactPadding(7, 13);
        btn.addActionListener(e -> {
            if (hasSelection) action.run();
        });
        btn.setEnabled(hasSelection);
        selectionButtons.add(btn);
        buttonsPanel.add(btn);
        return btn;
    }

    /**
     * Met à jour le texte de sélection et active / grise tous les boutons.
     *
     * @param selectionText description courte de la ligne sélectionnée, ou {@code null} si aucune
     */
    public void setSelection(String selectionText) {
        hasSelection = selectionText != null;
        if (hasSelection) {
            lblSelection.setText("Sélection : " + selectionText);
            lblSelection.setForeground(Theme.PRIMARY);
            lblSelection.setIcon(VectorIcons.of(VectorIcons.Type.CHECK, 14, Theme.PRIMARY));
        } else {
            lblSelection.setText(emptyText);
            lblSelection.setForeground(Theme.TEXT_MUTED);
            lblSelection.setIcon(VectorIcons.of(VectorIcons.Type.ARROW_RIGHT, 14, Theme.TEXT_MUTED));
        }
        for (RoundedButton b : selectionButtons) {
            b.setEnabled(hasSelection);
        }
        revalidate();
        repaint();
    }

    public boolean hasSelection() {
        return hasSelection;
    }

    /**
     * Regroupe la barre d'actions et le contenu (le tableau) dans un même panneau.
     */
    public static JPanel wrap(ActionBar bar, JComponent content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(bar, BorderLayout.NORTH);
        p.add(content, BorderLayout.CENTER);
        return p;
    }

    /**
     * FlowLayout qui passe à la ligne quand les boutons ne tiennent pas sur une seule ligne.
     */
    static class WrapLayout extends FlowLayout {

        private int lastPreferredHeight = -1;

        WrapLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        /**
         * Après chaque placement, si la largeur réelle demande un nombre de lignes différent,
         * on redemande la mise en page au parent pour que la barre prenne la bonne hauteur
         * (sinon les derniers boutons seraient cachés quand le volet de droite s'ouvre).
         */
        @Override
        public void layoutContainer(Container target) {
            super.layoutContainer(target);
            int h = preferredLayoutSize(target).height;
            if (h != lastPreferredHeight) {
                boolean firstPass = lastPreferredHeight < 0;
                lastPreferredHeight = h;
                if (!firstPass || h != target.getHeight()) {
                    SwingUtilities.invokeLater(() -> {
                        Container parent = target.getParent();
                        if (parent instanceof JComponent jc) {
                            jc.revalidate();
                            jc.repaint();
                        }
                    });
                }
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension minimum = layoutSize(target, false);
            minimum.width -= (getHgap() + 1);
            return minimum;
        }

        private Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                Container container = target;
                while (container.getSize().width == 0 && container.getParent() != null) {
                    container = container.getParent();
                }
                int targetWidth = container.getSize().width;
                if (targetWidth == 0) {
                    targetWidth = Integer.MAX_VALUE;
                }

                int hgap = getHgap();
                int vgap = getVgap();
                Insets insets = target.getInsets();
                int horizontalInsetsAndGap = insets.left + insets.right + (hgap * 2);
                int maxWidth = targetWidth - horizontalInsetsAndGap;

                Dimension dim = new Dimension(0, 0);
                int rowWidth = 0;
                int rowHeight = 0;

                for (int i = 0; i < target.getComponentCount(); i++) {
                    Component m = target.getComponent(i);
                    if (!m.isVisible()) continue;
                    Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                    if (rowWidth + d.width > maxWidth) {
                        addRow(dim, rowWidth, rowHeight);
                        rowWidth = 0;
                        rowHeight = 0;
                    }
                    if (rowWidth != 0) {
                        rowWidth += hgap;
                    }
                    rowWidth += d.width;
                    rowHeight = Math.max(rowHeight, d.height);
                }
                addRow(dim, rowWidth, rowHeight);

                dim.width += horizontalInsetsAndGap;
                dim.height += insets.top + insets.bottom + vgap * 2;

                Container scrollPane = SwingUtilities.getAncestorOfClass(JScrollPane.class, target);
                if (scrollPane != null && target.isValid()) {
                    dim.width -= (hgap + 1);
                }
                return dim;
            }
        }

        private void addRow(Dimension dim, int rowWidth, int rowHeight) {
            dim.width = Math.max(dim.width, rowWidth);
            if (dim.height > 0) {
                dim.height += getVgap();
            }
            dim.height += rowHeight;
        }
    }
}
