package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.Patient;

import java.util.List;
import java.util.Optional;

/**
 * Interface DAO pour la gestion des dossiers patients.
 */
public interface PatientDAO extends GenericDAO<Patient, Integer> {

    Optional<Patient> findByCin(String cin);

    Optional<Patient> findByNumeroDossier(String numeroDossier);

    List<Patient> searchByKeyword(String keyword);
}
