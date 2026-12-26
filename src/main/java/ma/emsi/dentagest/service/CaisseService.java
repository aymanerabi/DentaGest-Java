package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.FactureDAO;
import ma.emsi.dentagest.dao.FactureDAOImpl;
import ma.emsi.dentagest.dao.PaiementDAO;
import ma.emsi.dentagest.dao.PaiementDAOImpl;
import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service métier de facturation et de gestion de la caisse.
 * Exécute les créations et règlements de factures au sein d'une transaction JDBC atomique unique.
 */
public class CaisseService {

    private final FactureDAO factureDAO;
    private final PaiementDAO paiementDAO;

    public CaisseService() {
        this(new FactureDAOImpl(), new PaiementDAOImpl());
    }

    public CaisseService(FactureDAO factureDAO, PaiementDAO paiementDAO) {
        this.factureDAO = factureDAO;
        this.paiementDAO = paiementDAO;
    }

    /**
     * Génère une facture à partir d'une consultation clinique et de ses actes réalisés.
     */
    public Facture genererFactureDepuisConsultation(Consultation consultation) throws ValidationException {
        if (consultation == null || consultation.getId() == null) {
            throw new ValidationException("Veuillez sélectionner une consultation valide.");
        }

        Optional<Facture> existante = factureDAO.findByConsultationId(consultation.getId());
        if (existante.isPresent()) {
            throw new ValidationException("Une facture (" + existante.get().getNumeroFacture()
                    + ") existe déjà pour cette consultation.");
        }

        BigDecimal total = consultation.calculerMontantTotal();
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            total = new BigDecimal("200.00");
        }

        String numero = genererProchainNumeroFacture();

