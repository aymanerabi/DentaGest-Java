package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.RendezVous;

import java.time.LocalDate;
import java.util.List;

/**
 * Interface DAO pour le suivi des rendez-vous et de l'agenda des dentistes.
 */
public interface RendezVousDAO extends GenericDAO<RendezVous, Integer> {

    List<RendezVous> findByDentisteId(Integer dentisteId);

    List<RendezVous> findByDate(LocalDate date);

    List<RendezVous> findByDentisteAndDate(Integer dentisteId, LocalDate date);

    List<RendezVous> findByPatientId(Integer patientId);
}
