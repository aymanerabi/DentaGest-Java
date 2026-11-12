package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.CategorieActe;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link ActeDAO} utilisant exclusivement {@link PreparedStatement}.
 */
public class ActeDAOImpl implements ActeDAO {

    private static final String SQL_INSERT = """
            INSERT INTO acte (code, libelle, categorie, tarif_base, description)
            VALUES (?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM acte WHERE id = ?";
    private static final String SQL_SELECT_BY_CODE = "SELECT * FROM acte WHERE code = ?";
    private static final String SQL_SELECT_BY_CATEGORIE = "SELECT * FROM acte WHERE categorie = ? ORDER BY code";
    private static final String SQL_SELECT_ALL = "SELECT * FROM acte ORDER BY code";

    private static final String SQL_UPDATE = """
            UPDATE acte SET code = ?, libelle = ?, categorie = ?, tarif_base = ?, description = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM acte WHERE id = ?";

    @Override
    public Acte create(Acte acte) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            if (acte.getId() == null) {
                acte.setId(InMemoryDataStore.nextActeId());
            }
            InMemoryDataStore.actes().put(acte.getId(), acte);
            return acte;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, acte.getCode());
            ps.setString(2, acte.getLibelle());
            ps.setString(3, acte.getCategorie().name());
            ps.setBigDecimal(4, acte.getTarifBase());
            ps.setString(5, acte.getDescription());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    acte.setId(rs.getInt(1));
                }
            }
            return acte;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la création de l'acte dentaire : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Acte> findById(Integer id) {
        if (id == null) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return Optional.ofNullable(InMemoryDataStore.actes().get(id));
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
            throw new DataAccessException("Erreur lors de la recherche de l'acte #" + id, e);
        }
    }

    @Override
    public Optional<Acte> findByCode(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.actes().values().stream()
                    .filter(a -> a.getCode() != null && a.getCode().equalsIgnoreCase(code.trim()))
                    .findFirst();
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_CODE)) {
            ps.setString(1, code.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche de l'acte par code : " + code, e);
        }
    }

    @Override
    public List<Acte> findByCategorie(CategorieActe categorie) {
        if (categorie == null) return findAll();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.actes().values().stream()
                    .filter(a -> a.getCategorie() == categorie)
                    .sorted(Comparator.comparing(Acte::getCode))
                    .toList();
        }

        List<Acte> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_CATEGORIE)) {
            ps.setString(1, categorie.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des actes par catégorie.", e);
        }
    }

    @Override
    public List<Acte> findAll() {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.actes().values().stream()
                    .sorted(Comparator.comparing(Acte::getCode))
                    .toList();
        }

        List<Acte> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération du catalogue des actes.", e);
        }
    }

    @Override
    public Acte update(Acte acte) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            InMemoryDataStore.actes().put(acte.getId(), acte);
            return acte;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, acte.getCode());
            ps.setString(2, acte.getLibelle());
            ps.setString(3, acte.getCategorie().name());
            ps.setBigDecimal(4, acte.getTarifBase());
            ps.setString(5, acte.getDescription());
            ps.setInt(6, acte.getId());
            ps.executeUpdate();
            return acte;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour de l'acte #" + acte.getId(), e);
        }
    }

    @Override
    public boolean delete(Integer id) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.actes().remove(id) != null;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la suppression de l'acte #" + id, e);
        }
    }

    private Acte mapRow(ResultSet rs) throws SQLException {
        return new Acte(
                rs.getInt("id"),
                rs.getString("code"),
                rs.getString("libelle"),
                CategorieActe.valueOf(rs.getString("categorie")),
                rs.getBigDecimal("tarif_base"),
                rs.getString("description")
        );
    }
}