        Facture facture = new Facture(
                null,
                numero,
                consultation.getId(),
                consultation.getPatientId(),
                LocalDateTime.now(),
                total,
                BigDecimal.ZERO,
                StatutFacture.NON_PAYEE
        );
        facture.setPatient(consultation.getPatient());
        facture.setConsultation(consultation);
        return factureDAO.create(facture);
    }

    private String genererProchainNumeroFacture() {
        int year = LocalDateTime.now().getYear();
        int seq = factureDAO.findAll().stream()
                .map(Facture::getId)
                .filter(id -> id != null)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;
        String candidate = String.format("FAC-%d-%04d", year, seq);
        while (factureDAO.findByNumeroFacture(candidate).isPresent()) {
            seq++;
            candidate = String.format("FAC-%d-%04d", year, seq);
        }
        return candidate;
    }

    /**
     * Crée une facture et enregistre simultanément un paiement initial au sein d'une SEULE transaction JDBC.
     */
    public Facture creerFactureAvecPaiementTransactionnel(Facture facture, Paiement paiementInitial)
            throws PaiementInvalideException, ValidationException {
        if (facture == null || facture.getMontantTotal() == null
                || facture.getMontantTotal().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Le montant total de la facture doit être strictement positif.");
        }

        if (paiementInitial != null) {
            validerMontantPaiement(facture, paiementInitial.getMontant());
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (paiementInitial != null) {
                    BigDecimal nouveauPaye = (facture.getMontantPaye() != null ? facture.getMontantPaye() : BigDecimal.ZERO)
                            .add(paiementInitial.getMontant());
                    facture.setMontantPaye(nouveauPaye);
                    facture.recalculerStatut();
                } else {
                    facture.recalculerStatut();
                }

                Facture factureCreee = factureDAO.create(facture, conn);

                if (paiementInitial != null) {
                    paiementInitial.setFactureId(factureCreee.getId());
                    paiementDAO.create(paiementInitial, conn);
                }

                conn.commit();
                return factureCreee;
            } catch (Exception ex) {
                conn.rollback();
                throw new PaiementInvalideException(
                        "La transaction bancaire/caisse a été annulée (Rollback JDBC) : " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new PaiementInvalideException("Erreur de connexion transactionnelle JDBC : " + e.getMessage(), e);
        }
    }

    /**
     * Enregistre un nouveau paiement sur une facture existante et met à jour le solde/statut
     * de la facture au sein d'une SEULE transaction JDBC atomique.
     */
    public Paiement enregistrerPaiement(Integer factureId, BigDecimal montant,
                                        ModePaiement modePaiement, String reference)
            throws PaiementInvalideException {
        if (factureId == null) {
            throw new PaiementInvalideException("Veuillez sélectionner une facture à régler.");
        }

        Facture facture = factureDAO.findById(factureId)
                .orElseThrow(() -> new PaiementInvalideException("Facture introuvable (#" + factureId + ")."));

        validerMontantPaiement(facture, montant);

        String ref = reference != null && !reference.isBlank()
                ? reference.trim()
                : genererReferencePaiement(modePaiement);

        Paiement paiement = new Paiement(
                null,
                facture.getId(),
                LocalDateTime.now(),
                montant,
                modePaiement != null ? modePaiement : ModePaiement.ESPECES,
                ref
        );

        BigDecimal ancienMontantPaye = facture.getMontantPaye();
        StatutFacture ancienStatut = facture.getStatut();
        BigDecimal nouveauMontantPaye = (ancienMontantPaye != null ? ancienMontantPaye : BigDecimal.ZERO).add(montant);

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Paiement paiementCree = paiementDAO.create(paiement, conn);
                facture.setMontantPaye(nouveauMontantPaye);
                facture.recalculerStatut();
                factureDAO.update(facture, conn);
                conn.commit();
                return paiementCree;
            } catch (Exception ex) {
                conn.rollback();
                facture.setMontantPaye(ancienMontantPaye);
                facture.setStatut(ancienStatut);
                throw new PaiementInvalideException(
                        "Échec de la transaction d'encaissement (Rollback effectué) : " + ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new PaiementInvalideException("Erreur technique lors de la transaction JDBC : " + e.getMessage(), e);
        }
    }

    /**
     * Annule une facture n'ayant reçu aucun règlement.
     */
    public Facture annulerFacture(Integer factureId) throws ValidationException {
        if (factureId == null) {
            throw new ValidationException("Veuillez sélectionner une facture à annuler.");
        }
        Facture facture = factureDAO.findById(factureId)
                .orElseThrow(() -> new ValidationException("Facture introuvable (#" + factureId + ")."));
        if (facture.getStatut() == StatutFacture.ANNULEE) {
            throw new ValidationException("Cette facture est déjà annulée.");
        }
        if (facture.getMontantPaye() != null && facture.getMontantPaye().compareTo(BigDecimal.ZERO) > 0) {
            throw new ValidationException("Impossible d'annuler une facture qui comporte déjà des règlements encaissés.");
        }
        facture.setStatut(StatutFacture.ANNULEE);
        return factureDAO.update(facture);
    }

    public static String genererReferencePaiement(ModePaiement mode) {
        String prefix = switch (mode != null ? mode : ModePaiement.ESPECES) {
            case ESPECES -> "ESP";
            case CARTE_BANCAIRE -> "TPE";
            case CHEQUE -> "CHQ";
            case VIREMENT -> "VIR";
        };
        LocalDateTime now = LocalDateTime.now();
        return String.format("%s-%04d%02d%02d-%04d",
                prefix, now.getYear(), now.getMonthValue(), now.getDayOfMonth(),
                (int) (System.currentTimeMillis() % 10000));
    }

    public List<Consultation> listerConsultationsNonFacturees(List<Consultation> consultations) {
        Set<Integer> dejaFacturees = factureDAO.findAll().stream()
                .map(Facture::getConsultationId)
                .collect(Collectors.toSet());
        return consultations.stream()
                .filter(c -> c.getId() != null && !dejaFacturees.contains(c.getId()))
                .toList();
    }

    public Optional<Facture> trouverParId(Integer id) {
        return factureDAO.findById(id);
    }

    public Optional<Facture> trouverParConsultationId(Integer consultationId) {
        return factureDAO.findByConsultationId(consultationId);
    }

    public List<Facture> listerFacturesParPatient(Integer patientId) {
        return factureDAO.findByPatientId(patientId);
    }

    public List<Facture> listerToutesLesFactures() {
        return factureDAO.findAll();
    }

    public List<Paiement> listerPaiementsParFacture(Integer factureId) {
        return paiementDAO.findByFactureId(factureId);
    }

    public List<Paiement> listerTousLesPaiements() {
        return paiementDAO.findAll();
    }

    private void validerMontantPaiement(Facture facture, BigDecimal montant) throws PaiementInvalideException {
        if (facture.getStatut() == StatutFacture.ANNULEE) {
            throw new PaiementInvalideException("Impossible d'enregistrer un paiement sur une facture annulée.");
        }
        if (facture.getStatut() == StatutFacture.PAYEE && facture.getResteAPayer().compareTo(BigDecimal.ZERO) == 0) {
            throw new PaiementInvalideException("Cette facture est déjà intégralement soldée.");
        }
        if (montant == null || montant.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaiementInvalideException("Le montant du paiement doit être strictement supérieur à 0 MAD.");
        }
        BigDecimal reste = facture.getResteAPayer();
        if (montant.compareTo(reste) > 0) {
            throw new PaiementInvalideException(String.format(
                    "Le montant saisi (%s MAD) dépasse le reste à payer de la facture (%s MAD).",
                    montant, reste));
        }
    }
}
