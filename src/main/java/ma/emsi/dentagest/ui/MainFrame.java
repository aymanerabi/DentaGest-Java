package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fenêtre principale de DentaGest dotée d'une barre latérale sobre avec icônes vectorielles
 * Java2D et d'une gestion stricte des droits d'accès par rôle (RBAC).
 */
public class MainFrame extends JFrame {

    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final JLabel lblStatus = new JLabel("Prêt.");
    private final JLabel lblPageTitle = new JLabel("Tableau de bord");

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentCards = new JPanel(cardLayout);
    private final List<SidebarButton> sidebarButtons = new ArrayList<>();

    private DashboardPanel dashboardPanel;
    private PatientPanel patientPanel;
    private AgendaPanel agendaPanel;
    private ConsultationPanel consultationPanel;
    private CaissePanel caissePanel;

    public MainFrame(AuthentificationService authService, Utilisateur utilisateurConnecte) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;

        setTitle("DentaGest — " + utilisateurConnecte.getNomComplet()
                + " (" + utilisateurConnecte.getRole().getLibelle() + ")");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1360, 840);
        setMinimumSize(new Dimension(1140, 720));
        setLocationRelativeTo(null);

        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(UITheme.BG_LIGHT);

        root.add(construireSidebar(), BorderLayout.WEST);

        JPanel mainArea = new JPanel(new BorderLayout(0, 0));
        mainArea.setBackground(UITheme.BG_LIGHT);
        mainArea.add(construireTopBar(), BorderLayout.NORTH);

        Runnable synchroniserTousLesModules = this::synchroniserModules;

        dashboardPanel = new DashboardPanel(this::mettreAJourStatut);
        patientPanel = new PatientPanel(this::mettreAJourStatut, synchroniserTousLesModules);
        agendaPanel = new AgendaPanel(authService, utilisateurConnecte, this::mettreAJourStatut, synchroniserTousLesModules);
        caissePanel = new CaissePanel(this::mettreAJourStatut, synchroniserTousLesModules);

        contentCards.setBackground(UITheme.BG_LIGHT);
        contentCards.add(dashboardPanel, "DASHBOARD");
        contentCards.add(patientPanel, "PATIENTS");
        contentCards.add(agendaPanel, "AGENDA");

        if (authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            consultationPanel = new ConsultationPanel(authService, utilisateurConnecte,
                    this::mettreAJourStatut, synchroniserTousLesModules);
            contentCards.add(consultationPanel, "CONSULTATIONS");
        }

        contentCards.add(caissePanel, "CAISSE");

        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            contentCards.add(construirePanneauAdministration(), "ADMIN");
        }

        mainArea.add(contentCards, BorderLayout.CENTER);
        mainArea.add(construireStatusBar(), BorderLayout.SOUTH);

        root.add(mainArea, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel construireSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 16));
        sidebar.setBackground(UITheme.PRIMARY_DARK);
        sidebar.setPreferredSize(new Dimension(248, getHeight()));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 14, 18, 14));

        // En-tête de la barre latérale
        JPanel brandBox = new JPanel(new BorderLayout(10, 0));
        brandBox.setOpaque(false);
        brandBox.setBorder(BorderFactory.createEmptyBorder(0, 6, 14, 6));

        JPanel logoMark = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UITheme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 2, 30, 30, 8, 8));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(15, 9, 15, 25);
                g2.drawLine(7, 17, 23, 17);
                g2.dispose();
            }
        };
        logoMark.setOpaque(false);
        logoMark.setPreferredSize(new Dimension(30, 34));

        JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 0));
        brandText.setOpaque(false);
        JLabel lblBrand = new JLabel("DentaGest");
        lblBrand.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblBrand.setForeground(Color.WHITE);

        JLabel lblEdition = new JLabel("Cabinet Dentaire");
        lblEdition.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblEdition.setForeground(new Color(148, 163, 184));

        brandText.add(lblBrand);
        brandText.add(lblEdition);

        brandBox.add(logoMark, BorderLayout.WEST);
        brandBox.add(brandText, BorderLayout.CENTER);
        sidebar.add(brandBox, BorderLayout.NORTH);

        // Liste des modules avec icônes vectorielles
        JPanel navList = new JPanel();
        navList.setOpaque(false);
        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));

        ajouterBoutonMenu(navList, "Tableau de bord", VectorIcons.Type.DASHBOARD,
                "DASHBOARD", "Tableau de bord", true);
        ajouterBoutonMenu(navList, "Dossiers patients", VectorIcons.Type.PATIENTS,
                "PATIENTS", "Dossiers patients", false);
        ajouterBoutonMenu(navList, "Agenda & Rendez-vous", VectorIcons.Type.AGENDA,
                "AGENDA", "Agenda & Rendez-vous", false);

        if (authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            ajouterBoutonMenu(navList, "Consultations & PDF", VectorIcons.Type.CONSULTATION,
                    "CONSULTATIONS", "Consultations cliniques & Documents PDF", false);
        }

        ajouterBoutonMenu(navList, "Facturation & Caisse", VectorIcons.Type.CAISSE,
                "CAISSE", "Facturation & Suivi de caisse", false);

        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            navList.add(Box.createVerticalStrut(14));
            ajouterBoutonMenu(navList, "Comptes & Sécurité", VectorIcons.Type.SHIELD,
                    "ADMIN", "Administration des comptes (RG-08)", false);
        }

        sidebar.add(navList, BorderLayout.CENTER);

        // Bas de la barre latérale : Profil connecté + Déconnexion
        JPanel bottomBox = new JPanel(new BorderLayout(0, 10));
        bottomBox.setOpaque(false);
        bottomBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(30, 41, 59)),
                BorderFactory.createEmptyBorder(14, 4, 0, 4)
        ));

        JPanel userRow = new JPanel(new BorderLayout(10, 0));
        userRow.setOpaque(false);

        String initiales = extraireInitiales(utilisateurConnecte);
        JLabel avatar = new JLabel(initiales, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(30, 58, 138));
                g2.fill(new Ellipse2D.Float(0, 0, 34, 34));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setPreferredSize(new Dimension(34, 34));
        avatar.setFont(new Font("Segoe UI", Font.BOLD, 12));
        avatar.setForeground(Color.WHITE);

        JPanel userInfo = new JPanel(new GridLayout(2, 1, 0, 1));
        userInfo.setOpaque(false);
        JLabel lblNom = new JLabel(utilisateurConnecte.getNomComplet());
        lblNom.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblNom.setForeground(Color.WHITE);

        JLabel lblRole = new JLabel(utilisateurConnecte.getRole().getLibelle());
        lblRole.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblRole.setForeground(new Color(148, 163, 184));

        userInfo.add(lblNom);
        userInfo.add(lblRole);

        userRow.add(avatar, BorderLayout.WEST);
        userRow.add(userInfo, BorderLayout.CENTER);
        bottomBox.add(userRow, BorderLayout.NORTH);

        JButton btnLogout = new JButton("Déconnexion");
        btnLogout.setIcon(VectorIcons.of(VectorIcons.Type.LOGOUT, 14, new Color(203, 213, 225)));
        btnLogout.setIconTextGap(8);
        btnLogout.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btnLogout.setForeground(new Color(203, 213, 225));
        btnLogout.setBackground(new Color(30, 41, 59));
        btnLogout.setFocusPainted(false);
        btnLogout.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        btnLogout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnLogout.addActionListener(e -> seDeconnecter());
        bottomBox.add(btnLogout, BorderLayout.SOUTH);

        sidebar.add(bottomBox, BorderLayout.SOUTH);
        return sidebar;
    }

    private void ajouterBoutonMenu(JPanel parent, String texte, VectorIcons.Type iconType,
                                   String cardKey, String pageTitle, boolean actifParDefaut) {
        SidebarButton btn = new SidebarButton(texte, iconType, actifParDefaut);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(224, 40));
        btn.addActionListener(e -> {
            sidebarButtons.forEach(b -> b.setActif(false));
            btn.setActif(true);
            lblPageTitle.setText(pageTitle);
            cardLayout.show(contentCards, cardKey);
        });
        sidebarButtons.add(btn);
        parent.add(btn);
        parent.add(Box.createVerticalStrut(4));
    }

    private JPanel construireTopBar() {
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 24, 14, 24)
        ));

        lblPageTitle.setFont(UITheme.FONT_TITLE);
        lblPageTitle.setForeground(UITheme.TEXT_DARK);

        String dateJour = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE dd MMMM yyyy", Locale.FRENCH));
        JLabel lblDate = new JLabel(Character.toUpperCase(dateJour.charAt(0)) + dateJour.substring(1));
        lblDate.setFont(UITheme.FONT_REGULAR);
        lblDate.setForeground(UITheme.TEXT_MUTED);

        topBar.add(lblPageTitle, BorderLayout.WEST);
        topBar.add(lblDate, BorderLayout.EAST);
        return topBar;
    }

    private JPanel construireStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Color.WHITE);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(6, 24, 6, 24)
        ));

        lblStatus.setFont(UITheme.FONT_SMALL);
        lblStatus.setForeground(UITheme.TEXT_MUTED);

        String etatDb = DatabaseConnection.isDatabaseAvailable()
                ? "MySQL 8 connecté"
                : "Mode autonome en mémoire";
        JLabel lblDb = new JLabel(etatDb);
        lblDb.setFont(UITheme.FONT_SMALL);
        lblDb.setForeground(UITheme.TEXT_MUTED);

        statusBar.add(lblStatus, BorderLayout.WEST);
        statusBar.add(lblDb, BorderLayout.EAST);
        return statusBar;
    }

    private JPanel construirePanneauAdministration() {
        JPanel panel = new JPanel(new BorderLayout(16, 16));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        String[] cols = {"ID", "Nom complet", "CIN", "Téléphone", "Identifiant", "Rôle RBAC", "Empreinte SHA-256 (RG-08)", "Statut"};
        var model = new javax.swing.table.DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        Runnable rafraichirTableUsers = () -> {
            model.setRowCount(0);
            for (Utilisateur u : authService.listerTousLesUtilisateurs()) {
                model.addRow(new Object[]{
                        u.getId(),
                        u.getNomComplet(),
                        u.getCin(),
                        u.getTelephone(),
                        u.getUsername(),
                        u.getRole().getLibelle(),
                        u.getPasswordHash(),
                        u.isActif() ? "Actif" : "Désactivé"
                });
            }
        };
        rafraichirTableUsers.run();

        JTable tableUsers = new JTable(model);
        UITheme.styliserTable(tableUsers);
        tableUsers.getColumnModel().getColumn(0).setMaxWidth(45);

        JScrollPane scrollTable = new JScrollPane(tableUsers);
        scrollTable.setBorder(null);
        JPanel leftCard = UITheme.creerCarteSection(
                "Comptes utilisateurs enregistrés",
                "Liste des accès et empreintes cryptographiques SHA-256 (Règle RG-08)",
                scrollTable,
                null
        );

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Color.WHITE);
        fields.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JComboBox<RoleUtilisateur> cbRole = new JComboBox<>(RoleUtilisateur.values());
        cbRole.setSelectedItem(RoleUtilisateur.DENTISTE);
        JTextField txtNom = new JTextField();
        JTextField txtPrenom = new JTextField();
        JTextField txtCin = new JTextField();
        JTextField txtTel = new JTextField("0661000000");
        JTextField txtEmail = new JTextField();
        JTextField txtUsername = new JTextField();
        JPasswordField txtPass = new JPasswordField();
        JTextField txtSpecOuPoste = new JTextField("Chirurgie Dentaire Générale");
        JTextField txtOrdre = new JTextField("ONMD-4010");

        int r = 0;
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Rôle RBAC"), cbRole);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Nom"), txtNom);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Prénom"), txtPrenom);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("N° CIN"), txtCin);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Téléphone"), txtTel);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelChamp("Email"), txtEmail);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Identifiant"), txtUsername);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Mot de passe"), txtPass);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelChamp("Spécialité / Poste"), txtSpecOuPoste);
        ajouterChampAdmin(fields, gbc, r, UITheme.creerLabelChamp("N° Ordre ONMD"), txtOrdre);

        JPanel footerBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        JButton btnCreerCompte = UITheme.creerBoutonAvecIcone("Créer le compte", VectorIcons.Type.PLUS, UITheme.PRIMARY);
        footerBtn.add(btnCreerCompte);

        btnCreerCompte.addActionListener(e -> {
            RoleUtilisateur role = (RoleUtilisateur) cbRole.getSelectedItem();
            String nom = txtNom.getText().trim().toUpperCase();
            String prenom = txtPrenom.getText().trim();
            String cin = txtCin.getText().trim().toUpperCase();
            String tel = txtTel.getText().trim();
            String email = txtEmail.getText().trim();
            String login = txtUsername.getText().trim();
            String pwd = new String(txtPass.getPassword());

            Utilisateur nouveau = switch (role != null ? role : RoleUtilisateur.DENTISTE) {
                case DENTISTE -> new ma.emsi.dentagest.model.Dentiste(
                        null, nom, prenom, cin, tel, email, "Casablanca",
                        login, "", txtSpecOuPoste.getText().trim(), txtOrdre.getText().trim(),
                        true, java.time.LocalDateTime.now());
                case SECRETAIRE -> new ma.emsi.dentagest.model.Secretaire(
                        null, nom, prenom, cin, tel, email, "Casablanca",
                        login, "", txtSpecOuPoste.getText().trim(), java.math.BigDecimal.ZERO,
                        true, java.time.LocalDateTime.now());
                case ADMINISTRATEUR -> new ma.emsi.dentagest.model.Administrateur(
                        null, nom, prenom, cin, tel, email, "Casablanca",
                        login, "", 3, true, java.time.LocalDateTime.now());
            };

            try {
                authService.creerCompteUtilisateur(nouveau, pwd);
                rafraichirTableUsers.run();
                synchroniserModules();
                txtNom.setText("");
                txtPrenom.setText("");
                txtCin.setText("");
                txtUsername.setText("");
                txtPass.setText("");
                JOptionPane.showMessageDialog(this,
                        "Le compte utilisateur '" + login + "' a été créé.",
                        "Compte créé", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "Erreur de validation", JOptionPane.WARNING_MESSAGE);
            }
        });

        JScrollPane scrollFields = new JScrollPane(fields);
        scrollFields.setBorder(null);
        JPanel rightCard = UITheme.creerCarteSection(
                "Nouveau compte utilisateur",
                "Le mot de passe est automatiquement haché en SHA-256",
                scrollFields,
                footerBtn
        );

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.66);
        split.setBorder(null);
        split.setOpaque(false);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void ajouterChampAdmin(JPanel p, GridBagConstraints gbc, int row, JComponent lbl, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.38;
        p.add(lbl, gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.62;
        p.add(field, gbc);
    }

    private String extraireInitiales(Utilisateur u) {
        String n = u.getNom() != null && !u.getNom().isEmpty() ? u.getNom().substring(0, 1) : "D";
        String p = u.getPrenom() != null && !u.getPrenom().isEmpty() ? u.getPrenom().substring(0, 1) : "G";
        return (n + p).toUpperCase();
    }

    private void synchroniserModules() {
        if (dashboardPanel != null) dashboardPanel.rafraichirDonneesAsynchrone();
        if (agendaPanel != null) agendaPanel.rechargerReferentielsEtAgenda();
        if (consultationPanel != null) consultationPanel.rechargerDonnees();
        if (caissePanel != null) caissePanel.rechargerDonneesCaisse();
    }

    private void mettreAJourStatut(String message) {
        SwingUtilities.invokeLater(() -> lblStatus.setText(message));
    }

    private void seDeconnecter() {
        authService.deconnecter();
        LoginFrame loginFrame = new LoginFrame(authService);
        loginFrame.setVisible(true);
        dispose();
    }

    private static class SidebarButton extends JButton {
        private final VectorIcons.Type iconType;
        private boolean actif;
        private boolean survol = false;

        SidebarButton(String text, VectorIcons.Type iconType, boolean actif) {
            super(text);
            this.iconType = iconType;
            this.actif = actif;
            setFont(new Font("Segoe UI", actif ? Font.BOLD : Font.PLAIN, 13));
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(12);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
            mettreAJourStyle();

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

        void setActif(boolean actif) {
            this.actif = actif;
            setFont(new Font("Segoe UI", actif ? Font.BOLD : Font.PLAIN, 13));
            mettreAJourStyle();
            repaint();
        }

        private void mettreAJourStyle() {
            Color fg = actif ? Color.WHITE : new Color(148, 163, 184);
            setForeground(fg);
            setIcon(VectorIcons.of(iconType, 16, fg));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (actif) {
                g2.setColor(new Color(30, 41, 59));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                g2.setColor(new Color(56, 189, 248));
                g2.fill(new RoundRectangle2D.Float(0, 9, 3, getHeight() - 18, 3, 3));
            } else if (survol) {
                g2.setColor(new Color(30, 41, 59, 140));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
            }

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
