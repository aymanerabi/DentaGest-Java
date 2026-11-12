package ma.emsi.dentagest.exception;

/**
 * Exception métier levée lorsqu'un paiement est invalide (montant négatif ou nul,
 * dépassement du reste à payer de la facture, ou facture annulée).
 */
public class PaiementInvalideException extends Exception {

    public PaiementInvalideException(String message) {
        super(message);
    }

    public PaiementInvalideException(String message, Throwable cause) {
        super(message, cause);
    }
}
