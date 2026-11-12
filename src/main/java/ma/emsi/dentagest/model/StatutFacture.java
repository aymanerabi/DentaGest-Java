package ma.emsi.dentagest.model;

/**
 * États de règlement d'une facture patient.
 */
public enum StatutFacture {
    NON_PAYEE("Non payée"),
    PARTIELLEMENT_PAYEE("Partiellement payée"),
    PAYEE("Payée"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutFacture(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
