package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link PaiementDAO} utilisant exclusivement {@link PreparedStatement}.
 */
public class PaiementDAOImpl implements PaiementDAO {

    private static final String SQL_INSERT = """
            INSERT INTO paiement (facture_id, date_paiement, montant, mode_paiement, reference_transaction)
            VALUES (?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM paiement WHERE id = ?";
    private static final String SQL_SELECT_BY_FACTURE = "SELECT * FROM paiement WHERE facture_id = ? ORDER BY date_paiement ASC";
    private static final String SQL_SELECT_ALL = "SELECT * FROM paiement ORDER BY date_paiement DESC";

    private static final String SQL_UPDATE = """
            UPDATE paiement SET facture_id = ?, date_paiement = ?, montant = ?,
                                mode_paiement = ?, reference_transaction = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM paiement WHERE id = ?";

    @Override
    public Paiement create(Paiement paiement) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return createInMemory(paiement);
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            return create(paiement, conn);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de l'enregistrement du paiement : " + e.getMessage(), e);
        }
    }

    @Override
    public Paiement create(Paiement paiement, Connection connection) throws SQLException {
        if (connection == null && !DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return createInMemory(paiement);
        }

        try (PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, paiement.getFactureId());
            ps.setTimestamp(2, Timestamp.valueOf(
                    paiement.getDatePaiement() != null ? paiement.getDatePaiement() : LocalDateTime.now()));
            ps.setBigDecimal(3, paiement.getMontant());
            ps.setString(4, (paiement.getModePaiement() != null ? paiement.getModePaiement() : ModePaiement.ESPECES).name());
            ps.setString(5, paiement.getReferenceTransaction());
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    paiement.setId(rs.getInt(1));
                }
            }
            return paiement;
        }
    }

    @Override
    public Optional<Paiement> findById(Integer id) {
        if (id == null) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return Optional.ofNullable(InMemoryDataStore.paiements().get(id));
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_ID)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche du paiement #" + id, e);
        }
    }

    @Override
    public List<Paiement> findByFactureId(Integer factureId) {
        if (factureId == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.paiements().values().stream()
                    .filter(p -> Objects.equals(p.getFactureId(), factureId))
                    .sorted(Comparator.comparing(Paiement::getDatePaiement))
                    .toList();
        }

        List<Paiement> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_FACTURE)) {
            ps.setInt(1, factureId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des paiements de la facture #" + factureId, e);
        }
    }

    @Override
    public List<Paiement> findAll() {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.paiements().values().stream()
                    .sorted(Comparator.comparing(Paiement::getDatePaiement).reversed())
                    .toList();
        }

        List<Paiement> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des paiements.", e);
        }
    }

    @Override
    public Paiement update(Paiement paiement) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            InMemoryDataStore.paiements().put(paiement.getId(), paiement);
            return paiement;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            ps.setInt(1, paiement.getFactureId());
            ps.setTimestamp(2, Timestamp.valueOf(paiement.getDatePaiement()));
            ps.setBigDecimal(3, paiement.getMontant());
            ps.setString(4, paiement.getModePaiement().name());
            ps.setString(5, paiement.getReferenceTransaction());
            ps.setInt(6, paiement.getId());
            ps.executeUpdate();
            return paiement;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour du paiement #" + paiement.getId(), e);
        }
    }

    @Override
    public boolean delete(Integer id) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.paiements().remove(id) != null;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la suppression du paiement #" + id, e);
        }
    }

    private Paiement createInMemory(Paiement paiement) {
        if (paiement.getId() == null) {
            paiement.setId(InMemoryDataStore.nextPaiementId());
        }
        InMemoryDataStore.paiements().put(paiement.getId(), paiement);
        return paiement;
    }

    private Paiement mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("date_paiement");
        return new Paiement(
                rs.getInt("id"),
                rs.getInt("facture_id"),
                ts != null ? ts.toLocalDateTime() : LocalDateTime.now(),
                rs.getBigDecimal("montant"),
                ModePaiement.valueOf(rs.getString("mode_paiement")),
                rs.getString("reference_transaction")
        );
    }
}
