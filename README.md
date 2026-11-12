# DentaGest — Système de Gestion de Cabinet Dentaire

Application complète de gestion de cabinet dentaire développée en **Java 21 / 25 (LTS)** selon une architecture multicouche stricte (`ma.emsi.dentagest`).

## Architecture des Packages
- `ma.emsi.dentagest.model` : Hiérarchie POO (`Personne` $\rightarrow$ `Patient`, `Utilisateur` $\rightarrow$ `Dentiste`, `Secretaire`, `Administrateur`), `RendezVous`, `Consultation`, `Acte`, `ActeRealise`, `Facture`, `Paiement`, `DocumentMedical` (`Ordonnance`, `Certificat`).
- `ma.emsi.dentagest.dao` : Interfaces DAO et implémentations **JDBC pur** utilisant exclusivement `PreparedStatement`.
- `ma.emsi.dentagest.service` : Règles métier, transactions JDBC atomiques (`CaisseService`), `Map<LocalDate, List<RendezVous>>` (`AgendaService`), Streams & Lambdas (`StatistiquesService`), `Predicate` & `Comparator`.
- `ma.emsi.dentagest.exception` : Exceptions métier (`AuthentificationException`, `RendezVousChevauchementException`, `PaiementInvalideException`, `ValidationException`).
- `ma.emsi.dentagest.ui` : Interface graphique Swing en français avec graphiques **JFreeChart** et multithreading **`SwingWorker`**.
- `ma.emsi.dentagest.util` : Connexion JDBC (`DatabaseConnection`), hachage SHA-256 (`PasswordUtils` - RG-08) et génération PDF (`PdfExportUtils` avec Apache PDFBox).

## Identifiants de Test (RBAC)
| Profil | Nom d'utilisateur | Mot de passe |
| :--- | :--- | :--- |
| **Administrateur** | `admin` | `admin123` |
| **Chirurgien-Dentiste** | `dr.ayoub` | `dent123` |
| **Chirurgien-Dentiste** | `dr.alami` | `dent123` |
| **Chirurgien-Dentiste** | `dr.bennani` | `dent123` |
| **Secrétaire Médicale** | `sec.salma` | `sec123` |

## Commandes Maven
```bash
# Exécuter la suite de tests unitaires JUnit 5
mvn test

# Lancer l'application Swing DentaGest
mvn exec:java
```

Documentation complète et diagrammes UML/MPD : [docs/RAPPORT_TECHNIQUE_DENTAGEST.md](docs/RAPPORT_TECHNIQUE_DENTAGEST.md)
