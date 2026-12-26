package ma.emsi.dentagest.service;

import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.DatabaseConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests d'intégration bout-en-bout sur base SQL JDBC réelle vérifiant l'ensemble
 * des parcours réels : Patient → Rendez-vous → Consultation & Actes → PDF → Facturation → Utilisateurs.
 */
class EndToEndWorkflowTest {

    private PatientService patientService;
    private AgendaService agendaService;
    private ConsultationService consultationService;
    private CaisseService caisseService;
    private AuthentificationService authService;

    @BeforeEach
    void setUp() {
        DatabaseConnection.useTestDatabaseAndReset();
        patientService = new PatientService();
        agendaService = new AgendaService();
        consultationService = new ConsultationService();
        caisseService = new CaisseService();
        authService = new AuthentificationService();
    }

    @Test
    @DisplayName("Parcours complet réel : Patient -> RDV -> Consultation -> Actes -> PDF -> Facture -> Paiement")
    void testParcoursCliniqueComplet(@TempDir Path tempDir) throws Exception {
        // 1. Créer & modifier un patient réel
        Patient p = new Patient(null, null, "TAZI", "Salma", "BK908070",
                LocalDate.of(1996, 5, 12), "F", "0661223344", "salma@email.ma",
                "Maarif, Casablanca", "A+", "CNOPS", "RAS", "Aucune", LocalDate.now());
        p = patientService.enregistrerPatient(p);
        assertNotNull(p.getId());
        assertNotNull(p.getNumeroDossier());

        p.setTelephone("0661998877");
        patientService.modifierPatient(p);
        assertEquals("0661998877", patientService.trouverParId(p.getId()).orElseThrow().getTelephone());

        // 2. Planifier RDV & transition de statut
        Dentiste dentiste = authService.listerDentistes().get(0);
        RendezVous rdv = new RendezVous(null, p.getId(), dentiste.getId(),
                LocalDate.now().plusDays(3).atTime(10, 0), 45,
                "Bilan & détartrage", StatutRendezVous.PLANIFIE, "Premier RDV");
        rdv = agendaService.planifierRendezVous(rdv);
        assertNotNull(rdv.getId());

        agendaService.changerStatut(rdv.getId(), StatutRendezVous.CONFIRME);
        assertEquals(1, agendaService.listerParPatient(p.getId()).size());
        assertEquals(StatutRendezVous.CONFIRME, agendaService.listerParPatient(p.getId()).get(0).getStatut());

        // 3. Créer Consultation + Actes + Ajout/Suppression acte + Modification diagnostic
        Acte acteConsult = consultationService.listerCatalogueActes().get(0);
        Acte acteParo = consultationService.listerCatalogueActes().stream()
                .filter(a -> "PARO-01".equals(a.getCode())).findFirst().orElseThrow();

        Consultation c = new Consultation(null, rdv.getId(), p.getId(), dentiste.getId(),
                LocalDateTime.now(), "Bilan & détartrage", "", "Gingivite légère constatée au détartrage.");
        c.setPatient(p);
        c.setDentiste(dentiste);
        ActeRealise ar1 = new ActeRealise(null, null, acteConsult.getId(), 0, 1, acteConsult.getTarifBase(), "Bilan");
        ar1.setActe(acteConsult);
        c.ajouterActeRealise(ar1);

        c = consultationService.enregistrerConsultation(c);
        assertNotNull(c.getId());
        // Le RDV lié passe automatiquement à TERMINE
        assertEquals(StatutRendezVous.TERMINE, agendaService.listerParPatient(p.getId()).get(0).getStatut());

        ActeRealise ar2 = consultationService.ajouterActeAConsultation(
                new ActeRealise(null, c.getId(), acteParo.getId(), 0, 1, acteParo.getTarifBase(), "Détartrage"));
        assertEquals(2, consultationService.trouverParId(c.getId()).orElseThrow().getActesRealises().size());

        assertTrue(consultationService.supprimerActeRealise(ar2.getId()));
        assertEquals(1, consultationService.trouverParId(c.getId()).orElseThrow().getActesRealises().size());

        c.setObservations("Suivi recommandé dans 6 mois.");
        consultationService.modifierConsultation(c);
        assertEquals("Suivi recommandé dans 6 mois.", consultationService.trouverParId(c.getId()).orElseThrow().getObservations());

        // 4. Générer et persister Ordonnance & Certificat PDF réels
        File ordFile = tempDir.resolve("ord_test.pdf").toFile();
        Ordonnance ord = new Ordonnance(null, c.getId(), p.getId(), dentiste.getId(),
                LocalDate.now(), "Bain de bouche Chlorhexidine 0.12% pendant 7 jours.", ordFile.getPath());
        ord.setPatient(p);
        ord.setDentiste(dentiste);
        consultationService.genererEtEnregistrerOrdonnance(ord, ordFile);
        assertTrue(ordFile.exists() && ordFile.length() > 0);

        File certFile = tempDir.resolve("cert_test.pdf").toFile();
        Certificat cert = new Certificat(null, c.getId(), p.getId(), dentiste.getId(),
                LocalDate.now(), 2, "Repos post-soins", certFile.getPath());
        cert.setPatient(p);
        cert.setDentiste(dentiste);
        consultationService.genererEtEnregistrerCertificat(cert, certFile);
        assertTrue(certFile.exists() && certFile.length() > 0);
        assertEquals(2, consultationService.listerDocumentsParConsultation(c.getId()).size());

        // 5. Facturation (consultations non facturées) + Encaissement atomique
        final Integer consultId = c.getId();
        List<Consultation> nonFacturees = caisseService.listerConsultationsNonFacturees(
                consultationService.listerToutesLesConsultations());
        assertTrue(nonFacturees.stream().anyMatch(x -> x.getId().equals(consultId)));

        Consultation freshC = consultationService.trouverParId(c.getId()).orElseThrow();
        Facture fac = caisseService.genererFactureDepuisConsultation(freshC);
        assertEquals(StatutFacture.NON_PAYEE, fac.getStatut());

        caisseService.enregistrerPaiement(fac.getId(), fac.getMontantTotal(), ModePaiement.CARTE_BANCAIRE, "TPE-E2E-1");
        Facture payee = caisseService.trouverParId(fac.getId()).orElseThrow();
        assertEquals(StatutFacture.PAYEE, payee.getStatut());
        assertEquals(0, BigDecimal.ZERO.compareTo(payee.getResteAPayer()));
    }

    @Test
    @DisplayName("Administration comptes RBAC : création, désactivation, réinitialisation SHA-256 et suppression")
    void testGestionComptesUtilisateurs() throws Exception {
        Utilisateur cree = authService.creerCompteUtilisateur(
                new Secretaire(null, "BENALI", "Nadia", "BE778899", "0661778899",
                        "nadia@dentagest.ma", "Casablanca", "nadia", "",
                        "Secrétaire", BigDecimal.ZERO, true, LocalDateTime.now()),
                "init1234"
        );
        assertNotNull(cree.getId());
        assertNotNull(authService.authentifier("nadia", "init1234"));

        // Réinitialisation mot de passe SHA-256
        authService.reinitialiserMotDePasse(cree.getId(), "nouveau99");
        assertNotNull(authService.authentifier("nadia", "nouveau99"));

        // Désactivation / réactivation
        authService.authentifier("ayoub", "admin123");
        authService.basculerStatutActif(cree.getId(), false);
        assertThrows(Exception.class, () -> authService.authentifier("nadia", "nouveau99"));

        authService.basculerStatutActif(cree.getId(), true);
        assertTrue(authService.supprimerUtilisateur(cree.getId()));
    }
}
