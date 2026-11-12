-- =============================================================================
-- DENTAGEST - SCRIPT DE CRÉATION ET D'INITIALISATION DE BASE DE DONNÉES (MySQL 8)
-- Architecture : ma.emsi.dentagest
-- Encodage     : UTF8MB4
-- =============================================================================

DROP DATABASE IF EXISTS dentagest;
CREATE DATABASE dentagest
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE dentagest;

-- -----------------------------------------------------------------------------
-- 1. TABLE : utilisateur (Héritage Single-Table pour Administrateur, Dentiste, Secretaire)
-- -----------------------------------------------------------------------------
CREATE TABLE utilisateur (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(80) NOT NULL,
    prenom VARCHAR(80) NOT NULL,
    cin VARCHAR(20) NOT NULL UNIQUE,
    telephone VARCHAR(25) NOT NULL,
    email VARCHAR(120) UNIQUE,
    adresse VARCHAR(255),
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL COMMENT 'Empreinte SHA-256 du mot de passe (RG-08)',
    role ENUM('ADMINISTRATEUR', 'DENTISTE', 'SECRETAIRE') NOT NULL,
    -- Attributs spécifiques à Dentiste
    specialite VARCHAR(100) NULL,
    numero_ordre VARCHAR(50) NULL,
    -- Attributs spécifiques à Secretaire
    poste VARCHAR(100) NULL,
    prime DECIMAL(10, 2) DEFAULT 0.00,
    -- Attributs spécifiques à Administrateur
    niveau_acces INT DEFAULT 1,
    actif BOOLEAN NOT NULL DEFAULT TRUE,
    date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_utilisateur_role (role),
    INDEX idx_utilisateur_username (username)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 2. TABLE : patient (Étend la classe abstraite Personne côté Java)
-- -----------------------------------------------------------------------------
CREATE TABLE patient (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_dossier VARCHAR(30) NOT NULL UNIQUE,
    nom VARCHAR(80) NOT NULL,
    prenom VARCHAR(80) NOT NULL,
    cin VARCHAR(20) NOT NULL UNIQUE,
    date_naissance DATE NOT NULL,
    sexe ENUM('M', 'F') NOT NULL,
    telephone VARCHAR(25) NOT NULL,
    email VARCHAR(120),
    adresse VARCHAR(255),
    groupe_sanguin ENUM('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-') DEFAULT 'O+',
    assurance VARCHAR(80) DEFAULT 'Aucune',
    antecedents_medicaux TEXT,
    allergies TEXT,
    date_inscription DATE NOT NULL DEFAULT (CURRENT_DATE),
    INDEX idx_patient_nom (nom, prenom),
    INDEX idx_patient_cin (cin)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 3. TABLE : acte (Catalogue des actes dentaires codifiés)
-- -----------------------------------------------------------------------------
CREATE TABLE acte (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    libelle VARCHAR(150) NOT NULL,
    categorie ENUM('CONSULTATION', 'SOINS_CONSERVATEURS', 'ENDODONTIE', 'CHIRURGIE', 'PROTHESE', 'PARODONTOLOGIE', 'ORTHODONTIE', 'RADIOLOGIE') NOT NULL,
    tarif_base DECIMAL(10, 2) NOT NULL CHECK (tarif_base >= 0),
    description TEXT
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 4. TABLE : rendez_vous (Agenda des dentistes)
-- -----------------------------------------------------------------------------
CREATE TABLE rendez_vous (
    id INT AUTO_INCREMENT PRIMARY KEY,
    patient_id INT NOT NULL,
    dentiste_id INT NOT NULL,
    date_heure_debut DATETIME NOT NULL,
    duree_minutes INT NOT NULL DEFAULT 30 CHECK (duree_minutes >= 15),
    motif VARCHAR(255) NOT NULL,
    statut ENUM('PLANIFIE', 'CONFIRME', 'EN_COURS', 'TERMINE', 'ANNULE') NOT NULL DEFAULT 'PLANIFIE',
    notes TEXT,
    CONSTRAINT fk_rdv_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE CASCADE,
    CONSTRAINT fk_rdv_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur(id) ON DELETE RESTRICT,
    INDEX idx_rdv_dentiste_date (dentiste_id, date_heure_debut),
    INDEX idx_rdv_patient (patient_id)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 5. TABLE : consultation (Dossier clinique de visite)
-- -----------------------------------------------------------------------------
CREATE TABLE consultation (
    id INT AUTO_INCREMENT PRIMARY KEY,
    rendez_vous_id INT NULL UNIQUE,
    patient_id INT NOT NULL,
    dentiste_id INT NOT NULL,
    date_consultation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    motif VARCHAR(255) NOT NULL,
    diagnostic TEXT NOT NULL,
    observations TEXT,
    CONSTRAINT fk_consult_rdv FOREIGN KEY (rendez_vous_id) REFERENCES rendez_vous(id) ON DELETE SET NULL,
    CONSTRAINT fk_consult_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE CASCADE,
    CONSTRAINT fk_consult_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur(id) ON DELETE RESTRICT,
    INDEX idx_consult_patient (patient_id),
    INDEX idx_consult_date (date_consultation)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 6. TABLE : acte_realise (Actes réalisés lors d'une consultation)
-- -----------------------------------------------------------------------------
CREATE TABLE acte_realise (
    id INT AUTO_INCREMENT PRIMARY KEY,
    consultation_id INT NOT NULL,
    acte_id INT NOT NULL,
    numero_dent INT NOT NULL DEFAULT 0 COMMENT 'Numérotation FDI (11-48) ou 0 pour global',
    quantite INT NOT NULL DEFAULT 1 CHECK (quantite >= 1),
    prix_applique DECIMAL(10, 2) NOT NULL CHECK (prix_applique >= 0),
    remarque VARCHAR(255),
    CONSTRAINT fk_ar_consultation FOREIGN KEY (consultation_id) REFERENCES consultation(id) ON DELETE CASCADE,
    CONSTRAINT fk_ar_acte FOREIGN KEY (acte_id) REFERENCES acte(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 7. TABLE : facture (Facturation des consultations)
-- -----------------------------------------------------------------------------
CREATE TABLE facture (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero_facture VARCHAR(30) NOT NULL UNIQUE,
    consultation_id INT NOT NULL UNIQUE,
    patient_id INT NOT NULL,
    date_facture DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    montant_total DECIMAL(10, 2) NOT NULL CHECK (montant_total >= 0),
    montant_paye DECIMAL(10, 2) NOT NULL DEFAULT 0.00 CHECK (montant_paye >= 0),
    statut ENUM('NON_PAYEE', 'PARTIELLEMENT_PAYEE', 'PAYEE', 'ANNULEE') NOT NULL DEFAULT 'NON_PAYEE',
    CONSTRAINT fk_facture_consultation FOREIGN KEY (consultation_id) REFERENCES consultation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_facture_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE RESTRICT,
    INDEX idx_facture_statut (statut),
    INDEX idx_facture_date (date_facture)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 8. TABLE : paiement (Encaissements liés aux factures)
-- -----------------------------------------------------------------------------
CREATE TABLE paiement (
    id INT AUTO_INCREMENT PRIMARY KEY,
    facture_id INT NOT NULL,
    date_paiement DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    montant DECIMAL(10, 2) NOT NULL CHECK (montant > 0),
    mode_paiement ENUM('ESPECES', 'CARTE_BANCAIRE', 'CHEQUE', 'VIREMENT') NOT NULL DEFAULT 'ESPECES',
    reference_transaction VARCHAR(100),
    CONSTRAINT fk_paiement_facture FOREIGN KEY (facture_id) REFERENCES facture(id) ON DELETE CASCADE,
    INDEX idx_paiement_date (date_paiement)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------------------
-- 9. TABLE : document_medical (Ordonnances et Certificats Médicaux)
-- -----------------------------------------------------------------------------
CREATE TABLE document_medical (
    id INT AUTO_INCREMENT PRIMARY KEY,
    consultation_id INT NOT NULL,
    patient_id INT NOT NULL,
    dentiste_id INT NOT NULL,
    type_document ENUM('ORDONNANCE', 'CERTIFICAT_MEDICAL') NOT NULL,
    date_emission DATE NOT NULL DEFAULT (CURRENT_DATE),
    contenu_prescriptions TEXT NULL COMMENT 'Médicaments et posologies pour ordonnance',
    jours_repos INT DEFAULT 0 COMMENT 'Nombre de jours de repos pour certificat médical',
    motif_certificat VARCHAR(255) NULL,
    chemin_pdf VARCHAR(255) NULL,
    CONSTRAINT fk_doc_consultation FOREIGN KEY (consultation_id) REFERENCES consultation(id) ON DELETE CASCADE,
    CONSTRAINT fk_doc_patient FOREIGN KEY (patient_id) REFERENCES patient(id) ON DELETE CASCADE,
    CONSTRAINT fk_doc_dentiste FOREIGN KEY (dentiste_id) REFERENCES utilisateur(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- =============================================================================
-- JEU DE DONNÉES DE TEST COMPLET (DATASET ROBUSTE)
-- =============================================================================

-- 1. Utilisateurs (Mots de passe hachés via SHA2-256 :
--    admin / admin123
--    dr.alami / dent123
--    dr.bennani / dent123
--    sec.salma / sec123
--    dr.ayoub / dent123 )
INSERT INTO utilisateur (nom, prenom, cin, telephone, email, adresse, username, password_hash, role, specialite, numero_ordre, poste, prime, niveau_acces, actif) VALUES
('EL FASSI', 'Karim', 'AB102030', '0661102030', 'k.elfassi@dentagest.ma', 'Bd Zerktouni, Casablanca', 'admin', SHA2('admin123', 256), 'ADMINISTRATEUR', NULL, NULL, NULL, 0.00, 3, TRUE),
('ALAMI', 'Youssef', 'BE445566', '0661445566', 'y.alami@dentagest.ma', 'Quartier Maarif, Casablanca', 'dr.alami', SHA2('dent123', 256), 'DENTISTE', 'Chirurgie Dentaire & Implantologie', 'ONMD-1042', NULL, 0.00, 2, TRUE),
('BENNANI', 'Nadia', 'BK778899', '0662778899', 'n.bennani@dentagest.ma', ' Quartier Gauthier, Casablanca', 'dr.bennani', SHA2('dent123', 256), 'DENTISTE', 'Orthodontie & Esthétique', 'ONMD-2089', NULL, 0.00, 2, TRUE),
('TAZI', 'Salma', 'BH334455', '0663334455', 's.tazi@dentagest.ma', '2 Mars, Casablanca', 'sec.salma', SHA2('sec123', 256), 'SECRETAIRE', NULL, NULL, 'Secrétaire Médicale Principale', 1200.00, 1, TRUE),
('AYOUB', 'Docteur', 'BK909011', '0661909011', 'dr.ayoub@dentagest.ma', 'Bd d''Anfa, Casablanca', 'dr.ayoub', SHA2('dent123', 256), 'DENTISTE', 'Parodontologie & Esthétique Dentaire', 'ONMD-3055', NULL, 0.00, 2, TRUE);

-- 2. Patients
INSERT INTO patient (numero_dossier, nom, prenom, cin, date_naissance, sexe, telephone, email, adresse, groupe_sanguin, assurance, antecedents_medicaux, allergies, date_inscription) VALUES
('DOS-2026-001', 'MANSOURI', 'Amine', 'BK512340', '1988-04-15', 'M', '0661987654', 'amine.mansouri@email.ma', '14 Rue Ibnou Toufail, Casablanca', 'O+', 'CNOPS', 'Hypertension artérielle contrôlée', 'Pénicilline', '2026-09-01'),
('DOS-2026-002', 'CHAOUI', 'Kenza', 'BE623451', '1995-11-22', 'F', '0664112233', 'kenza.chaoui@email.ma', '88 Bd Anfa, Casablanca', 'A+', 'CNSS', 'Aucun antécédent notable', 'Aucune', '2026-09-10'),
('DOS-2026-003', 'BERRADA', 'Mehdi', 'BH734562', '1979-07-03', 'M', '0665443322', 'mehdi.berrada@email.ma', 'Résidence Al Manar, Californie, Casablanca', 'B+', 'AXA Assurance', 'Diabète type 2 équilibré', 'Latex', '2026-09-18'),
('DOS-2026-004', 'OUAZZANI', 'Fatima Zahra', 'AB845673', '2001-02-19', 'F', '0667889900', 'fz.ouazzani@email.ma', 'Rue d''Alger, Casablanca', 'O-', 'RMA Watanya', 'Asthme léger saisonnier', 'Aspirine / AINS', '2026-10-02'),
('DOS-2026-005', 'IDRISSI', 'Omar', 'CD956784', '1992-08-30', 'M', '0668556677', 'omar.idrissi@email.ma', 'Hay Hassani, Casablanca', 'AB+', 'CNOPS', 'Aucun', 'Aucune', '2026-10-12'),
('DOS-2026-006', 'LAHLOU', 'Meryem', 'BK112299', '1985-12-09', 'F', '0669123456', 'meryem.lahlou@email.ma', 'Bourgogne, Casablanca', 'A-', 'Sanlam', 'Grossesse 2e trimestre', 'Iode', '2026-10-25');

-- 3. Catalogue des Actes Dentaires
INSERT INTO acte (code, libelle, categorie, tarif_base, description) VALUES
('CONS-01', 'Consultation dentaire initiale & Bilan clinique', 'CONSULTATION', 200.00, 'Examen endobuccal complet et établissement du plan de traitement'),
('RAD-01', 'Radiographie rétro-alvéolaire numérique', 'RADIOLOGIE', 150.00, 'Cliché radiologique ciblé haute définition'),
('RAD-02', 'Radiographie panoramique dentaire (Orthopantomogramme)', 'RADIOLOGIE', 300.00, 'Cliché panoramique complet des maxillaires'),
('PARO-01', 'Détartrage complet sus et sous-gingival + Polissage', 'PARODONTOLOGIE', 400.00, 'Assainissement parodontal ultrasonique des deux arcades'),
('SOIN-01', 'Restauration composite esthétique (1 à 2 faces)', 'SOINS_CONSERVATEURS', 450.00, 'Soin conservateur par résine composite photopolymérisable'),
('SOIN-02', 'Restauration composite complexe (3 faces ou plus)', 'SOINS_CONSERVATEURS', 600.00, 'Reconstitution coronaire stratifiée'),
('ENDO-01', 'Traitement endodontique monoradiculé (Incisive/Canine)', 'ENDODONTIE', 800.00, 'Dévitalisation et obturation canalaire'),
('ENDO-02', 'Traitement endodontique pluriradiculé (Prémolaire/Molaire)', 'ENDODONTIE', 1200.00, 'Dévitalisation mécanisée sous digue et obturation tridimensionnelle'),
('CHIR-01', 'Extraction dentaire simple', 'CHIRURGIE', 350.00, 'Avulsion dentaire sous anesthésie locale'),
('CHIR-02', 'Extraction chirurgicale de dent de sagesse incluse', 'CHIRURGIE', 1500.00, 'Alvéolectomie et avulsion chirurgicale avec sutures'),
('PROT-01', 'Couronne céramo-céramique (Zircone)', 'PROTHESE', 3500.00, 'Prothèse fixée unitaire tout céramique haute esthétique'),
('ORTH-01', 'Semestre de traitement orthodontique multi-attaches', 'ORTHODONTIE', 4500.00, 'Suivi et activation orthodontique semestrielle');

-- 4. Rendez-vous (Historiques et du jour)
INSERT INTO rendez_vous (patient_id, dentiste_id, date_heure_debut, duree_minutes, motif, statut, notes) VALUES
(1, 2, '2026-10-15 09:30:00', 45, 'Douleur aiguë molaire inférieure droite (46)', 'TERMINE', 'Urgence endodontique traitée'),
(2, 3, '2026-10-20 11:00:00', 30, 'Détartrage et contrôle esthétique', 'TERMINE', 'RAS, patiente coopérante'),
(3, 2, '2026-11-05 14:30:00', 60, 'Pose couronne Zircone sur dent 26', 'TERMINE', 'Scellement définitif réalisé'),
(4, 3, '2026-11-10 10:00:00', 45, 'Soin carie prémolaire et bilan orthodontique', 'TERMINE', 'Suivi programmé'),
(5, 2, CONCAT(CURRENT_DATE, ' 09:00:00'), 30, 'Contrôle post-extraction et détartrage', 'CONFIRME', 'Patient ponctuel'),
(6, 2, CONCAT(CURRENT_DATE, ' 10:30:00'), 45, 'Sensibilité gingivale et soin composite', 'PLANIFIE', 'Précaution grossesse 2e trimestre'),
(1, 3, CONCAT(CURRENT_DATE, ' 11:30:00'), 45, 'Bilan esthétique et panoramique', 'CONFIRME', 'Attention allergie pénicilline'),
(2, 2, CONCAT(CURRENT_DATE, ' 15:00:00'), 60, 'Extraction dent de sagesse 38', 'PLANIFIE', 'Prévoir ordonnance post-opératoire');

-- 5. Consultations
INSERT INTO consultation (rendez_vous_id, patient_id, dentiste_id, date_consultation, motif, diagnostic, observations) VALUES
(1, 1, 2, '2026-10-15 09:35:00', 'Douleur aiguë molaire inférieure droite (46)', 'Pulpite irréversible aiguë sur la 46 avec réaction péri-apicale débutante', 'Anesthésie locale sans vasoconstricteur (HTA), biopulpectomie réalisée sous digue.'),
(2, 2, 3, '2026-10-20 11:05:00', 'Détartrage et contrôle esthétique', 'Gingivite tartrique modérée localisée au secteur incisivo-canin inférieur', 'Détartrage ultrasonique complet et enseignement à l''hygiène bucco-dentaire.'),
(3, 3, 2, '2026-11-05 14:35:00', 'Pose couronne Zircone sur dent 26', 'Délabrement coronaire post-endodontique de la 26 nécessitant une couronne', 'Essayage, contrôle de l''occlusion et assemblage définitif de la couronne zircone.'),
(4, 4, 3, '2026-11-10 10:05:00', 'Soin carie prémolaire et bilan orthodontique', 'Lésion carieuse dentinaire moyenne sur 14 (Classe II)', 'Éviction carieuse et restauration composite stratifiée sur la 14.');

-- 6. Actes Réalisés
INSERT INTO acte_realise (consultation_id, acte_id, numero_dent, quantite, prix_applique, remarque) VALUES
(1, 1, 0, 1, 200.00, 'Consultation d''urgence'),
(1, 2, 46, 1, 150.00, 'Cliché pré et post-opératoire 46'),
(1, 8, 46, 1, 1200.00, 'Endodontie molaire 46 (3 canaux)'),
(2, 1, 0, 1, 200.00, 'Bilan initial'),
(2, 4, 0, 1, 400.00, 'Détartrage complet + polissage'),
(3, 11, 26, 1, 3500.00, 'Couronne Zircone unitaire sur 26'),
(4, 1, 0, 1, 200.00, 'Consultation'),
(4, 5, 14, 1, 450.00, 'Composite 2 faces sur 14');

-- 7. Factures
INSERT INTO facture (numero_facture, consultation_id, patient_id, date_facture, montant_total, montant_paye, statut) VALUES
('FAC-2026-0001', 1, 1, '2026-10-15 10:30:00', 1550.00, 1550.00, 'PAYEE'),
('FAC-2026-0002', 2, 2, '2026-10-20 11:45:00', 600.00, 600.00, 'PAYEE'),
('FAC-2026-0003', 3, 3, '2026-11-05 15:40:00', 3500.00, 2000.00, 'PARTIELLEMENT_PAYEE'),
('FAC-2026-0004', 4, 4, '2026-11-10 11:00:00', 650.00, 0.00, 'NON_PAYEE');

-- 8. Paiements
INSERT INTO paiement (facture_id, date_paiement, montant, mode_paiement, reference_transaction) VALUES
(1, '2026-10-15 10:35:00', 1550.00, 'CARTE_BANCAIRE', 'TPE-884920'),
(2, '2026-10-20 11:50:00', 600.00, 'ESPECES', 'ESP-20261020-01'),
(3, '2026-11-05 15:45:00', 1500.00, 'CHEQUE', 'CHQ-BMCE-441092'),
(3, '2026-11-08 16:15:00', 500.00, 'ESPECES', 'ESP-20261108-02');

-- 9. Documents Médicaux (Ordonnances et Certificats)
INSERT INTO document_medical (consultation_id, patient_id, dentiste_id, type_document, date_emission, contenu_prescriptions, jours_repos, motif_certificat, chemin_pdf) VALUES
(1, 1, 2, 'ORDONNANCE', '2026-10-15',
 '1. Spiramycine / Métronidazole (Birodogyl) : 1 comprimé 3 fois par jour pendant 6 jours (Alternative non-bêtalactamine car allergie Pénicilline).\n2. Paracétamol 1000 mg : 1 comprimé toutes les 6 heures en cas de douleur (max 4g/j).\n3. Bain de bouche Chlorhexidine 0,12% : 2 fois par jour après brossage pendant 7 jours.',
 0, NULL, 'exports/ordonnance_DOS-2026-001.pdf'),
(1, 1, 2, 'CERTIFICAT_MEDICAL', '2026-10-15',
 NULL, 2, 'Soins endodontiques chirurgicaux nécessitant un repos médical de 48 heures.', 'exports/certificat_DOS-2026-001.pdf');
