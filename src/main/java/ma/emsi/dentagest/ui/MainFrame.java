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
 * Fenêtre principale moderne de DentaGest avec barre de navigation latérale (Sidebar SaaS)
 * et adaptation dynamique des modules selon le rôle RBAC de l'utilisateur connecté.
 */
public class MainFrame extends JFrame {

    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final JLabel lblStatus = new JLabel("Prêt.");
    private final JLabel lblPageTitle = new JLabel("Tableau de Bord & Statistiques");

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

        setTitle("DentaGest Pro — " + utilisateurConnecte.getNomComplet()
                + " (" + utilisateurConnecte.getRole().getLibelle() + ")");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1380, 840);
        setMinimumSize(new Dimension(1150, 720));
        setLocationRelativeTo(null);

        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(UITheme.BG_LIGHT);

        // 1. Barre latérale gauche (Sidebar Navigation)
        JPanel sidebar = construireSidebar();
        root.add(sidebar, BorderLayout.WEST);

        // 2. Zone centrale (Top Bar + CardLayout des vues + Status Bar)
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
        JPanel sidebar = new JPanel(new BorderLayout(0, 12));
        sidebar.setBackground(UITheme.PRIMARY_DARK);
        sidebar.setPreferredSize(new Dimension(260, getHeight()));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 16, 20, 16));

        // En-tête Logo + Profil Utilisateur
        JPanel topBrandAndUser = new JPanel();
        topBrandAndUser.setOpaque(false);
        topBrandAndUser.setLayout(new BoxLayout(topBrandAndUser, BoxLayout.Y_AXIS));

        JLabel lblLogo = new JLabel("✚  DENTAGEST PRO");
        lblLogo.setFont(new Font("Segoe UI", Font.BOLD, 19));
        lblLogo.setForeground(Color.WHITE);
        lblLogo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblSub = new JLabel("Gestion Clinique & Dentaire");
        lblSub.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSub.setForeground(new Color(148, 163, 184));
        lblSub.setAlignmentX(Component.LEFT_ALIGNMENT);

        topBrandAndUser.add(lblLogo);
        topBrandAndUser.add(Box.createVerticalStrut(3));
        topBrandAndUser.add(lblSub);
        topBrandAndUser.add(Box.createVerticalStrut(20));

        // Carte profil utilisateur connecté
        JPanel userCard = new JPanel(new BorderLayout(10, 2)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(30, 41, 59));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
                g2.dispose();
            }
        };
        userCard.setOpaque(false);
        userCard.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        userCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        userCard.setMaximumSize(new Dimension(240, 68));

        // Avatar avec initiales
        String initiales = extraireInitiales(utilisateurConnecte);
        JLabel avatar = new JLabel(initiales, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UITheme.ACCENT);
                g2.fill(new Ellipse2D.Float(0, 0, 38, 38));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setPreferredSize(new Dimension(38, 38));
        avatar.setFont(new Font("Segoe UI", Font.BOLD, 14));
        avatar.setForeground(Color.WHITE);

        JPanel userTexts = new JPanel(new GridLayout(2, 1, 0, 2));
        userTexts.setOpaque(false);
        JLabel lblName = new JLabel(utilisateurConnecte.getNomComplet());
        lblName.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblName.setForeground(Color.WHITE);

        JLabel lblRole = new JLabel(utilisateurConnecte.getRole().getLibelle());
        lblRole.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblRole.setForeground(new Color(56, 189, 248));

        userTexts.add(lblName);
        userTexts.add(lblRole);

        userCard.add(avatar, BorderLayout.WEST);
        userCard.add(userTexts, BorderLayout.CENTER);
        topBrandAndUser.add(userCard);

        sidebar.add(topBrandAndUser, BorderLayout.NORTH);

        // Menu de navigation vertical
        JPanel navList = new JPanel();
        navList.setOpaque(false);
        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));

        JLabel lblMenuSection = new JLabel("MODULES CLINIQUES");
        lblMenuSection.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblMenuSection.setForeground(new Color(100, 116, 139));
        lblMenuSection.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 0));
        lblMenuSection.setAlignmentX(Component.LEFT_ALIGNMENT);
        navList.add(lblMenuSection);

        ajouterBoutonMenu(navList, "📊  Tableau de Bord", "DASHBOARD", "Tableau de Bord & Statistiques", true);
        ajouterBoutonMenu(navList, "👥  Dossiers Patients", "PATIENTS", "Gestion des Dossiers Patients", false);
        ajouterBoutonMenu(navList, "📅  Agenda & Rendez-vous", "AGENDA", "Agenda des Praticiens & Rendez-vous", false);

        if (authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            ajouterBoutonMenu(navList, "🩺  Consultations & PDF", "CONSULTATIONS",
                    "Consultations Cliniques, Actes FDI & Documents PDF", false);
        }

        ajouterBoutonMenu(navList, "💳  Facturation & Caisse", "CAISSE",
                "Facturation Patient & Caisse Transactionnelle", false);

        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            navList.add(Box.createVerticalStrut(12));
            JLabel lblAdminSec = new JLabel("SÉCURITÉ & SYSTÈME");
            lblAdminSec.setFont(new Font("Segoe UI", Font.BOLD, 10));
            lblAdminSec.setForeground(new Color(100, 116, 139));
            lblAdminSec.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 0));
            lblAdminSec.setAlignmentX(Component.LEFT_ALIGNMENT);
            navList.add(lblAdminSec);

            ajouterBoutonMenu(navList, "🔐  Comptes & Sécurité", "ADMIN",
                    "Administration des Comptes & Hachage SHA-256 (RG-08)", false);
        }

        sidebar.add(navList, BorderLayout.CENTER);

        // Bouton de déconnexion en bas de la Sidebar
        JButton btnLogout = UITheme.creerBouton("⏻  Se déconnecter", UITheme.DANGER);
        btnLogout.setPreferredSize(new Dimension(220, 40));
        btnLogout.addActionListener(e -> seDeconnecter());
        sidebar.add(btnLogout, BorderLayout.SOUTH);

        return sidebar;
    }

    private void ajouterBoutonMenu(JPanel parent, String texte, String cardKey, String pageTitle, boolean actifParDefaut) {
        SidebarButton btn = new SidebarButton(texte, actifParDefaut);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(235, 44));
        btn.addActionListener(e -> {
            sidebarButtons.forEach(b -> b.setActif(false));
            btn.setActif(true);
            lblPageTitle.setText(pageTitle);
            cardLayout.show(contentCards, cardKey);
        });
        sidebarButtons.add(btn);
        parent.add(btn);
        parent.add(Box.createVerticalStrut(6));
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
        JLabel lblDate = new JLabel("📅  " + Character.toUpperCase(dateJour.charAt(0)) + dateJour.substring(1));
        lblDate.setFont(UITheme.FONT_BOLD);
        lblDate.setForeground(UITheme.PRIMARY);

        topBar.add(lblPageTitle, BorderLayout.WEST);
        topBar.add(lblDate, BorderLayout.EAST);
        return topBar;
    }

    private JPanel construireStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Color.WHITE);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(7, 20, 7, 20)
        ));

        lblStatus.setFont(UITheme.FONT_SMALL);
        lblStatus.setForeground(UITheme.TEXT_MUTED);

        String etatDb = DatabaseConnection.isDatabaseAvailable()
                ? "● MySQL 8 Connecté (JDBC PreparedStatement)"
                : "● Mode Autonome en Mémoire Actif";
        JLabel lblDb = new JLabel(etatDb);
        lblDb.setFont(UITheme.FONT_BOLD);
        lblDb.setForeground(UITheme.SUCCESS);

        statusBar.add(lblStatus, BorderLayout.WEST);
        statusBar.add(lblDb, BorderLayout.EAST);
        return statusBar;
    }

    private JPanel construirePanneauAdministration() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        String[] cols = {"ID", "Nom Complet", "CIN", "Téléphone", "Identifiant", "Rôle RBAC", "Empreinte SHA-256 (RG-08)", "Statut"};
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

        // Formulaire de création d'un nouveau compte utilisateur
        JPanel formCard = new JPanel(new BorderLayout(8, 8));
        formCard.setBackground(Color.WHITE);
        formCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));

        JLabel lblForm = new JLabel("Créer un Nouveau Compte Utilisateur");
        lblForm.setFont(UITheme.FONT_SUBTITLE);
        lblForm.setForeground(UITheme.TEXT_DARK);
        formCard.add(lblForm, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Color.WHITE);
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
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Rôle RBAC :"), cbRole);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Nom :"), txtNom);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Prénom :"), txtPrenom);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("N° CIN :"), txtCin);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Téléphone :"), txtTel);
        ajouterChampAdmin(fields, gbc, r++, new JLabel("Email :"), txtEmail);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Identifiant (Login) :"), txtUsername);
        ajouterChampAdmin(fields, gbc, r++, UITheme.creerLabelObligatoire("Mot de passe :"), txtPass);
        ajouterChampAdmin(fields, gbc, r++, new JLabel("Spécialité / Poste :"), txtSpecOuPoste);
        ajouterChampAdmin(fields, gbc, r, new JLabel("N° Ordre ONMD :"), txtOrdre);

        formCard.add(new JScrollPane(fields), BorderLayout.CENTER);

        JButton btnCreerCompte = UITheme.creerBouton("+ Créer le Compte (Hachage SHA-256)", UITheme.SUCCESS);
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
                        "Le compte utilisateur '" + login + "' (" + role.getLibelle() + ") a été créé avec succès.",
                        "Compte créé", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "Erreur de création du compte", JOptionPane.WARNING_MESSAGE);
            }
        });
        formCard.add(btnCreerCompte, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(tableUsers), formCard);
        split.setResizeWeight(0.66);
        split.setBorder(null);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void ajouterChampAdmin(JPanel p, GridBagConstraints gbc, int row, JComponent lbl, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.4;
        p.add(lbl, gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.6;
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

    /**
     * Bouton personnalisé de la barre latérale avec indicateur visuel d'onglet actif.
     */
    private static class SidebarButton extends JButton {
        private boolean actif;
        private boolean survol = false;

        SidebarButton(String text, boolean actif) {
            super(text);
            this.actif = actif;
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setForeground(actif ? Color.WHITE : new Color(203, 213, 225));
            setHorizontalAlignment(SwingConstants.LEFT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 14));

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
            setForeground(actif ? Color.WHITE : new Color(203, 213, 225));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (actif) {
                g2.setColor(UITheme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g2.setColor(new Color(56, 189, 248));
                g2.fill(new RoundRectangle2D.Float(0, 8, 4, getHeight() - 16, 4, 4));
            } else if (survol) {
                g2.setColor(new Color(30, 41, 59));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
            }

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
