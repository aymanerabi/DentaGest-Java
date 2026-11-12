package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Entité représentant une facture émise à l'issue d'une consultation dentaire.
 */
public class Facture implements Serializable {

    private Integer id;
    private String numeroFacture;
    private Integer consultationId;
    private Consultation consultation;
    private Integer patientId;
    private Patient patient;
    private LocalDateTime dateFacture;
    private BigDecimal montantTotal;
    private BigDecimal montantPaye;
    private StatutFacture statut;
    private List<Paiement> paiements = new ArrayList<>();

    public Facture() {
        this.dateFacture = LocalDateTime.now();
        this.montantTotal = BigDecimal.ZERO;
        this.montantPaye = BigDecimal.ZERO;
        this.statut = StatutFacture.NON_PAYEE;
    }

    public Facture(Integer id, String numeroFacture, Integer consultationId, Integer patientId,
                   LocalDateTime dateFacture, BigDecimal montantTotal,
                   BigDecimal montantPaye, StatutFacture statut) {
        this.id = id;
        this.numeroFacture = numeroFacture;
        this.consultationId = consultationId;
        this.patientId = patientId;
        this.dateFacture = dateFacture != null ? dateFacture : LocalDateTime.now();
        this.montantTotal = montantTotal != null ? montantTotal : BigDecimal.ZERO;
        this.montantPaye = montantPaye != null ? montantPaye : BigDecimal.ZERO;
        this.statut = statut != null ? statut : StatutFacture.NON_PAYEE;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNumeroFacture() {
        return numeroFacture;
    }

    public void setNumeroFacture(String numeroFacture) {
        this.numeroFacture = numeroFacture;
    }

    public Integer getConsultationId() {
        return consultationId;
    }

    public void setConsultationId(Integer consultationId) {
        this.consultationId = consultationId;
    }

    public Consultation getConsultation() {
        return consultation;
    }

    public void setConsultation(Consultation consultation) {
        this.consultation = consultation;
        if (consultation != null && consultation.getId() != null) {
            this.consultationId = consultation.getId();
        }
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

    public LocalDateTime getDateFacture() {
        return dateFacture;
    }

    public void setDateFacture(LocalDateTime dateFacture) {
        this.dateFacture = dateFacture;
    }

    public BigDecimal getMontantTotal() {
        return montantTotal;
    }

    public void setMontantTotal(BigDecimal montantTotal) {
        this.montantTotal = montantTotal;
    }

    public BigDecimal getMontantPaye() {
        return montantPaye;
    }

    public void setMontantPaye(BigDecimal montantPaye) {
        this.montantPaye = montantPaye;
    }

    public StatutFacture getStatut() {
        return statut;
    }

    public void setStatut(StatutFacture statut) {
        this.statut = statut;
    }

    public List<Paiement> getPaiements() {
        return paiements;
    }

    public void setPaiements(List<Paiement> paiements) {
        this.paiements = paiements != null ? paiements : new ArrayList<>();
    }

    /**
     * Calcule le reste à payer sur la facture.
     */
    public BigDecimal getResteAPayer() {
        BigDecimal total = montantTotal != null ? montantTotal : BigDecimal.ZERO;
        BigDecimal paye = montantPaye != null ? montantPaye : BigDecimal.ZERO;
        BigDecimal reste = total.subtract(paye);
        return reste.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : reste;
    }

    /**
     * Met à jour automatiquement le statut de la facture selon les montants total et payé.
     */
    public void recalculerStatut() {
        if (statut == StatutFacture.ANNULEE) {
            return;
        }
        if (montantPaye == null || montantPaye.compareTo(BigDecimal.ZERO) <= 0) {
            this.statut = StatutFacture.NON_PAYEE;
        } else if (montantTotal != null && montantPaye.compareTo(montantTotal) >= 0) {
            this.statut = StatutFacture.PAYEE;
        } else {
            this.statut = StatutFacture.PARTIELLEMENT_PAYEE;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Facture facture)) return false;
        if (id != null && facture.id != null) {
            return Objects.equals(id, facture.id);
        }
        return Objects.equals(numeroFacture, facture.numeroFacture);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(numeroFacture);
    }

    @Override
    public String toString() {
        return numeroFacture + " (" + montantTotal + " MAD - " + statut + ")";
    }
}
