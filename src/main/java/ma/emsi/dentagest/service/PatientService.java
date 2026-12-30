package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.PatientDAO;
import ma.emsi.dentagest.dao.PatientDAOImpl;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Patient;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Service métier pour la gestion des dossiers patients.
 * Met en œuvre les {@link Comparator}, {@link Predicate}, {@link Set} et les Streams Java.
 */
public class PatientService {

    /**
     * Comparateurs prédéfinis pour le tri des tables de patients.
     */
    public static final Comparator<Patient> COMPARATEUR_NOM_ASC =
            Comparator.comparing(Patient::getNom, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(Patient::getPrenom, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));

    public static final Comparator<Patient> COMPARATEUR_NOM_DESC = COMPARATEUR_NOM_ASC.reversed();

    public static final Comparator<Patient> COMPARATEUR_DOSSIER_ASC =
            Comparator.comparing(Patient::getNumeroDossier, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));

    public static final Comparator<Patient> COMPARATEUR_AGE_ASC =
            Comparator.comparingInt(Patient::getAge);

    public static final Comparator<Patient> COMPARATEUR_AGE_DESC =
            Comparator.comparingInt(Patient::getAge).reversed();

    private final PatientDAO patientDAO;

    public PatientService() {
        this(new PatientDAOImpl());
    }

    public PatientService(PatientDAO patientDAO) {
        this.patientDAO = patientDAO;
    }

    /**
     * Valide et enregistre un nouveau dossier patient.
     */
    public Patient enregistrerPatient(Patient patient) throws ValidationException {
        validerPatient(patient, true);
        if (patient.getNumeroDossier() == null || patient.getNumeroDossier().isBlank()) {
            int year = LocalDate.now().getYear();
            int nextNum = patientDAO.findAll().stream()
                    .map(Patient::getId)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .max()
                    .orElse(0) + 1;
            String candidate = String.format("DOS-%d-%03d", year, nextNum);
            while (patientDAO.findByNumeroDossier(candidate).isPresent()) {
                nextNum++;
                candidate = String.format("DOS-%d-%03d", year, nextNum);
            }
            patient.setNumeroDossier(candidate);
        }
        return patientDAO.create(patient);
    }

    /**
     * Valide et met à jour un dossier patient existant.
     */
    public Patient modifierPatient(Patient patient) throws ValidationException {
        if (patient == null || patient.getId() == null) {
            throw new ValidationException("L'identifiant du patient à modifier est obligatoire.");
        }
        // RG-01 : le numéro de dossier est unique et ne change jamais
        patientDAO.findById(patient.getId()).ifPresent(existant -> {
            if (existant.getNumeroDossier() != null && !existant.getNumeroDossier().isBlank()) {
                patient.setNumeroDossier(existant.getNumeroDossier());
            }
        });
        validerPatient(patient, false);
        return patientDAO.update(patient);
    }

    /**
     * Archive ou restaure un dossier patient sans perte d'historique médical/comptable (EF-08 / RG-07).
     */
    public Patient archiverPatient(Integer id, boolean archive) throws ValidationException {
        Patient p = patientDAO.findById(id)
                .orElseThrow(() -> new ValidationException("Patient introuvable (#" + id + ")."));
        p.setArchive(archive);
        return patientDAO.update(p);
    }

    public boolean supprimerPatient(Integer id) {
        return patientDAO.delete(id);
    }

    public Optional<Patient> trouverParId(Integer id) {
        return patientDAO.findById(id);
    }

    public List<Patient> listerTousLesPatients() {
        return patientDAO.findAll();
    }

    /**
     * Retourne l'ensemble unique (Set) des organismes d'assurance des patients enregistrés.
     */
    public Set<String> obtenirAssurancesUniques() {
        return patientDAO.findAll().stream()
                .map(Patient::getAssurance)
                .filter(a -> a != null && !a.isBlank())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * Prédicat de filtrage multicritères par mot-clé (nom, prénom, CIN, n° dossier, téléphone).
     */
    public static Predicate<Patient> predicatMotCle(String motCle) {
        if (motCle == null || motCle.isBlank()) {
            return p -> true;
        }
        String kw = motCle.trim().toLowerCase();
        return p -> (p.getNom() != null && p.getNom().toLowerCase().contains(kw))
                || (p.getPrenom() != null && p.getPrenom().toLowerCase().contains(kw))
                || (p.getCin() != null && p.getCin().toLowerCase().contains(kw))
                || (p.getNumeroDossier() != null && p.getNumeroDossier().toLowerCase().contains(kw))
                || (p.getTelephone() != null && p.getTelephone().contains(kw));
    }

    /**
     * Prédicat de filtrage par organisme d'assurance.
     */
    public static Predicate<Patient> predicatAssurance(String assurance) {
        if (assurance == null || assurance.isBlank() || "Toutes".equalsIgnoreCase(assurance)) {
            return p -> true;
        }
        return p -> p.getAssurance() != null && p.getAssurance().equalsIgnoreCase(assurance.trim());
    }

    /**
     * Prédicat de filtrage par groupe sanguin.
     */
    public static Predicate<Patient> predicatGroupeSanguin(String groupeSanguin) {
        if (groupeSanguin == null || groupeSanguin.isBlank() || "Tous".equalsIgnoreCase(groupeSanguin)) {
            return p -> true;
        }
        return p -> p.getGroupeSanguin() != null && p.getGroupeSanguin().equalsIgnoreCase(groupeSanguin.trim());
    }

    /**
     * Filtre et trie une liste de patients en utilisant un {@link Predicate} et un {@link Comparator}.
     */
    public List<Patient> filtrerEtTrier(List<Patient> patients,
                                        Predicate<Patient> filtre,
                                        Comparator<Patient> comparateur) {
        Predicate<Patient> predEffectif = filtre != null ? filtre : p -> true;
        Comparator<Patient> compEffectif = comparateur != null ? comparateur : COMPARATEUR_NOM_ASC;

        return patients.stream()
                .filter(predEffectif)
                .sorted(compEffectif)
                .toList();
    }

    private void validerPatient(Patient p, boolean nouveau) throws ValidationException {
        if (p == null) {
            throw new ValidationException("Les informations du patient sont manquantes.");
        }
        if (p.getNom() == null || p.getNom().trim().length() < 2) {
            throw new ValidationException("Le nom du patient est obligatoire (minimum 2 caractères).");
        }
        if (p.getPrenom() == null || p.getPrenom().trim().length() < 2) {
            throw new ValidationException("Le prénom du patient est obligatoire (minimum 2 caractères).");
        }
        if (p.getCin() == null || !p.getCin().trim().matches("^[A-Za-z]{1,2}[0-9]{4,8}$")) {
            throw new ValidationException("Le numéro CIN est obligatoire et doit être valide (ex: BK512340).");
        }
        if (p.getTelephone() == null || !p.getTelephone().trim().matches("^[0-9+\\s-]{8,15}$")) {
            throw new ValidationException("Le numéro de téléphone est obligatoire (8 à 15 chiffres).");
        }
        if (p.getDateNaissance() == null || p.getDateNaissance().isAfter(LocalDate.now())) {
            throw new ValidationException("La date de naissance est obligatoire et ne peut pas être dans le futur.");
        }

        Optional<Patient> existant = patientDAO.findByCin(p.getCin().trim());
        if (existant.isPresent()) {
            if (nouveau || !Objects.equals(existant.get().getId(), p.getId())) {
                throw new ValidationException("Un dossier patient existe déjà avec le CIN : " + p.getCin());
            }
        }
    }
}
