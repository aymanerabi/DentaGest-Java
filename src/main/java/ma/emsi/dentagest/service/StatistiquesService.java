package ma.emsi.dentagest.service;

import ma.emsi.dentagest.dao.*;
import ma.emsi.dentagest.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service métier dédié au traitement analytique des données du Tableau de Bord (Dashboard).
 * Exploite intensivement les expressions Lambda et l'API Stream de Java (regroupements,
 * sommes, moyennes et statistiques d'activité).
 */
public class StatistiquesService {

    private static final DateTimeFormatter MOIS_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    private final FactureDAO factureDAO;
    private final PaiementDAO paiementDAO;
    private final RendezVousDAO rendezVousDAO;
    private final ConsultationDAO consultationDAO;
    private final PatientDAO patientDAO;

    public StatistiquesService() {
        this(new FactureDAOImpl(), new PaiementDAOImpl(), new RendezVousDAOImpl(),
                new ConsultationDAOImpl(), new PatientDAOImpl());
    }

    public StatistiquesService(FactureDAO factureDAO, PaiementDAO paiementDAO,
                               RendezVousDAO rendezVousDAO, ConsultationDAO consultationDAO,
                               PatientDAO patientDAO) {
        this.factureDAO = factureDAO;
        this.paiementDAO = paiementDAO;
        this.rendezVousDAO = rendezVousDAO;
        this.consultationDAO = consultationDAO;
        this.patientDAO = patientDAO;
    }

    /**
     * Calcule le chiffre d'affaires total facturé (hors factures annulées) via Stream/reduce.
     */
    public BigDecimal calculerChiffreAffairesTotal() {
        return factureDAO.findAll().stream()
                .filter(f -> f.getStatut() != StatutFacture.ANNULEE)
                .map(Facture::getMontantTotal)
                .filter(m -> m != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Calcule la somme totale des encaissements reçus.
     */
    public BigDecimal calculerTotalEncaisse() {
        return paiementDAO.findAll().stream()
                .map(Paiement::getMontant)
                .filter(m -> m != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Calcule le total des créances clients (reste à recouvrer sur les factures non soldées).
     */
    public BigDecimal calculerTotalResteARecouvrer() {
        return factureDAO.findAll().stream()
                .filter(f -> f.getStatut() != StatutFacture.ANNULEE && f.getStatut() != StatutFacture.PAYEE)
                .map(Facture::getResteAPayer)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Calcule le montant moyen d'une facture via Stream mapToDouble().average().
     */
    public BigDecimal calculerMontantMoyenFacture() {
        double moyenne = factureDAO.findAll().stream()
                .filter(f -> f.getStatut() != StatutFacture.ANNULEE && f.getMontantTotal() != null)
                .mapToDouble(f -> f.getMontantTotal().doubleValue())
                .average()
                .orElse(0.0);
        return BigDecimal.valueOf(moyenne).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calcule la durée moyenne (en minutes) des rendez-vous via Stream.
     */
    public double calculerDureeMoyenneRendezVous() {
        return rendezVousDAO.findAll().stream()
                .filter(r -> r.getStatut() != StatutRendezVous.ANNULE)
                .mapToInt(RendezVous::getDureeMinutes)
                .average()
                .orElse(30.0);
    }

    /**
     * Regroupe les encaissements par mode de paiement (Espèces, Carte, Chèque, Virement).
     */
    public Map<ModePaiement, BigDecimal> grouperEncaissementsParMode() {
        return paiementDAO.findAll().stream()
                .filter(p -> p.getModePaiement() != null && p.getMontant() != null)
                .collect(Collectors.groupingBy(
                        Paiement::getModePaiement,
                        () -> new EnumMap<>(ModePaiement.class),
                        Collectors.reducing(BigDecimal.ZERO, Paiement::getMontant, BigDecimal::add)
                ));
    }

    /**
     * Regroupe les encaissements par mois (format YYYY-MM) pour l'histogramme d'évolution des revenus.
     */
    public Map<String, BigDecimal> grouperRecettesParMois() {
        Map<String, BigDecimal> brut = paiementDAO.findAll().stream()
                .filter(p -> p.getDatePaiement() != null && p.getMontant() != null)
                .collect(Collectors.groupingBy(
                        p -> p.getDatePaiement().format(MOIS_FORMATTER),
                        Collectors.reducing(BigDecimal.ZERO, Paiement::getMontant, BigDecimal::add)
                ));

        return brut.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    /**
     * Regroupe le nombre de rendez-vous par statut pour le graphique de répartition de l'agenda.
     */
    public Map<StatutRendezVous, Long> compterRendezVousParStatut() {
        return rendezVousDAO.findAll().stream()
                .filter(r -> r.getStatut() != null)
                .collect(Collectors.groupingBy(
                        RendezVous::getStatut,
                        () -> new EnumMap<>(StatutRendezVous.class),
                        Collectors.counting()
                ));
    }

    /**
     * Regroupe le chiffre d'affaires généré par catégorie d'acte dentaire à partir des consultations.
     */
    public Map<CategorieActe, BigDecimal> grouperRevenusParCategorieActe() {
        List<Consultation> consultations = consultationDAO.findAll();
        return consultations.stream()
                .flatMap(c -> c.getActesRealises().stream())
                .filter(ar -> ar.getActe() != null && ar.getActe().getCategorie() != null)
                .collect(Collectors.groupingBy(
                        ar -> ar.getActe().getCategorie(),
                        () -> new EnumMap<>(CategorieActe.class),
                        Collectors.reducing(BigDecimal.ZERO, ActeRealise::getSousTotal, BigDecimal::add)
                ));
    }

    public int compterPatientsTotal() {
        return patientDAO.findAll().size();
    }

    public int compterConsultationsTotal() {
        return consultationDAO.findAll().size();
    }
}
