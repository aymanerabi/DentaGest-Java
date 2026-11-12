package ma.emsi.dentagest.model;

import java.time.LocalDateTime;

/**
 * Entité représentant un Administrateur du système DentaGest.
 * Hérite de {@link Utilisateur}.
 */
public class Administrateur extends Utilisateur {

    private int niveauAcces;

    public Administrateur() {
        super();
        setRole(RoleUtilisateur.ADMINISTRATEUR);
        this.niveauAcces = 3;
    }

    public Administrateur(Integer id, String nom, String prenom, String cin,
                          String telephone, String email, String adresse,
                          String username, String passwordHash,
                          int niveauAcces, boolean actif, LocalDateTime dateCreation) {
        super(id, nom, prenom, cin, telephone, email, adresse,
                username, passwordHash, RoleUtilisateur.ADMINISTRATEUR, actif, dateCreation);
        this.niveauAcces = niveauAcces;
    }

    public int getNiveauAcces() {
        return niveauAcces;
    }

    public void setNiveauAcces(int niveauAcces) {
        this.niveauAcces = niveauAcces;
    }

    @Override
    public String toString() {
        return getNomComplet() + " (Administrateur)";
    }
}
