package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Fenêtre d'authentification à deux colonnes de DentaGest.
 * Conçue avec une mise en page architecturale sobre et des dimensions explicites
 * garantissant l'absence totale de coupure de texte sur toutes les échelles DPI Windows.
 */
public class LoginFrame extends JFrame {

    private static final int FORM_WIDTH = 372;

    private final AuthentificationService authService;
    private final JTextField txtUsername = new JTextField();
    private final JPasswordField txtPassword = new JPasswordField();
    private final JLabel lblMessage = new JLabel(" ");
    private final JButton btnConnexion = UITheme.creerBouton("Se connecter", UITheme.PRIMARY);

    public LoginFrame(AuthentificationService authService) {
        this.authService = authService;
        setTitle("DentaGest — Authentification");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        initialiserInterface();
        pack();
        setLocationRelativeTo(null);
        setResizable(false);
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setPreferredSize(new Dimension(860, 540));

        // 1. Colonne gauche (360px) : Panneau éditorial sobre
        JPanel leftPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

                int w = getWidth();
                int h = getHeight();

                // Fond ardoise profond (#0F172A)
                g2.setColor(UITheme.PRIMARY_DARK);
                g2.fillRect(0, 0, w, h);

                // Bordure droite subtile 1px
                g2.setColor(new Color(30, 41, 59));
                g2.drawLine(w - 1, 0, w - 1, h);

                int padX = 40;

                // En-tête : Emblème + Nom de l'application
                g2.setColor(UITheme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(padX, 42, 30, 30, 8, 8));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Line2D.Float(padX + 15, 49, padX + 15, 65));
                g2.draw(new Line2D.Float(padX + 7, 57, padX + 23, 57));

                g2.setFont(new Font("Segoe UI", Font.BOLD, 18));
                g2.setColor(Color.WHITE);
                g2.drawString("DentaGest", padX + 42, 63);

                // Titre éditorial central
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                g2.setColor(new Color(56, 189, 248));
                g2.drawString("PLATEFORME CLINIQUE", padX, 148);

                g2.setFont(new Font("Segoe UI", Font.BOLD, 24));
                g2.setColor(Color.WHITE);
                g2.drawString("Gestion de Cabinet", padX, 180);
                g2.drawString("Dentaire", padX, 210);

                // Filet d'accentuation
                g2.setColor(UITheme.PRIMARY);
                g2.fillRect(padX, 228, 36, 3);

                // Liste structurée des modules métiers
                dessinerElementModule(g2, padX, 272, "01", "Dossiers & Suivi Patients",
                        "Fiches cliniques, antécédents et recherche");
                dessinerElementModule(g2, padX, 334, "02", "Agenda & Consultations",
                        "Planification par praticien, actes et ordonnances");
                dessinerElementModule(g2, padX, 396, "03", "Caisse & Facturation",
                        "Encaissements transactionnels et statistiques");

                // Ligne de séparation bas de page
                g2.setColor(new Color(30, 41, 59));
                g2.drawLine(padX, h - 72, w - padX, h - 72);

                // Indicateur de base de données en bas
                boolean dbOk = DatabaseConnection.isDatabaseAvailable();
                g2.setColor(dbOk ? new Color(16, 185, 129) : new Color(56, 189, 248));
                g2.fillOval(padX, h - 46, 8, 8);

                g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                g2.setColor(new Color(148, 163, 184));
                String etatDb = dbOk
                        ? "MySQL 8 connecté (mode persistant)"
                        : "Mode autonome en mémoire actif";
                g2.drawString(etatDb, padX + 16, h - 38);

