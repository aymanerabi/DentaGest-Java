package ma.emsi.dentagest.util;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Initialise le schéma SQL relationnel complet (9 tables avec clés étrangères et contraintes)
 * et charge les données initiales de référence UNE SEULE FOIS si la base locale est vide.
 * Toutes les opérations ultérieures de l'application sont persistées sur disque via JDBC.
 */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    /**
     * Crée le schéma s'il n'existe pas encore et insère les données initiales si la table
     * {@code utilisateur} est vide. Ne réinitialise jamais des données déjà enregistrées.
     */
    public static synchronized void initializeIfNeeded(Connection conn) throws SQLException {
        createSchema(conn);
        if (isDatabaseEmpty(conn)) {
            seedInitialData(conn);
        } else {
            ajouterCompteAymaneSiAbsent(conn);
            appliquerMigrationsSchema(conn);
        }
    }

    /**
     * Ajoute de manière idempotente les colonnes introduites après la création initiale de la base
     * (ex. {@code patient.archive} pour l'archivage doux EF-08 / RG-07).
     */
    private static void appliquerMigrationsSchema(Connection conn) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        boolean hasArchive = false;
        try (ResultSet cols = meta.getColumns(null, null, "patient", "archive")) {
            if (cols.next()) {
                hasArchive = true;
            }
        }
        if (!hasArchive) {
            try (ResultSet cols = meta.getColumns(null, null, "PATIENT", "ARCHIVE")) {
                if (cols.next()) {
                    hasArchive = true;
                }
            }
        }
        if (!hasArchive) {
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE patient ADD COLUMN archive BOOLEAN NOT NULL DEFAULT FALSE");
            }
        }
    }

    /**
     * Ajoute le compte administrateur « aymane » dans une base déjà initialisée avant son ajout
     * au jeu de données. Sans effet si l'identifiant ou le CIN existe déjà.
     */
    private static void ajouterCompteAymaneSiAbsent(Connection conn) throws SQLException {
        try (PreparedStatement check = conn.prepareStatement(
                "SELECT COUNT(*) FROM utilisateur WHERE username = ? OR cin = ?")) {
            check.setString(1, "aymane");
            check.setString(2, "AR778899");
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }
        String sqlUser = """
                INSERT INTO utilisateur (nom, prenom, cin, telephone, email, adresse, username, password_hash,
                                         role, specialite, numero_ordre, poste, prime, niveau_acces, actif, date_creation)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sqlUser)) {
            insertUser(ps, "AYMANE", "", "AR778899", "0662778899", "aymane@dentagest.ma",
                    "Agdal, Rabat", "aymane", PasswordUtils.hashPassword("aymane123"),
                    "ADMINISTRATEUR", null, null, null, BigDecimal.ZERO, 3, true,
                    Timestamp.valueOf(LocalDateTime.now()));
        }
    }

    /**
     * Réinitialise complètement la base de test (DROP ALL OBJECTS puis DDL + jeu initial).
     * Réservé exclusivement aux tests unitaires JUnit 5 sur base H2 en mémoire.
     */
    public static synchronized void resetAndSeedForTests(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("DROP ALL OBJECTS");
        }
        createSchema(conn);
        seedInitialData(conn);
    }

    private static boolean isDatabaseEmpty(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM utilisateur")) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    private static void createSchema(Connection conn) throws SQLException {
        String[] ddls = {
                """
                CREATE TABLE IF NOT EXISTS utilisateur (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    nom VARCHAR(80) NOT NULL,
                    prenom VARCHAR(80) NOT NULL,
                    cin VARCHAR(20) NOT NULL UNIQUE,
                    telephone VARCHAR(25) NOT NULL,
                    email VARCHAR(120) UNIQUE,
                    adresse VARCHAR(255),
                    username VARCHAR(50) NOT NULL UNIQUE,
                    password_hash VARCHAR(128) NOT NULL,
                    role VARCHAR(30) NOT NULL,
                    specialite VARCHAR(100) NULL,
                    numero_ordre VARCHAR(50) NULL,
                    poste VARCHAR(100) NULL,
                    prime DECIMAL(10, 2) DEFAULT 0.00,
                    niveau_acces INT DEFAULT 1,
                    actif BOOLEAN NOT NULL DEFAULT TRUE,
                    date_creation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS patient (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    numero_dossier VARCHAR(30) NOT NULL UNIQUE,
                    nom VARCHAR(80) NOT NULL,
                    prenom VARCHAR(80) NOT NULL,
                    cin VARCHAR(20) NOT NULL UNIQUE,
                    date_naissance DATE NOT NULL,
                    sexe VARCHAR(5) NOT NULL,
                    telephone VARCHAR(25) NOT NULL,
                    email VARCHAR(120),
                    adresse VARCHAR(255),
                    groupe_sanguin VARCHAR(10) DEFAULT 'O+',
                    assurance VARCHAR(80) DEFAULT 'Aucune',
                    antecedents_medicaux TEXT,
                    allergies TEXT,
                    date_inscription DATE NOT NULL DEFAULT CURRENT_DATE,
                    archive BOOLEAN NOT NULL DEFAULT FALSE
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS acte (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    code VARCHAR(20) NOT NULL UNIQUE,
                    libelle VARCHAR(150) NOT NULL,
                    categorie VARCHAR(40) NOT NULL,
                    tarif_base DECIMAL(10, 2) NOT NULL CHECK (tarif_base >= 0),
                    description TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS rendez_vous (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    patient_id INT NOT NULL,
                    dentiste_id INT NOT NULL,
                    date_heure_debut TIMESTAMP NOT NULL,
                    duree_minutes INT NOT NULL DEFAULT 30 CHECK (duree_minutes >= 15),
                    motif VARCHAR(255) NOT NULL,
                    statut VARCHAR(30) NOT NULL DEFAULT 'PLANIFIE',
                    notes TEXT,
                    CONSTRAINT fk_rdv_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE CASCADE,
                    CONSTRAINT fk_rdv_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur(id) ON DELETE RESTRICT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS consultation (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    rendez_vous_id INT NULL UNIQUE,
                    patient_id INT NOT NULL,
                    dentiste_id INT NOT NULL,
                    date_consultation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    motif VARCHAR(255) NOT NULL,
                    diagnostic TEXT NOT NULL,
                    observations TEXT,
                    CONSTRAINT fk_consult_rdv FOREIGN KEY (rendez_vous_id) REFERENCES rendez_vous(id) ON DELETE SET NULL,
                    CONSTRAINT fk_consult_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE CASCADE,
                    CONSTRAINT fk_consult_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur(id) ON DELETE RESTRICT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS acte_realise (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    consultation_id INT NOT NULL,
                    acte_id INT NOT NULL,
                    numero_dent INT NOT NULL DEFAULT 0,
                    quantite INT NOT NULL DEFAULT 1 CHECK (quantite >= 1),
                    prix_applique DECIMAL(10, 2) NOT NULL CHECK (prix_applique >= 0),
                    remarque VARCHAR(255),
                    CONSTRAINT fk_ar_consultation FOREIGN KEY (consultation_id) REFERENCES consultation(id) ON DELETE CASCADE,
                    CONSTRAINT fk_ar_acte FOREIGN KEY (acte_id) REFERENCES acte(id) ON DELETE RESTRICT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS facture (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    numero_facture VARCHAR(30) NOT NULL UNIQUE,
                    consultation_id INT NOT NULL UNIQUE,
                    patient_id INT NOT NULL,
                    date_facture TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    montant_total DECIMAL(10, 2) NOT NULL CHECK (montant_total >= 0),
                    montant_paye DECIMAL(10, 2) NOT NULL DEFAULT 0.00 CHECK (montant_paye >= 0),
                    statut VARCHAR(30) NOT NULL DEFAULT 'NON_PAYEE',
                    CONSTRAINT fk_facture_consultation FOREIGN KEY (consultation_id) REFERENCES consultation(id) ON DELETE RESTRICT,
                    CONSTRAINT fk_facture_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE RESTRICT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS paiement (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    facture_id INT NOT NULL,
                    date_paiement TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    montant DECIMAL(10, 2) NOT NULL CHECK (montant > 0),
                    mode_paiement VARCHAR(30) NOT NULL DEFAULT 'ESPECES',
                    reference_transaction VARCHAR(100),
                    CONSTRAINT fk_paiement_facture FOREIGN KEY (facture_id) REFERENCES facture(id) ON DELETE CASCADE
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS document_medical (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    consultation_id INT NOT NULL,
                    patient_id INT NOT NULL,
                    dentiste_id INT NOT NULL,
                    type_document VARCHAR(30) NOT NULL,
                    date_emission DATE NOT NULL DEFAULT CURRENT_DATE,
                    contenu_prescriptions TEXT NULL,
                    jours_repos INT DEFAULT 0,
                    motif_certificat VARCHAR(255) NULL,
                    chemin_pdf VARCHAR(255) NULL,
                    CONSTRAINT fk_doc_consultation FOREIGN KEY (consultation_id) REFERENCES consultation(id) ON DELETE CASCADE,
                    CONSTRAINT fk_doc_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE CASCADE,
                    CONSTRAINT fk_doc_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur(id) ON DELETE RESTRICT
                )
                """
        };

        try (Statement st = conn.createStatement()) {
            for (String ddl : ddls) {
                st.execute(ddl);
            }
        }
    }

    private static void seedInitialData(Connection conn) throws SQLException {
        boolean prevAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            // 1. Utilisateurs (Ayoub Admin, Adam Dentiste, Ibtissam Secrétaire, Aymane Admin)
            String sqlUser = """
                    INSERT INTO utilisateur (nom, prenom, cin, telephone, email, adresse, username, password_hash,
                                             role, specialite, numero_ordre, poste, prime, niveau_acces, actif, date_creation)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlUser)) {
                Timestamp created = Timestamp.valueOf(LocalDateTime.now().minusMonths(3));

                insertUser(ps, "AYOUB", "", "AB102030", "0661102030", "ayoub@dentagest.ma",
                        "Bd Zerktouni, Casablanca", "ayoub", PasswordUtils.hashPassword("admin123"),
                        "ADMINISTRATEUR", null, null, null, BigDecimal.ZERO, 3, true, created);

                insertUser(ps, "ADAM", "", "BE445566", "0661445566", "adam@dentagest.ma",
                        "Quartier Maarif, Casablanca", "adam", PasswordUtils.hashPassword("dent123"),
                        "DENTISTE", "Chirurgie Dentaire & Implantologie", "ONMD-1042", null, BigDecimal.ZERO, 2, true, created);

                insertUser(ps, "IBTISSAM", "", "BH334455", "0663334455", "ibtissam@dentagest.ma",
                        "2 Mars, Casablanca", "ibtissam", PasswordUtils.hashPassword("sec123"),
                        "SECRETAIRE", null, null, "Secrétaire Médicale Principale", new BigDecimal("1200.00"), 1, true, created);

                insertUser(ps, "AYMANE", "", "AR778899", "0662778899", "aymane@dentagest.ma",
                        "Agdal, Rabat", "aymane", PasswordUtils.hashPassword("aymane123"),
                        "ADMINISTRATEUR", null, null, null, BigDecimal.ZERO, 3, true, created);
            }

            // 2. Patients
            String sqlPatient = """
                    INSERT INTO patient (numero_dossier, nom, prenom, cin, date_naissance, sexe, telephone, email,
                                         adresse, groupe_sanguin, assurance, antecedents_medicaux, allergies, date_inscription)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlPatient)) {
                insertPatient(ps, "DOS-2026-001", "MANSOURI", "Amine", "BK512340", LocalDate.of(1988, 4, 15), "M",
                        "0661987654", "amine.mansouri@email.ma", "14 Rue Ibnou Toufail, Casablanca", "O+", "CNOPS",
                        "Hypertension artérielle contrôlée", "Pénicilline", LocalDate.of(2026, 9, 1));
                insertPatient(ps, "DOS-2026-002", "CHAOUI", "Kenza", "BE623451", LocalDate.of(1995, 11, 22), "F",
                        "0664112233", "kenza.chaoui@email.ma", "88 Bd Anfa, Casablanca", "A+", "CNSS",
                        "Aucun antécédent notable", "Aucune", LocalDate.of(2026, 9, 10));
                insertPatient(ps, "DOS-2026-003", "BERRADA", "Mehdi", "BH734562", LocalDate.of(1979, 7, 3), "M",
                        "0665443322", "mehdi.berrada@email.ma", "Résidence Al Manar, Californie, Casablanca", "B+", "AXA Assurance",
                        "Diabète type 2 équilibré", "Latex", LocalDate.of(2026, 9, 18));
                insertPatient(ps, "DOS-2026-004", "OUAZZANI", "Fatima Zahra", "AB845673", LocalDate.of(2001, 2, 19), "F",
                        "0667889900", "fz.ouazzani@email.ma", "Rue d'Alger, Casablanca", "O-", "RMA Watanya",
                        "Asthme léger saisonnier", "Aspirine / AINS", LocalDate.of(2026, 10, 2));
                insertPatient(ps, "DOS-2026-005", "IDRISSI", "Omar", "CD956784", LocalDate.of(1992, 8, 30), "M",
                        "0668556677", "omar.idrissi@email.ma", "Hay Hassani, Casablanca", "AB+", "CNOPS",
                        "Aucun", "Aucune", LocalDate.of(2026, 10, 12));
                insertPatient(ps, "DOS-2026-006", "LAHLOU", "Meryem", "BK112299", LocalDate.of(1985, 12, 9), "F",
                        "0669123456", "meryem.lahlou@email.ma", "Bourgogne, Casablanca", "A-", "Sanlam",
                        "Grossesse 2e trimestre", "Iode", LocalDate.of(2026, 10, 25));
            }

            // 3. Catalogue des Actes Dentaires
            String sqlActe = "INSERT INTO acte (code, libelle, categorie, tarif_base, description) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sqlActe)) {
                insertActe(ps, "CONS-01", "Consultation dentaire initiale & Bilan clinique", "CONSULTATION", "200.00", "Examen endobuccal complet et plan de traitement");
                insertActe(ps, "RAD-01", "Radiographie rétro-alvéolaire numérique", "RADIOLOGIE", "150.00", "Cliché radiologique ciblé haute définition");
                insertActe(ps, "RAD-02", "Radiographie panoramique dentaire", "RADIOLOGIE", "300.00", "Cliché panoramique complet des maxillaires");
                insertActe(ps, "PARO-01", "Détartrage complet sus et sous-gingival + Polissage", "PARODONTOLOGIE", "400.00", "Assainissement parodontal ultrasonique");
                insertActe(ps, "SOIN-01", "Restauration composite esthétique (1 à 2 faces)", "SOINS_CONSERVATEURS", "450.00", "Soin conservateur par résine composite");
                insertActe(ps, "SOIN-02", "Restauration composite complexe (3 faces ou plus)", "SOINS_CONSERVATEURS", "600.00", "Reconstitution coronaire stratifiée");
                insertActe(ps, "ENDO-01", "Traitement endodontique monoradiculé", "ENDODONTIE", "800.00", "Dévitalisation incisive / canine");
                insertActe(ps, "ENDO-02", "Traitement endodontique pluriradiculé (Molaire)", "ENDODONTIE", "1200.00", "Dévitalisation mécanisée sous digue");
                insertActe(ps, "CHIR-01", "Extraction dentaire simple", "CHIRURGIE", "350.00", "Avulsion dentaire sous anesthésie locale");
                insertActe(ps, "CHIR-02", "Extraction chirurgicale dent de sagesse incluse", "CHIRURGIE", "1500.00", "Alvéolectomie et avulsion chirurgicale");
                insertActe(ps, "PROT-01", "Couronne céramo-céramique (Zircone)", "PROTHESE", "3500.00", "Prothèse fixée unitaire tout céramique");
                insertActe(ps, "ORTH-01", "Semestre de traitement orthodontique multi-attaches", "ORTHODONTIE", "4500.00", "Suivi et activation orthodontique");
            }

            // 4. Rendez-vous (Historiques + Aujourd'hui)
            LocalDate today = LocalDate.now();
            String sqlRdv = """
                    INSERT INTO rendez_vous (patient_id, dentiste_id, date_heure_debut, duree_minutes, motif, statut, notes)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlRdv)) {
                insertRdv(ps, 1, 2, LocalDateTime.of(2026, 10, 15, 9, 30), 45, "Douleur aiguë molaire inférieure droite (46)", "TERMINE", "Urgence endodontique traitée");
                insertRdv(ps, 2, 2, LocalDateTime.of(2026, 10, 20, 11, 0), 30, "Détartrage et contrôle esthétique", "TERMINE", "RAS, patiente coopérante");
                insertRdv(ps, 3, 2, LocalDateTime.of(2026, 11, 5, 14, 30), 60, "Pose couronne Zircone sur dent 26", "TERMINE", "Scellement définitif réalisé");
                insertRdv(ps, 4, 2, LocalDateTime.of(2026, 11, 10, 10, 0), 45, "Soin carie prémolaire et bilan orthodontique", "TERMINE", "Suivi programmé");
                insertRdv(ps, 5, 2, today.atTime(9, 0), 30, "Contrôle post-extraction et détartrage", "CONFIRME", "Patient ponctuel");
                insertRdv(ps, 6, 2, today.atTime(10, 30), 45, "Sensibilité gingivale et soin composite", "PLANIFIE", "Précaution grossesse 2e trimestre");
                insertRdv(ps, 1, 2, today.plusDays(1).atTime(11, 30), 45, "Bilan esthétique et panoramique", "CONFIRME", "Attention allergie pénicilline");
                insertRdv(ps, 2, 2, today.atTime(15, 0), 60, "Extraction dent de sagesse 38", "PLANIFIE", "Prévoir ordonnance post-opératoire");
            }

            // 5. Consultations
            String sqlConsult = """
                    INSERT INTO consultation (rendez_vous_id, patient_id, dentiste_id, date_consultation, motif, diagnostic, observations)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlConsult)) {
                insertConsult(ps, 1, 1, 2, LocalDateTime.of(2026, 10, 15, 9, 35),
                        "Douleur aiguë molaire inférieure droite (46)",
                        "Pulpite irréversible aiguë sur la 46 avec réaction péri-apicale débutante",
                        "Anesthésie locale sans vasoconstricteur (HTA), biopulpectomie réalisée sous digue.");
                insertConsult(ps, 2, 2, 2, LocalDateTime.of(2026, 10, 20, 11, 5),
                        "Détartrage et contrôle esthétique",
                        "Gingivite tartrique modérée localisée au secteur incisivo-canin inférieur",
                        "Détartrage ultrasonique complet et enseignement à l'hygiène bucco-dentaire.");
                insertConsult(ps, 3, 3, 2, LocalDateTime.of(2026, 11, 5, 14, 35),
                        "Pose couronne Zircone sur dent 26",
                        "Délabrement coronaire post-endodontique de la 26 nécessitant une couronne",
                        "Essayage, contrôle de l'occlusion et assemblage définitif de la couronne zircone.");
                insertConsult(ps, 4, 4, 2, LocalDateTime.of(2026, 11, 10, 10, 5),
                        "Soin carie prémolaire et bilan orthodontique",
                        "Lésion carieuse dentinaire moyenne sur 14 (Classe II)",
                        "Éviction carieuse et restauration composite stratifiée sur la 14.");
            }

            // 6. Actes réalisés
            String sqlAr = """
                    INSERT INTO acte_realise (consultation_id, acte_id, numero_dent, quantite, prix_applique, remarque)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlAr)) {
                insertAr(ps, 1, 1, 0, 1, "200.00", "Consultation d'urgence");
                insertAr(ps, 1, 2, 46, 1, "150.00", "Cliché pré et post-opératoire 46");
                insertAr(ps, 1, 8, 46, 1, "1200.00", "Endodontie molaire 46 (3 canaux)");
                insertAr(ps, 2, 1, 0, 1, "200.00", "Bilan initial");
                insertAr(ps, 2, 4, 0, 1, "400.00", "Détartrage complet + polissage");
                insertAr(ps, 3, 11, 26, 1, "3500.00", "Couronne Zircone unitaire sur 26");
                insertAr(ps, 4, 1, 0, 1, "200.00", "Consultation");
                insertAr(ps, 4, 5, 14, 1, "450.00", "Composite 2 faces sur 14");
            }

            // 7. Factures
            String sqlFacture = """
                    INSERT INTO facture (numero_facture, consultation_id, patient_id, date_facture, montant_total, montant_paye, statut)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlFacture)) {
                insertFacture(ps, "FAC-2026-0001", 1, 1, LocalDateTime.of(2026, 10, 15, 10, 30), "1550.00", "1550.00", "PAYEE");
                insertFacture(ps, "FAC-2026-0002", 2, 2, LocalDateTime.of(2026, 10, 20, 11, 45), "600.00", "600.00", "PAYEE");
                insertFacture(ps, "FAC-2026-0003", 3, 3, LocalDateTime.of(2026, 11, 5, 15, 40), "3500.00", "2000.00", "PARTIELLEMENT_PAYEE");
                insertFacture(ps, "FAC-2026-0004", 4, 4, LocalDateTime.of(2026, 11, 10, 11, 0), "650.00", "0.00", "NON_PAYEE");
            }

            // 8. Paiements
            String sqlPaiement = """
                    INSERT INTO paiement (facture_id, date_paiement, montant, mode_paiement, reference_transaction)
                    VALUES (?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlPaiement)) {
                insertPaiement(ps, 1, LocalDateTime.of(2026, 10, 15, 10, 35), "1550.00", "CARTE_BANCAIRE", "TPE-884920");
                insertPaiement(ps, 2, LocalDateTime.of(2026, 10, 20, 11, 50), "600.00", "ESPECES", "ESP-20261020-01");
                insertPaiement(ps, 3, LocalDateTime.of(2026, 11, 5, 15, 45), "1500.00", "CHEQUE", "CHQ-BMCE-441092");
                insertPaiement(ps, 3, LocalDateTime.of(2026, 11, 8, 16, 15), "500.00", "ESPECES", "ESP-20261108-02");
            }

            // 9. Documents Médicaux
            String sqlDoc = """
                    INSERT INTO document_medical (consultation_id, patient_id, dentiste_id, type_document,
                                                  date_emission, contenu_prescriptions, jours_repos, motif_certificat, chemin_pdf)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sqlDoc)) {
                ps.setInt(1, 1);
                ps.setInt(2, 1);
                ps.setInt(3, 2);
                ps.setString(4, "ORDONNANCE");
                ps.setDate(5, Date.valueOf(LocalDate.of(2026, 10, 15)));
                ps.setString(6, "1. Spiramycine / Métronidazole (Birodogyl) : 1 comprimé 3 fois/jour pendant 6 jours (alternative allergie Pénicilline).\n"
                        + "2. Paracétamol 1000 mg : 1 comprimé toutes les 6h si douleur.\n"
                        + "3. Bain de bouche Chlorhexidine 0,12% : 2 fois/jour pendant 7 jours.");
                ps.setInt(7, 0);
                ps.setNull(8, Types.VARCHAR);
                ps.setString(9, "exports/ordonnance_DOS-2026-001.pdf");
                ps.executeUpdate();

                ps.setInt(1, 1);
                ps.setInt(2, 1);
                ps.setInt(3, 2);
                ps.setString(4, "CERTIFICAT_MEDICAL");
                ps.setDate(5, Date.valueOf(LocalDate.of(2026, 10, 15)));
                ps.setNull(6, Types.VARCHAR);
                ps.setInt(7, 2);
                ps.setString(8, "Soins endodontiques chirurgicaux nécessitant un repos médical de 48 heures.");
                ps.setString(9, "exports/certificat_DOS-2026-001.pdf");
                ps.executeUpdate();
            }

            conn.commit();
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(prevAutoCommit);
        }
    }

    private static void insertUser(PreparedStatement ps, String nom, String prenom, String cin, String tel,
                                   String email, String adresse, String username, String hash, String role,
                                   String spec, String ordre, String poste, BigDecimal prime, int niveau,
                                   boolean actif, Timestamp created) throws SQLException {
        ps.setString(1, nom);
        ps.setString(2, prenom);
        ps.setString(3, cin);
        ps.setString(4, tel);
        ps.setString(5, email);
        ps.setString(6, adresse);
        ps.setString(7, username);
        ps.setString(8, hash);
        ps.setString(9, role);
        ps.setString(10, spec);
        ps.setString(11, ordre);
        ps.setString(12, poste);
        ps.setBigDecimal(13, prime);
        ps.setInt(14, niveau);
        ps.setBoolean(15, actif);
        ps.setTimestamp(16, created);
        ps.executeUpdate();
    }

    private static void insertPatient(PreparedStatement ps, String dossier, String nom, String prenom, String cin,
                                      LocalDate dob, String sexe, String tel, String email, String adresse,
                                      String sang, String assurance, String antecedents, String allergies,
                                      LocalDate inscription) throws SQLException {
        ps.setString(1, dossier);
        ps.setString(2, nom);
        ps.setString(3, prenom);
        ps.setString(4, cin);
        ps.setDate(5, Date.valueOf(dob));
        ps.setString(6, sexe);
        ps.setString(7, tel);
        ps.setString(8, email);
        ps.setString(9, adresse);
        ps.setString(10, sang);
        ps.setString(11, assurance);
        ps.setString(12, antecedents);
        ps.setString(13, allergies);
        ps.setDate(14, Date.valueOf(inscription));
        ps.executeUpdate();
    }

    private static void insertActe(PreparedStatement ps, String code, String libelle, String categorie,
                                   String tarif, String desc) throws SQLException {
        ps.setString(1, code);
        ps.setString(2, libelle);
        ps.setString(3, categorie);
        ps.setBigDecimal(4, new BigDecimal(tarif));
        ps.setString(5, desc);
        ps.executeUpdate();
    }

    private static void insertRdv(PreparedStatement ps, int patId, int dentId, LocalDateTime dt, int duree,
                                  String motif, String statut, String notes) throws SQLException {
        ps.setInt(1, patId);
        ps.setInt(2, dentId);
        ps.setTimestamp(3, Timestamp.valueOf(dt));
        ps.setInt(4, duree);
        ps.setString(5, motif);
        ps.setString(6, statut);
        ps.setString(7, notes);
        ps.executeUpdate();
    }

    private static void insertConsult(PreparedStatement ps, int rdvId, int patId, int dentId, LocalDateTime dt,
                                      String motif, String diag, String obs) throws SQLException {
        ps.setInt(1, rdvId);
        ps.setInt(2, patId);
        ps.setInt(3, dentId);
        ps.setTimestamp(4, Timestamp.valueOf(dt));
        ps.setString(5, motif);
        ps.setString(6, diag);
        ps.setString(7, obs);
        ps.executeUpdate();
    }

    private static void insertAr(PreparedStatement ps, int consultId, int acteId, int dent, int qte,
                                 String prix, String remarque) throws SQLException {
        ps.setInt(1, consultId);
        ps.setInt(2, acteId);
        ps.setInt(3, dent);
        ps.setInt(4, qte);
        ps.setBigDecimal(5, new BigDecimal(prix));
        ps.setString(6, remarque);
        ps.executeUpdate();
    }

    private static void insertFacture(PreparedStatement ps, String num, int consultId, int patId, LocalDateTime dt,
                                      String total, String paye, String statut) throws SQLException {
        ps.setString(1, num);
        ps.setInt(2, consultId);
        ps.setInt(3, patId);
        ps.setTimestamp(4, Timestamp.valueOf(dt));
        ps.setBigDecimal(5, new BigDecimal(total));
        ps.setBigDecimal(6, new BigDecimal(paye));
        ps.setString(7, statut);
        ps.executeUpdate();
    }

    private static void insertPaiement(PreparedStatement ps, int factureId, LocalDateTime dt, String montant,
                                       String mode, String ref) throws SQLException {
        ps.setInt(1, factureId);
        ps.setTimestamp(2, Timestamp.valueOf(dt));
        ps.setBigDecimal(3, new BigDecimal(montant));
        ps.setString(4, mode);
        ps.setString(5, ref);
        ps.executeUpdate();
    }
}
