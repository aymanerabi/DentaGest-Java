package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Barre latérale de navigation partagée de DentaGest.
 * Calcule dynamiquement les initiales de l'avatar utilisateur connecté
 * (ex: {@code AY} pour Ayoub, {@code AD} pour Adam, {@code IB} pour Ibtissam).
 */
public class Sidebar extends JPanel {

    private final List<NavButton> navButtons = new ArrayList<>();
    private final BiConsumer<String, String> onNavigate;

    public Sidebar(AuthentificationService authService,
                   Utilisateur utilisateurConnecte,
                   BiConsumer<String, String> onNavigate,
                   Runnable onLogout) {
        this.onNavigate = onNavigate;

        setLayout(new BorderLayout(0, Theme.SPACE_LG));
        setBackground(Theme.CARD_BG);
        setPreferredSize(new Dimension(236, 0));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(18, 12, 16, 12)
        ));

        add(buildBrandHeader(), BorderLayout.NORTH);
        add(buildNavigationList(authService, utilisateurConnecte), BorderLayout.CENTER);
        add(buildUserFooter(utilisateurConnecte, onLogout), BorderLayout.SOUTH);
    }

    /**
     * Calcule dynamiquement 2 initiales pertinentes à partir du nom/prénom (ou identifiant)
     * de l'utilisateur connecté, qu'il possède un nom composé ou un prénom seul.
     */
    public static String computeInitials(Utilisateur u) {
        if (u == null) {
            return "DG";
        }
        String nom = u.getNom() != null ? u.getNom().trim() : "";
        String prenom = u.getPrenom() != null ? u.getPrenom().trim() : "";

        if (!nom.isEmpty() && !prenom.isEmpty()) {
            return (nom.substring(0, 1) + prenom.substring(0, 1)).toUpperCase();
        }

        String single = !nom.isEmpty() ? nom : prenom;
        if (single.isEmpty() && u.getUsername() != null) {
            single = u.getUsername().trim();
        }
        if (single.isEmpty()) {
            return "DG";
        }

        String[] parts = single.split("[\\s\\-_]+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
        }
        String compact = single.replaceAll("[^\\p{L}\\p{N}]", "");
        if (compact.length() >= 2) {
            return compact.substring(0, 2).toUpperCase();
        }
        return compact.isEmpty() ? "DG" : compact.toUpperCase();
    }

    private JPanel buildBrandHeader() {
        JPanel brandBox = new JPanel(new BorderLayout(10, 0));
        brandBox.setOpaque(false);
        brandBox.setBorder(BorderFactory.createEmptyBorder(0, 6, 12, 6));

        JComponent logoMark = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                g2.setColor(Theme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 2, 30, 30, 8, 8));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(15, 10, 15, 24);
                g2.drawLine(8, 17, 22, 17);
                g2.dispose();
            }
        };
        logoMark.setPreferredSize(new Dimension(30, 34));

        JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 0));
        brandText.setOpaque(false);

        JLabel lblBrand = new JLabel("DentaGest");
        lblBrand.setFont(Theme.FONT_CARD_TITLE);
        lblBrand.setForeground(Theme.TEXT_DARK);

        JLabel lblEdition = new JLabel("Cabinet Dentaire");
        lblEdition.setFont(Theme.FONT_SMALL);
        lblEdition.setForeground(Theme.TEXT_MUTED);

        brandText.add(lblBrand);
        brandText.add(lblEdition);

        brandBox.add(logoMark, BorderLayout.WEST);
        brandBox.add(brandText, BorderLayout.CENTER);
        return brandBox;
    }

    private JPanel buildNavigationList(AuthentificationService authService, Utilisateur utilisateurConnecte) {
        JPanel navList = new JPanel();
        navList.setOpaque(false);
        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));

        addNavItem(navList, "Tableau de bord", VectorIcons.Type.DASHBOARD,
                "DASHBOARD", "Tableau de bord", true);
        addNavItem(navList, "Dossiers patients", VectorIcons.Type.PATIENTS,
                "PATIENTS", "Dossiers patients", false);
        addNavItem(navList, "Agenda & Rendez-vous", VectorIcons.Type.AGENDA,
                "AGENDA", "Agenda & Rendez-vous", false);

        if (authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            addNavItem(navList, "Consultations & PDF", VectorIcons.Type.CONSULTATION,
                    "CONSULTATIONS", "Consultations & Documents PDF", false);
        }

        addNavItem(navList, "Facturation & Caisse", VectorIcons.Type.CAISSE,
                "CAISSE", "Facturation & Caisse", false);

        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            navList.add(Box.createVerticalStrut(12));
            addNavItem(navList, "Comptes & Sécurité", VectorIcons.Type.SHIELD,
                    "ADMIN", "Comptes & Sécurité", false);
        }

        return navList;
    }

    private void addNavItem(JPanel parent, String label, VectorIcons.Type iconType,
                            String cardKey, String pageTitle, boolean activeByDefault) {
        NavButton btn = new NavButton(label, iconType, activeByDefault);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(224, 38));
        btn.addActionListener(e -> {
            navButtons.forEach(b -> b.setActive(false));
            btn.setActive(true);
            if (onNavigate != null) {
                onNavigate.accept(cardKey, pageTitle);
            }
        });
        navButtons.add(btn);
        parent.add(btn);
        parent.add(Box.createVerticalStrut(4));
    }

    private JPanel buildUserFooter(Utilisateur utilisateurConnecte, Runnable onLogout) {
        JPanel bottomBox = new JPanel(new BorderLayout(0, 10));
        bottomBox.setOpaque(false);
        bottomBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 4, 0, 4)
        ));

        JPanel userRow = new JPanel(new BorderLayout(10, 0));
        userRow.setOpaque(false);

        String initials = computeInitials(utilisateurConnecte);
        JComponent avatar = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                int size = Math.min(getWidth(), getHeight());
                g2.setColor(Theme.PRIMARY);
                g2.fill(new Ellipse2D.Float(0, 0, size, size));

                g2.setFont(Theme.FONT_META_SEMIBOLD);
                g2.setColor(Color.WHITE);
                FontMetrics fm = g2.getFontMetrics();
                int tx = (size - fm.stringWidth(initials)) / 2;
                int ty = ((size - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(initials, tx, ty);
                g2.dispose();
            }
        };
        avatar.setPreferredSize(new Dimension(34, 34));

        JPanel userInfo = new JPanel(new GridLayout(2, 1, 0, 1));
        userInfo.setOpaque(false);

        JLabel lblNom = new JLabel(utilisateurConnecte.getNomComplet());
        lblNom.setFont(Theme.FONT_UI_SEMIBOLD);
        lblNom.setForeground(Theme.TEXT_DARK);

        JLabel lblRole = new JLabel(utilisateurConnecte.getRole().getLibelle());
        lblRole.setFont(Theme.FONT_SMALL);
        lblRole.setForeground(Theme.TEXT_MUTED);

        userInfo.add(lblNom);
        userInfo.add(lblRole);

        userRow.add(avatar, BorderLayout.WEST);
        userRow.add(userInfo, BorderLayout.CENTER);
        bottomBox.add(userRow, BorderLayout.NORTH);

        RoundedButton btnLogout = new RoundedButton(
                "Déconnexion",
                VectorIcons.Type.LOGOUT,
                RoundedButton.Variant.SUBTLE
        ).withFont(Theme.FONT_META).withCompactPadding(7, 12);
        btnLogout.addActionListener(e -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });
        bottomBox.add(btnLogout, BorderLayout.SOUTH);

        return bottomBox;
    }

    private static final class NavButton extends JButton {
        private final VectorIcons.Type iconType;
        private boolean active;
        private boolean hovered = false;

        NavButton(String text, VectorIcons.Type iconType, boolean active) {
            super(text);
            this.iconType = iconType;
            this.active = active;
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(11);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            applyVisualState();

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        void setActive(boolean active) {
            this.active = active;
            applyVisualState();
            repaint();
        }

        private void applyVisualState() {
            setFont(active ? Theme.FONT_UI_SEMIBOLD : Theme.FONT_UI_MEDIUM);
            Color fg = active ? Theme.PRIMARY : Theme.TEXT_MUTED;
            setForeground(fg);
            setIcon(VectorIcons.of(iconType, 16, fg));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);

            if (active) {
                g2.setColor(Theme.SUBTLE_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD, Theme.RADIUS_MD));
                g2.setColor(Theme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 9, 3, getHeight() - 18, 3, 3));
            } else if (hovered) {
                g2.setColor(new Color(238, 242, 235, 175));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD, Theme.RADIUS_MD));
            }

            g2.dispose();
            Graphics2D gText = (Graphics2D) g;
            Theme.enableAntialiasing(gText);
            super.paintComponent(gText);
        }
    }
}
