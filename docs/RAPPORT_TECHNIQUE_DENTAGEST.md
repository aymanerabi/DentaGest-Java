# Rapport Technique Complet & Manuel Utilisateur — Projet DentaGest

> [!NOTE]
> **Système Informatisé de Gestion de Cabinet Dentaire (DentaGest)**  
> **Architecture :** `ma.emsi.dentagest` (`model`, `dao`, `service`, `exception`, `ui`, `util`)  
> **Stack Technique :** Java 21 / 25 (LTS), Maven, JDBC Pur (MySQL 8), Swing + JFreeChart, Apache PDFBox, JUnit 5.

---

## 1. Architecture Logicielle & Justifications des Choix Techniques

### 1.1 Découpage en Couches (`ma.emsi.dentagest`)
L'application respecte rigoureusement le patron architectural multicouche afin de garantir la séparation des responsabilités (SoC), la maintenabilité et la testabilité unitaire :

```mermaid
flowchart TD
    UI["Couche UI (Swing + JFreeChart + SwingWorker)<br/>ma.emsi.dentagest.ui"] --> SERVICE["Couche Métier & Validation (Streams, Collections, Transactions)<br/>ma.emsi.dentagest.service"]
    SERVICE --> DAO["Couche d'Accès aux Données (DAO JDBC Pur / PreparedStatement)<br/>ma.emsi.dentagest.dao"]
    SERVICE --> EXCEPTION["Exceptions Métier Personnalisées<br/>ma.emsi.dentagest.exception"]
    SERVICE --> UTIL["Utilitaires Transverses (JDBC, SHA-256 RG-08, PDFBox)<br/>ma.emsi.dentagest.util"]
    DAO --> MODEL["Modèle Objet & Héritage POO<br/>ma.emsi.dentagest.model"]
    DAO --> MYSQL[("Base de Données Relationnelle<br/>MySQL 8 (dentagest)")]
```

### 1.2 Justifications des Choix Techniques
| Composant | Technologie retenue | Justification académique et industrielle |
| :--- | :--- | :--- |
| **Plateforme Java** | **Java 21 / 25 (LTS)** | Bénéficie du *Pattern Matching for `instanceof`*, des *Switch Expressions* exhaustives, des `Record` (pour le transfert de données du Dashboard) et des *Text Blocks* SQL multilignes. |
| **Accès aux données** | **JDBC Pur + `PreparedStatement`** | Maîtrise complète du cycle de vie des connexions SQL et des transactions atomiques (`setAutoCommit(false)`, `commit()`, `rollback()`) sans la surcharge ni l'opacité d'un ORM. L'usage exclusif de `PreparedStatement` élimine tout risque d'injection SQL. |
| **Sécurité (RG-08)** | **SHA-256 (`MessageDigest`)** | Conformément à la règle de gestion **RG-08**, aucun mot de passe n'est stocké en clair. Les empreintes SHA-256 sont compatibles nativement avec `SHA2(pwd, 256)` de MySQL 8 et comparées en temps constant (`MessageDigest.isEqual`). |
| **Interface Graphique** | **Java Swing + JFreeChart** | Interface francophone ergonomique intégrant des graphiques vectoriels interactifs (`BarChart`, `PieChart`). Toutes les opérations lourdes (calculs statistiques, accès BD, génération PDF) sont déportées dans des threads `SwingWorker` pour ne jamais bloquer l'*Event Dispatch Thread* (EDT). |
| **Export Documentaire** | **Apache PDFBox** | Génération programmatique native de documents officiels A4 (Ordonnances médicales, Certificats médicaux de repos et Factures détaillées) sans dépendance externe lourde. |
| **Qualité & Validation** | **JUnit 5 (Jupiter)** | Validation automatisée des règles métier critiques (détection de chevauchement d'agenda, transactions de caisse, agrégations Streams/Lambdas et contrôle d'accès RBAC). |

---

## 2. Diagramme de Classes UML (Couche `model` & Héritage POO)

Le modèle objet applique strictement l'héritage orienté objet demandé :
- La classe abstraite `Personne` factorise l'état civil (`id`, `nom`, `prenom`, `cin`, `telephone`, `email`, `adresse`) et est étendue par `Patient` et `Utilisateur`.
- La classe abstraite `Utilisateur` est spécialisée en trois sous-classes concrètes : `Dentiste`, `Secretaire` et `Administrateur`.
- La classe abstraite `DocumentMedical` est spécialisée en `Ordonnance` et `Certificat`.
- Toutes les entités implémentent l'encapsulation complète ainsi que `equals(Object)` et `hashCode()` pour garantir un comportement déterministe dans les collections Java (`Set`, `Map`, `List`).

