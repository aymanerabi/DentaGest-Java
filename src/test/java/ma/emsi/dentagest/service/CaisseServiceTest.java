package ma.emsi.dentagest.service;

import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.DatabaseConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Suite de tests unitaires JUnit 5 pour {@link CaisseService} sur base SQL JDBC réelle.
 */
class CaisseServiceTest {

    private CaisseService caisseService;
    private ConsultationService consultationService;

    @BeforeEach
    void setUp() {
        DatabaseConnection.useTestDatabaseAndReset();
        caisseService = new CaisseService();
        consultationService = new ConsultationService();
    }

    @Test
    @DisplayName("Enregistrement d'un paiement partiel puis total mettant à jour le statut de la facture")
    void testEnregistrerPaiementEtTransitionStatut() throws PaiementInvalideException {
        // Facture #4 (FAC-2026-0004) a un montant total de 650.00 MAD et 0.00 MAD payé (NON_PAYEE)
        Paiement p1 = caisseService.enregistrerPaiement(4, new BigDecimal("250.00"), ModePaiement.ESPECES, "ESP-TEST-1");
        assertNotNull(p1.getId());

        Facture fApresPartiel = caisseService.trouverParId(4).orElseThrow();
        assertEquals(0, new BigDecimal("250.00").compareTo(fApresPartiel.getMontantPaye()));
        assertEquals(0, new BigDecimal("400.00").compareTo(fApresPartiel.getResteAPayer()));
        assertEquals(StatutFacture.PARTIELLEMENT_PAYEE, fApresPartiel.getStatut());

        // Règlement du solde restant (400.00 MAD)
        caisseService.enregistrerPaiement(4, new BigDecimal("400.00"), ModePaiement.CARTE_BANCAIRE, "TPE-TEST-2");
        Facture fApresSolde = caisseService.trouverParId(4).orElseThrow();
        assertEquals(0, new BigDecimal("650.00").compareTo(fApresSolde.getMontantPaye()));
        assertEquals(0, BigDecimal.ZERO.compareTo(fApresSolde.getResteAPayer()));
        assertEquals(StatutFacture.PAYEE, fApresSolde.getStatut());
    }

    @Test
    @DisplayName("Rejet d'un paiement supérieur au reste à payer (PaiementInvalideException)")
    void testPaiementDepassantResteAPayer() {
        // Facture #3 a un total de 3500 MAD et 2000 MAD déjà payés -> Reste à payer = 1500 MAD
        assertThrows(PaiementInvalideException.class,
                () -> caisseService.enregistrerPaiement(3, new BigDecimal("1800.00"), ModePaiement.CHEQUE, "CHQ-ERR"),
                "Un paiement supérieur au reste à payer doit lever PaiementInvalideException");
    }

    @Test
    @DisplayName("Création transactionnelle d'une facture et de son acompte initial")
    void testCreerFactureAvecPaiementTransactionnel() throws PaiementInvalideException, ValidationException {
        // Créer une nouvelle consultation non encore facturée pour respecter UNIQUE(consultation_id) en SQL réel
        Consultation consult = consultationService.enregistrerConsultation(new Consultation(
                null, null, 5, 2, LocalDateTime.now(),
                "Contrôle et soin", "Carie simple", "RAS"
        ));

        Facture nouvelle = new Facture(
                null, "FAC-2026-9999", consult.getId(), 5, LocalDateTime.now(),
                new BigDecimal("1200.00"), BigDecimal.ZERO, StatutFacture.NON_PAYEE
        );
        Paiement acompte = new Paiement(
                null, null, LocalDateTime.now(),
                new BigDecimal("500.00"), ModePaiement.ESPECES, "ACOMPTE-01"
        );

        Facture enregistree = caisseService.creerFactureAvecPaiementTransactionnel(nouvelle, acompte);
        assertNotNull(enregistree.getId());
        assertEquals(StatutFacture.PARTIELLEMENT_PAYEE, enregistree.getStatut());
        assertEquals(0, new BigDecimal("700.00").compareTo(enregistree.getResteAPayer()));
    }
}
