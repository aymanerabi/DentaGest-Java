package ma.emsi.dentagest.exception;

/**
 * Exception métier levée lors d'un échec d'authentification (identifiant inconnu,
 * mot de passe erroné ou compte désactivé).
 */
public class AuthentificationException extends Exception {

    public AuthentificationException(String message) {
        super(message);
    }

    public AuthentificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
