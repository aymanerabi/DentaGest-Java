package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entité représentant un encaissement financier associé à une facture.
 */
public class Paiement implements Serializable {

    private Integer id;
    private Integer factureId;
    private LocalDateTime datePaiement;
    private BigDecimal montant;
    private ModePaiement modePaiement;
    private String referenceTransaction;

    public Paiement() {
        this.datePaiement = LocalDateTime.now();
        this.montant = BigDecimal.ZERO;
        this.modePaiement = ModePaiement.ESPECES;
    }

    public Paiement(Integer id, Integer factureId, LocalDateTime datePaiement,
                    BigDecimal montant, ModePaiement modePaiement, String referenceTransaction) {
        this.id = id;
        this.factureId = factureId;
        this.datePaiement = datePaiement != null ? datePaiement : LocalDateTime.now();
        this.montant = montant != null ? montant : BigDecimal.ZERO;
        this.modePaiement = modePaiement != null ? modePaiement : ModePaiement.ESPECES;
        this.referenceTransaction = referenceTransaction;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getFactureId() {
        return factureId;
    }

    public void setFactureId(Integer factureId) {
        this.factureId = factureId;
    }

    public LocalDateTime getDatePaiement() {
        return datePaiement;
    }

    public void setDatePaiement(LocalDateTime datePaiement) {
        this.datePaiement = datePaiement;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }

    public ModePaiement getModePaiement() {
        return modePaiement;
    }

    public void setModePaiement(ModePaiement modePaiement) {
        this.modePaiement = modePaiement;
    }

    public String getReferenceTransaction() {
        return referenceTransaction;
    }

    public void setReferenceTransaction(String referenceTransaction) {
        this.referenceTransaction = referenceTransaction;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Paiement paiement)) return false;
        if (id != null && paiement.id != null) {
            return Objects.equals(id, paiement.id);
        }
        return Objects.equals(factureId, paiement.factureId)
                && Objects.equals(datePaiement, paiement.datePaiement)
                && Objects.equals(montant, paiement.montant);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(factureId, datePaiement, montant);
    }

    @Override
    public String toString() {
        return "Paiement #" + id + " : " + montant + " MAD (" + modePaiement + ")";
    }
}