```mermaid
classDiagram
    direction TB

    class Personne {
        <<abstract>>
        -Integer id
        -String nom
        -String prenom
        -String cin
        -String telephone
        -String email
        -String adresse
        +getNomComplet() String
        +equals(Object) boolean
        +hashCode() int
    }

    class Patient {
        -String numeroDossier
        -LocalDate dateNaissance
        -String sexe
        -String groupeSanguin
        -String assurance
        -String antecedentsMedicaux
        -String allergies
        -LocalDate dateInscription
        +getAge() int
    }

    class Utilisateur {
        <<abstract>>
        -String username
        -String passwordHash
        -RoleUtilisateur role
        -boolean actif
        -LocalDateTime dateCreation
    }

    class Dentiste {
        -String specialite
        -String numeroOrdre
    }

    class Secretaire {
        -String poste
        -BigDecimal prime
    }

    class Administrateur {
        -int niveauAcces
    }

    class RendezVous {
        -Integer id
        -Integer patientId
        -Integer dentisteId
        -LocalDateTime dateHeureDebut
        -int dureeMinutes
        -String motif
        -StatutRendezVous statut
        -String notes
        +getDateHeureFin() LocalDateTime
        +chevauche(RendezVous) boolean
    }

    class Consultation {
        -Integer id
        -Integer rendezVousId
        -Integer patientId
        -Integer dentisteId
        -LocalDateTime dateConsultation
        -String motif
        -String diagnostic
        -String observations
        +calculerMontantTotal() BigDecimal
    }

    class Acte {
        -Integer id
        -String code
        -String libelle
        -CategorieActe categorie
        -BigDecimal tarifBase
        -String description
    }

    class ActeRealise {
        -Integer id
        -Integer consultationId
        -Integer acteId
        -int numeroDent
        -int quantite
        -BigDecimal prixApplique
        -String remarque
        +getSousTotal() BigDecimal
    }

    class Facture {
        -Integer id
        -String numeroFacture
        -Integer consultationId
        -Integer patientId
        -LocalDateTime dateFacture
        -BigDecimal montantTotal
        -BigDecimal montantPaye
        -StatutFacture statut
        +getResteAPayer() BigDecimal
        +recalculerStatut() void
    }

    class Paiement {
        -Integer id
        -Integer factureId
        -LocalDateTime datePaiement
        -BigDecimal montant
        -ModePaiement modePaiement
        -String referenceTransaction
    }

    class DocumentMedical {
        <<abstract>>
        -Integer id
        -Integer consultationId
        -Integer patientId
        -Integer dentisteId
        -TypeDocumentMedical typeDocument
        -LocalDate dateEmission
        -String cheminPdf
    }

    class Ordonnance {
        -String contenuPrescriptions
    }

    class Certificat {
        -int joursRepos
        -String motifCertificat
    }

    Personne <|-- Patient
    Personne <|-- Utilisateur
    Utilisateur <|-- Dentiste
    Utilisateur <|-- Secretaire
    Utilisateur <|-- Administrateur
    DocumentMedical <|-- Ordonnance
    DocumentMedical <|-- Certificat

    Patient "1" --> "*" RendezVous : planifie
    Dentiste "1" --> "*" RendezVous : assure
    RendezVous "0..1" --> "0..1" Consultation : donne lieu à
    Patient "1" --> "*" Consultation : bénéficie
    Dentiste "1" --> "*" Consultation : réalise
    Consultation "1" *-- "*" ActeRealise : contient
    Acte "1" --> "*" ActeRealise : codifie
    Consultation "1" --> "0..1" Facture : génère
    Facture "1" *-- "*" Paiement : encaisse
    Consultation "1" --> "*" DocumentMedical : prescrit
```

---

## 3. Modèle Physique de Données (MPD — MySQL 8)

