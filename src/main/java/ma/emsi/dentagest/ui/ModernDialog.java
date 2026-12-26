package ma.emsi.dentagest.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * Boîte de dialogue modale spacieuse et confortable :
 * - En-tête épuré avec titre et sous-titre
 * - Bannière d'erreur en ligne
 * - Contenu défilable sans écrasement vertical des champs
 * - Pied de page structuré (Annuler / Action principale) + touche Échap.
 */
public class ModernDialog extends JDialog {

    private final RoundedPanel errorBanner;
    private final JLabel lblError = new JLabel();
    private final ScrollableBodyPanel bodyContainer = new ScrollableBodyPanel();
    private final JPanel footerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));

    public ModernDialog(Component owner, String title, String subtitle, int width, int height) {
        super(SwingUtilities.getWindowAncestor(owner), title, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(true);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Color.WHITE);

        // Header
        JPanel header = new JPanel(new BorderLayout(8, 4));
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(18, 24, 15, 24)
        ));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_SECTION_TITLE.deriveFont(17f));
        lblTitle.setForeground(Theme.TEXT_DARK);
        header.add(lblTitle, BorderLayout.NORTH);

        if (subtitle != null && !subtitle.isBlank()) {
            JLabel lblSub = new JLabel(subtitle);
            lblSub.setFont(Theme.FONT_META);
            lblSub.setForeground(Theme.TEXT_MUTED);
            header.add(lblSub, BorderLayout.SOUTH);
        }

        // Error banner (hidden by default)
        errorBanner = new RoundedPanel(new BorderLayout(8, 0), Theme.RADIUS_MD, Theme.DANGER_BG, Theme.DANGER_BORDER);
        errorBanner.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        lblError.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 15, Theme.DANGER));
        lblError.setIconTextGap(8);
        lblError.setFont(Theme.FONT_META_SEMIBOLD);
        lblError.setForeground(Theme.DANGER);
        errorBanner.add(lblError, BorderLayout.CENTER);
        errorBanner.setVisible(false);

        JPanel centerStack = new JPanel(new BorderLayout(0, 12));
        centerStack.setBackground(Color.WHITE);
        centerStack.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        centerStack.add(errorBanner, BorderLayout.NORTH);

        JScrollPane bodyScroll = Theme.createScrollPane(bodyContainer);
        bodyScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        centerStack.add(bodyScroll, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.CARD_FOOTER_BG);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(13, 24, 13, 24)
        ));
        footerActions.setOpaque(false);
        footer.add(footerActions, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);
        root.add(centerStack, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(width, usable.width - 40), Math.min(height, usable.height - 40));
        setMinimumSize(new Dimension(Math.min(width, 480), Math.min(height, 340)));
        setLocationRelativeTo(owner);

        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );
    }

    public void setBody(JComponent content) {
        bodyContainer.removeAll();
        bodyContainer.add(content, BorderLayout.CENTER);
        bodyContainer.revalidate();
        bodyContainer.repaint();
    }

    public void addFooterButton(JButton button) {
        footerActions.add(button);
    }

    public void showError(String message) {
        lblError.setText("<html>" + message + "</html>");
        errorBanner.setVisible(true);
        revalidate();
        repaint();
    }

    public void clearError() {
        errorBanner.setVisible(false);
        lblError.setText("");
        revalidate();
        repaint();
    }

    private static final class ScrollableBodyPanel extends JPanel implements Scrollable {
        ScrollableBodyPanel() {
            super(new BorderLayout());
            setBackground(Color.WHITE);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 60;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
