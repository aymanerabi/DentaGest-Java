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

/**
 * Service métier de facturation et de gestion de la caisse.
 * Garantit que l'émission/mise à jour d'une facture et l'enregistrement d'un paiement
 * s'exécutent au sein d'une transaction JDBC unique et atomique (commit / rollback).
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
            total = new BigDecimal("200.00"); // Tarif consultation de base par défaut
        }

        String numero = String.format("FAC-%d-%04d",
                LocalDateTime.now().getYear(),
                factureDAO.findAll().size() + 1);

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

    /**
     * Crée une facture et enregistre simultanément un paiement initial au sein d'une SEULE transaction JDBC.
     * En cas d'erreur, la transaction est intégralement annulée (rollback).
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

        // Si le serveur MySQL est joignable, exécution dans une transaction JDBC atomique stricte
        if (DatabaseConnection.isDatabaseAvailable()) {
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

        // Mode mémoire (fallback ou tests unitaires JUnit) avec sauvegarde d'état pour rollback atomique
        BigDecimal ancienPaye = facture.getMontantPaye();
        StatutFacture ancienStatut = facture.getStatut();
        try {
            if (paiementInitial != null) {
                BigDecimal nouveauPaye = (ancienPaye != null ? ancienPaye : BigDecimal.ZERO)
                        .add(paiementInitial.getMontant());
                facture.setMontantPaye(nouveauPaye);
                facture.recalculerStatut();
            } else {
                facture.recalculerStatut();
            }
            Facture creee = factureDAO.create(facture);
            if (paiementInitial != null) {
                paiementInitial.setFactureId(creee.getId());
                paiementDAO.create(paiementInitial);
            }
            return creee;
        } catch (RuntimeException ex) {
            facture.setMontantPaye(ancienPaye);
            facture.setStatut(ancienStatut);
            if (facture.getId() != null) {
                factureDAO.delete(facture.getId());
            }
            throw new PaiementInvalideException("Transaction annulée suite à une erreur : " + ex.getMessage(), ex);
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

        Paiement paiement = new Paiement(
                null,
                facture.getId(),
                LocalDateTime.now(),
                montant,
                modePaiement != null ? modePaiement : ModePaiement.ESPECES,
                reference != null && !reference.isBlank() ? reference : "ENC-" + System.currentTimeMillis() % 100000
        );

        BigDecimal ancienMontantPaye = facture.getMontantPaye();
        StatutFacture ancienStatut = facture.getStatut();
        BigDecimal nouveauMontantPaye = (ancienMontantPaye != null ? ancienMontantPaye : BigDecimal.ZERO).add(montant);

        if (DatabaseConnection.isDatabaseAvailable()) {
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

        // Mode autonome / test unitaire avec rollback d'état en cas d'exception
        try {
            facture.setMontantPaye(nouveauMontantPaye);
            facture.recalculerStatut();
            factureDAO.update(facture);
            return paiementDAO.create(paiement);
        } catch (RuntimeException ex) {
            facture.setMontantPaye(ancienMontantPaye);
            facture.setStatut(ancienStatut);
            factureDAO.update(facture);
            throw new PaiementInvalideException("Erreur lors de l'enregistrement du paiement : " + ex.getMessage(), ex);
        }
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
