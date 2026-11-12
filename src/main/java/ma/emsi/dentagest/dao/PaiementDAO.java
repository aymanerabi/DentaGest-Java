package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.Paiement;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Interface DAO pour la gestion des paiements avec support transactionnel JDBC.
 */
public interface PaiementDAO extends GenericDAO<Paiement, Integer> {

    List<Paiement> findByFactureId(Integer factureId);

    /**
     * Enregistre un paiement dans le cadre d'une transaction JDBC atomique partagée avec FactureDAO.
     */
    Paiement create(Paiement paiement, Connection connection) throws SQLException;
}
