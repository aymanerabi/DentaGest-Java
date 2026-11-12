package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entité représentant un rendez-vous planifié entre un patient et un dentiste.
 */
public class RendezVous implements Serializable {

    private Integer id;
    private Integer patientId;
    private Patient patient;
    private Integer dentisteId;
    private Dentiste dentiste;
    private LocalDateTime dateHeureDebut;
    private int dureeMinutes;
    private String motif;
    private StatutRendezVous statut;
    private String notes;

    public RendezVous() {
        this.dureeMinutes = 30;
        this.statut = StatutRendezVous.PLANIFIE;
    }

    public RendezVous(Integer id, Integer patientId, Integer dentisteId,
                      LocalDateTime dateHeureDebut, int dureeMinutes,
                      String motif, StatutRendezVous statut, String notes) {
        this.id = id;
        this.patientId = patientId;
        this.dentisteId = dentisteId;
        this.dateHeureDebut = dateHeureDebut;
        this.dureeMinutes = dureeMinutes;
        this.motif = motif;
        this.statut = statut != null ? statut : StatutRendezVous.PLANIFIE;
        this.notes = notes;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getPatientId() {
        return patientId;
    }

    public void setPatientId(Integer patientId) {
        this.patientId = patientId;
    }

    public Patient getPatient() {
        return patient;
    }

    public void setPatient(Patient patient) {
        this.patient = patient;
        if (patient != null && patient.getId() != null) {
            this.patientId = patient.getId();
        }
    }

    public Integer getDentisteId() {
        return dentisteId;
    }

    public void setDentisteId(Integer dentisteId) {
        this.dentisteId = dentisteId;
    }

    public Dentiste getDentiste() {
        return dentiste;
    }

    public void setDentiste(Dentiste dentiste) {
        this.dentiste = dentiste;
        if (dentiste != null && dentiste.getId() != null) {
            this.dentisteId = dentiste.getId();
        }
    }

    public LocalDateTime getDateHeureDebut() {
        return dateHeureDebut;
    }

    public void setDateHeureDebut(LocalDateTime dateHeureDebut) {
        this.dateHeureDebut = dateHeureDebut;
    }

    public int getDureeMinutes() {
        return dureeMinutes;
    }

    public void setDureeMinutes(int dureeMinutes) {
        this.dureeMinutes = dureeMinutes;
    }

    /**
     * Calcule la date et l'heure de fin du rendez-vous selon sa durée.
     */
    public LocalDateTime getDateHeureFin() {
        if (dateHeureDebut == null) {
            return null;
        }
        return dateHeureDebut.plusMinutes(dureeMinutes);
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public StatutRendezVous getStatut() {
        return statut;
    }

    public void setStatut(StatutRendezVous statut) {
        this.statut = statut;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    /**
     * Vérifie si ce rendez-vous chevauche un autre créneau horaire pour le même dentiste.
     */
    public boolean chevauche(RendezVous autre) {
        if (autre == null || this.dateHeureDebut == null || autre.dateHeureDebut == null) {
            return false;
        }
        if (this.id != null && Objects.equals(this.id, autre.id)) {
            return false;
        }
        if (this.statut == StatutRendezVous.ANNULE || autre.statut == StatutRendezVous.ANNULE) {
            return false;
        }
        if (!Objects.equals(this.dentisteId, autre.dentisteId)) {
            return false;
        }
        LocalDateTime debutA = this.dateHeureDebut;
        LocalDateTime finA = this.getDateHeureFin();
        LocalDateTime debutB = autre.dateHeureDebut;
        LocalDateTime finB = autre.getDateHeureFin();
        return debutA.isBefore(finB) && debutB.isBefore(finA);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RendezVous that)) return false;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return Objects.equals(dentisteId, that.dentisteId)
                && Objects.equals(dateHeureDebut, that.dateHeureDebut);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(dentisteId, dateHeureDebut);
    }

    @Override
    public String toString() {
        return "RDV #" + id + " [" + dateHeureDebut + " - " + motif + "]";
    }
}
