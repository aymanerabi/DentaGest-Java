package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.util.DatabaseConnection;

import javax.swing.*;
import java.awt.*;

/**
 * Fenêtre d'authentification moderne à deux colonnes (44 % / 56 %).
 * Se connecte à la base SQL réelle (MySQL 8 ou H2 local persistant).
 */
public class LoginFrame extends JFrame {

    private static final int WINDOW_WIDTH = 940;
    private static final int WINDOW_HEIGHT = 580;
    private static final int LEFT_WIDTH = 414;
    private static final int RIGHT_WIDTH = WINDOW_WIDTH - LEFT_WIDTH;
    private static final int FORM_WIDTH = 416;

    private final AuthentificationService authService;
    private final RoundedTextField txtUsername = new RoundedTextField()
            .withPlaceholder("Ex : ayoub, ibtissam, adam, aymane")
            .withClearButton(true);
    private final JPasswordField txtPassword = new JPasswordField();
    private final RoundedPanel errorBox = new RoundedPanel(new BorderLayout(8, 0), Theme.RADIUS_MD, Theme.DANGER_BG, Theme.DANGER_BORDER);
    private final JLabel lblMessage = new JLabel();
    private final RoundedButton btnConnexion = new RoundedButton("Se connecter", RoundedButton.Variant.PRIMARY);
    private Timer lockoutTimer;

    public LoginFrame(AuthentificationService authService) {
        this.authService = authService;
        setTitle("DentaGest — Connexion");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        initialiserInterface();
        pack();
        setLocationRelativeTo(null);
        setResizable(false);
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new GridBagLayout());
        root.setPreferredSize(new Dimension(WINDOW_WIDTH, WINDOW_HEIGHT));

        BrandPanel leftCover = new BrandPanel(
                "DentaGest",
                "Gestion de cabinet dentaire",
                "Dossiers médicaux, agenda praticiens, actes FDI et facturation persistés en base SQL."
        );
        leftCover.setPreferredSize(new Dimension(LEFT_WIDTH, WINDOW_HEIGHT));
        leftCover.setMinimumSize(new Dimension(LEFT_WIDTH, WINDOW_HEIGHT));

