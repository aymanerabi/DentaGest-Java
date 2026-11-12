package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.PasswordUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Référentiel de données en mémoire pré-initialisé avec le jeu de données de référence
 * de {@code dentagest_schema.sql}. Permet l'exécution des tests unitaires JUnit 5
 * et le fonctionnement autonome de l'interface si le serveur MySQL local est arrêté.
 */
public final class InMemoryDataStore {

    private static final Map<Integer, Utilisateur> UTILISATEURS = new ConcurrentHashMap<>();
    private static final Map<Integer, Patient> PATIENTS = new ConcurrentHashMap<>();
    private static final Map<Integer, Acte> ACTES = new ConcurrentHashMap<>();
    private static final Map<Integer, RendezVous> RENDEZ_VOUS = new ConcurrentHashMap<>();
    private static final Map<Integer, Consultation> CONSULTATIONS = new ConcurrentHashMap<>();
    private static final Map<Integer, ActeRealise> ACTES_REALISES = new ConcurrentHashMap<>();
    private static final Map<Integer, Facture> FACTURES = new ConcurrentHashMap<>();
    private static final Map<Integer, Paiement> PAIEMENTS = new ConcurrentHashMap<>();
    private static final Map<Integer, DocumentMedical> DOCUMENTS = new ConcurrentHashMap<>();

    private static final AtomicInteger SEQ_UTILISATEUR = new AtomicInteger(10);
    private static final AtomicInteger SEQ_PATIENT = new AtomicInteger(10);
    private static final AtomicInteger SEQ_ACTE = new AtomicInteger(20);
    private static final AtomicInteger SEQ_RDV = new AtomicInteger(20);
    private static final AtomicInteger SEQ_CONSULT = new AtomicInteger(20);
    private static final AtomicInteger SEQ_ACTE_REALISE = new AtomicInteger(30);
    private static final AtomicInteger SEQ_FACTURE = new AtomicInteger(20);
    private static final AtomicInteger SEQ_PAIEMENT = new AtomicInteger(20);
    private static final AtomicInteger SEQ_DOC = new AtomicInteger(20);

    static {
        resetAndSeed();
    }

    private InMemoryDataStore() {
    }

