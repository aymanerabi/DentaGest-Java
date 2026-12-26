package ma.emsi.dentagest.service;

import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.DatabaseConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Suite de tests unitaires JUnit 5 validant les calculs Streams/Lambdas du Tableau de Bord,
 * les Collections (Set, List, Map), les Predicates/Comparators et l'authentification SHA-256 (RG-08).
 */
class StatistiquesEtCollectionsTest {

    private StatistiquesService statistiquesService;
    private PatientService patientService;
    private AuthentificationService authService;

    @BeforeEach
    void setUp() {
        DatabaseConnection.useTestDatabaseAndReset();
        statistiquesService = new StatistiquesService();
        patientService = new PatientService();
        authService = new AuthentificationService();
    }

    @Test
    @DisplayName("Calculs financiers du Tableau de Bord via Java Streams (CA, Encaissé, Reste, Moyenne)")
    void testCalculsFinanciersStreams() {
        // Factures : 1550 + 600 + 3500 + 650 = 6300.00 MAD
        BigDecimal caTotal = statistiquesService.calculerChiffreAffairesTotal();
        assertEquals(0, new BigDecimal("6300.00").compareTo(caTotal));

        // Paiements : 1550 + 600 + 1500 + 500 = 4150.00 MAD
        BigDecimal totalEncaisse = statistiquesService.calculerTotalEncaisse();
        assertEquals(0, new BigDecimal("4150.00").compareTo(totalEncaisse));

        // Reste à recouvrer : 1500 (Facture #3) + 650 (Facture #4) = 2150.00 MAD
        BigDecimal reste = statistiquesService.calculerTotalResteARecouvrer();
        assertEquals(0, new BigDecimal("2150.00").compareTo(reste));

        // Moyenne des 4 factures : 6300 / 4 = 1575.00 MAD
        BigDecimal moyenne = statistiquesService.calculerMontantMoyenFacture();
        assertEquals(0, new BigDecimal("1575.00").compareTo(moyenne));

        // Regroupement par mode de paiement
        Map<ModePaiement, BigDecimal> parMode = statistiquesService.grouperEncaissementsParMode();
        assertEquals(0, new BigDecimal("1100.00").compareTo(parMode.get(ModePaiement.ESPECES)));
        assertEquals(0, new BigDecimal("1550.00").compareTo(parMode.get(ModePaiement.CARTE_BANCAIRE)));
        assertEquals(0, new BigDecimal("1500.00").compareTo(parMode.get(ModePaiement.CHEQUE)));
    }

    @Test
    @DisplayName("Filtrage par Predicate, tri par Comparator et extraction de Set<String> sur les patients")
    void testPatientCollectionsPredicateComparator() {
        Set<String> assurances = patientService.obtenirAssurancesUniques();
        assertTrue(assurances.contains("CNOPS"));
        assertTrue(assurances.contains("CNSS"));

        List<Patient> tous = patientService.listerTousLesPatients();
        Predicate<Patient> filtreCnops = PatientService.predicatAssurance("CNOPS");
        List<Patient> patientsCnops = patientService.filtrerEtTrier(tous, filtreCnops, PatientService.COMPARATEUR_NOM_ASC);

        assertEquals(2, patientsCnops.size(), "2 patients sont affiliés à la CNOPS dans le jeu de test");
        assertEquals("IDRISSI", patientsCnops.get(0).getNom(), "IDRISSI doit précéder MANSOURI par ordre alphabétique");
        assertEquals("MANSOURI", patientsCnops.get(1).getNom());
    }

    @Test
    @DisplayName("Authentification SHA-256 (RG-08) et contrôle d'accès par rôle (RBAC)")
    void testAuthentificationEtRbac() throws AuthentificationException {
        Utilisateur dentiste = authService.authentifier("adam", "dent123");
        assertInstanceOf(Dentiste.class, dentiste);
        assertEquals(RoleUtilisateur.DENTISTE, dentiste.getRole());

        assertTrue(authService.aAccesAuModule(dentiste, "CONSULTATIONS"));
        assertFalse(authService.aAccesAuModule(dentiste, "UTILISATEURS"));

        Utilisateur secretaire = authService.authentifier("ibtissam", "sec123");
        assertInstanceOf(Secretaire.class, secretaire);
        assertFalse(authService.aAccesAuModule(secretaire, "CONSULTATIONS"),
                "Une secrétaire ne doit pas avoir accès à la saisie clinique des consultations");

        Utilisateur admin = authService.authentifier("ayoub", "admin123");
        assertInstanceOf(Administrateur.class, admin);
        assertTrue(authService.aAccesAuModule(admin, "UTILISATEURS"));

        assertThrows(AuthentificationException.class,
                () -> authService.authentifier("adam", "mauvais_mot_de_passe"));
    }
}
