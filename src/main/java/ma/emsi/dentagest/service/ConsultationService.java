package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.*;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.PdfExportUtils;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Service métier gérant les consultations cliniques, les actes dentaires réalisés
 * ainsi que la génération des ordonnances et certificats médicaux PDF.
 */
public class ConsultationService {

    private final ConsultationDAO consultationDAO;
    private final ActeDAO acteDAO;
    private final RendezVousDAO rendezVousDAO;
    private final DocumentMedicalDAO documentMedicalDAO;

    public ConsultationService() {
        this(new ConsultationDAOImpl(), new ActeDAOImpl(), new RendezVousDAOImpl(), new DocumentMedicalDAOImpl());
    }

    public ConsultationService(ConsultationDAO consultationDAO, ActeDAO acteDAO,
                               RendezVousDAO rendezVousDAO, DocumentMedicalDAO documentMedicalDAO) {
        this.consultationDAO = consultationDAO;
        this.acteDAO = acteDAO;
        this.rendezVousDAO = rendezVousDAO;
        this.documentMedicalDAO = documentMedicalDAO;
    }

    /**
     * Enregistre une nouvelle consultation avec ses actes réalisés et clôture le rendez-vous associé.
     */
    public Consultation enregistrerConsultation(Consultation consultation) throws ValidationException {
        if (consultation == null) {
            throw new ValidationException("La consultation ne peut pas être nulle.");
        }
        if (consultation.getPatientId() == null) {
            throw new ValidationException("Veuillez sélectionner un patient.");
        }
        if (consultation.getDentisteId() == null) {
            throw new ValidationException("Veuillez sélectionner un dentiste.");
        }
        if (consultation.getMotif() == null || consultation.getMotif().isBlank()) {
            throw new ValidationException("Le motif de la consultation est obligatoire.");
        }
        // Compatibilité schéma SQL : le champ observations porte le compte-rendu clinique unique
        String obs = consultation.getObservations() != null ? consultation.getObservations().trim() : "";
        String diag = consultation.getDiagnostic() != null ? consultation.getDiagnostic().trim() : "";
        if (diag.isBlank()) {
            consultation.setDiagnostic(!obs.isBlank() ? obs : consultation.getMotif().trim());
        }
        if (obs.isBlank() && !diag.isBlank()) {
            consultation.setObservations(diag);
        }

        Consultation creee = consultationDAO.create(consultation);

        // Si un rendez-vous est lié, passer automatiquement son statut à TERMINE
        if (consultation.getRendezVousId() != null) {
            rendezVousDAO.findById(consultation.getRendezVousId()).ifPresent(rdv -> {
                rdv.setStatut(StatutRendezVous.TERMINE);
                rendezVousDAO.update(rdv);
            });
        }
        return creee;
    }

    public ActeRealise ajouterActeAConsultation(ActeRealise acteRealise) throws ValidationException {
        if (acteRealise == null || acteRealise.getConsultationId() == null || acteRealise.getActeId() == null) {
            throw new ValidationException("La consultation et l'acte dentaire sont obligatoires.");
        }
        return consultationDAO.addActeRealise(acteRealise);
    }

    public boolean supprimerActeRealise(Integer acteRealiseId) {
        return consultationDAO.deleteActeRealise(acteRealiseId);
    }

    public Consultation modifierConsultation(Consultation consultation) throws ValidationException {
        if (consultation == null || consultation.getId() == null) {
            throw new ValidationException("La consultation à modifier est introuvable.");
        }
        if (consultation.getMotif() == null || consultation.getMotif().isBlank()) {
            throw new ValidationException("Le motif de la consultation est obligatoire.");
        }
        // Compatibilité schéma SQL : le champ observations porte le compte-rendu clinique unique
        String obs = consultation.getObservations() != null ? consultation.getObservations().trim() : "";
        String diag = consultation.getDiagnostic() != null ? consultation.getDiagnostic().trim() : "";
        if (diag.isBlank()) {
            consultation.setDiagnostic(!obs.isBlank() ? obs : consultation.getMotif().trim());
        }
        if (obs.isBlank() && !diag.isBlank()) {
            consultation.setObservations(diag);
        }
        return consultationDAO.update(consultation);
    }