                g2.dispose();
            }

            private void dessinerElementModule(Graphics2D g2, int x, int y, String num, String titre, String desc) {
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                g2.setColor(new Color(56, 189, 248));
                g2.drawString(num, x, y);

                g2.setFont(new Font("Segoe UI", Font.BOLD, 13));
                g2.setColor(new Color(241, 245, 249));
                g2.drawString(titre, x + 26, y);

                g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                g2.setColor(new Color(148, 163, 184));
                g2.drawString(desc, x + 26, y + 18);
            }
        };
        leftPanel.setPreferredSize(new Dimension(360, 540));

        // 2. Colonne droite (500px) : Formulaire d'authentification spacieux
        JPanel rightPanel = new JPanel(new BorderLayout());
        rightPanel.setBackground(Color.WHITE);
        rightPanel.setPreferredSize(new Dimension(500, 540));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(48, 64, 34, 64));

        JPanel formCol = new JPanel();
        formCol.setOpaque(false);
        formCol.setLayout(new BoxLayout(formCol, BoxLayout.Y_AXIS));

        JLabel lblTitre = new JLabel("Connexion");
        lblTitre.setFont(new Font("Segoe UI", Font.BOLD, 24));
        lblTitre.setForeground(UITheme.TEXT_DARK);
        fixerLargeur(lblTitre, 32);

        JLabel lblSousTitre = new JLabel("Entrez vos identifiants pour accéder à votre session");
        lblSousTitre.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblSousTitre.setForeground(UITheme.TEXT_MUTED);
        fixerLargeur(lblSousTitre, 22);

        formCol.add(lblTitre);
        formCol.add(Box.createVerticalStrut(4));
        formCol.add(lblSousTitre);
        formCol.add(Box.createVerticalStrut(32));

        // Champ Identifiant
        JLabel lblUser = UITheme.creerLabelObligatoire("Identifiant");
        fixerLargeur(lblUser, 22);
        formCol.add(lblUser);
        formCol.add(Box.createVerticalStrut(6));

        txtUsername.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        fixerLargeur(txtUsername, 40);
        txtUsername.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nom d'utilisateur (ex: dr.ayoub)");
        txtUsername.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        formCol.add(txtUsername);
        formCol.add(Box.createVerticalStrut(18));

        // Champ Mot de passe
        JLabel lblPass = UITheme.creerLabelObligatoire("Mot de passe");
        fixerLargeur(lblPass, 22);
        formCol.add(lblPass);
        formCol.add(Box.createVerticalStrut(6));

        txtPassword.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        fixerLargeur(txtPassword, 40);
        txtPassword.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Mot de passe");
        txtPassword.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        formCol.add(txtPassword);
        formCol.add(Box.createVerticalStrut(10));

        // Message d'erreur ou d'état
        lblMessage.setFont(UITheme.FONT_SMALL);
        lblMessage.setForeground(UITheme.DANGER);
        fixerLargeur(lblMessage, 20);
        formCol.add(lblMessage);
        formCol.add(Box.createVerticalStrut(10));

        // Bouton principal Se connecter (hauteur fixe 42px garantie)
        fixerLargeur(btnConnexion, 42);
        formCol.add(btnConnexion);

        rightPanel.add(formCol, BorderLayout.CENTER);

        // Sélecteur de profils de démonstration en bas à droite
        JPanel demoFooter = new JPanel(new BorderLayout(0, 10));
        demoFooter.setOpaque(false);
        demoFooter.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(16, 0, 0, 0)
        ));

        JLabel lblDemo = new JLabel("Comptes de démonstration (connexion en un clic) :");
        lblDemo.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblDemo.setForeground(UITheme.TEXT_MUTED);
        demoFooter.add(lblDemo, BorderLayout.NORTH);

        JPanel pillsGrid = new JPanel(new GridLayout(1, 4, 8, 0));
        pillsGrid.setOpaque(false);
        pillsGrid.setPreferredSize(new Dimension(FORM_WIDTH, 34));
        pillsGrid.add(creerBoutonCompte("Dr. Ayoub", "dr.ayoub", "dent123"));
        pillsGrid.add(creerBoutonCompte("Dr. Alami", "dr.alami", "dent123"));
        pillsGrid.add(creerBoutonCompte("Secrétaire", "sec.salma", "sec123"));
        pillsGrid.add(creerBoutonCompte("Admin", "admin", "admin123"));
        demoFooter.add(pillsGrid, BorderLayout.CENTER);

        rightPanel.add(demoFooter, BorderLayout.SOUTH);

        root.add(leftPanel, BorderLayout.WEST);
        root.add(rightPanel, BorderLayout.CENTER);

        btnConnexion.addActionListener(e -> lancerAuthentification());
        txtPassword.addActionListener(e -> lancerAuthentification());

        setContentPane(root);
    }

    private void fixerLargeur(JComponent comp, int hauteur) {
        Dimension dim = new Dimension(FORM_WIDTH, hauteur);
        comp.setPreferredSize(dim);
        comp.setMinimumSize(dim);
        comp.setMaximumSize(dim);
        comp.setAlignmentX(Component.LEFT_ALIGNMENT);
    }

    private JButton creerBoutonCompte(String label, String user, String pass) {
        JButton btn = new JButton(label);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setFocusPainted(false);
        btn.putClientProperty(FlatClientProperties.STYLE,
                "arc: 6; background: #F8FAFC; foreground: #334155; "
                        + "hoverBackground: #E2E8F0; borderColor: #CBD5E1; borderWidth: 1; "
                        + "focusWidth: 0; margin: 4,4,4,4");
        btn.addActionListener(e -> {
            txtUsername.setText(user);
            txtPassword.setText(pass);
            lancerAuthentification();
        });
        return btn;
    }

    private void lancerAuthentification() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        btnConnexion.setEnabled(false);
        lblMessage.setForeground(UITheme.TEXT_MUTED);
        lblMessage.setText("Vérification des identifiants...");

        SwingWorker<Utilisateur, Void> worker = new SwingWorker<>() {
            @Override
            protected Utilisateur doInBackground() throws Exception {
                return authService.authentifier(username, password);
            }

            @Override
            protected void done() {
                btnConnexion.setEnabled(true);
                try {
                    Utilisateur connecte = get();
                    MainFrame mainFrame = new MainFrame(authService, connecte);
                    mainFrame.setVisible(true);
                    dispose();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    lblMessage.setForeground(UITheme.DANGER);
                    if (cause instanceof AuthentificationException) {
                        lblMessage.setText(cause.getMessage());
                    } else {
                        lblMessage.setText("Erreur : " + cause.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }
}
