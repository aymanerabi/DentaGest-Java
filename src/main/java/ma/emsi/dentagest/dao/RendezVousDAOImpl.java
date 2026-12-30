package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link RendezVousDAO}.
 */
public class RendezVousDAOImpl implements RendezVousDAO {

    private static final String SQL_INSERT = """
            INSERT INTO rendez_vous (patient_id, dentiste_id, date_heure_debut, duree_minutes, motif, statut, notes)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM rendez_vous WHERE id = ?";
    private static final String SQL_SELECT_ALL = "SELECT * FROM rendez_vous ORDER BY date_heure_debut DESC";
    private static final String SQL_SELECT_BY_DENTISTE = "SELECT * FROM rendez_vous WHERE dentiste_id = ? ORDER BY date_heure_debut ASC";
    private static final String SQL_SELECT_BY_DATE = "SELECT * FROM rendez_vous WHERE CAST(date_heure_debut AS DATE) = ? ORDER BY date_heure_debut ASC";
    private static final String SQL_SELECT_BY_DENTISTE_AND_DATE = "SELECT * FROM rendez_vous WHERE dentiste_id = ? AND CAST(date_heure_debut AS DATE) = ? ORDER BY date_heure_debut ASC";
    private static final String SQL_SELECT_BY_PATIENT = "SELECT * FROM rendez_vous WHERE patient_id = ? ORDER BY date_heure_debut DESC";

    private static final String SQL_UPDATE = """
            UPDATE rendez_vous SET patient_id = ?, dentiste_id = ?, date_heure_debut = ?,
                                   duree_minutes = ?, motif = ?, statut = ?, notes = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM rendez_vous WHERE id = ?";

    private final PatientDAO patientDAO = new PatientDAOImpl();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAOImpl();

    @Override
    public RendezVous create(RendezVous rdv) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            remplirParametres(ps, rdv);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    rdv.setId(rs.getInt(1));
                }
            }
            enrichirAssociations(rdv);
            return rdv;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la création du rendez-vous : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<RendezVous> findById(Integer id) {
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
            throw new DataAccessException("Erreur lors de la recherche du rendez-vous #" + id, e);
        }
    }

    @Override
    public List<RendezVous> findAll() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_ALL, null, null);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous.", e);
        }
    }

    @Override
    public List<RendezVous> findByDentisteId(Integer dentisteId) {
        if (dentisteId == null) return List.of();
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_BY_DENTISTE, dentisteId, null);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération de l'agenda du dentiste #" + dentisteId, e);
        }
    }

    @Override
    public List<RendezVous> findByDate(LocalDate date) {
        if (date == null) return List.of();
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_BY_DATE, null, Date.valueOf(date));
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous du " + date, e);
        }
    }

    @Override
    public List<RendezVous> findByDentisteAndDate(Integer dentisteId, LocalDate date) {
        if (dentisteId == null || date == null) return List.of();
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_BY_DENTISTE_AND_DATE, dentisteId, Date.valueOf(date));
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous du dentiste #" + dentisteId, e);
        }
    }

    @Override
    public List<RendezVous> findByPatientId(Integer patientId) {
        if (patientId == null) return List.of();
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_BY_PATIENT, patientId, null);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous du patient #" + patientId, e);
        }
    }

    private List<RendezVous> queryListBatched(Connection conn, String sql, Integer intParam, Date dateParam)
            throws SQLException {
        List<RendezVous> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            if (intParam != null) {
                ps.setInt(idx++, intParam);
            }
            if (dateParam != null) {
                ps.setDate(idx, dateParam);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapBaseRow(rs));
                }
            }
        }
        if (list.isEmpty()) {
            return list;
        }
        Map<Integer, Patient> patients = PatientDAOImpl.loadMap(conn);
        Map<Integer, Dentiste> dentistes = UtilisateurDAOImpl.loadDentistesMap(conn);
        for (RendezVous rdv : list) {
            if (rdv.getPatientId() != null) {
                rdv.setPatient(patients.get(rdv.getPatientId()));
            }
            if (rdv.getDentisteId() != null) {
                rdv.setDentiste(dentistes.get(rdv.getDentisteId()));
            }
        }
        return list;
    }

    private static RendezVous mapBaseRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("date_heure_debut");
        return new RendezVous(
                rs.getInt("id"),
                rs.getInt("patient_id"),
                rs.getInt("dentiste_id"),
                ts != null ? ts.toLocalDateTime() : null,
                rs.getInt("duree_minutes"),
                rs.getString("motif"),
                StatutRendezVous.valueOf(rs.getString("statut")),
                rs.getString("notes")
        );
    }

    @Override
    public RendezVous update(RendezVous rdv) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            remplirParametres(ps, rdv);
            ps.setInt(8, rdv.getId());
            ps.executeUpdate();
            enrichirAssociations(rdv);
            return rdv;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour du rendez-vous #" + rdv.getId(), e);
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
            throw new DataAccessException("Erreur lors de la suppression du rendez-vous #" + id, e);
        }
    }

    private void remplirParametres(PreparedStatement ps, RendezVous rdv) throws SQLException {
        ps.setInt(1, rdv.getPatientId());
        ps.setInt(2, rdv.getDentisteId());
        ps.setTimestamp(3, Timestamp.valueOf(rdv.getDateHeureDebut()));
        ps.setInt(4, rdv.getDureeMinutes());
        ps.setString(5, rdv.getMotif());
        ps.setString(6, (rdv.getStatut() != null ? rdv.getStatut() : StatutRendezVous.PLANIFIE).name());
        ps.setString(7, rdv.getNotes());
    }

    private RendezVous mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("date_heure_debut");
        RendezVous rdv = new RendezVous(
                rs.getInt("id"),
                rs.getInt("patient_id"),
                rs.getInt("dentiste_id"),
                ts != null ? ts.toLocalDateTime() : null,
                rs.getInt("duree_minutes"),
                rs.getString("motif"),
                StatutRendezVous.valueOf(rs.getString("statut")),
                rs.getString("notes")
        );
        enrichirAssociations(rdv);
        return rdv;
    }

    private void enrichirAssociations(RendezVous rdv) {
        if (rdv.getPatient() == null && rdv.getPatientId() != null) {
            patientDAO.findById(rdv.getPatientId()).ifPresent(rdv::setPatient);
        }
        if (rdv.getDentiste() == null && rdv.getDentisteId() != null) {
            utilisateurDAO.findById(rdv.getDentisteId()).ifPresent(u -> {
                if (u instanceof Dentiste d) {
                    rdv.setDentiste(d);
                }
            });
        }
    }
}
