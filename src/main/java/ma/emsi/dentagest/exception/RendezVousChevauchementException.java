package ma.emsi.dentagest.exception;

/**
 * Exception métier levée lorsqu'un rendez-vous chevauche un créneau horaire
 * déjà réservé dans l'agenda du même dentiste.
 */
public class RendezVousChevauchementException extends Exception {

    public RendezVousChevauchementException(String message) {
        super(message);
    }

    public RendezVousChevauchementException(String message, Throwable cause) {
        super(message, cause);
    }
}
