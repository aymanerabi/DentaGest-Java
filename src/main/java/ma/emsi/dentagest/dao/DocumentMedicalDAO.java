package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.DocumentMedical;

import java.util.List;

/**
 * Interface DAO pour la persistance des ordonnances et certificats médicaux.
 */
public interface DocumentMedicalDAO extends GenericDAO<DocumentMedical, Integer> {

    List<DocumentMedical> findByConsultationId(Integer consultationId);

    List<DocumentMedical> findByPatientId(Integer patientId);
}
