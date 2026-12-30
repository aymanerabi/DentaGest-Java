package ma.emsi.dentagest.model;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/**
 * Entité représentant le dossier administratif et médical d'un patient du cabinet.
 * Hérite de {@link Personne}.
 */
public class Patient extends Personne {

    private String numeroDossier;
    private LocalDate dateNaissance;
    private String sexe; // "M" ou "F"
    private String groupeSanguin;
    private String assurance;
    private String antecedentsMedicaux;
    private String allergies;
    private LocalDate dateInscription;
    private boolean archive;

    public Patient() {
        super();
        this.dateInscription = LocalDate.now();
        this.groupeSanguin = "O+";
        this.assurance = "Aucune";
        this.sexe = "M";
    }

    public Patient(Integer id, String numeroDossier, String nom, String prenom, String cin,
                   LocalDate dateNaissance, String sexe, String telephone, String email,
                   String adresse, String groupeSanguin, String assurance,
                   String antecedentsMedicaux, String allergies, LocalDate dateInscription) {
        super(id, nom, prenom, cin, telephone, email, adresse);
        this.numeroDossier = numeroDossier;
        this.dateNaissance = dateNaissance;
        this.sexe = sexe;
        this.groupeSanguin = groupeSanguin;
        this.assurance = assurance;
        this.antecedentsMedicaux = antecedentsMedicaux;
        this.allergies = allergies;
        this.dateInscription = dateInscription != null ? dateInscription : LocalDate.now();
    }

    public String getNumeroDossier() {
        return numeroDossier;
    }

    public void setNumeroDossier(String numeroDossier) {
        this.numeroDossier = numeroDossier;
    }

    public LocalDate getDateNaissance() {
        return dateNaissance;
    }

    public void setDateNaissance(LocalDate dateNaissance) {
        this.dateNaissance = dateNaissance;
    }

    public String getSexe() {
        return sexe;
    }

    public void setSexe(String sexe) {
        this.sexe = sexe;
    }

    public String getGroupeSanguin() {
        return groupeSanguin;
    }

    public void setGroupeSanguin(String groupeSanguin) {
        this.groupeSanguin = groupeSanguin;
    }

    public String getAssurance() {
        return assurance;
    }

    public void setAssurance(String assurance) {
        this.assurance = assurance;
    }

    public String getAntecedentsMedicaux() {
        return antecedentsMedicaux;
    }

    public void setAntecedentsMedicaux(String antecedentsMedicaux) {
        this.antecedentsMedicaux = antecedentsMedicaux;
    }

    public String getAllergies() {
        return allergies;
    }

    public void setAllergies(String allergies) {
        this.allergies = allergies;
    }

    public LocalDate getDateInscription() {
        return dateInscription;
    }

    public void setDateInscription(LocalDate dateInscription) {
        this.dateInscription = dateInscription;
    }

    public boolean isArchive() {
        return archive;
    }

    public void setArchive(boolean archive) {
        this.archive = archive;
    }

    /**
     * Calcule l'âge du patient en années révolues.
     */
    public int getAge() {
        if (dateNaissance == null) {
            return 0;
        }
        return Period.between(dateNaissance, LocalDate.now()).getYears();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Patient patient)) return false;
        if (getId() != null && patient.getId() != null) {
            return Objects.equals(getId(), patient.getId());
        }
        return Objects.equals(numeroDossier, patient.numeroDossier)
                && Objects.equals(getCin(), patient.getCin());
    }

    @Override
    public int hashCode() {
        return getId() != null ? Objects.hash(getId()) : Objects.hash(numeroDossier, getCin());
    }

    @Override
    public String toString() {
        return (numeroDossier != null ? "[" + numeroDossier + "] " : "") + getNomComplet();
    }
}
