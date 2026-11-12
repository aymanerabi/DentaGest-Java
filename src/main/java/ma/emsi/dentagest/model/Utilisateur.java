package ma.emsi.dentagest.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Classe abstraite représentant un membre du personnel du cabinet ayant un accès à l'application.
 * Hérite de {@link Personne} et est spécialisée par {@link Dentiste}, {@link Secretaire} et {@link Administrateur}.
 */
public abstract class Utilisateur extends Personne {

    private String username;
    private String passwordHash;
    private RoleUtilisateur role;
    private boolean actif;
    private LocalDateTime dateCreation;

    protected Utilisateur() {
        super();
        this.actif = true;
        this.dateCreation = LocalDateTime.now();
    }

    protected Utilisateur(Integer id, String nom, String prenom, String cin,
                          String telephone, String email, String adresse,
                          String username, String passwordHash, RoleUtilisateur role,
                          boolean actif, LocalDateTime dateCreation) {
        super(id, nom, prenom, cin, telephone, email, adresse);
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.actif = actif;
        this.dateCreation = dateCreation != null ? dateCreation : LocalDateTime.now();
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public RoleUtilisateur getRole() {
        return role;
    }

    public void setRole(RoleUtilisateur role) {
        this.role = role;
    }

    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Utilisateur that)) return false;
        if (getId() != null && that.getId() != null) {
            return Objects.equals(getId(), that.getId());
        }
        return Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return getId() != null ? Objects.hash(getId()) : Objects.hash(username);
    }
}
