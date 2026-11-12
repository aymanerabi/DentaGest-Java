package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Fenêtre d'authentification sobre et professionnelle de DentaGest.
 * Vérifie l'identifiant et l'empreinte SHA-256 (RG-08) de manière asynchrone via {@link SwingWorker}.
 */
public class LoginFrame extends JFrame {

    private final AuthentificationService authService;
    private final JTextField txtUsername = new JTextField(22);
    private final JPasswordField txtPassword = new JPasswordField(22);
    private final JLabel lblMessage = new JLabel(" ");
    private final JButton btnConnexion = UITheme.creerBouton("Se connecter", UITheme.PRIMARY);

    public LoginFrame(AuthentificationService authService) {
        this.authService = authService;
        setTitle("DentaGest — Authentification");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(480, 560);
        setLocationRelativeTo(null);
        setResizable(false);
        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(UITheme.BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        // Carte centrale blanche à bordure fine
        JPanel card = new JPanel(new BorderLayout(0, 18));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1),
                BorderFactory.createEmptyBorder(32, 36, 28, 36)
        ));
        card.setPreferredSize(new Dimension(410, 490));

        // 1. En-tête minimaliste avec emblème géométrique
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JPanel badgeIcon = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UITheme.PRIMARY);
                g2.fill(new RoundRectangle2D.Float(0, 0, 40, 40, 10, 10));
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(20, 12, 20, 28);
                g2.drawLine(12, 20, 28, 20);
                g2.dispose();
            }
        };
        badgeIcon.setOpaque(false);
        badgeIcon.setPreferredSize(new Dimension(40, 40));
        badgeIcon.setMaximumSize(new Dimension(40, 40));
        badgeIcon.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblTitre = new JLabel("DentaGest");
        lblTitre.setFont(new Font("Segoe UI", Font.BOLD, 22));
        lblTitre.setForeground(UITheme.TEXT_DARK);
        lblTitre.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblSousTitre = new JLabel("Système de gestion de cabinet dentaire");
        lblSousTitre.setFont(UITheme.FONT_REGULAR);
        lblSousTitre.setForeground(UITheme.TEXT_MUTED);
        lblSousTitre.setAlignmentX(Component.LEFT_ALIGNMENT);

        header.add(badgeIcon);
        header.add(Box.createVerticalStrut(14));
        header.add(lblTitre);
        header.add(Box.createVerticalStrut(3));
        header.add(lblSousTitre);
        card.add(header, BorderLayout.NORTH);

        // 2. Champs de saisie
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 0, 4, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        gbc.gridy = 0;
        form.add(UITheme.creerLabelObligatoire("Identifiant"), gbc);

        gbc.gridy = 1;
        txtUsername.setFont(UITheme.FONT_REGULAR);
        txtUsername.setPreferredSize(new Dimension(320, 38));
        txtUsername.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nom d'utilisateur");
        txtUsername.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        form.add(txtUsername, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(12, 0, 4, 0);
        form.add(UITheme.creerLabelObligatoire("Mot de passe"), gbc);

        gbc.gridy = 3;
        gbc.insets = new Insets(4, 0, 4, 0);
        txtPassword.setFont(UITheme.FONT_REGULAR);
        txtPassword.setPreferredSize(new Dimension(320, 38));
        txtPassword.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Mot de passe");
        txtPassword.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        form.add(txtPassword, gbc);

        gbc.gridy = 4;
        lblMessage.setFont(UITheme.FONT_SMALL);
        lblMessage.setForeground(UITheme.DANGER);
        form.add(lblMessage, gbc);

        gbc.gridy = 5;
        gbc.insets = new Insets(8, 0, 4, 0);
        btnConnexion.setPreferredSize(new Dimension(320, 40));
        form.add(btnConnexion, gbc);

        card.add(form, BorderLayout.CENTER);

        // 3. Pied de carte : Sélecteur discret de comptes de démonstration + état BD
        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_COLOR));

        JLabel lblComptes = new JLabel("Comptes d'essai :");
        lblComptes.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblComptes.setForeground(UITheme.TEXT_MUTED);
        lblComptes.setBorder(BorderFactory.createEmptyBorder(10, 0, 2, 0));
        footer.add(lblComptes, BorderLayout.NORTH);

        JPanel pillsGrid = new JPanel(new GridLayout(2, 2, 6, 6));
        pillsGrid.setOpaque(false);
        pillsGrid.add(creerBoutonCompte("Dr. Ayoub", "dr.ayoub", "dent123"));
        pillsGrid.add(creerBoutonCompte("Dr. Alami", "dr.alami", "dent123"));
        pillsGrid.add(creerBoutonCompte("Secrétaire", "sec.salma", "sec123"));
        pillsGrid.add(creerBoutonCompte("Administrateur", "admin", "admin123"));
        footer.add(pillsGrid, BorderLayout.CENTER);

        String etatDb = DatabaseConnection.isDatabaseAvailable()
                ? "MySQL 8 connecté (localhost:3306)"
                : "Base de données : Mode autonome en mémoire";
        JLabel lblDb = new JLabel(etatDb);
        lblDb.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblDb.setForeground(UITheme.TEXT_MUTED);
        lblDb.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        footer.add(lblDb, BorderLayout.SOUTH);

        card.add(footer, BorderLayout.SOUTH);
        root.add(card);

        btnConnexion.addActionListener(e -> lancerAuthentification());
        txtPassword.addActionListener(e -> lancerAuthentification());

        setContentPane(root);
    }

    private JButton creerBoutonCompte(String label, String user, String pass) {
        JButton btn = UITheme.creerBouton(label, UITheme.TEXT_MUTED);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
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
        lblMessage.setText("Vérification en cours...");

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
