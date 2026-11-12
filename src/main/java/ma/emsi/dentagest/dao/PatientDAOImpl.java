package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link PatientDAO}.
 * Toutes les requêtes utilisent {@link PreparedStatement} pour la sécurité SQL.
 */
public class PatientDAOImpl implements PatientDAO {

    private static final String SQL_INSERT = """
            INSERT INTO patient (numero_dossier, nom, prenom, cin, date_naissance, sexe, telephone,
                                 email, adresse, groupe_sanguin, assurance, antecedents_medicaux,
                                 allergies, date_inscription)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM patient WHERE id = ?";
    private static final String SQL_SELECT_BY_CIN = "SELECT * FROM patient WHERE cin = ?";
    private static final String SQL_SELECT_BY_DOSSIER = "SELECT * FROM patient WHERE numero_dossier = ?";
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
                               assurance = ?, antecedents_medicaux = ?, allergies = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM patient WHERE id = ?";

    @Override
    public Patient create(Patient patient) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            if (patient.getId() == null) {
                patient.setId(InMemoryDataStore.nextPatientId());
            }
            if (patient.getNumeroDossier() == null || patient.getNumeroDossier().isBlank()) {
                patient.setNumeroDossier(String.format("DOS-2026-%03d", patient.getId()));
            }
            InMemoryDataStore.patients().put(patient.getId(), patient);
            return patient;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            if (patient.getNumeroDossier() == null || patient.getNumeroDossier().isBlank()) {
                patient.setNumeroDossier("DOS-" + System.currentTimeMillis() % 100000);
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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return Optional.ofNullable(InMemoryDataStore.patients().get(id));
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
            throw new DataAccessException("Erreur lors de la recherche du patient #" + id, e);
        }
    }

    @Override
    public Optional<Patient> findByCin(String cin) {
        if (cin == null || cin.isBlank()) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.patients().values().stream()
                    .filter(p -> p.getCin() != null && p.getCin().equalsIgnoreCase(cin.trim()))
                    .findFirst();
        }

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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.patients().values().stream()
                    .filter(p -> p.getNumeroDossier() != null && p.getNumeroDossier().equalsIgnoreCase(numeroDossier.trim()))
                    .findFirst();
        }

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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return new ArrayList<>(InMemoryDataStore.patients().values().stream()
                    .sorted(Comparator.comparing(Patient::getNom, Comparator.nullsLast(String::compareToIgnoreCase)))
                    .toList());
        }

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
        String kw = keyword.trim().toLowerCase();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.patients().values().stream()
                    .filter(p -> (p.getNom() != null && p.getNom().toLowerCase().contains(kw))
                            || (p.getPrenom() != null && p.getPrenom().toLowerCase().contains(kw))
                            || (p.getCin() != null && p.getCin().toLowerCase().contains(kw))
                            || (p.getNumeroDossier() != null && p.getNumeroDossier().toLowerCase().contains(kw))
                            || (p.getTelephone() != null && p.getTelephone().contains(kw)))
                    .sorted(Comparator.comparing(Patient::getNom, Comparator.nullsLast(String::compareToIgnoreCase)))
                    .toList();
        }

        List<Patient> list = new ArrayList<>();
        String pattern = "%" + kw + "%";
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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            InMemoryDataStore.patients().put(patient.getId(), patient);
            return patient;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            remplirParametres(ps, patient);
            ps.setInt(14, patient.getId());
            ps.executeUpdate();
            return patient;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour du patient #" + patient.getId(), e);
        }
    }

    @Override
    public boolean delete(Integer id) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.patients().remove(id) != null;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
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

    private Patient mapRow(ResultSet rs) throws SQLException {
        Date dn = rs.getDate("date_naissance");
        Date di = rs.getDate("date_inscription");
        return new Patient(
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
    }
}
