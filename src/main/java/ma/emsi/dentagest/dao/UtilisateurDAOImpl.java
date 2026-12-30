package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link UtilisateurDAO}.
 */
public class UtilisateurDAOImpl implements UtilisateurDAO {

    private static final String SQL_INSERT = """
            INSERT INTO utilisateur (nom, prenom, cin, telephone, email, adresse, username, password_hash,
                                     role, specialite, numero_ordre, poste, prime, niveau_acces, actif, date_creation)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM utilisateur WHERE id = ?";
    private static final String SQL_SELECT_BY_USERNAME = "SELECT * FROM utilisateur WHERE LOWER(username) = LOWER(?)";
    private static final String SQL_SELECT_ALL = "SELECT * FROM utilisateur ORDER BY nom, prenom";
    private static final String SQL_SELECT_DENTISTES = "SELECT * FROM utilisateur WHERE role = 'DENTISTE' AND actif = TRUE ORDER BY nom, prenom";
    private static final String SQL_SELECT_ALL_DENTISTES = "SELECT * FROM utilisateur WHERE role = 'DENTISTE' ORDER BY nom, prenom";

    private static final String SQL_UPDATE = """
            UPDATE utilisateur SET nom = ?, prenom = ?, cin = ?, telephone = ?, email = ?, adresse = ?,
                                   username = ?, password_hash = ?, role = ?, specialite = ?, numero_ordre = ?,
                                   poste = ?, prime = ?, niveau_acces = ?, actif = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM utilisateur WHERE id = ?";

    @Override
    public Utilisateur create(Utilisateur entity) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            remplirParametres(ps, entity);
            ps.setTimestamp(16, Timestamp.valueOf(
                    entity.getDateCreation() != null ? entity.getDateCreation() : LocalDateTime.now()));
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    entity.setId(rs.getInt(1));
                }
            }
            return entity;
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                throw new DataAccessException("Un compte existe déjà avec ce CIN, cet email ou cet identifiant.", e);
            }
            throw new DataAccessException("Erreur lors de la création de l'utilisateur : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Utilisateur> findById(Integer id) {
        if (id == null) return Optional.empty();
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
            throw new DataAccessException("Erreur lors de la recherche de l'utilisateur #" + id, e);
        }
    }

    @Override
    public Optional<Utilisateur> findByUsername(String username) {
        if (username == null || username.isBlank()) return Optional.empty();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_USERNAME)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche de l'identifiant : " + username, e);
        }
    }

    @Override
    public List<Utilisateur> findAll() {
        List<Utilisateur> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des utilisateurs.", e);
        }
    }

    @Override
    public List<Dentiste> findAllDentistes() {
        List<Dentiste> dentistes = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_DENTISTES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Utilisateur u = mapRow(rs);
                if (u instanceof Dentiste d) {
                    dentistes.add(d);
                }
            }
            return dentistes;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des dentistes.", e);
        }
    }

    @Override
    public Utilisateur update(Utilisateur entity) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            remplirParametres(ps, entity);
            ps.setInt(16, entity.getId());
            ps.executeUpdate();
            return entity;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour de l'utilisateur.", e);
        }
    }

    @Override
    public boolean delete(Integer id) {
        if (id == null) return false;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                throw new DataAccessException(
                        "Impossible de supprimer ce compte car il est lié à des rendez-vous ou consultations. Désactivez-le à la place.", e);
            }
            throw new DataAccessException("Erreur lors de la suppression de l'utilisateur #" + id, e);
        }
    }

    private void remplirParametres(PreparedStatement ps, Utilisateur u) throws SQLException {
        ps.setString(1, u.getNom());
        ps.setString(2, u.getPrenom() != null ? u.getPrenom() : "");
        ps.setString(3, u.getCin());
        ps.setString(4, u.getTelephone());
        String email = u.getEmail() != null && !u.getEmail().isBlank() ? u.getEmail().trim() : null;
        if (email != null) {
            ps.setString(5, email);
        } else {
            ps.setNull(5, Types.VARCHAR);
        }
        ps.setString(6, u.getAdresse());
        ps.setString(7, u.getUsername());
        ps.setString(8, u.getPasswordHash());
        ps.setString(9, u.getRole().name());

        if (u instanceof Dentiste d) {
            ps.setString(10, d.getSpecialite());
            ps.setString(11, d.getNumeroOrdre());
            ps.setNull(12, Types.VARCHAR);
            ps.setBigDecimal(13, BigDecimal.ZERO);
            ps.setInt(14, 2);
        } else if (u instanceof Secretaire s) {
            ps.setNull(10, Types.VARCHAR);
            ps.setNull(11, Types.VARCHAR);
            ps.setString(12, s.getPoste());
            ps.setBigDecimal(13, s.getPrime() != null ? s.getPrime() : BigDecimal.ZERO);
            ps.setInt(14, 1);
        } else if (u instanceof Administrateur a) {
            ps.setNull(10, Types.VARCHAR);
            ps.setNull(11, Types.VARCHAR);
            ps.setNull(12, Types.VARCHAR);
            ps.setBigDecimal(13, BigDecimal.ZERO);
            ps.setInt(14, a.getNiveauAcces());
        } else {
            ps.setNull(10, Types.VARCHAR);
            ps.setNull(11, Types.VARCHAR);
            ps.setNull(12, Types.VARCHAR);
            ps.setBigDecimal(13, BigDecimal.ZERO);
            ps.setInt(14, 1);
        }
        ps.setBoolean(15, u.isActif());
    }

    static Map<Integer, Dentiste> loadDentistesMap(Connection conn) throws SQLException {
        Map<Integer, Dentiste> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL_DENTISTES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Utilisateur u = mapRow(rs);
                if (u instanceof Dentiste d) {
                    map.put(d.getId(), d);
                }
            }
        }
        return map;
    }

    private static Utilisateur mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String nom = rs.getString("nom");
        String prenom = rs.getString("prenom");
        String cin = rs.getString("cin");
        String telephone = rs.getString("telephone");
        String email = rs.getString("email");
        String adresse = rs.getString("adresse");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");
        RoleUtilisateur role = RoleUtilisateur.valueOf(rs.getString("role"));
        boolean actif = rs.getBoolean("actif");
        Timestamp ts = rs.getTimestamp("date_creation");
        LocalDateTime dateCreation = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();

        return switch (role) {
            case DENTISTE -> new Dentiste(id, nom, prenom, cin, telephone, email, adresse,
                    username, passwordHash, rs.getString("specialite"), rs.getString("numero_ordre"),
                    actif, dateCreation);
            case SECRETAIRE -> new Secretaire(id, nom, prenom, cin, telephone, email, adresse,
                    username, passwordHash, rs.getString("poste"), rs.getBigDecimal("prime"),
                    actif, dateCreation);
            case ADMINISTRATEUR -> new Administrateur(id, nom, prenom, cin, telephone, email, adresse,
                    username, passwordHash, rs.getInt("niveau_acces"), actif, dateCreation);
        };
    }
}