    /**
     * Réinitialise et peuple le jeu de données complet identique au script SQL MySQL 8.
     */
    public static synchronized void resetAndSeed() {
        UTILISATEURS.clear();
        PATIENTS.clear();
        ACTES.clear();
        RENDEZ_VOUS.clear();
        CONSULTATIONS.clear();
        ACTES_REALISES.clear();
        FACTURES.clear();
        PAIEMENTS.clear();
        DOCUMENTS.clear();

        // 1. Utilisateurs
        Administrateur admin = new Administrateur(1, "EL FASSI", "Karim", "AB102030", "0661102030",
                "k.elfassi@dentagest.ma", "Bd Zerktouni, Casablanca",
                "admin", PasswordUtils.hashPassword("admin123"), 3, true, LocalDateTime.now().minusMonths(3));
        Dentiste d1 = new Dentiste(2, "ALAMI", "Youssef", "BE445566", "0661445566",
                "y.alami@dentagest.ma", "Quartier Maarif, Casablanca",
                "dr.alami", PasswordUtils.hashPassword("dent123"),
                "Chirurgie Dentaire & Implantologie", "ONMD-1042", true, LocalDateTime.now().minusMonths(3));
        Dentiste d2 = new Dentiste(3, "BENNANI", "Nadia", "BK778899", "0662778899",
                "n.bennani@dentagest.ma", "Quartier Gauthier, Casablanca",
                "dr.bennani", PasswordUtils.hashPassword("dent123"),
                "Orthodontie & Esthétique", "ONMD-2089", true, LocalDateTime.now().minusMonths(3));
        Secretaire sec = new Secretaire(4, "TAZI", "Salma", "BH334455", "0663334455",
                "s.tazi@dentagest.ma", "2 Mars, Casablanca",
                "sec.salma", PasswordUtils.hashPassword("sec123"),
                "Secrétaire Médicale Principale", new BigDecimal("1200.00"), true, LocalDateTime.now().minusMonths(3));
        Dentiste d3 = new Dentiste(5, "AYOUB", "Docteur", "BK909011", "0661909011",
                "dr.ayoub@dentagest.ma", "Bd d'Anfa, Casablanca",
                "dr.ayoub", PasswordUtils.hashPassword("dent123"),
                "Parodontologie & Esthétique Dentaire", "ONMD-3055", true, LocalDateTime.now().minusMonths(1));

        UTILISATEURS.put(admin.getId(), admin);
        UTILISATEURS.put(d1.getId(), d1);
        UTILISATEURS.put(d2.getId(), d2);
        UTILISATEURS.put(sec.getId(), sec);
        UTILISATEURS.put(d3.getId(), d3);

        // 2. Patients
        Patient p1 = new Patient(1, "DOS-2026-001", "MANSOURI", "Amine", "BK512340",
                LocalDate.of(1988, 4, 15), "M", "0661987654", "amine.mansouri@email.ma",
                "14 Rue Ibnou Toufail, Casablanca", "O+", "CNOPS",
                "Hypertension artérielle contrôlée", "Pénicilline", LocalDate.of(2026, 9, 1));
        Patient p2 = new Patient(2, "DOS-2026-002", "CHAOUI", "Kenza", "BE623451",
                LocalDate.of(1995, 11, 22), "F", "0664112233", "kenza.chaoui@email.ma",
                "88 Bd Anfa, Casablanca", "A+", "CNSS",
                "Aucun antécédent notable", "Aucune", LocalDate.of(2026, 9, 10));
        Patient p3 = new Patient(3, "DOS-2026-003", "BERRADA", "Mehdi", "BH734562",
                LocalDate.of(1979, 7, 3), "M", "0665443322", "mehdi.berrada@email.ma",
                "Résidence Al Manar, Californie, Casablanca", "B+", "AXA Assurance",
                "Diabète type 2 équilibré", "Latex", LocalDate.of(2026, 9, 18));
        Patient p4 = new Patient(4, "DOS-2026-004", "OUAZZANI", "Fatima Zahra", "AB845673",
                LocalDate.of(2001, 2, 19), "F", "0667889900", "fz.ouazzani@email.ma",
                "Rue d'Alger, Casablanca", "O-", "RMA Watanya",
                "Asthme léger saisonnier", "Aspirine / AINS", LocalDate.of(2026, 10, 2));
        Patient p5 = new Patient(5, "DOS-2026-005", "IDRISSI", "Omar", "CD956784",
                LocalDate.of(1992, 8, 30), "M", "0668556677", "omar.idrissi@email.ma",
                "Hay Hassani, Casablanca", "AB+", "CNOPS",
                "Aucun", "Aucune", LocalDate.of(2026, 10, 12));
        Patient p6 = new Patient(6, "DOS-2026-006", "LAHLOU", "Meryem", "BK112299",
                LocalDate.of(1985, 12, 9), "F", "0669123456", "meryem.lahlou@email.ma",
                "Bourgogne, Casablanca", "A-", "Sanlam",
                "Grossesse 2e trimestre", "Iode", LocalDate.of(2026, 10, 25));

        for (Patient p : List.of(p1, p2, p3, p4, p5, p6)) {
            PATIENTS.put(p.getId(), p);
        }

        // 3. Catalogue des Actes
        List<Acte> actesInit = List.of(
                new Acte(1, "CONS-01", "Consultation dentaire initiale & Bilan clinique", CategorieActe.CONSULTATION, new BigDecimal("200.00"), "Examen endobuccal complet"),
                new Acte(2, "RAD-01", "Radiographie rétro-alvéolaire numérique", CategorieActe.RADIOLOGIE, new BigDecimal("150.00"), "Cliché radiologique ciblé"),
                new Acte(3, "RAD-02", "Radiographie panoramique dentaire", CategorieActe.RADIOLOGIE, new BigDecimal("300.00"), "Cliché panoramique complet"),
                new Acte(4, "PARO-01", "Détartrage complet sus et sous-gingival + Polissage", CategorieActe.PARODONTOLOGIE, new BigDecimal("400.00"), "Assainissement parodontal"),
                new Acte(5, "SOIN-01", "Restauration composite esthétique (1 à 2 faces)", CategorieActe.SOINS_CONSERVATEURS, new BigDecimal("450.00"), "Soin conservateur composite"),
                new Acte(6, "SOIN-02", "Restauration composite complexe (3 faces ou plus)", CategorieActe.SOINS_CONSERVATEURS, new BigDecimal("600.00"), "Reconstitution coronaire"),
                new Acte(7, "ENDO-01", "Traitement endodontique monoradiculé", CategorieActe.ENDODONTIE, new BigDecimal("800.00"), "Dévitalisation incisive/canine"),
                new Acte(8, "ENDO-02", "Traitement endodontique pluriradiculé (Molaire)", CategorieActe.ENDODONTIE, new BigDecimal("1200.00"), "Dévitalisation mécanisée"),
                new Acte(9, "CHIR-01", "Extraction dentaire simple", CategorieActe.CHIRURGIE, new BigDecimal("350.00"), "Avulsion dentaire simple"),
                new Acte(10, "CHIR-02", "Extraction chirurgicale dent de sagesse incluse", CategorieActe.CHIRURGIE, new BigDecimal("1500.00"), "Avulsion chirurgicale"),
                new Acte(11, "PROT-01", "Couronne céramo-céramique (Zircone)", CategorieActe.PROTHESE, new BigDecimal("3500.00"), "Prothèse fixée Zircone"),
                new Acte(12, "ORTH-01", "Semestre de traitement orthodontique multi-attaches", CategorieActe.ORTHODONTIE, new BigDecimal("4500.00"), "Suivi orthodontique")
        );
        for (Acte a : actesInit) {
            ACTES.put(a.getId(), a);
        }

        // 4. Rendez-vous (Historiques + Aujourd'hui)
        LocalDate today = LocalDate.now();
        List<RendezVous> rdvsInit = List.of(
                creerRdv(1, p1, d1, LocalDateTime.of(2026, 10, 15, 9, 30), 45, "Douleur aiguë molaire inférieure droite (46)", StatutRendezVous.TERMINE, "Urgence endodontique traitée"),
                creerRdv(2, p2, d2, LocalDateTime.of(2026, 10, 20, 11, 0), 30, "Détartrage et contrôle esthétique", StatutRendezVous.TERMINE, "RAS, patiente coopérante"),
                creerRdv(3, p3, d1, LocalDateTime.of(2026, 11, 5, 14, 30), 60, "Pose couronne Zircone sur dent 26", StatutRendezVous.TERMINE, "Scellement définitif réalisé"),
                creerRdv(4, p4, d2, LocalDateTime.of(2026, 11, 10, 10, 0), 45, "Soin carie prémolaire et bilan orthodontique", StatutRendezVous.TERMINE, "Suivi programmé"),
                creerRdv(5, p5, d1, today.atTime(9, 0), 30, "Contrôle post-extraction et détartrage", StatutRendezVous.CONFIRME, "Patient ponctuel"),
                creerRdv(6, p6, d1, today.atTime(10, 30), 45, "Sensibilité gingivale et soin composite", StatutRendezVous.PLANIFIE, "Précaution grossesse 2e trimestre"),
                creerRdv(7, p1, d2, today.atTime(11, 30), 45, "Bilan esthétique et panoramique", StatutRendezVous.CONFIRME, "Attention allergie pénicilline"),
                creerRdv(8, p2, d1, today.atTime(15, 0), 60, "Extraction dent de sagesse 38", StatutRendezVous.PLANIFIE, "Prévoir ordonnance post-opératoire")
        );
        for (RendezVous r : rdvsInit) {
            RENDEZ_VOUS.put(r.getId(), r);
        }

        // 5. Consultations et Actes Réalisés
        Consultation c1 = new Consultation(1, 1, 1, 2, LocalDateTime.of(2026, 10, 15, 9, 35),
                "Douleur aiguë molaire inférieure droite (46)",
                "Pulpite irréversible aiguë sur la 46 avec réaction péri-apicale débutante",
                "Anesthésie locale sans vasoconstricteur (HTA), biopulpectomie réalisée sous digue.");
        c1.setPatient(p1);
        c1.setDentiste(d1);

        Consultation c2 = new Consultation(2, 2, 2, 3, LocalDateTime.of(2026, 10, 20, 11, 5),
                "Détartrage et contrôle esthétique",
                "Gingivite tartrique modérée localisée au secteur incisivo-canin inférieur",
                "Détartrage ultrasonique complet et enseignement à l'hygiène bucco-dentaire.");
        c2.setPatient(p2);
        c2.setDentiste(d2);

        Consultation c3 = new Consultation(3, 3, 3, 2, LocalDateTime.of(2026, 11, 5, 14, 35),
                "Pose couronne Zircone sur dent 26",
                "Délabrement coronaire post-endodontique de la 26 nécessitant une couronne",
                "Essayage, contrôle de l'occlusion et assemblage définitif de la couronne zircone.");
        c3.setPatient(p3);
        c3.setDentiste(d1);

        Consultation c4 = new Consultation(4, 4, 4, 3, LocalDateTime.of(2026, 11, 10, 10, 5),
                "Soin carie prémolaire et bilan orthodontique",
                "Lésion carieuse dentinaire moyenne sur 14 (Classe II)",
                "Éviction carieuse et restauration composite stratifiée sur la 14.");
        c4.setPatient(p4);
        c4.setDentiste(d2);

        List<ActeRealise> arsInit = List.of(
                creerActeRealise(1, 1, ACTES.get(1), 0, 1, new BigDecimal("200.00"), "Consultation d'urgence"),
                creerActeRealise(2, 1, ACTES.get(2), 46, 1, new BigDecimal("150.00"), "Cliché pré et post-opératoire 46"),
                creerActeRealise(3, 1, ACTES.get(8), 46, 1, new BigDecimal("1200.00"), "Endodontie molaire 46 (3 canaux)"),
                creerActeRealise(4, 2, ACTES.get(1), 0, 1, new BigDecimal("200.00"), "Bilan initial"),
                creerActeRealise(5, 2, ACTES.get(4), 0, 1, new BigDecimal("400.00"), "Détartrage complet + polissage"),
                creerActeRealise(6, 3, ACTES.get(11), 26, 1, new BigDecimal("3500.00"), "Couronne Zircone unitaire sur 26"),
                creerActeRealise(7, 4, ACTES.get(1), 0, 1, new BigDecimal("200.00"), "Consultation"),
                creerActeRealise(8, 4, ACTES.get(5), 14, 1, new BigDecimal("450.00"), "Composite 2 faces sur 14")
        );
        for (ActeRealise ar : arsInit) {
            ACTES_REALISES.put(ar.getId(), ar);
        }
        c1.setActesRealises(new ArrayList<>(List.of(arsInit.get(0), arsInit.get(1), arsInit.get(2))));
        c2.setActesRealises(new ArrayList<>(List.of(arsInit.get(3), arsInit.get(4))));
        c3.setActesRealises(new ArrayList<>(List.of(arsInit.get(5))));
        c4.setActesRealises(new ArrayList<>(List.of(arsInit.get(6), arsInit.get(7))));

        for (Consultation c : List.of(c1, c2, c3, c4)) {
            CONSULTATIONS.put(c.getId(), c);
        }

        // 6. Factures et Paiements
        Facture f1 = new Facture(1, "FAC-2026-0001", 1, 1, LocalDateTime.of(2026, 10, 15, 10, 30),
                new BigDecimal("1550.00"), new BigDecimal("1550.00"), StatutFacture.PAYEE);
        f1.setPatient(p1);
        f1.setConsultation(c1);

        Facture f2 = new Facture(2, "FAC-2026-0002", 2, 2, LocalDateTime.of(2026, 10, 20, 11, 45),
                new BigDecimal("600.00"), new BigDecimal("600.00"), StatutFacture.PAYEE);
        f2.setPatient(p2);
        f2.setConsultation(c2);

        Facture f3 = new Facture(3, "FAC-2026-0003", 3, 3, LocalDateTime.of(2026, 11, 5, 15, 40),
                new BigDecimal("3500.00"), new BigDecimal("2000.00"), StatutFacture.PARTIELLEMENT_PAYEE);
        f3.setPatient(p3);
        f3.setConsultation(c3);

        Facture f4 = new Facture(4, "FAC-2026-0004", 4, 4, LocalDateTime.of(2026, 11, 10, 11, 0),
                new BigDecimal("650.00"), BigDecimal.ZERO, StatutFacture.NON_PAYEE);
        f4.setPatient(p4);
        f4.setConsultation(c4);

        for (Facture f : List.of(f1, f2, f3, f4)) {
            FACTURES.put(f.getId(), f);
        }

        List<Paiement> paiementsInit = List.of(
                new Paiement(1, 1, LocalDateTime.of(2026, 10, 15, 10, 35), new BigDecimal("1550.00"), ModePaiement.CARTE_BANCAIRE, "TPE-884920"),
                new Paiement(2, 2, LocalDateTime.of(2026, 10, 20, 11, 50), new BigDecimal("600.00"), ModePaiement.ESPECES, "ESP-20261020-01"),
                new Paiement(3, 3, LocalDateTime.of(2026, 11, 5, 15, 45), new BigDecimal("1500.00"), ModePaiement.CHEQUE, "CHQ-BMCE-441092"),
                new Paiement(4, 3, LocalDateTime.of(2026, 11, 8, 16, 15), new BigDecimal("500.00"), ModePaiement.ESPECES, "ESP-20261108-02")
        );
        for (Paiement pay : paiementsInit) {
            PAIEMENTS.put(pay.getId(), pay);
        }

        // 7. Documents Médicaux
        Ordonnance ord1 = new Ordonnance(1, 1, 1, 2, LocalDate.of(2026, 10, 15),
                "1. Spiramycine / Métronidazole (Birodogyl) : 1 comprimé 3 fois/jour pendant 6 jours.\n"
                        + "2. Paracétamol 1000 mg : 1 comprimé toutes les 6h si douleur.\n"
                        + "3. Bain de bouche Chlorhexidine 0,12% : 2 fois/jour pendant 7 jours.",
                "exports/ordonnance_DOS-2026-001.pdf");
        ord1.setPatient(p1);
        ord1.setDentiste(d1);

        Certificat cert1 = new Certificat(2, 1, 1, 2, LocalDate.of(2026, 10, 15),
                2, "Soins endodontiques chirurgicaux nécessitant un repos médical de 48 heures.",
                "exports/certificat_DOS-2026-001.pdf");
        cert1.setPatient(p1);
        cert1.setDentiste(d1);

        DOCUMENTS.put(ord1.getId(), ord1);
        DOCUMENTS.put(cert1.getId(), cert1);
    }

