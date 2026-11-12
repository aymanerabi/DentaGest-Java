package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Entité représentant une consultation clinique effectuée par un dentiste pour un patient.
 */
public class Consultation implements Serializable {

    private Integer id;
    private Integer rendezVousId;
    private Integer patientId;
    private Patient patient;
    private Integer dentisteId;
    private Dentiste dentiste;
    private LocalDateTime dateConsultation;
    private String motif;
    private String diagnostic;
    private String observations;
    private List<ActeRealise> actesRealises = new ArrayList<>();

    public Consultation() {
        this.dateConsultation = LocalDateTime.now();
    }

    public Consultation(Integer id, Integer rendezVousId, Integer patientId, Integer dentisteId,
                        LocalDateTime dateConsultation, String motif,
                        String diagnostic, String observations) {
        this.id = id;
        this.rendezVousId = rendezVousId;
        this.patientId = patientId;
        this.dentisteId = dentisteId;
        this.dateConsultation = dateConsultation != null ? dateConsultation : LocalDateTime.now();
        this.motif = motif;
        this.diagnostic = diagnostic;
        this.observations = observations;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getRendezVousId() {
        return rendezVousId;
    }

    public void setRendezVousId(Integer rendezVousId) {
        this.rendezVousId = rendezVousId;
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

    public LocalDateTime getDateConsultation() {
        return dateConsultation;
    }

    public void setDateConsultation(LocalDateTime dateConsultation) {
        this.dateConsultation = dateConsultation;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public String getDiagnostic() {
        return diagnostic;
    }

    public void setDiagnostic(String diagnostic) {
        this.diagnostic = diagnostic;
    }

    public String getObservations() {
        return observations;
    }

    public void setObservations(String observations) {
        this.observations = observations;
    }

    public List<ActeRealise> getActesRealises() {
        return actesRealises;
    }

    public void setActesRealises(List<ActeRealise> actesRealises) {
        this.actesRealises = actesRealises != null ? actesRealises : new ArrayList<>();
    }

    public void ajouterActeRealise(ActeRealise acteRealise) {
        if (acteRealise != null) {
            this.actesRealises.add(acteRealise);
        }
    }

    /**
     * Calcule la somme totale des actes réalisés durant cette consultation.
     */
    public BigDecimal calculerMontantTotal() {
        return actesRealises.stream()
                .map(ActeRealise::getSousTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Consultation that)) return false;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return Objects.equals(patientId, that.patientId)
                && Objects.equals(dateConsultation, that.dateConsultation);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(patientId, dateConsultation);
    }

    @Override
    public String toString() {
        return "Consultation #" + id + " - " + motif;
    }
}
