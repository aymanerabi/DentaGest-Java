package ma.emsi.dentagest.model;

import java.time.LocalDate;

/**
 * Entité représentant une Ordonnance médicale de prescription médicamenteuse.
 * Hérite de {@link DocumentMedical}.
 */
public class Ordonnance extends DocumentMedical {

    private String contenuPrescriptions;

    public Ordonnance() {
        super();
        setTypeDocument(TypeDocumentMedical.ORDONNANCE);
    }

    public Ordonnance(Integer id, Integer consultationId, Integer patientId, Integer dentisteId,
                      LocalDate dateEmission, String contenuPrescriptions, String cheminPdf) {
        super(id, consultationId, patientId, dentisteId, TypeDocumentMedical.ORDONNANCE, dateEmission, cheminPdf);
        this.contenuPrescriptions = contenuPrescriptions;
    }

    public String getContenuPrescriptions() {
        return contenuPrescriptions;
    }

    public void setContenuPrescriptions(String contenuPrescriptions) {
        this.contenuPrescriptions = contenuPrescriptions;
    }

    @Override
    public String toString() {
        return "Ordonnance #" + getId() + " (" + getDateEmission() + ")";
    }
}
