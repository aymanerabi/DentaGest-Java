package ma.emsi.dentagest;

import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.ui.LoginFrame;
import ma.emsi.dentagest.ui.Theme;

import javax.swing.*;

/**
 * Point d'entrée principal de l'application DentaGest.
 * Initialise le système de design éditorial {@link Theme} et lance la fenêtre d'authentification
 * sur l'Event Dispatch Thread (EDT).
 */
public class Main {

    public static void main(String[] args) {
        Theme.initLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            AuthentificationService authService = new AuthentificationService();
            LoginFrame loginFrame = new LoginFrame(authService);
            loginFrame.setVisible(true);
        });
    }
}