Le schéma relationnel est défini dans [dentagest_schema.sql](file:///c:/Users/ayoub/Desktop/Java/sql/dentagest_schema.sql) avec le moteur transactionnel `InnoDB` et l'encodage `utf8mb4`. L'héritage de `Utilisateur` (`Administrateur`, `Dentiste`, `Secretaire`) est représenté selon la stratégie *Single-Table Inheritance* avec discriminateur `role`, garantissant des performances optimales lors de l'authentification et des jointures.

```mermaid
erDiagram
    UTILISATEUR ||--o{ RENDEZ_VOUS : "dentiste_id"
    PATIENT ||--o{ RENDEZ_VOUS : "patient_id"
    RENDEZ_VOUS |o--o| CONSULTATION : "rendez_vous_id"
    PATIENT ||--o{ CONSULTATION : "patient_id"
    UTILISATEUR ||--o{ CONSULTATION : "dentiste_id"
    CONSULTATION ||--o{ ACTE_REALISE : "consultation_id"
    ACTE ||--o{ ACTE_REALISE : "acte_id"
    CONSULTATION ||--o| FACTURE : "consultation_id"
    PATIENT ||--o{ FACTURE : "patient_id"
    FACTURE ||--o{ PAIEMENT : "facture_id"
    CONSULTATION ||--o{ DOCUMENT_MEDICAL : "consultation_id"

    UTILISATEUR {
        int id PK
        varchar nom
        varchar prenom
        varchar cin UK
        varchar username UK
        varchar password_hash
        enum role
        varchar specialite
        varchar numero_ordre
        varchar poste
        decimal prime
        boolean actif
    }

    PATIENT {
        int id PK
        varchar numero_dossier UK
        varchar nom
        varchar prenom
        varchar cin UK
        date date_naissance
        enum sexe
        varchar telephone
        enum groupe_sanguin
        varchar assurance
        text antecedents_medicaux
        text allergies
    }

    RENDEZ_VOUS {
        int id PK
        int patient_id FK
        int dentiste_id FK
        datetime date_heure_debut
        int duree_minutes
        varchar motif
        enum statut
    }

    CONSULTATION {
        int id PK
        int rendez_vous_id FK
        int patient_id FK
        int dentiste_id FK
        datetime date_consultation
        varchar motif
        text diagnostic
    }

    ACTE {
        int id PK
        varchar code UK
        varchar libelle
        enum categorie
        decimal tarif_base
    }

    ACTE_REALISE {
        int id PK
        int consultation_id FK
        int acte_id FK
        int numero_dent
        int quantite
        decimal prix_applique
    }

    FACTURE {
        int id PK
        varchar numero_facture UK
        int consultation_id FK
        int patient_id FK
        decimal montant_total
        decimal montant_paye
        enum statut
    }

    PAIEMENT {
        int id PK
        int facture_id FK
        datetime date_paiement
        decimal montant
        enum mode_paiement
        varchar reference_transaction
    }

    DOCUMENT_MEDICAL {
        int id PK
        int consultation_id FK
        int patient_id FK
        int dentiste_id FK
        enum type_document
        date date_emission
        text contenu_prescriptions
        int jours_repos
        varchar chemin_pdf
    }
```

---

## 4. Validations Académiques (Transactions JDBC, Collections, Streams, Lambdas)

### 4.1 Gestion Transactionnelle Atomique (`CaisseService`)
Dans [CaisseService.java](file:///c:/Users/ayoub/Desktop/Java/src/main/java/ma/emsi/dentagest/service/CaisseService.java), l'enregistrement d'une facture et de son paiement partage la **même instance `java.sql.Connection`** :
1. Désactivation de l'auto-commit : `conn.setAutoCommit(false);`
2. Insertion du paiement via `paiementDAO.create(paiement, conn)` et mise à jour du montant payé et du statut de la facture via `factureDAO.update(facture, conn)`.
3. Validation atomique : `conn.commit();`
4. En cas d'erreur SQL ou métier (`PaiementInvalideException`), exécution immédiate de `conn.rollback();` et affichage d'un message explicite en français à l'opérateur sans aucun plantage de l'application.

### 4.2 Modélisation de l'Agenda en `Map<LocalDate, List<RendezVous>>`
Dans [AgendaService.java](file:///c:/Users/ayoub/Desktop/Java/src/main/java/ma/emsi/dentagest/service/AgendaService.java), la méthode `construireAgendaDentiste(Integer dentisteId)` utilise `Collectors.groupingBy` dans un `TreeMap` pour organiser les rendez-vous jour par jour, triés chronologiquement :
```java
return rdvs.stream()
        .filter(r -> r.getDateHeureDebut() != null)
        .sorted(COMPARATEUR_CHRONOLOGIQUE)
        .collect(Collectors.groupingBy(
                r -> r.getDateHeureDebut().toLocalDate(),
                TreeMap::new,
                Collectors.toList()
        ));
```

### 4.3 Agrégations par Streams & Lambdas (`StatistiquesService`)
Dans [StatistiquesService.java](file:///c:/Users/ayoub/Desktop/Java/src/main/java/ma/emsi/dentagest/service/StatistiquesService.java) :
- **Sommes (`reduce`)** : Chiffre d'affaires facturé, total encaissé et créances à recouvrer.
- **Moyennes (`mapToDouble().average()`)** : Panier moyen par facture et durée moyenne des rendez-vous.
- **Regroupements (`Collectors.groupingBy`)** : Répartition des recettes par mode de paiement, chiffre d'affaires par spécialité d'acte dentaire (`flatMap` sur les actes réalisés) et comptage des rendez-vous par statut (`Collectors.counting()`).

### 4.4 Filtrage (`Predicate`) et Tri (`Comparator`)
Dans [PatientService.java](file:///c:/Users/ayoub/Desktop/Java/src/main/java/ma/emsi/dentagest/service/PatientService.java) et [AgendaService.java](file:///c:/Users/ayoub/Desktop/Java/src/main/java/ma/emsi/dentagest/service/AgendaService.java), les recherches multicritères combinent dynamiquement plusieurs `Predicate<Patient>` avec `.and(...)` et trient les résultats via des `Comparator<Patient>` dédiés (`COMPARATEUR_NOM_ASC`, `COMPARATEUR_DOSSIER_ASC`, `COMPARATEUR_AGE_ASC`).

---

## 5. Manuel Utilisateur Rapide

### 5.1 Prérequis et Initialisation de la Base de Données MySQL 8
1. Importer le script [dentagest_schema.sql](file:///c:/Users/ayoub/Desktop/Java/sql/dentagest_schema.sql) dans MySQL 8 :
   ```sql
   SOURCE sql/dentagest_schema.sql;
   ```
2. Vérifier les paramètres de connexion dans [db.properties](file:///c:/Users/ayoub/Desktop/Java/src/main/resources/db.properties) (`localhost:3306/dentagest`, utilisateur `root`, mot de passe vide par défaut).
   > **Note pratique :** Si le serveur MySQL local n'est pas démarré lors de la démonstration, DentaGest bascule automatiquement sur son référentiel mémoire préchargé avec le jeu de données exact du script SQL.

### 5.2 Comptes de Connexion (Profils RBAC)
L'écran d'authentification permet de saisir les identifiants ou d'utiliser les boutons d'accès rapide de soutenance :

| Rôle RBAC | Identifiant | Mot de passe | Droits d'accès dans l'interface |
| :--- | :--- | :--- | :--- |
| **Administrateur** | `ayoub` | `admin123` | Accès intégral : Tableau de bord, Patients, Agenda, Consultations & PDF, Caisse, Administration & Empreintes SHA-256. |
| **Administrateur** | `aymane` | `aymane123` | Accès intégral (second compte administrateur). |
| **Chirurgien-Dentiste** | `adam` | `dent123` | Tableau de bord clinique, Dossiers Patients, Agenda personnel, **Consultations, Actes FDI, Ordonnances & Certificats PDF**, Caisse. |
| **Secrétaire Médicale** | `ibtissam` | `sec123` | Tableau de bord, Dossiers Patients, Agenda & Rendez-vous, Facturation & Caisse (accès restreint : pas d'accès à la saisie clinique médicale). |

### 5.3 Guide par Écran
1. **Tableau de Bord :** Visualisez en un coup d'œil les 6 cartes KPI financières et cliniques ainsi que les 2 graphiques **JFreeChart** (Histogramme des revenus par spécialité et Camembert des statuts de rendez-vous).
2. **Dossiers Patients :** Recherchez instantanément par nom, CIN ou téléphone, filtrez par assurance (`CNOPS`, `CNSS`, etc.) ou groupe sanguin, et triez la table. Les champs obligatoires sont marqués d'un astérisque rouge (`*`) et encadrés en rouge en cas d'erreur de saisie.
3. **Agenda & Rendez-vous :** Sélectionnez le dentiste pour consulter son agenda, cochez *"Afficher uniquement les rendez-vous du jour"* pour la vue quotidienne, et surveillez la bannière jaune d'alerte des prochains rendez-vous. Tout conflit horaire est bloqué par `RendezVousChevauchementException`.
4. **Consultations & Ordonnances PDF :** Sélectionnez un patient, saisissez le diagnostic, ajoutez les actes dentaires réalisés par numéro de dent FDI, puis cliquez sur **"Générer l'Ordonnance en PDF"** ou **"Générer le Certificat Médical en PDF"** (les fichiers sont créés en arrière-plan dans le dossier `exports/`).
5. **Facturation & Caisse :** Émettez une facture à partir d'une consultation, encaissez un règlement partiel ou total (en Espèces, Carte Bancaire, Chèque ou Virement) dans une transaction atomique, et exportez la facture en PDF.
