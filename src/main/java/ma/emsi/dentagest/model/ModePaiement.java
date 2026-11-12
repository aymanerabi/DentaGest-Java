package ma.emsi.dentagest.model;

/**
 * Moyens de paiement acceptés à la caisse du cabinet.
 */
public enum ModePaiement {
    ESPECES("Espèces"),
    CARTE_BANCAIRE("Carte Bancaire"),
    CHEQUE("Chèque"),
    VIREMENT("Virement Bancaire");

    private final String libelle;

    ModePaiement(String libelle) {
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
