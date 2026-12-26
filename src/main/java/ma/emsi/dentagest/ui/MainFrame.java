package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Fenêtre principale moderne de DentaGest avec navigation fluide inter-modules
 * (Patient → RDV, RDV → Consultation, Consultation → Caisse) et synchronisation temps réel avec la base SQL.
 */
public class MainFrame extends JFrame {

    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final JLabel lblStatus = new JLabel("Prêt.") {
        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width + 16, d.height);
        }
    };
    private final JLabel lblPageTitle = new JLabel("Tableau de bord") {
        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width + 24, d.height);
        }
    };

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentCards = new JPanel(cardLayout);

    private Sidebar sidebar;
    private DashboardPanel dashboardPanel;
    private PatientPanel patientPanel;
    private AgendaPanel agendaPanel;
    private ConsultationPanel consultationPanel;
    private CaissePanel caissePanel;
    private AdminPanel adminPanel;

    public MainFrame(AuthentificationService authService, Utilisateur utilisateurConnecte) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;

        setTitle("DentaGest — " + utilisateurConnecte.getNomComplet()
                + " (" + utilisateurConnecte.getRole().getLibelle() + ")");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Rectangle usableBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int targetW = Math.min(1440, Math.max(1180, usableBounds.width - 24));
        int targetH = Math.min(880, Math.max(700, usableBounds.height - 24));
        setSize(targetW, targetH);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);

        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Theme.BG_LIGHT);

        sidebar = new Sidebar(
                authService,
                utilisateurConnecte,
                (cardKey, pageTitle) -> {
                    lblPageTitle.setText(pageTitle);
                    lblPageTitle.revalidate();
                    cardLayout.show(contentCards, cardKey);
                },
                this::seDeconnecter
        );
        root.add(sidebar, BorderLayout.WEST);

        JPanel mainArea = new JPanel(new BorderLayout(0, 0));
        mainArea.setBackground(Theme.BG_LIGHT);
        mainArea.add(construireTopBar(), BorderLayout.NORTH);

        Runnable synchroniserTousLesModules = this::synchroniserModules;

        boolean canClinical = authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS");
        boolean canDeletePatient = utilisateurConnecte.getRole() != RoleUtilisateur.SECRETAIRE;

        dashboardPanel = new DashboardPanel(utilisateurConnecte, this::mettreAJourStatut, this::naviguerVers, this::ouvrirFactureDansCaisse);
        patientPanel = new PatientPanel(this::mettreAJourStatut, synchroniserTousLesModules,
                this::planifierRdvPourPatient, canClinical, canDeletePatient);
        agendaPanel = new AgendaPanel(authService, utilisateurConnecte, this::mettreAJourStatut,
                synchroniserTousLesModules, canClinical ? this::demarrerConsultationDepuisRdv : null);
        caissePanel = new CaissePanel(this::mettreAJourStatut, synchroniserTousLesModules);

        contentCards.setBackground(Theme.BG_LIGHT);
        contentCards.add(dashboardPanel, "DASHBOARD");
        contentCards.add(patientPanel, "PATIENTS");
        contentCards.add(agendaPanel, "AGENDA");

        if (authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            consultationPanel = new ConsultationPanel(authService, utilisateurConnecte,
                    this::mettreAJourStatut, synchroniserTousLesModules, this::ouvrirFactureDansCaisse);
            contentCards.add(consultationPanel, "CONSULTATIONS");
        }

        contentCards.add(caissePanel, "CAISSE");

        if (utilisateurConnecte.getRole() == RoleUtilisateur.ADMINISTRATEUR) {
            adminPanel = new AdminPanel(authService, utilisateurConnecte,
                    this::mettreAJourStatut, synchroniserTousLesModules);
            contentCards.add(adminPanel, "ADMIN");
        }

        mainArea.add(contentCards, BorderLayout.CENTER);
        mainArea.add(construireStatusBar(), BorderLayout.SOUTH);

        root.add(mainArea, BorderLayout.CENTER);
        setContentPane(root);
    }

    public void naviguerVers(String cardKey) {
        String title = sidebar.setActiveCard(cardKey);
        lblPageTitle.setText(title);
        lblPageTitle.revalidate();
        cardLayout.show(contentCards, cardKey);
    }

    private void planifierRdvPourPatient(Patient p) {
        naviguerVers("AGENDA");
        SwingUtilities.invokeLater(() -> agendaPanel.ouvrirNouveauRdvPourPatient(p));
    }

    private void demarrerConsultationDepuisRdv(RendezVous rdv) {
        if (consultationPanel == null) return;
        naviguerVers("CONSULTATIONS");
        SwingUtilities.invokeLater(() -> consultationPanel.ouvrirNouvelleConsultationPourRdv(rdv));
    }

    private void ouvrirFactureDansCaisse(Integer factureId) {
        naviguerVers("CAISSE");
        SwingUtilities.invokeLater(() -> caissePanel.selectionnerFactureParId(factureId));
    }

    private JPanel construireTopBar() {
        JPanel topBar = new JPanel(new BorderLayout(12, 0));
        topBar.setBackground(Theme.CARD_BG);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 24, 14, 24)
        ));

        lblPageTitle.setFont(Theme.FONT_DISPLAY);
        lblPageTitle.setForeground(Theme.TEXT_DARK);

        JPanel rightMeta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        rightMeta.setOpaque(false);

        String dateJour = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH));
        JLabel lblDate = new JLabel(Character.toUpperCase(dateJour.charAt(0)) + dateJour.substring(1)
                + "   ·   " + DatabaseConnection.getDatabaseModeLabel());
        lblDate.setFont(Theme.FONT_META);
        lblDate.setForeground(Theme.TEXT_MUTED);

        rightMeta.add(lblDate);

        topBar.add(lblPageTitle, BorderLayout.WEST);
        topBar.add(rightMeta, BorderLayout.EAST);
        return topBar;
    }

    private JPanel construireStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Theme.CARD_BG);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(6, 24, 6, 24)
        ));

        lblStatus.setFont(Theme.FONT_SMALL);
        lblStatus.setForeground(Theme.TEXT_MUTED);

        JLabel lblDb = new JLabel(DatabaseConnection.getDatabaseModeLabel()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(d.width + 12, d.height);
            }
        };
        lblDb.setFont(Theme.FONT_SMALL);
        lblDb.setForeground(Theme.TEXT_MUTED);

        statusBar.add(lblStatus, BorderLayout.WEST);
        statusBar.add(lblDb, BorderLayout.EAST);
        return statusBar;
    }

    private void synchroniserModules() {
        if (dashboardPanel != null) dashboardPanel.rafraichirDonneesAsynchrone();
        if (patientPanel != null) patientPanel.chargerPatientsAsynchrone();
        if (agendaPanel != null) agendaPanel.rechargerReferentielsEtAgenda();
        if (consultationPanel != null) consultationPanel.rechargerDonnees();
        if (caissePanel != null) caissePanel.rechargerDonneesCaisse();
        if (adminPanel != null) adminPanel.rechargerUtilisateurs();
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
