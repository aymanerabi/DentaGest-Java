package ma.emsi.dentagest.exception;

/**
 * Exception métier levée lorsqu'une saisie utilisateur ne respecte pas les règles
 * de validation des données (champs obligatoires manquants, format CIN/téléphone invalide, etc.).
 */
public class ValidationException extends Exception {

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
