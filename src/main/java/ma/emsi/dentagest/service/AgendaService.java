package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.RendezVousDAO;
import ma.emsi.dentagest.dao.RendezVousDAOImpl;
import ma.emsi.dentagest.exception.RendezVousChevauchementException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Service métier de gestion des agendas des dentistes et du suivi des rendez-vous.
 * Modélise l'agenda d'un dentiste sous la forme {@code Map<LocalDate, List<RendezVous>>}
 * et prévient tout chevauchement horaire via {@link RendezVousChevauchementException}.
 */
public class AgendaService {

    public static final LocalTime HEURE_OUVERTURE = LocalTime.of(8, 0);
    public static final LocalTime HEURE_FERMETURE = LocalTime.of(19, 0);

    public static final Comparator<RendezVous> COMPARATEUR_CHRONOLOGIQUE =
            Comparator.comparing(RendezVous::getDateHeureDebut, Comparator.nullsLast(Comparator.naturalOrder()));

    public static final Comparator<RendezVous> COMPARATEUR_PATIENT =
            Comparator.comparing(r -> r.getPatient() != null ? r.getPatient().getNomComplet() : "",
                    String.CASE_INSENSITIVE_ORDER);

    private final RendezVousDAO rendezVousDAO;

    public AgendaService() {
        this(new RendezVousDAOImpl());
    }

    public AgendaService(RendezVousDAO rendezVousDAO) {
        this.rendezVousDAO = rendezVousDAO;
    }

    /**
     * Planifie un nouveau rendez-vous après vérification stricte des règles de gestion
     * et détection des chevauchements horaires pour le même dentiste.
     */
    public RendezVous planifierRendezVous(RendezVous nouveau)
            throws RendezVousChevauchementException, ValidationException {
        validerRendezVous(nouveau);
        verifierAbsenceChevauchement(nouveau);
        return rendezVousDAO.create(nouveau);
    }

    /**
     * Met à jour un rendez-vous existant en vérifiant l'absence de conflit horaire.
     */
    public RendezVous modifierRendezVous(RendezVous rdv)
            throws RendezVousChevauchementException, ValidationException {
        if (rdv == null || rdv.getId() == null) {
            throw new ValidationException("L'identifiant du rendez-vous est requis pour la modification.");
        }
        validerRendezVous(rdv);
        verifierAbsenceChevauchement(rdv);
        return rendezVousDAO.update(rdv);
    }

    public RendezVous changerStatut(Integer rdvId, StatutRendezVous nouveauStatut) throws ValidationException {
        RendezVous rdv = rendezVousDAO.findById(rdvId)
                .orElseThrow(() -> new ValidationException("Rendez-vous introuvable (#" + rdvId + ")."));
        rdv.setStatut(nouveauStatut);
        return rendezVousDAO.update(rdv);
    }

    public boolean supprimerRendezVous(Integer id) {
        return rendezVousDAO.delete(id);
    }

    /**
     * Construit l'agenda complet d'un dentiste sous forme de {@code Map<LocalDate, List<RendezVous>>}
     * trié par date croissante et par heure de début croissante au sein de chaque journée.
     */
    public Map<LocalDate, List<RendezVous>> construireAgendaDentiste(Integer dentisteId) {
        List<RendezVous> rdvs = dentisteId != null
                ? rendezVousDAO.findByDentisteId(dentisteId)
                : rendezVousDAO.findAll();

        return rdvs.stream()
                .filter(r -> r.getDateHeureDebut() != null)
                .sorted(COMPARATEUR_CHRONOLOGIQUE)
                .collect(Collectors.groupingBy(
                        r -> r.getDateHeureDebut().toLocalDate(),
                        TreeMap::new,
                        Collectors.toList()
                ));
    }

    /**
     * Retourne les rendez-vous du jour courant pour un dentiste donné (ou tous les dentistes si null).
     */
    public List<RendezVous> obtenirRendezVousDuJour(Integer dentisteId) {
        LocalDate aujourdhui = LocalDate.now();
        if (dentisteId == null) {
            return rendezVousDAO.findByDate(aujourdhui);
        }
        return rendezVousDAO.findByDentisteAndDate(dentisteId, aujourdhui);
    }

    public List<RendezVous> listerTousLesRendezVous() {
        return rendezVousDAO.findAll();
    }

    public List<RendezVous> listerParPatient(Integer patientId) {
        return rendezVousDAO.findByPatientId(patientId);
    }

    /**
     * Détecte les rendez-vous prévus aujourd'hui dans la fenêtre temporelle à venir (ex: prochaines 120 minutes)
     * afin de déclencher une notification d'alerte à l'écran.
     */
    public List<RendezVous> detecterRendezVousProches(Integer dentisteId, int fenetreMinutes) {
        LocalDateTime maintenant = LocalDateTime.now();
        LocalDateTime limite = maintenant.plusMinutes(fenetreMinutes);

        return obtenirRendezVousDuJour(dentisteId).stream()
                .filter(r -> r.getStatut() == StatutRendezVous.PLANIFIE || r.getStatut() == StatutRendezVous.CONFIRME)
                .filter(r -> r.getDateHeureDebut() != null
                        && !r.getDateHeureDebut().isBefore(maintenant.minusMinutes(15))
                        && !r.getDateHeureDebut().isAfter(limite))
                .sorted(COMPARATEUR_CHRONOLOGIQUE)
                .toList();
    }