    public boolean supprimerConsultation(Integer consultationId) {
        return consultationDAO.delete(consultationId);
    }

    public List<Consultation> listerToutesLesConsultations() {
        return consultationDAO.findAll();
    }

    public List<Consultation> listerParPatient(Integer patientId) {
        return consultationDAO.findByPatientId(patientId);
    }

    public Optional<Consultation> trouverParId(Integer id) {
        return consultationDAO.findById(id);
    }

    public List<Acte> listerCatalogueActes() {
        return acteDAO.findAll();
    }

    public Acte creerActeCatalogue(Acte acte) throws ValidationException {
        validerActe(acte);
        return acteDAO.create(acte);
    }

    public Acte modifierActeCatalogue(Acte acte) throws ValidationException {
        if (acte == null || acte.getId() == null) {
            throw new ValidationException("L'identifiant de l'acte est requis.");
        }
        validerActe(acte);
        return acteDAO.update(acte);
    }

    public boolean supprimerActeCatalogue(Integer id) {
        return acteDAO.delete(id);
    }

    private void validerActe(Acte acte) throws ValidationException {
        if (acte == null) {
            throw new ValidationException("Les informations de l'acte sont manquantes.");
        }
        if (acte.getCode() == null || acte.getCode().isBlank()) {
            throw new ValidationException("Le code de l'acte est obligatoire.");
        }
        if (acte.getLibelle() == null || acte.getLibelle().isBlank()) {
            throw new ValidationException("Le libellé de l'acte est obligatoire.");
        }
        if (acte.getCategorie() == null) {
            throw new ValidationException("La catégorie de l'acte est obligatoire.");
        }
        if (acte.getTarifBase() == null || acte.getTarifBase().compareTo(java.math.BigDecimal.ZERO) < 0) {
            throw new ValidationException("Le tarif de base doit être positif ou nul.");
        }
    }

    /**
     * Crée et exporte en PDF une ordonnance médicale pour une consultation donnée.
     */
    public Ordonnance genererEtEnregistrerOrdonnance(Ordonnance ordonnance, File fichierPdf)
            throws ValidationException, IOException {
        if (ordonnance == null || ordonnance.getContenuPrescriptions() == null
                || ordonnance.getContenuPrescriptions().isBlank()) {
            throw new ValidationException("Le contenu des prescriptions médicales ne peut pas être vide.");
        }
        ordonnance.setCheminPdf(fichierPdf.getPath());
        documentMedicalDAO.create(ordonnance);
        PdfExportUtils.genererOrdonnancePdf(ordonnance, ordonnance.getPatient(), ordonnance.getDentiste(), fichierPdf);
        return ordonnance;
    }

    /**
     * Crée et exporte en PDF un certificat médical de repos.
     */
    public Certificat genererEtEnregistrerCertificat(Certificat certificat, File fichierPdf)
            throws ValidationException, IOException {
        if (certificat == null || certificat.getJoursRepos() <= 0) {
            throw new ValidationException("Le nombre de jours de repos médical doit être supérieur ou égal à 1.");
        }
        certificat.setCheminPdf(fichierPdf.getPath());
        documentMedicalDAO.create(certificat);
        PdfExportUtils.genererCertificatPdf(certificat, certificat.getPatient(), certificat.getDentiste(), fichierPdf);
        return certificat;
    }

    public List<DocumentMedical> listerDocumentsParPatient(Integer patientId) {
        return documentMedicalDAO.findByPatientId(patientId);
    }

    public List<DocumentMedical> listerDocumentsParConsultation(Integer consultationId) {
        return documentMedicalDAO.findByConsultationId(consultationId);
    }

    public List<DocumentMedical> listerTousLesDocuments() {
        return documentMedicalDAO.findAll();
    }
}
