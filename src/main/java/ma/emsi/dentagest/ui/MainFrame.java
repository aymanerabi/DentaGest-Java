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
        panel.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel lblTitre = new JLabel("Gestion des Comptes Utilisateurs & Empreintes Cryptographiques SHA-256 (RG-08)");
        lblTitre.setFont(UITheme.FONT_TITLE);
        lblTitre.setForeground(UITheme.PRIMARY_DARK);
        panel.add(lblTitre, BorderLayout.NORTH);

        String[] cols = {"ID", "Nom Complet", "CIN", "Identifiant", "Rôle RBAC", "Empreinte SHA-256 (RG-08)", "Statut"};
        var model = new javax.swing.table.DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        for (Utilisateur u : authService.listerTousLesUtilisateurs()) {
            model.addRow(new Object[]{
                    u.getId(),
                    u.getNomComplet(),
                    u.getCin(),
                    u.getUsername(),
                    u.getRole().getLibelle(),
                    u.getPasswordHash(),
                    u.isActif() ? "Actif" : "Désactivé"
            });
        }
        JTable tableUsers = new JTable(model);
        UITheme.styliserTable(tableUsers);
        tableUsers.getColumnModel().getColumn(0).setMaxWidth(50);

        panel.add(new JScrollPane(tableUsers), BorderLayout.CENTER);
        return panel;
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
