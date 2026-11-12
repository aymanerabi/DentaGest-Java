package ma.emsi.dentagest.model;

/**
 * Énumération des rôles utilisateurs au sein du cabinet dentaire DentaGest.
 */
public enum RoleUtilisateur {
    ADMINISTRATEUR("Administrateur"),
    DENTISTE("Chirurgien-Dentiste"),
    SECRETAIRE("Secrétaire Médicale");

    private final String libelle;

    RoleUtilisateur(String libelle) {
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