        JPanel rightPanel = new JPanel(new BorderLayout(0, 0));
        rightPanel.setBackground(Theme.CARD_BG);
        rightPanel.setPreferredSize(new Dimension(RIGHT_WIDTH, WINDOW_HEIGHT));
        rightPanel.setMinimumSize(new Dimension(RIGHT_WIDTH, WINDOW_HEIGHT));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(52, 54, 22, 54));

        JPanel formCol = new JPanel();
        formCol.setOpaque(false);
        formCol.setLayout(new BoxLayout(formCol, BoxLayout.Y_AXIS));

        JLabel lblTitre = new JLabel("Connexion");
        lblTitre.setFont(Theme.FONT_DISPLAY_XL);
        lblTitre.setForeground(Theme.TEXT_DARK);
        fixerLargeur(lblTitre, 34);

        JLabel lblSub = new JLabel("Identifiez-vous pour accéder à votre espace clinique.");
        lblSub.setFont(Theme.FONT_UI_REGULAR);
        lblSub.setForeground(Theme.TEXT_MUTED);
        fixerLargeur(lblSub, 22);

        formCol.add(lblTitre);
        formCol.add(Box.createVerticalStrut(4));
        formCol.add(lblSub);
        formCol.add(Box.createVerticalStrut(28));

        // Bannière d'erreur en ligne
        errorBox.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        lblMessage.setFont(Theme.FONT_META_SEMIBOLD);
        lblMessage.setForeground(Theme.DANGER);
        lblMessage.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 14, Theme.DANGER));
        lblMessage.setIconTextGap(8);
        errorBox.add(lblMessage, BorderLayout.CENTER);
        errorBox.setVisible(false);
        fixerLargeur(errorBox, 38);
        formCol.add(errorBox);
        formCol.add(Box.createVerticalStrut(10));

        // Champ Identifiant
        JLabel lblUser = Theme.createFormLabel("Identifiant");
        fixerLargeur(lblUser, 20);
        formCol.add(lblUser);
        formCol.add(Box.createVerticalStrut(6));

        fixerLargeur(txtUsername, 42);
        formCol.add(txtUsername);
        formCol.add(Box.createVerticalStrut(18));

        // Champ Mot de passe
        JLabel lblPass = Theme.createFormLabel("Mot de passe");
        fixerLargeur(lblPass, 20);
        formCol.add(lblPass);
        formCol.add(Box.createVerticalStrut(6));

        txtPassword.setFont(Theme.FONT_UI_REGULAR);
        txtPassword.setForeground(Theme.TEXT_DARK);
        fixerLargeur(txtPassword, 42);
        txtPassword.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Votre mot de passe");
        txtPassword.putClientProperty(FlatClientProperties.STYLE,
                "arc: 8; borderColor: #CBD5E1; focusedBorderColor: #0F766E; focusWidth: 1; showRevealButton: true");
        formCol.add(txtPassword);
        formCol.add(Box.createVerticalStrut(24));

        // Bouton principal
        fixerLargeur(btnConnexion, 44);
        formCol.add(btnConnexion);

        rightPanel.add(formCol, BorderLayout.CENTER);

        // Pied de colonne : Accès rapide + statut SQL réel
        JPanel southStack = new JPanel(new BorderLayout(0, 14));
        southStack.setOpaque(false);

        JPanel quickFooter = new JPanel(new BorderLayout(0, 8));
        quickFooter.setOpaque(false);
        quickFooter.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 0, 0, 0)
        ));

        JLabel lblQuick = new JLabel("Accès rapide (profils du cabinet)");
        lblQuick.setFont(Theme.FONT_SMALL_MEDIUM);
        lblQuick.setForeground(Theme.TEXT_MUTED);
        quickFooter.add(lblQuick, BorderLayout.NORTH);

        JPanel pillsGrid = new JPanel(new GridLayout(2, 2, 8, 8));
        pillsGrid.setOpaque(false);
        pillsGrid.setPreferredSize(new Dimension(FORM_WIDTH, 76));
        pillsGrid.add(creerBoutonCompte("Ayoub · Admin", "ayoub", "admin123"));
        pillsGrid.add(creerBoutonCompte("Adam · Dentiste", "adam", "dent123"));
        pillsGrid.add(creerBoutonCompte("Ibtissam · Secrétaire", "ibtissam", "sec123"));
        pillsGrid.add(creerBoutonCompte("Aymane · Admin", "aymane", "aymane123"));
        quickFooter.add(pillsGrid, BorderLayout.CENTER);

        JPanel statusCorner = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        statusCorner.setOpaque(false);
        PillBadge dbBadge = new PillBadge(DatabaseConnection.getDatabaseModeLabel(), PillBadge.Tone.SUCCESS, true);
        statusCorner.add(dbBadge);

        southStack.add(quickFooter, BorderLayout.CENTER);
        southStack.add(statusCorner, BorderLayout.SOUTH);

        rightPanel.add(southStack, BorderLayout.SOUTH);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.44;
        root.add(leftCover, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.56;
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
                .withFont(Theme.FONT_SMALL_MEDIUM)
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
        if (authService.estBloqueTemporairement()) {
            demarrerCompteAReboursBlocage();
            return;
        }
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        txtUsername.setError(false);
        errorBox.setVisible(false);
        btnConnexion.setEnabled(false);
        btnConnexion.setText("Connexion en cours...");

        SwingWorker<Utilisateur, Void> worker = new SwingWorker<>() {
            @Override
            protected Utilisateur doInBackground() throws Exception {
                return authService.authentifier(username, password);
            }

            @Override
            protected void done() {
                btnConnexion.setEnabled(true);
                btnConnexion.setText("Se connecter");
                try {
                    Utilisateur connecte = get();
                    if (lockoutTimer != null) lockoutTimer.stop();
                    MainFrame mainFrame = new MainFrame(authService, connecte);
                    mainFrame.setVisible(true);
                    dispose();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    txtUsername.setError(true);
                    lblMessage.setText(cause instanceof AuthentificationException
                            ? cause.getMessage()
                            : "Erreur : " + cause.getMessage());
                    errorBox.setVisible(true);
                    if (authService.estBloqueTemporairement()) {
                        demarrerCompteAReboursBlocage();
                    }
                    revalidate();
                    repaint();
                }
            }
        };
        worker.execute();
    }

    private void demarrerCompteAReboursBlocage() {
        if (lockoutTimer != null && lockoutTimer.isRunning()) {
            return;
        }
        txtUsername.setEnabled(false);
        txtPassword.setEnabled(false);
        btnConnexion.setEnabled(false);
        Runnable updateText = () -> {
            long restant = authService.getSecondesBlocageRestantes();
            if (restant <= 0) {
                if (lockoutTimer != null) lockoutTimer.stop();
                txtUsername.setEnabled(true);
                txtPassword.setEnabled(true);
                btnConnexion.setEnabled(true);
                btnConnexion.setText("Se connecter");
                errorBox.setVisible(false);
            } else {
                btnConnexion.setText("Bloqué (" + restant + " s)");
                lblMessage.setText("3 échecs consécutifs · Saisie bloquée pendant " + restant + " s (EF-01).");
                errorBox.setVisible(true);
            }
            revalidate();
            repaint();
        };
        updateText.run();
        lockoutTimer = new Timer(1000, e -> updateText.run());
        lockoutTimer.start();
    }
}
