package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;

/**
 * Fenêtre principale de l'application DentaGest.
 * Adapte dynamiquement les modules accessibles selon le profil de l'utilisateur connecté
 * (Administrateur, Chirurgien-Dentiste ou Secrétaire Médicale).
 */
public class MainFrame extends JFrame {

    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final JLabel lblStatus = new JLabel("Prêt.");

    private DashboardPanel dashboardPanel;
    private PatientPanel patientPanel;
    private AgendaPanel agendaPanel;
    private ConsultationPanel consultationPanel;
    private CaissePanel caissePanel;

    public MainFrame(AuthentificationService authService, Utilisateur utilisateurConnecte) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;

        setTitle("DentaGest - Système de Gestion de Cabinet Dentaire ["
                + utilisateurConnecte.getNomComplet() + " - " + utilisateurConnecte.getRole().getLibelle() + "]");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1340, 820);
        setMinimumSize(new Dimension(1120, 700));
        setLocationRelativeTo(null);

        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_LIGHT);

        // 1. Barre d'en-tête supérieure avec profil utilisateur et bouton de déconnexion
        JPanel topHeader = new JPanel(new BorderLayout(15, 0));
        topHeader.setBackground(UITheme.PRIMARY_DARK);
        topHeader.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        JLabel lblApp = new JLabel("DENTAGEST — Cabinet Dentaire Informatisé");
        lblApp.setFont(new Font("Segoe UI", Font.BOLD, 19));
        lblApp.setForeground(Color.WHITE);

        JPanel rightProfile = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        rightProfile.setOpaque(false);

        JLabel lblUser = new JLabel("Connecté : " + utilisateurConnecte.getNomComplet()
                + "  |  Profil : " + utilisateurConnecte.getRole().getLibelle());
        lblUser.setFont(UITheme.FONT_BOLD);
        lblUser.setForeground(new Color(215, 240, 250));

        JButton btnDeconnexion = UITheme.creerBouton("Déconnexion", UITheme.DANGER);
        btnDeconnexion.addActionListener(e -> seDeconnecter());

        rightProfile.add(lblUser);
        rightProfile.add(btnDeconnexion);

        topHeader.add(lblApp, BorderLayout.WEST);
        topHeader.add(rightProfile, BorderLayout.EAST);
        root.add(topHeader, BorderLayout.NORTH);

        // 2. Conteneur à onglets adapté au rôle (RBAC)
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(UITheme.FONT_BOLD);

        Runnable synchroniserTousLesModules = this::synchroniserModules;

        dashboardPanel = new DashboardPanel(this::mettreAJourStatut);
        patientPanel = new PatientPanel(this::mettreAJourStatut, synchroniserTousLesModules);
        agendaPanel = new AgendaPanel(authService, utilisateurConnecte, this::mettreAJourStatut, synchroniserTousLesModules);
        caissePanel = new CaissePanel(this::mettreAJourStatut, synchroniserTousLesModules);

        tabbedPane.addTab("  Tableau de Bord  ", dashboardPanel);
        tabbedPane.addTab("  Dossiers Patients  ", patientPanel);
        tabbedPane.addTab("  Agenda & Rendez-vous  ", agendaPanel);

        // Contrôle d'accès RBAC : Le module clinique (Consultations, Actes, Ordonnances & Certificats PDF)
        // est strictement réservé aux Chirurgiens-Dentistes et aux Administrateurs.
        if (authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            consultationPanel = new ConsultationPanel(authService, utilisateurConnecte,
                    this::mettreAJourStatut, synchroniserTousLesModules);
            tabbedPane.addTab("  Consultations & Ordonnances PDF  ", consultationPanel);
        }

        tabbedPane.addTab("  Facturation & Caisse  ", caissePanel);

        // Module d'administration des comptes utilisateurs (réservé à l'Administrateur)
        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            tabbedPane.addTab("  Administration & Sécurité (RG-08)  ", construirePanneauAdministration());
        }

        root.add(tabbedPane, BorderLayout.CENTER);

        // 3. Barre d'état inférieure (Status Bar)
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Color.WHITE);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(6, 16, 6, 16)
        ));

        lblStatus.setFont(UITheme.FONT_SMALL);
        lblStatus.setForeground(UITheme.TEXT_DARK);

        String etatDb = DatabaseConnection.isDatabaseAvailable()
                ? "Base de données : MySQL 8 (Connectée)"
                : "Base de données : Mode Mémoire Autonome (Jeu d'essai actif)";
        JLabel lblDb = new JLabel(etatDb);
        lblDb.setFont(UITheme.FONT_SMALL);
        lblDb.setForeground(UITheme.PRIMARY);

        statusBar.add(lblStatus, BorderLayout.WEST);
        statusBar.add(lblDb, BorderLayout.EAST);
        root.add(statusBar, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private JPanel construirePanneauAdministration() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JLabel lblTitre = new JLabel("Gestion des Comptes Utilisateurs & Empreintes Cryptographiques SHA-256 (RG-08)");
        lblTitre.setFont(UITheme.FONT_TITLE);
        lblTitre.setForeground(UITheme.PRIMARY_DARK);
        panel.add(lblTitre, BorderLayout.NORTH);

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
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblForm = new JLabel("Créer un Nouveau Compte Utilisateur");
        lblForm.setFont(UITheme.FONT_SUBTITLE);
        lblForm.setForeground(UITheme.PRIMARY_DARK);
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
}
