package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;

/**
 * Fenêtre d'authentification éditoriale à deux colonnes (split 45 % / 55 %).
 * - Gauche (45 %) : Photographie plein cadre {@link CoverImagePanel} avec dégradé sombre (scrim).
 * - Droite (55 %) : Formulaire épuré sans sous-titre superflu, boutons de démonstration équilibrés
 *   sans troncature et indicateur discret d'état mémoire/base en bas à droite (11px).
 */
public class LoginFrame extends JFrame {

    private static final int WINDOW_WIDTH = 920;
    private static final int WINDOW_HEIGHT = 560;
    private static final int LEFT_WIDTH = 414;   // Exactement 45 % de 920px
    private static final int RIGHT_WIDTH = WINDOW_WIDTH - LEFT_WIDTH; // 506px (55 %)
    private static final int FORM_WIDTH = 418;   // 506 - 2 * 44px de marges latérales

    private final AuthentificationService authService;
    private final RoundedTextField txtUsername = new RoundedTextField()
            .withPlaceholder("Ex : ayoub, ibtissam, adam")
            .withClearButton(true);
    private final JPasswordField txtPassword = new JPasswordField();
    private final JLabel lblMessage = new JLabel(" ");
    private final RoundedButton btnConnexion = new RoundedButton("Se connecter", RoundedButton.Variant.PRIMARY);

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
        JPanel root = new JPanel(new GridBagLayout());
        root.setPreferredSize(new Dimension(WINDOW_WIDTH, WINDOW_HEIGHT));

        // 1. Colonne gauche (45 %) : Photographie plein cadre + scrim éditorial
        BrandPanel leftCover = new BrandPanel(
                "DentaGest",
                "Gestion de cabinet dentaire"
        );
        leftCover.setPreferredSize(new Dimension(LEFT_WIDTH, WINDOW_HEIGHT));
        leftCover.setMinimumSize(new Dimension(LEFT_WIDTH, WINDOW_HEIGHT));

