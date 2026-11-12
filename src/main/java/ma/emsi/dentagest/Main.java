package ma.emsi.dentagest;

import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.ui.LoginFrame;
import ma.emsi.dentagest.ui.UITheme;

import javax.swing.*;

/**
 * Point d'entrée principal de l'application DentaGest.
 * Initialise le thème graphique Swing et lance la fenêtre d'authentification sécurisée
 * sur l'Event Dispatch Thread (EDT).
 */
public class Main {

    public static void main(String[] args) {
        UITheme.initialiserLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            AuthentificationService authService = new AuthentificationService();
            LoginFrame loginFrame = new LoginFrame(authService);
            loginFrame.setVisible(true);
        });
    }
}
