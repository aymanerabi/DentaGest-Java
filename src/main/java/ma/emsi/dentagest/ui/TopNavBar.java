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
 * Barre de navigation supérieure moderne, épurée et adaptée au profil connecté (RBAC Section 4).
 * Remplace la barre latérale afin de libérer toute la largeur utile pour les tableaux et graphiques.
 */
public class TopNavBar extends JPanel {

    private final Map<String, NavPill> navButtons = new LinkedHashMap<>();
    private final Map<String, String> pageTitles = new LinkedHashMap<>();
    private final BiConsumer<String, String> onNavigate;
    private final CardLayout cardLayout = new CardLayout();
    private final JLabel lblCollapsedTitle = new JLabel("DentaGest");
    private boolean collapsed = false;

    public TopNavBar(AuthentificationService authService,
                     Utilisateur utilisateurConnecte,
                     BiConsumer<String, String> onNavigate,
                     Runnable onLogout) {
        this.onNavigate = onNavigate;

        setLayout(cardLayout);
        setBackground(Theme.CARD_BG);
        setPreferredSize(new Dimension(0, 62));

        JPanel expandedPanel = new JPanel(new BorderLayout(18, 0));
        expandedPanel.setBackground(Theme.CARD_BG);
        expandedPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(0, 22, 0, 14)
        ));
        expandedPanel.add(buildBrand(), BorderLayout.WEST);
        expandedPanel.add(buildNavRow(authService, utilisateurConnecte), BorderLayout.CENTER);
        expandedPanel.add(buildUserActions(authService, utilisateurConnecte, onLogout), BorderLayout.EAST);

        JPanel collapsedBar = buildCollapsedStrip();

        add(expandedPanel, "EXPANDED");
        add(collapsedBar, "COLLAPSED");
        cardLayout.show(this, "EXPANDED");
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    public void setCollapsed(boolean collapsed) {
        this.collapsed = collapsed;
        setPreferredSize(new Dimension(0, collapsed ? 28 : 62));
        cardLayout.show(this, collapsed ? "COLLAPSED" : "EXPANDED");
        Container parent = getParent();
        if (parent != null) {
            parent.revalidate();
            parent.repaint();
        } else {
            revalidate();
            repaint();
        }
    }

    private JPanel buildCollapsedStrip() {
        JPanel strip = new JPanel(new GridBagLayout());
        strip.setOpaque(true);
        strip.setBackground(Theme.BG_LIGHT);
        strip.setPreferredSize(new Dimension(0, 26));

        final boolean[] hover = {false};
        JComponent pill = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                int w = getWidth();
                int h = getHeight();

                // Sleek floating tab pill attached to the top edge
                Shape shape = new RoundRectangle2D.Float(0, -10, w, h + 10, 14, 14);
                g2.setColor(hover[0] ? Theme.PRIMARY_SOFT : Theme.CARD_BG);
                g2.fill(shape);
                g2.setColor(hover[0] ? Theme.PRIMARY : Theme.BORDER_COLOR);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(0.5f, -10.5f, w - 1f, h + 9.5f, 14, 14));

                // Subtle green dot indicator
                g2.setColor(Theme.PRIMARY);
                g2.fillOval(12, (h - 6) / 2, 6, 6);

                // Page label
                g2.setFont(Theme.FONT_SMALL_MEDIUM);
                g2.setColor(hover[0] ? Theme.PRIMARY : Theme.TEXT_SECONDARY);
                FontMetrics fm = g2.getFontMetrics();
                String text = lblCollapsedTitle.getText();
                int ty = (h + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(text, 24, ty);

                // Crisp vector chevron down icon
                int cx = w - 18;
                int cy = h / 2;
                g2.setColor(hover[0] ? Theme.PRIMARY : Theme.TEXT_MUTED);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                g2.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                FontMetrics fm = getFontMetrics(Theme.FONT_SMALL_MEDIUM);
                int tw = fm.stringWidth(lblCollapsedTitle.getText());
                return new Dimension(Math.max(150, tw + 56), 24);
            }
        };
        pill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        pill.setToolTipText("Afficher la barre de navigation");
        pill.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                setCollapsed(false);
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                hover[0] = true;
                pill.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover[0] = false;
                pill.repaint();
            }
        });

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.anchor = GridBagConstraints.NORTH;
        strip.add(pill, gbc);
        return strip;
    }

    public String setActiveCard(String cardKey) {
        navButtons.forEach((key, btn) -> btn.setActive(key.equals(cardKey)));
        String title = pageTitles.getOrDefault(cardKey, "DentaGest");
        lblCollapsedTitle.setText(title);
        repaint();
        return title;
    }

    private JPanel buildBrand() {
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 14));
        brand.setOpaque(false);

        JComponent logo = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                g2.setColor(Theme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 0, 32, 32, 9, 9));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(16, 8, 16, 24);
                g2.drawLine(8, 16, 24, 16);
                g2.dispose();
            }
        };
        logo.setPreferredSize(new Dimension(32, 32));

        JLabel title = new JLabel("DentaGest");
        title.setFont(Theme.FONT_SECTION_TITLE.deriveFont(16f));
        title.setForeground(Theme.TEXT_DARK);

        brand.add(logo);
        brand.add(title);
        return brand;
    }

    private JPanel buildNavRow(AuthentificationService authService, Utilisateur u) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 12));
        row.setOpaque(false);

        String defaultCard = authService.getModuleAccueil(u);
        boolean isDentiste = u.getRole() == RoleUtilisateur.DENTISTE;

        if (authService.aAccesAuModule(u, "DASHBOARD")) {
            addNavItem(row, isDentiste ? "Mon activité" : "Tableau de bord", VectorIcons.Type.DASHBOARD,
                    "DASHBOARD", isDentiste ? "Tableau de bord · Mon activité" : "Tableau de bord",
                    "DASHBOARD".equals(defaultCard));
        }
        if (authService.aAccesAuModule(u, "PATIENTS")) {
            addNavItem(row, "Patients", VectorIcons.Type.PATIENTS,
                    "PATIENTS", "Dossiers patients", "PATIENTS".equals(defaultCard));
        }
        if (authService.aAccesAuModule(u, "AGENDA")) {
            addNavItem(row, isDentiste ? "Mon agenda" : "Agenda", VectorIcons.Type.AGENDA,
                    "AGENDA", isDentiste ? "Mon agenda" : "Agenda & Rendez-vous", "AGENDA".equals(defaultCard));
        }
        if (authService.aAccesAuModule(u, "CONSULTATIONS")) {
            addNavItem(row, "Consultations", VectorIcons.Type.CONSULTATION,
                    "CONSULTATIONS", "Consultations & Documents PDF", "CONSULTATIONS".equals(defaultCard));
        }
        if (authService.aAccesAuModule(u, "CAISSE")) {
            addNavItem(row, "Caisse", VectorIcons.Type.CAISSE,
                    "CAISSE", "Facturation & Caisse", "CAISSE".equals(defaultCard));
        }
        if (authService.aAccesAuModule(u, "CATALOGUE")) {
            addNavItem(row, "Actes & Tarifs", VectorIcons.Type.CONSULTATION,
                    "CATALOGUE", "Catalogue des actes et tarifs", "CATALOGUE".equals(defaultCard));
        }
        if (authService.aAccesAuModule(u, "ADMIN")) {
            addNavItem(row, "Comptes", VectorIcons.Type.SHIELD,
                    "ADMIN", "Comptes & Sécurité", "ADMIN".equals(defaultCard));
        }

        return row;
    }

    private void addNavItem(JPanel parent, String label, VectorIcons.Type iconType,
                            String cardKey, String pageTitle, boolean activeByDefault) {
        NavPill btn = new NavPill(label, iconType, activeByDefault);
        btn.addActionListener(e -> {
            setActiveCard(cardKey);
            if (onNavigate != null) {
                onNavigate.accept(cardKey, pageTitle);
            }
        });
        navButtons.put(cardKey, btn);
        pageTitles.put(cardKey, pageTitle);
        parent.add(btn);
    }

    private JPanel buildUserActions(AuthentificationService authService, Utilisateur u, Runnable onLogout) {
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 12));
        right.setOpaque(false);

        AvatarCircle avatar = new AvatarCircle(u.getNomComplet(), 32);

        JPanel userText = new JPanel(new GridLayout(2, 1, 0, 0));
        userText.setOpaque(false);
        JLabel lblNom = new JLabel(u.getNomComplet());
        lblNom.setFont(Theme.FONT_META_SEMIBOLD);
        lblNom.setForeground(Theme.TEXT_DARK);
        JLabel lblRole = new JLabel(u.getRole().getLibelle());
        lblRole.setFont(Theme.FONT_SMALL);
        lblRole.setForeground(Theme.TEXT_MUTED);
        userText.add(lblNom);
        userText.add(lblRole);

        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(1, 24));
        sep.setForeground(Theme.BORDER_COLOR);

        RoundedButton btnPass = new RoundedButton("", VectorIcons.Type.SHIELD, RoundedButton.Variant.GHOST)
                .withCompactPadding(7, 8);
        btnPass.setToolTipText("Changer mon mot de passe (EF-03)");
        btnPass.addActionListener(e -> ouvrirDialogueChangementMotDePasse(authService, u));

        RoundedButton btnLogout = new RoundedButton("Quitter", VectorIcons.Type.LOGOUT, RoundedButton.Variant.SUBTLE)
                .withFont(Theme.FONT_SMALL_MEDIUM).withCompactPadding(6, 10);
        btnLogout.setToolTipText("Déconnexion");
        btnLogout.addActionListener(e -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        JComponent btnCollapse = new JComponent() {
            private boolean hover = false;

            {
                setPreferredSize(new Dimension(28, 28));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText("Réduire la barre de navigation");
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        setCollapsed(true);
                    }

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                if (hover) {
                    g2.setColor(Theme.SUBTLE_BG);
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_SM, Theme.RADIUS_SM));
                }
                int cx = getWidth() / 2;
                int cy = getHeight() / 2;
                g2.setColor(hover ? Theme.PRIMARY : Theme.TEXT_MUTED);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(cx - 4, cy + 2, cx, cy - 2);
                g2.drawLine(cx, cy - 2, cx + 4, cy + 2);
                g2.dispose();
            }
        };

        right.add(avatar);
        right.add(userText);
        right.add(sep);
        right.add(btnPass);
        right.add(btnLogout);
        right.add(btnCollapse);
        return right;
    }

    private void ouvrirDialogueChangementMotDePasse(AuthentificationService authService, Utilisateur user) {
        ModernDialog dlg = new ModernDialog(this, "Changer mon mot de passe",
                "Sécurité du compte · Hachage SHA-256 (EF-03 / RG-08)", 420, 320);

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 8));
        form.setOpaque(false);

        JPasswordField txtOld = new JPasswordField();
        JPasswordField txtNew = new JPasswordField();
        JPasswordField txtConfirm = new JPasswordField();

        for (JPasswordField pf : new JPasswordField[]{txtOld, txtNew, txtConfirm}) {
            pf.setFont(Theme.FONT_UI_REGULAR);
            pf.setPreferredSize(new Dimension(280, 36));
        }

        form.add(labelWrap("Mot de passe actuel *", txtOld));
        form.add(labelWrap("Nouveau mot de passe (min. 4 car.) *", txtNew));
        form.add(labelWrap("Confirmer le nouveau mot de passe *", txtConfirm));

        dlg.setBody(form);
        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());
        RoundedButton btnSave = new RoundedButton("Mettre à jour", RoundedButton.Variant.PRIMARY);
        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnSave);

        btnSave.addActionListener(e -> {
            String oldP = new String(txtOld.getPassword());
            String newP = new String(txtNew.getPassword());
            String confP = new String(txtConfirm.getPassword());
            if (!newP.equals(confP)) {
                dlg.showError("Les nouveaux mots de passe ne correspondent pas.");
                return;
            }
            try {
                authService.changerMotDePasse(user.getId(), oldP, newP);
                dlg.dispose();
                JOptionPane.showMessageDialog(this,
                        "Votre mot de passe a été modifié avec succès.",
                        "Mot de passe mis à jour", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                dlg.showError(ex.getMessage());
            }
        });
        dlg.setVisible(true);
    }

    private static JPanel labelWrap(String label, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        p.add(Theme.createFormLabel(label), BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private static final class NavPill extends JButton {
        private final VectorIcons.Type iconType;
        private boolean active;
        private boolean hovered = false;

        NavPill(String text, VectorIcons.Type iconType, boolean active) {
            super(text);
            this.iconType = iconType;
            this.active = active;
            setIconTextGap(7);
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
            setFont(active ? Theme.FONT_META_SEMIBOLD : Theme.FONT_UI_MEDIUM.deriveFont(12.5f));
            setForeground(active ? Theme.PRIMARY : Theme.TEXT_SECONDARY);
            setIcon(VectorIcons.of(iconType, 15, active ? Theme.PRIMARY : Theme.TEXT_MUTED));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);
            if (active) {
                g2.setColor(Theme.PRIMARY_SOFT);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD, Theme.RADIUS_MD));
                g2.setColor(Theme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(10, getHeight() - 3f, getWidth() - 20, 2.5f, 2, 2));
            } else if (hovered) {
                g2.setColor(Theme.SUBTLE_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), Theme.RADIUS_MD, Theme.RADIUS_MD));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
