package ma.emsi.dentagest.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Entité d'association représentant un acte dentaire effectivement réalisé
 * au cours d'une consultation sur une dent donnée.
 */
public class ActeRealise implements Serializable {

    private Integer id;
    private Integer consultationId;
    private Integer acteId;
    private Acte acte;
    private int numeroDent; // Numérotation FDI (11-48) ou 0 pour global
    private int quantite;
    private BigDecimal prixApplique;
    private String remarque;

    public ActeRealise() {
        this.quantite = 1;
        this.prixApplique = BigDecimal.ZERO;
    }

    public ActeRealise(Integer id, Integer consultationId, Integer acteId,
                       int numeroDent, int quantite, BigDecimal prixApplique, String remarque) {
        this.id = id;
        this.consultationId = consultationId;
        this.acteId = acteId;
        this.numeroDent = numeroDent;
        this.quantite = quantite > 0 ? quantite : 1;
        this.prixApplique = prixApplique != null ? prixApplique : BigDecimal.ZERO;
        this.remarque = remarque;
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

    public Integer getActeId() {
        return acteId;
    }

    public void setActeId(Integer acteId) {
        this.acteId = acteId;
    }

    public Acte getActe() {
        return acte;
    }

    public void setActe(Acte acte) {
        this.acte = acte;
        if (acte != null && acte.getId() != null) {
            this.acteId = acte.getId();
        }
    }

    public int getNumeroDent() {
        return numeroDent;
    }

    public void setNumeroDent(int numeroDent) {
        this.numeroDent = numeroDent;
    }

    public int getQuantite() {
        return quantite;
    }

    public void setQuantite(int quantite) {
        this.quantite = quantite;
    }

    public BigDecimal getPrixApplique() {
        return prixApplique;
    }

    public void setPrixApplique(BigDecimal prixApplique) {
        this.prixApplique = prixApplique;
    }

    public String getRemarque() {
        return remarque;
    }

    public void setRemarque(String remarque) {
        this.remarque = remarque;
    }

    /**
     * Calcule le sous-total (prixApplique * quantite) pour cette ligne d'acte.
     */
    public BigDecimal getSousTotal() {
        if (prixApplique == null) {
            return BigDecimal.ZERO;
        }
        return prixApplique.multiply(BigDecimal.valueOf(Math.max(1, quantite)));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ActeRealise that)) return false;
        if (id != null && that.id != null) {
            return Objects.equals(id, that.id);
        }
        return numeroDent == that.numeroDent
                && Objects.equals(consultationId, that.consultationId)
                && Objects.equals(acteId, that.acteId);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(consultationId, acteId, numeroDent);
    }

    @Override
    public String toString() {
        String lib = acte != null ? acte.getLibelle() : "Acte #" + acteId;
        return lib + (numeroDent > 0 ? " (Dent " + numeroDent + ")" : "") + " : " + getSousTotal() + " MAD";
    }
}
