package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;

import java.util.List;

/**
 * Interface DAO pour la gestion des consultations cliniques et des actes réalisés.
 */
public interface ConsultationDAO extends GenericDAO<Consultation, Integer> {

    List<Consultation> findByPatientId(Integer patientId);

    List<Consultation> findByDentisteId(Integer dentisteId);

    List<ActeRealise> findActesRealisesByConsultationId(Integer consultationId);

    ActeRealise addActeRealise(ActeRealise acteRealise);

    boolean deleteActeRealise(Integer acteRealiseId);
}
