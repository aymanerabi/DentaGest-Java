package ma.emsi.dentagest.model;

/**
 * Catégories cliniques des actes dentaires codifiés.
 */
public enum CategorieActe {
    CONSULTATION("Consultation & Bilan"),
    SOINS_CONSERVATEURS("Soins Conservateurs"),
    ENDODONTIE("Endodontie"),
    CHIRURGIE("Chirurgie Orale"),
    PROTHESE("Prothèse Dentaire"),
    PARODONTOLOGIE("Parodontologie"),
    ORTHODONTIE("Orthodontie"),
    RADIOLOGIE("Radiologie");

    private final String libelle;

    CategorieActe(String libelle) {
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