    /**
     * Prédicat de filtrage par statut de rendez-vous.
     */
    public static Predicate<RendezVous> predicatParStatut(StatutRendezVous statut) {
        if (statut == null) {
            return r -> true;
        }
        return r -> r.getStatut() == statut;
    }

    /**
     * Prédicat de filtrage par date précise.
     */
    public static Predicate<RendezVous> predicatParDate(LocalDate date) {
        if (date == null) {
            return r -> true;
        }
        return r -> r.getDateHeureDebut() != null && r.getDateHeureDebut().toLocalDate().equals(date);
    }

    /**
     * Prédicat de filtrage par recherche textuelle (nom patient ou motif).
     */
    public static Predicate<RendezVous> predicatRecherche(String texte) {
        if (texte == null || texte.isBlank()) {
            return r -> true;
        }
        String kw = texte.trim().toLowerCase();
        return r -> (r.getMotif() != null && r.getMotif().toLowerCase().contains(kw))
                || (r.getPatient() != null && r.getPatient().getNomComplet().toLowerCase().contains(kw));
    }

    /**
     * Filtre et trie une collection de rendez-vous selon un {@link Predicate} et un {@link Comparator}.
     */
    public List<RendezVous> filtrerEtTrier(List<RendezVous> source,
                                           Predicate<RendezVous> predicat,
                                           Comparator<RendezVous> comparateur) {
        Predicate<RendezVous> p = predicat != null ? predicat : r -> true;
        Comparator<RendezVous> c = comparateur != null ? comparateur : COMPARATEUR_CHRONOLOGIQUE;
        return source.stream()
                .filter(p)
                .sorted(c)
                .toList();
    }

    private void validerRendezVous(RendezVous rdv) throws ValidationException {
        if (rdv == null) {
            throw new ValidationException("Les données du rendez-vous sont nulles.");
        }
        if (rdv.getPatientId() == null) {
            throw new ValidationException("Veuillez sélectionner un patient pour le rendez-vous.");
        }
        if (rdv.getDentisteId() == null) {
            throw new ValidationException("Veuillez sélectionner un chirurgien-dentiste.");
        }
        if (rdv.getDateHeureDebut() == null) {
            throw new ValidationException("La date et l'heure de début du rendez-vous sont obligatoires.");
        }
        if (rdv.getDureeMinutes() < 15 || rdv.getDureeMinutes() > 240) {
            throw new ValidationException("La durée du rendez-vous doit être comprise entre 15 et 240 minutes.");
        }
        if (rdv.getMotif() == null || rdv.getMotif().isBlank()) {
            throw new ValidationException("Le motif de consultation est obligatoire.");
        }
        // RG-03 : un rendez-vous actif ne peut pas être fixé dans le passé ni hors horaires d'ouverture
        if (rdv.getStatut() != StatutRendezVous.ANNULE
                && rdv.getStatut() != StatutRendezVous.TERMINE
                && rdv.getStatut() != StatutRendezVous.PATIENT_ABSENT) {
            LocalDateTime debut = rdv.getDateHeureDebut();
            if (rdv.getId() == null && debut.isBefore(LocalDateTime.now().minusMinutes(1))) {
                throw new ValidationException("Impossible de planifier un rendez-vous dans le passé (RG-03).");
            }
            LocalTime heureDebut = debut.toLocalTime();
            LocalTime heureFin = rdv.getDateHeureFin().toLocalTime();
            if (heureDebut.isBefore(HEURE_OUVERTURE) || heureFin.isAfter(HEURE_FERMETURE) || heureFin.isBefore(heureDebut)) {
                throw new ValidationException(
                        "Le rendez-vous doit être compris dans les horaires d'ouverture du cabinet (08:00 – 19:00) (RG-03).");
            }
        }
    }

    private void verifierAbsenceChevauchement(RendezVous candidat) throws RendezVousChevauchementException {
        if (candidat.getStatut() == StatutRendezVous.ANNULE) {
            return;
        }
        LocalDate dateRdv = candidat.getDateHeureDebut().toLocalDate();
        List<RendezVous> rdvsExistants = rendezVousDAO.findByDentisteAndDate(candidat.getDentisteId(), dateRdv);

        for (RendezVous existant : rdvsExistants) {
            if (candidat.chevauche(existant)) {
                String patientConflit = existant.getPatient() != null
                        ? existant.getPatient().getNomComplet()
                        : "Patient #" + existant.getPatientId();
                throw new RendezVousChevauchementException(String.format(
                        "Conflit d'agenda détecté : Ce créneau (%s - %s) chevauche le rendez-vous existant de %s (%s - %s).",
                        candidat.getDateHeureDebut().toLocalTime(),
                        candidat.getDateHeureFin().toLocalTime(),
                        patientConflit,
                        existant.getDateHeureDebut().toLocalTime(),
                        existant.getDateHeureFin().toLocalTime()
                ));
            }
        }
    }
}
