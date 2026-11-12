package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Classe abstraite de base pour les documents médicaux émis par le dentiste
 * ({@link Ordonnance} et {@link Certificat}).
 */
public abstract class DocumentMedical implements Serializable {

    private Integer id;
    private Integer consultationId;
    private Integer patientId;
    private Patient patient;
    private Integer dentisteId;
    private Dentiste dentiste;
    private TypeDocumentMedical typeDocument;
    private LocalDate dateEmission;
    private String cheminPdf;

    protected DocumentMedical() {
        this.dateEmission = LocalDate.now();
    }

    protected DocumentMedical(Integer id, Integer consultationId, Integer patientId, Integer dentisteId,
                              TypeDocumentMedical typeDocument, LocalDate dateEmission, String cheminPdf) {
        this.id = id;
        this.consultationId = consultationId;
        this.patientId = patientId;
        this.dentisteId = dentisteId;
        this.typeDocument = typeDocument;
        this.dateEmission = dateEmission != null ? dateEmission : LocalDate.now();
        this.cheminPdf = cheminPdf;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getConsultationId() {
        return consultationId;
    }

    public void setConsultationId(Integer consultationId) {
        this.consultationId = consultationId;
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

    public TypeDocumentMedical getTypeDocument() {
        return typeDocument;
    }

    public void setTypeDocument(TypeDocumentMedical typeDocument) {
        this.typeDocument = typeDocument;
    }

    public LocalDate getDateEmission() {
        return dateEmission;
    }

    public void setDateEmission(LocalDate dateEmission) {
        this.dateEmission = dateEmission;
    }

    public String getCheminPdf() {
        return cheminPdf;
    }

    public void setCheminPdf(String cheminPdf) {
        this.cheminPdf = cheminPdf;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DocumentMedical that)) return false;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return Objects.equals(consultationId, that.consultationId)
                && typeDocument == that.typeDocument
                && Objects.equals(dateEmission, that.dateEmission);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(consultationId, typeDocument, dateEmission);
    }
}
