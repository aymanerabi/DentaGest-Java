package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import ma.emsi.dentagest.model.RoleUtilisateur;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import javax.swing.table.TableColumnModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Fenêtre principale de DentaGest.
 * Intègre la barre latérale partagée {@link Sidebar}, un en-tête éditorial épuré
 * (sans sur-titre parasite ni point vert désaligné) et le routage RBAC par cartes.
 */
public class MainFrame extends JFrame {

    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final JLabel lblStatus = new JLabel("Prêt.");
    private final JLabel lblPageTitle = new JLabel("Tableau de bord");

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentCards = new JPanel(cardLayout);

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

        Rectangle usableBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int targetW = Math.min(1380, Math.max(1120, usableBounds.width - 28));
        int targetH = Math.min(840, Math.max(680, usableBounds.height - 28));
        setSize(targetW, targetH);
        setMinimumSize(new Dimension(1060, 650));
        setLocationRelativeTo(null);

        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Theme.BG_LIGHT);

        Sidebar sidebar = new Sidebar(
                authService,
                utilisateurConnecte,
                (cardKey, pageTitle) -> {
                    lblPageTitle.setText(pageTitle);
                    cardLayout.show(contentCards, cardKey);
                },
                this::seDeconnecter
        );
        root.add(sidebar, BorderLayout.WEST);

        JPanel mainArea = new JPanel(new BorderLayout(0, 0));
        mainArea.setBackground(Theme.BG_LIGHT);
        mainArea.add(construireTopBar(), BorderLayout.NORTH);

        Runnable synchroniserTousLesModules = this::synchroniserModules;

        dashboardPanel = new DashboardPanel(this::mettreAJourStatut);
        patientPanel = new PatientPanel(this::mettreAJourStatut, synchroniserTousLesModules);
        agendaPanel = new AgendaPanel(authService, utilisateurConnecte, this::mettreAJourStatut, synchroniserTousLesModules);
        caissePanel = new CaissePanel(this::mettreAJourStatut, synchroniserTousLesModules);

        contentCards.setBackground(Theme.BG_LIGHT);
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

    /**
     * Barre supérieure épurée (UNSLOP Rule 1) :
     * - Sans le sur-titre "CABINET · ACTIVITÉ DU JOUR"
     * - Sans le point vert désaligné à côté de la date
     */
    private JPanel construireTopBar() {
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Theme.BG_LIGHT);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(12, 24, 12, 24)
        ));

        lblPageTitle.setFont(Theme.FONT_DISPLAY);
        lblPageTitle.setForeground(Theme.TEXT_DARK);

        String dateJour = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH));
        JLabel lblDate = new JLabel(Character.toUpperCase(dateJour.charAt(0)) + dateJour.substring(1));
        lblDate.setFont(Theme.FONT_META);
        lblDate.setForeground(Theme.TEXT_MUTED);
        lblDate.setVerticalAlignment(SwingConstants.CENTER);

        topBar.add(lblPageTitle, BorderLayout.WEST);
        topBar.add(lblDate, BorderLayout.EAST);
        return topBar;
    }

    private JPanel construireStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Theme.CARD_BG);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(5, 24, 5, 24)
        ));

        lblStatus.setFont(Theme.FONT_SMALL);
        lblStatus.setForeground(Theme.TEXT_MUTED);

        String etatDb = DatabaseConnection.isDatabaseAvailable()
                ? "MySQL 8 connecté"
                : "Mode autonome en mémoire";
        JLabel lblDb = new JLabel(etatDb);
        lblDb.setFont(Theme.FONT_SMALL);
        lblDb.setForeground(Theme.TEXT_MUTED);

        statusBar.add(lblStatus, BorderLayout.WEST);
        statusBar.add(lblDb, BorderLayout.EAST);
        return statusBar;
    }

    private JPanel construirePanneauAdministration() {
        JPanel panel = new JPanel(new BorderLayout(16, 16));
        panel.setBackground(Theme.BG_LIGHT);
        panel.setBorder(Theme.createPageBorder());

        String[] cols = {"Nom complet", "CIN", "Téléphone", "Identifiant", "Rôle", "Empreinte SHA-256", "Statut"};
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
        Theme.styleTable(tableUsers);
        TableColumnModel cm = tableUsers.getColumnModel();
        cm.getColumn(0).setPreferredWidth(130);
        cm.getColumn(1).setPreferredWidth(85);
        cm.getColumn(2).setPreferredWidth(105);
        cm.getColumn(3).setPreferredWidth(95);
        cm.getColumn(4).setPreferredWidth(120);
        cm.getColumn(5).setPreferredWidth(180);
        cm.getColumn(6).setPreferredWidth(100);
        cm.getColumn(6).setMinWidth(95);

        JScrollPane scrollTable = new JScrollPane(tableUsers);
        scrollTable.setBorder(null);
        JPanel leftCard = Theme.createSectionCard(
                "Comptes utilisateurs enregistrés",
                null,
                scrollTable,
                null
        );

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Theme.CARD_BG);
        fields.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JComboBox<RoleUtilisateur> cbRole = new JComboBox<>(RoleUtilisateur.values());
        cbRole.setSelectedItem(RoleUtilisateur.DENTISTE);
        RoundedTextField txtNom = new RoundedTextField();
        RoundedTextField txtPrenom = new RoundedTextField();
        RoundedTextField txtCin = new RoundedTextField();
        RoundedTextField txtTel = new RoundedTextField("0661000000");
        RoundedTextField txtEmail = new RoundedTextField();
        RoundedTextField txtUsername = new RoundedTextField();
        JPasswordField txtPass = new JPasswordField();
        txtPass.putClientProperty(FlatClientProperties.STYLE, "arc: 8; showRevealButton: true");
        RoundedTextField txtSpecOuPoste = new RoundedTextField("Chirurgie Dentaire Générale");
        RoundedTextField txtOrdre = new RoundedTextField("ONMD-4010");

        int r = 0;
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Rôle RBAC"), cbRole);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Nom"), txtNom);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Prénom"), txtPrenom);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("N° CIN"), txtCin);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Téléphone"), txtTel);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Email"), txtEmail);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Identifiant"), txtUsername);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Mot de passe"), txtPass);
        ajouterChampAdmin(fields, gbc, r++, Theme.createFormLabel("Spécialité / Poste"), txtSpecOuPoste);
        ajouterChampAdmin(fields, gbc, r, Theme.createFormLabel("N° Ordre ONMD"), txtOrdre);

        JPanel footerBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        RoundedButton btnCreerCompte = new RoundedButton("Créer le compte", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY);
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
        JPanel rightCard = Theme.createSectionCard(
                "Nouveau compte utilisateur",
                null,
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
