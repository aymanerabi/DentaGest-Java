package ma.emsi.dentagest.model;

import java.time.LocalDateTime;

/**
 * Entité représentant un Chirurgien-Dentiste exerçant au cabinet.
 * Hérite de {@link Utilisateur}.
 */
public class Dentiste extends Utilisateur {

    private String specialite;
    private String numeroOrdre;

    public Dentiste() {
        super();
        setRole(RoleUtilisateur.DENTISTE);
    }

    public Dentiste(Integer id, String nom, String prenom, String cin,
                    String telephone, String email, String adresse,
                    String username, String passwordHash,
                    String specialite, String numeroOrdre,
                    boolean actif, LocalDateTime dateCreation) {
        super(id, nom, prenom, cin, telephone, email, adresse,
                username, passwordHash, RoleUtilisateur.DENTISTE, actif, dateCreation);
        this.specialite = specialite;
        this.numeroOrdre = numeroOrdre;
    }

    public String getSpecialite() {
        return specialite;
    }

    public void setSpecialite(String specialite) {
        this.specialite = specialite;
    }

    public String getNumeroOrdre() {
        return numeroOrdre;
    }

    public void setNumeroOrdre(String numeroOrdre) {
        this.numeroOrdre = numeroOrdre;
    }

    @Override
    public String toString() {
        return "Dr. " + getNomComplet() + (specialite != null && !specialite.isBlank() ? " (" + specialite + ")" : "");
    }
}
