package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Classe abstraite représentant toute personne physique au sein du système DentaGest.
 * Sert de classe mère pour {@link Patient} et {@link Utilisateur}.
 */
public abstract class Personne implements Serializable {

    private Integer id;
    private String nom;
    private String prenom;
    private String cin;
    private String telephone;
    private String email;
    private String adresse;

    protected Personne() {
    }

    protected Personne(Integer id, String nom, String prenom, String cin,
                       String telephone, String email, String adresse) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.cin = cin;
        this.telephone = telephone;
        this.email = email;
        this.adresse = adresse;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getCin() {
        return cin;
    }

    public void setCin(String cin) {
        this.cin = cin;
    }

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAdresse() {
        return adresse;
    }

    public void setAdresse(String adresse) {
        this.adresse = adresse;
    }

    /**
     * Retourne le nom complet formaté (NOM Prénom).
     */
    public String getNomComplet() {
        String n = nom != null ? nom.toUpperCase() : "";
        String p = prenom != null ? prenom : "";
        return (n + " " + p).trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Personne personne = (Personne) o;
        if (id != null && personne.id != null) {
            return Objects.equals(id, personne.id);
        }
        return Objects.equals(cin, personne.cin);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(cin);
    }

    @Override
    public String toString() {
        return getNomComplet() + (cin != null ? " (" + cin + ")" : "");
    }
}
