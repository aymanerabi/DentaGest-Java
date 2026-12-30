package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link PatientDAO}.
 * Toutes les requêtes s'exécutent via {@link PreparedStatement} sur la base SQL réelle.
 */
public class PatientDAOImpl implements PatientDAO {

    private static final String SQL_INSERT = """
            INSERT INTO patient (numero_dossier, nom, prenom, cin, date_naissance, sexe, telephone,
                                 email, adresse, groupe_sanguin, assurance, antecedents_medicaux,
                                 allergies, date_inscription)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM patient WHERE id = ?";
    private static final String SQL_SELECT_BY_CIN = "SELECT * FROM patient WHERE UPPER(cin) = UPPER(?)";
    private static final String SQL_SELECT_BY_DOSSIER = "SELECT * FROM patient WHERE UPPER(numero_dossier) = UPPER(?)";
    private static final String SQL_SELECT_ALL = "SELECT * FROM patient ORDER BY nom, prenom";

    private static final String SQL_SEARCH = """
            SELECT * FROM patient
            WHERE LOWER(nom) LIKE ? OR LOWER(prenom) LIKE ? OR LOWER(cin) LIKE ?
               OR LOWER(numero_dossier) LIKE ? OR telephone LIKE ?
            ORDER BY nom, prenom
            """;

    private static final String SQL_UPDATE = """
            UPDATE patient SET numero_dossier = ?, nom = ?, prenom = ?, cin = ?, date_naissance = ?,
                               sexe = ?, telephone = ?, email = ?, adresse = ?, groupe_sanguin = ?,
                               assurance = ?, antecedents_medicaux = ?, allergies = ?, archive = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM patient WHERE id = ?";

    @Override
    public Patient create(Patient patient) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            if (patient.getNumeroDossier() == null || patient.getNumeroDossier().isBlank()) {
                patient.setNumeroDossier("DOS-" + LocalDate.now().getYear() + "-" + (System.currentTimeMillis() % 10000));
            }
            remplirParametres(ps, patient);
            ps.setDate(14, Date.valueOf(
                    patient.getDateInscription() != null ? patient.getDateInscription() : LocalDate.now()));
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    patient.setId(rs.getInt(1));
                }
            }
            return patient;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la création du patient : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Patient> findById(Integer id) {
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
            throw new DataAccessException("Erreur lors de la recherche du patient #" + id, e);
        }
    }

    @Override
    public Optional<Patient> findByCin(String cin) {
        if (cin == null || cin.isBlank()) return Optional.empty();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_CIN)) {
            ps.setString(1, cin.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche du patient par CIN : " + cin, e);
        }
    }

    @Override
    public Optional<Patient> findByNumeroDossier(String numeroDossier) {
        if (numeroDossier == null || numeroDossier.isBlank()) return Optional.empty();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_DOSSIER)) {
            ps.setString(1, numeroDossier.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche du dossier : " + numeroDossier, e);
        }
    }

    @Override
    public List<Patient> findAll() {
        List<Patient> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération de la liste des patients.", e);
        }
    }

    @Override
    public List<Patient> searchByKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        List<Patient> list = new ArrayList<>();
        String pattern = "%" + keyword.trim().toLowerCase() + "%";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SEARCH)) {
            for (int i = 1; i <= 5; i++) {
                ps.setString(i, pattern);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la recherche de patients.", e);
        }
    }

    @Override
    public Patient update(Patient patient) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            remplirParametres(ps, patient);
            ps.setBoolean(14, patient.isArchive());
            ps.setInt(15, patient.getId());
            ps.executeUpdate();
            return patient;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour du patient #" + patient.getId(), e);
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
                        "Impossible de supprimer ce patient car des factures comptables y sont associées.", e);
            }
            throw new DataAccessException("Erreur lors de la suppression du patient #" + id, e);
        }
    }

    private void remplirParametres(PreparedStatement ps, Patient p) throws SQLException {
        ps.setString(1, p.getNumeroDossier());
        ps.setString(2, p.getNom());
        ps.setString(3, p.getPrenom());
        ps.setString(4, p.getCin());
        ps.setDate(5, Date.valueOf(p.getDateNaissance() != null ? p.getDateNaissance() : LocalDate.of(1990, 1, 1)));
        ps.setString(6, p.getSexe() != null ? p.getSexe() : "M");
        ps.setString(7, p.getTelephone());
        ps.setString(8, p.getEmail());
        ps.setString(9, p.getAdresse());
        ps.setString(10, p.getGroupeSanguin() != null ? p.getGroupeSanguin() : "O+");
        ps.setString(11, p.getAssurance() != null ? p.getAssurance() : "Aucune");
        ps.setString(12, p.getAntecedentsMedicaux());
        ps.setString(13, p.getAllergies());
    }

    static Map<Integer, Patient> loadMap(Connection conn) throws SQLException {
        Map<Integer, Patient> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Patient p = mapRow(rs);
                map.put(p.getId(), p);
            }
        }
        return map;
    }

    private static Patient mapRow(ResultSet rs) throws SQLException {
        Date dn = rs.getDate("date_naissance");
        Date di = rs.getDate("date_inscription");
        Patient p = new Patient(
                rs.getInt("id"),
                rs.getString("numero_dossier"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("cin"),
                dn != null ? dn.toLocalDate() : null,
                rs.getString("sexe"),
                rs.getString("telephone"),
                rs.getString("email"),
                rs.getString("adresse"),
                rs.getString("groupe_sanguin"),
                rs.getString("assurance"),
                rs.getString("antecedents_medicaux"),
                rs.getString("allergies"),
                di != null ? di.toLocalDate() : LocalDate.now()
        );
        p.setArchive(rs.getBoolean("archive"));
        return p;
    }
}
