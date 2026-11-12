package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.Facture;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Interface DAO pour la gestion des factures avec support des transactions JDBC partagées.
 */
public interface FactureDAO extends GenericDAO<Facture, Integer> {

    Optional<Facture> findByNumeroFacture(String numeroFacture);

    Optional<Facture> findByConsultationId(Integer consultationId);

    List<Facture> findByPatientId(Integer patientId);

    /**
     * Crée une facture au sein d'une transaction JDBC existante.
     */
    Facture create(Facture facture, Connection connection) throws SQLException;

    /**
     * Met à jour une facture au sein d'une transaction JDBC existante.
     */
    Facture update(Facture facture, Connection connection) throws SQLException;
}
