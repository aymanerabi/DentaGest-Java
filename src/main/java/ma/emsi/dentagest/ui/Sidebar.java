package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Barre latérale moderne de navigation pour DentaGest.
 * Supporte la synchronisation programmatique de l'élément actif lors de la navigation inter-modules.
 */
public class Sidebar extends JPanel {

    private final Map<String, NavButton> navButtons = new LinkedHashMap<>();
    private final Map<String, String> pageTitles = new LinkedHashMap<>();
    private final BiConsumer<String, String> onNavigate;

    public Sidebar(AuthentificationService authService,
                   Utilisateur utilisateurConnecte,
                   BiConsumer<String, String> onNavigate,
                   Runnable onLogout) {
        this.onNavigate = onNavigate;

        setLayout(new BorderLayout(0, Theme.SPACE_LG));
        setBackground(Theme.CARD_BG);
        setPreferredSize(new Dimension(244, 0));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(20, 14, 16, 14)
        ));

        add(buildBrandHeader(), BorderLayout.NORTH);
        add(buildNavigationList(authService, utilisateurConnecte), BorderLayout.CENTER);
        add(buildUserFooter(utilisateurConnecte, onLogout), BorderLayout.SOUTH);
    }

    /**
     * Met à jour visuellement le bouton actif pour une carte donnée (navigation inter-modules).
     */
    public String setActiveCard(String cardKey) {
        navButtons.forEach((key, btn) -> btn.setActive(key.equals(cardKey)));
        return pageTitles.getOrDefault(cardKey, "Tableau de bord");
    }

    public static String computeInitials(Utilisateur u) {
        if (u == null) return "DG";
        String nom = u.getNom() != null ? u.getNom().trim() : "";
        String prenom = u.getPrenom() != null ? u.getPrenom().trim() : "";
        if (!nom.isEmpty() && !prenom.isEmpty()) {
            return (nom.substring(0, 1) + prenom.substring(0, 1)).toUpperCase();
        }
        return AvatarCircle.extractInitials(!nom.isEmpty() ? nom : (!prenom.isEmpty() ? prenom : u.getUsername()));
    }

    private JPanel buildBrandHeader() {
        JPanel brandBox = new JPanel(new BorderLayout(11, 0));
        brandBox.setOpaque(false);
        brandBox.setBorder(BorderFactory.createEmptyBorder(0, 6, 14, 6));

        JComponent logoMark = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                g2.setColor(Theme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 1, 34, 34, 10, 10));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(17, 10, 17, 26);
                g2.drawLine(9, 18, 25, 18);
                g2.dispose();
            }
        };
        logoMark.setPreferredSize(new Dimension(34, 36));

        JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 1));
        brandText.setOpaque(false);

        JLabel lblBrand = new JLabel("DentaGest");
        lblBrand.setFont(Theme.FONT_SECTION_TITLE.deriveFont(15.5f));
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

        navList.add(createSectionLabel("CLINIQUE"));
        navList.add(Box.createVerticalStrut(6));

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

        navList.add(Box.createVerticalStrut(14));
        navList.add(createSectionLabel("GESTION"));
        navList.add(Box.createVerticalStrut(6));

        addNavItem(navList, "Facturation & Caisse", VectorIcons.Type.CAISSE,
                "CAISSE", "Facturation & Caisse", false);

        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            addNavItem(navList, "Comptes & Sécurité", VectorIcons.Type.SHIELD,
                    "ADMIN", "Comptes & Sécurité", false);
        }

        return navList;
    }

    private JLabel createSectionLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(Theme.FONT_SMALL_MEDIUM.deriveFont(10.5f));
        lbl.setForeground(Theme.TEXT_MUTED);
        lbl.setBorder(BorderFactory.createEmptyBorder(2, 12, 2, 12));
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private void addNavItem(JPanel parent, String label, VectorIcons.Type iconType,
                            String cardKey, String pageTitle, boolean activeByDefault) {
        NavButton btn = new NavButton(label, iconType, activeByDefault);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(224, 40));
        btn.addActionListener(e -> {
            setActiveCard(cardKey);
            if (onNavigate != null) {
                onNavigate.accept(cardKey, pageTitle);
            }
        });
        navButtons.put(cardKey, btn);
        pageTitles.put(cardKey, pageTitle);
        parent.add(btn);
        parent.add(Box.createVerticalStrut(4));
    }

    private JPanel buildUserFooter(Utilisateur utilisateurConnecte, Runnable onLogout) {
        JPanel bottomBox = new JPanel(new BorderLayout(0, 12));
        bottomBox.setOpaque(false);
        bottomBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 4, 0, 4)
        ));

        JPanel userRow = new JPanel(new BorderLayout(10, 0));
        userRow.setOpaque(false);

        AvatarCircle avatar = new AvatarCircle(utilisateurConnecte.getNomComplet(), 36);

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
        ).withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(7, 12);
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
            setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 12));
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
            Color fg = active ? Theme.PRIMARY : Theme.TEXT_SECONDARY;
            setForeground(fg);
            setIcon(VectorIcons.of(iconType, 16, active ? Theme.PRIMARY : Theme.TEXT_MUTED));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);

            if (active) {
                g2.setColor(Theme.PRIMARY_SOFT);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD, Theme.RADIUS_MD));
                g2.setColor(Theme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 9, 3.5f, getHeight() - 18, 3, 3));
            } else if (hovered) {
                g2.setColor(Theme.SUBTLE_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD, Theme.RADIUS_MD));
            }

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
