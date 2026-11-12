package ma.emsi.dentagest.model;

/**
 * Types de documents médicaux générés par le cabinet.
 */
public enum TypeDocumentMedical {
    ORDONNANCE("Ordonnance Médicale"),
    CERTIFICAT_MEDICAL("Certificat Médical de Repos");

    private final String libelle;

    TypeDocumentMedical(String libelle) {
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
