package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.StatutFacture;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link FactureDAO}.
 * Supporte les transactions JDBC atomiques via le passage d'une {@link Connection} partagée.
 */
public class FactureDAOImpl implements FactureDAO {

    private static final String SQL_INSERT = """
            INSERT INTO facture (numero_facture, consultation_id, patient_id, date_facture, montant_total, montant_paye, statut)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM facture WHERE id = ?";
    private static final String SQL_SELECT_BY_NUMERO = "SELECT * FROM facture WHERE numero_facture = ?";
    private static final String SQL_SELECT_BY_CONSULTATION = "SELECT * FROM facture WHERE consultation_id = ?";
    private static final String SQL_SELECT_BY_PATIENT = "SELECT * FROM facture WHERE patient_id = ? ORDER BY date_facture DESC";
    private static final String SQL_SELECT_ALL = "SELECT * FROM facture ORDER BY date_facture DESC";

    private static final String SQL_UPDATE = """
            UPDATE facture SET numero_facture = ?, consultation_id = ?, patient_id = ?,
                               date_facture = ?, montant_total = ?, montant_paye = ?, statut = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM facture WHERE id = ?";

    private final PatientDAO patientDAO = new PatientDAOImpl();
    private final ConsultationDAO consultationDAO = new ConsultationDAOImpl();

    @Override
    public Facture create(Facture facture) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return createInMemory(facture);
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            return create(facture, conn);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la création de la facture : " + e.getMessage(), e);
        }
    }

    @Override
    public Facture create(Facture facture, Connection connection) throws SQLException {
        if (connection == null && !DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return createInMemory(facture);
        }

        if (facture.getNumeroFacture() == null || facture.getNumeroFacture().isBlank()) {
            facture.setNumeroFacture("FAC-2026-" + String.format("%04d", (int) (System.currentTimeMillis() % 10000)));
        }

        try (PreparedStatement ps = connection.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            remplirParametres(ps, facture);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    facture.setId(rs.getInt(1));
                }
            }
            enrichirAssociations(facture);
            return facture;
        }
    }

    @Override
    public Facture update(Facture facture) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            enrichirAssociations(facture);
            InMemoryDataStore.factures().put(facture.getId(), facture);
            return facture;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            return update(facture, conn);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour de la facture #" + facture.getId(), e);
        }
    }

    @Override
    public Facture update(Facture facture, Connection connection) throws SQLException {
        if (connection == null && !DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            enrichirAssociations(facture);
            InMemoryDataStore.factures().put(facture.getId(), facture);
            return facture;
        }

        try (PreparedStatement ps = connection.prepareStatement(SQL_UPDATE)) {
            remplirParametres(ps, facture);
            ps.setInt(8, facture.getId());
            ps.executeUpdate();
            enrichirAssociations(facture);
            return facture;
        }
    }

    @Override
    public Optional<Facture> findById(Integer id) {
        if (id == null) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            Facture f = InMemoryDataStore.factures().get(id);
            if (f != null) enrichirAssociations(f);
            return Optional.ofNullable(f);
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
            throw new DataAccessException("Erreur lors de la recherche de la facture #" + id, e);
        }
    }

    @Override
    public Optional<Facture> findByNumeroFacture(String numeroFacture) {
        if (numeroFacture == null || numeroFacture.isBlank()) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.factures().values().stream()
                    .filter(f -> f.getNumeroFacture() != null && f.getNumeroFacture().equalsIgnoreCase(numeroFacture.trim()))
                    .peek(this::enrichirAssociations)
                    .findFirst();
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_NUMERO)) {
            ps.setString(1, numeroFacture.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche de la facture " + numeroFacture, e);
        }
    }

    @Override
    public Optional<Facture> findByConsultationId(Integer consultationId) {
        if (consultationId == null) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.factures().values().stream()
                    .filter(f -> Objects.equals(f.getConsultationId(), consultationId))
                    .peek(this::enrichirAssociations)
                    .findFirst();
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_CONSULTATION)) {
            ps.setInt(1, consultationId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche de la facture par consultation #" + consultationId, e);
        }
    }

    @Override
    public List<Facture> findByPatientId(Integer patientId) {
        if (patientId == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.factures().values().stream()
                    .filter(f -> Objects.equals(f.getPatientId(), patientId))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(Facture::getDateFacture).reversed())
                    .toList();
        }

        List<Facture> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_PATIENT)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des factures du patient #" + patientId, e);
        }
    }

    @Override
    public List<Facture> findAll() {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            List<Facture> list = new ArrayList<>(InMemoryDataStore.factures().values());
            list.forEach(this::enrichirAssociations);
            list.sort(Comparator.comparing(Facture::getDateFacture).reversed());
            return list;
        }

        List<Facture> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des factures.", e);
        }
    }

    @Override
    public boolean delete(Integer id) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.factures().remove(id) != null;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la suppression de la facture #" + id, e);
        }
    }

    private Facture createInMemory(Facture facture) {
        if (facture.getId() == null) {
            facture.setId(InMemoryDataStore.nextFactureId());
        }
        if (facture.getNumeroFacture() == null || facture.getNumeroFacture().isBlank()) {
            facture.setNumeroFacture(String.format("FAC-2026-%04d", facture.getId()));
        }
        enrichirAssociations(facture);
        InMemoryDataStore.factures().put(facture.getId(), facture);
        return facture;
    }

    private void remplirParametres(PreparedStatement ps, Facture f) throws SQLException {
        ps.setString(1, f.getNumeroFacture());
        ps.setInt(2, f.getConsultationId());
        ps.setInt(3, f.getPatientId());
        ps.setTimestamp(4, Timestamp.valueOf(f.getDateFacture() != null ? f.getDateFacture() : LocalDateTime.now()));
        ps.setBigDecimal(5, f.getMontantTotal());
        ps.setBigDecimal(6, f.getMontantPaye());
        ps.setString(7, (f.getStatut() != null ? f.getStatut() : StatutFacture.NON_PAYEE).name());
    }

    private Facture mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("date_facture");
        Facture f = new Facture(
                rs.getInt("id"),
                rs.getString("numero_facture"),
                rs.getInt("consultation_id"),
                rs.getInt("patient_id"),
                ts != null ? ts.toLocalDateTime() : LocalDateTime.now(),
                rs.getBigDecimal("montant_total"),
                rs.getBigDecimal("montant_paye"),
                StatutFacture.valueOf(rs.getString("statut"))
        );
        enrichirAssociations(f);
        return f;
    }

    private void enrichirAssociations(Facture f) {
        if (f.getPatient() == null && f.getPatientId() != null) {
            patientDAO.findById(f.getPatientId()).ifPresent(f::setPatient);
        }
        if (f.getConsultation() == null && f.getConsultationId() != null) {
            consultationDAO.findById(f.getConsultationId()).ifPresent(f::setConsultation);
        }
    }
}
