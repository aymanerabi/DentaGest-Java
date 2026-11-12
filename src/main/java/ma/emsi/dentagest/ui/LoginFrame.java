package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;

/**
 * Fenêtre d'authentification sécurisée (Login) de DentaGest.
 * Vérifie l'identifiant et le mot de passe haché (SHA-256 selon RG-08) dans un thread
 * {@link SwingWorker} afin de ne jamais figer l'interface graphique.
 */
public class LoginFrame extends JFrame {

    private final AuthentificationService authService;
    private final JTextField txtUsername = new JTextField(20);
    private final JPasswordField txtPassword = new JPasswordField(20);
    private final JLabel lblMessage = new JLabel(" ");
    private final JButton btnConnexion = UITheme.creerBouton("Se connecter", UITheme.PRIMARY);

    public LoginFrame(AuthentificationService authService) {
        this.authService = authService;
        setTitle("DentaGest - Authentification Sécurisée");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(520, 470);
        setLocationRelativeTo(null);
        setResizable(false);
        initialiserInterface();
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UITheme.BG_LIGHT);

        // En-tête médical
        JPanel header = new JPanel(new GridLayout(3, 1, 2, 2));
        header.setBackground(UITheme.PRIMARY_DARK);
        header.setBorder(BorderFactory.createEmptyBorder(20, 25, 18, 25));

        JLabel lblTitre = new JLabel("DENTAGEST", SwingConstants.CENTER);
        lblTitre.setFont(new Font("Segoe UI", Font.BOLD, 26));
        lblTitre.setForeground(Color.WHITE);

        JLabel lblSousTitre = new JLabel("Système Informatisé de Gestion de Cabinet Dentaire", SwingConstants.CENTER);
        lblSousTitre.setFont(UITheme.FONT_REGULAR);
        lblSousTitre.setForeground(new Color(210, 235, 245));

        String modeDb = DatabaseConnection.isDatabaseAvailable()
                ? "Connecté à MySQL 8 (localhost:3306/dentagest)"
                : "Mode Autonome Actif (Jeu de test préchargé - MySQL hors ligne)";
        JLabel lblMode = new JLabel(modeDb, SwingConstants.CENTER);
        lblMode.setFont(UITheme.FONT_SMALL);
        lblMode.setForeground(new Color(165, 235, 215));

        header.add(lblTitre);
        header.add(lblSousTitre);
        header.add(lblMode);
        root.add(header, BorderLayout.NORTH);

        // Formulaire central
        JPanel formCard = new JPanel(new GridBagLayout());
        formCard.setBackground(Color.WHITE);
        formCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(20, 35, 15, 35),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                        BorderFactory.createEmptyBorder(20, 25, 20, 25)
                )
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        gbc.gridx = 0;
        gbc.gridy = 0;
        formCard.add(UITheme.creerLabelObligatoire("Nom d'utilisateur :"), gbc);

        gbc.gridy = 1;
        txtUsername.setFont(UITheme.FONT_REGULAR);
        txtUsername.setBorder(UITheme.bordureChampNormal());
        formCard.add(txtUsername, gbc);

        gbc.gridy = 2;
        formCard.add(UITheme.creerLabelObligatoire("Mot de passe :"), gbc);

        gbc.gridy = 3;
        txtPassword.setFont(UITheme.FONT_REGULAR);
        txtPassword.setBorder(UITheme.bordureChampNormal());
        formCard.add(txtPassword, gbc);

        gbc.gridy = 4;
        lblMessage.setFont(UITheme.FONT_SMALL);
        lblMessage.setForeground(UITheme.DANGER);
        lblMessage.setHorizontalAlignment(SwingConstants.CENTER);
        formCard.add(lblMessage, gbc);

        gbc.gridy = 5;
        btnConnexion.setPreferredSize(new Dimension(200, 38));
        formCard.add(btnConnexion, gbc);

        root.add(formCard, BorderLayout.CENTER);

        // Barre d'accès rapide pour démonstration / soutenance des 3 profils RBAC
        JPanel demoPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 10));
        demoPanel.setBackground(UITheme.BG_LIGHT);
        demoPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                " Accès rapide Soutenance (Profils RBAC) "
        ));

        JButton btnAdmin = creerBoutonDemo("Admin (admin)", "admin", "admin123");
        JButton btnDentAyoub = creerBoutonDemo("Dr. Ayoub (dr.ayoub)", "dr.ayoub", "dent123");
        JButton btnDent1 = creerBoutonDemo("Dr. Alami (dr.alami)", "dr.alami", "dent123");
        JButton btnSec = creerBoutonDemo("Secrétaire (sec.salma)", "sec.salma", "sec123");

        demoPanel.add(btnAdmin);
        demoPanel.add(btnDentAyoub);
        demoPanel.add(btnDent1);
        demoPanel.add(btnSec);

        root.add(demoPanel, BorderLayout.SOUTH);

        btnConnexion.addActionListener(e -> lancerAuthentification());
        txtPassword.addActionListener(e -> lancerAuthentification());

        setContentPane(root);
    }

    private JButton creerBoutonDemo(String label, String user, String pass) {
        JButton btn = new JButton(label);
        btn.setFont(UITheme.FONT_SMALL);
        btn.setFocusPainted(false);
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

        txtUsername.setBorder(username.isEmpty() ? UITheme.bordureChampErreur() : UITheme.bordureChampNormal());
        txtPassword.setBorder(password.isEmpty() ? UITheme.bordureChampErreur() : UITheme.bordureChampNormal());

        btnConnexion.setEnabled(false);
        lblMessage.setForeground(UITheme.PRIMARY);
        lblMessage.setText("Vérification des identifiants en cours...");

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
                        lblMessage.setText("Erreur d'authentification : " + cause.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }
}