        // 2. Colonne droite (55 %) : Formulaire épuré
        JPanel rightPanel = new JPanel(new BorderLayout(0, 0));
        rightPanel.setBackground(Theme.CARD_BG);
        rightPanel.setPreferredSize(new Dimension(RIGHT_WIDTH, WINDOW_HEIGHT));
        rightPanel.setMinimumSize(new Dimension(RIGHT_WIDTH, WINDOW_HEIGHT));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(60, 44, 18, 44));

        JPanel formCol = new JPanel();
        formCol.setOpaque(false);
        formCol.setLayout(new BoxLayout(formCol, BoxLayout.Y_AXIS));

        JLabel lblTitre = new JLabel("Connexion");
        lblTitre.setFont(Theme.FONT_DISPLAY_XL);
        lblTitre.setForeground(Theme.TEXT_DARK);
        fixerLargeur(lblTitre, 40);

        formCol.add(lblTitre);
        formCol.add(Box.createVerticalStrut(34));

        // Champ Identifiant (sans astérisque rouge parasite)
        JLabel lblUser = Theme.createFormLabel("Identifiant");
        fixerLargeur(lblUser, 20);
        formCol.add(lblUser);
        formCol.add(Box.createVerticalStrut(6));

        fixerLargeur(txtUsername, 40);
        formCol.add(txtUsername);
        formCol.add(Box.createVerticalStrut(20));

        // Champ Mot de passe
        JLabel lblPass = Theme.createFormLabel("Mot de passe");
        fixerLargeur(lblPass, 20);
        formCol.add(lblPass);
        formCol.add(Box.createVerticalStrut(6));

        txtPassword.setFont(Theme.FONT_UI_REGULAR);
        txtPassword.setForeground(Theme.TEXT_DARK);
        fixerLargeur(txtPassword, 40);
        txtPassword.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Mot de passe");
        txtPassword.putClientProperty(FlatClientProperties.STYLE,
                "arc: 8; borderColor: #C4CDC5; focusedBorderColor: #1D5B4E; focusWidth: 1; showRevealButton: true");
        formCol.add(txtPassword);
        formCol.add(Box.createVerticalStrut(10));

        // Message d'erreur ou de progression
        lblMessage.setFont(Theme.FONT_SMALL);
        lblMessage.setForeground(Theme.DANGER);
        fixerLargeur(lblMessage, 18);
        formCol.add(lblMessage);
        formCol.add(Box.createVerticalStrut(10));

        // Bouton principal d'action
        fixerLargeur(btnConnexion, 42);
        formCol.add(btnConnexion);

        rightPanel.add(formCol, BorderLayout.CENTER);

        // Pied de colonne droite : Comptes de démonstration sans troncature + statut discret 11px en bas à droite
        JPanel southStack = new JPanel(new BorderLayout(0, 14));
        southStack.setOpaque(false);

        JPanel demoFooter = new JPanel(new BorderLayout(0, 8));
        demoFooter.setOpaque(false);
        demoFooter.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 0, 0, 0)
        ));

        JLabel lblDemo = new JLabel("Comptes de démonstration");
        lblDemo.setFont(Theme.FONT_SMALL_MEDIUM);
        lblDemo.setForeground(Theme.TEXT_MUTED);
        demoFooter.add(lblDemo, BorderLayout.NORTH);

        JPanel pillsGrid = new JPanel(new GridLayout(1, 3, 8, 0));
        pillsGrid.setOpaque(false);
        pillsGrid.setPreferredSize(new Dimension(FORM_WIDTH, 34));
        pillsGrid.add(creerBoutonCompte("Ayoub · Dentiste", "ayoub", "dent123"));
        pillsGrid.add(creerBoutonCompte("Ibtissam · Secrétaire", "ibtissam", "sec123"));
        pillsGrid.add(creerBoutonCompte("Adam · Admin", "adam", "admin123"));
        demoFooter.add(pillsGrid, BorderLayout.CENTER);

        // Indicateur discret 11px dans le coin inférieur droit
        boolean dbOk = DatabaseConnection.isDatabaseAvailable();
        String texteStatut = dbOk ? "MySQL 8 connecté" : "Mode autonome en mémoire actif";
        Color dotColor = dbOk ? Theme.SUCCESS : Theme.TEXT_MUTED;

        JPanel statusCorner = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        statusCorner.setOpaque(false);
        JComponent statusDot = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                g2.setColor(dotColor);
                g2.fillOval(0, 2, 6, 6);
                g2.dispose();
            }
        };
        statusDot.setPreferredSize(new Dimension(6, 10));

        JLabel lblMode = new JLabel(texteStatut);
        lblMode.setFont(Theme.FONT_SMALL);
        lblMode.setForeground(Theme.TEXT_MUTED);

        statusCorner.add(statusDot);
        statusCorner.add(lblMode);

        southStack.add(demoFooter, BorderLayout.CENTER);
        southStack.add(statusCorner, BorderLayout.SOUTH);

        rightPanel.add(southStack, BorderLayout.SOUTH);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.45;
        root.add(leftCover, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.55;
        root.add(rightPanel, gbc);

        btnConnexion.addActionListener(e -> lancerAuthentification());
        txtUsername.addActionListener(e -> txtPassword.requestFocusInWindow());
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

    private RoundedButton creerBoutonCompte(String label, String user, String pass) {
        RoundedButton btn = new RoundedButton(label, RoundedButton.Variant.SUBTLE)
                .withFont(Theme.FONT_META)
                .withCompactPadding(5, 4)
                .withCornerRadius(Theme.RADIUS_SM);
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

        txtUsername.setError(false);
        btnConnexion.setEnabled(false);
        lblMessage.setForeground(Theme.TEXT_MUTED);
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
                    txtUsername.setError(true);
                    lblMessage.setForeground(Theme.DANGER);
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
