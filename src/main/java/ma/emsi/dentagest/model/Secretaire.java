package ma.emsi.dentagest.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entité représentant une Secrétaire Médicale du cabinet dentaire.
 * Hérite de {@link Utilisateur}.
 */
public class Secretaire extends Utilisateur {

    private String poste;
    private BigDecimal prime;

    public Secretaire() {
        super();
        setRole(RoleUtilisateur.SECRETAIRE);
        this.prime = BigDecimal.ZERO;
    }

    public Secretaire(Integer id, String nom, String prenom, String cin,
                      String telephone, String email, String adresse,
                      String username, String passwordHash,
                      String poste, BigDecimal prime,
                      boolean actif, LocalDateTime dateCreation) {
        super(id, nom, prenom, cin, telephone, email, adresse,
                username, passwordHash, RoleUtilisateur.SECRETAIRE, actif, dateCreation);
        this.poste = poste;
        this.prime = prime != null ? prime : BigDecimal.ZERO;
    }

    public String getPoste() {
        return poste;
    }

    public void setPoste(String poste) {
        this.poste = poste;
    }

    public BigDecimal getPrime() {
        return prime;
    }

    public void setPrime(BigDecimal prime) {
        this.prime = prime;
    }

    @Override
    public String toString() {
        return getNomComplet() + " - " + (poste != null ? poste : "Secrétaire");
    }
}
