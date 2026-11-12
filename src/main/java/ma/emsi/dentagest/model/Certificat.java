package ma.emsi.dentagest.model;

import java.time.LocalDate;

/**
 * Entité représentant un Certificat médical de repos ou d'aptitude délivré à un patient.
 * Hérite de {@link DocumentMedical}.
 */
public class Certificat extends DocumentMedical {

    private int joursRepos;
    private String motifCertificat;

    public Certificat() {
        super();
        setTypeDocument(TypeDocumentMedical.CERTIFICAT_MEDICAL);
        this.joursRepos = 1;
    }

    public Certificat(Integer id, Integer consultationId, Integer patientId, Integer dentisteId,
                      LocalDate dateEmission, int joursRepos, String motifCertificat, String cheminPdf) {
        super(id, consultationId, patientId, dentisteId, TypeDocumentMedical.CERTIFICAT_MEDICAL, dateEmission, cheminPdf);
        this.joursRepos = joursRepos;
        this.motifCertificat = motifCertificat;
    }

    public int getJoursRepos() {
        return joursRepos;
    }

    public void setJoursRepos(int joursRepos) {
        this.joursRepos = joursRepos;
    }

    public String getMotifCertificat() {
        return motifCertificat;
    }

    public void setMotifCertificat(String motifCertificat) {
        this.motifCertificat = motifCertificat;
    }

    @Override
    public String toString() {
        return "Certificat Médical #" + getId() + " (" + joursRepos + " jour(s) - " + getDateEmission() + ")";
    }
}