    private static RendezVous creerRdv(int id, Patient p, Dentiste d, LocalDateTime debut, int duree,
                                       String motif, StatutRendezVous statut, String notes) {
        RendezVous r = new RendezVous(id, p.getId(), d.getId(), debut, duree, motif, statut, notes);
        r.setPatient(p);
        r.setDentiste(d);
        return r;
    }

    private static ActeRealise creerActeRealise(int id, int consultId, Acte acte, int dent, int qte,
                                                BigDecimal prix, String remarque) {
        ActeRealise ar = new ActeRealise(id, consultId, acte.getId(), dent, qte, prix, remarque);
        ar.setActe(acte);
        return ar;
    }

    public static Map<Integer, Utilisateur> utilisateurs() { return UTILISATEURS; }
    public static Map<Integer, Patient> patients() { return PATIENTS; }
    public static Map<Integer, Acte> actes() { return ACTES; }
    public static Map<Integer, RendezVous> rendezVous() { return RENDEZ_VOUS; }
    public static Map<Integer, Consultation> consultations() { return CONSULTATIONS; }
    public static Map<Integer, ActeRealise> actesRealises() { return ACTES_REALISES; }
    public static Map<Integer, Facture> factures() { return FACTURES; }
    public static Map<Integer, Paiement> paiements() { return PAIEMENTS; }
    public static Map<Integer, DocumentMedical> documents() { return DOCUMENTS; }

    public static int nextUtilisateurId() { return SEQ_UTILISATEUR.incrementAndGet(); }
    public static int nextPatientId() { return SEQ_PATIENT.incrementAndGet(); }
    public static int nextActeId() { return SEQ_ACTE.incrementAndGet(); }
    public static int nextRdvId() { return SEQ_RDV.incrementAndGet(); }
    public static int nextConsultId() { return SEQ_CONSULT.incrementAndGet(); }
    public static int nextActeRealiseId() { return SEQ_ACTE_REALISE.incrementAndGet(); }
    public static int nextFactureId() { return SEQ_FACTURE.incrementAndGet(); }
    public static int nextPaiementId() { return SEQ_PAIEMENT.incrementAndGet(); }
    public static int nextDocId() { return SEQ_DOC.incrementAndGet(); }
}
