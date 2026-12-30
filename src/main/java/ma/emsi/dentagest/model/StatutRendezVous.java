package ma.emsi.dentagest.model;

/**
 * États possibles d'un rendez-vous dans l'agenda d'un dentiste.
 */
public enum StatutRendezVous {
    PLANIFIE("Planifié"),
    CONFIRME("Confirmé"),
    EN_COURS("En cours"),
    TERMINE("Terminé"),
    ANNULE("Annulé"),
    PATIENT_ABSENT("Patient absent");

    private final String libelle;

    StatutRendezVous(String libelle) {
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
