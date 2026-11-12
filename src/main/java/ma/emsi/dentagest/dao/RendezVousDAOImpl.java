package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link RendezVousDAO}.
 * Utilise exclusivement {@link PreparedStatement}.
 */
public class RendezVousDAOImpl implements RendezVousDAO {

    private static final String SQL_INSERT = """
            INSERT INTO rendez_vous (patient_id, dentiste_id, date_heure_debut, duree_minutes, motif, statut, notes)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM rendez_vous WHERE id = ?";
    private static final String SQL_SELECT_ALL = "SELECT * FROM rendez_vous ORDER BY date_heure_debut DESC";
    private static final String SQL_SELECT_BY_DENTISTE = "SELECT * FROM rendez_vous WHERE dentiste_id = ? ORDER BY date_heure_debut ASC";
    private static final String SQL_SELECT_BY_DATE = "SELECT * FROM rendez_vous WHERE DATE(date_heure_debut) = ? ORDER BY date_heure_debut ASC";
    private static final String SQL_SELECT_BY_DENTISTE_AND_DATE = "SELECT * FROM rendez_vous WHERE dentiste_id = ? AND DATE(date_heure_debut) = ? ORDER BY date_heure_debut ASC";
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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            if (rdv.getId() == null) {
                rdv.setId(InMemoryDataStore.nextRdvId());
            }
            enrichirAssociations(rdv);
            InMemoryDataStore.rendezVous().put(rdv.getId(), rdv);
            return rdv;
        }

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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            RendezVous rdv = InMemoryDataStore.rendezVous().get(id);
            if (rdv != null) enrichirAssociations(rdv);
            return Optional.ofNullable(rdv);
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
            throw new DataAccessException("Erreur lors de la recherche du rendez-vous #" + id, e);
        }
    }

    @Override
    public List<RendezVous> findAll() {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            List<RendezVous> list = new ArrayList<>(InMemoryDataStore.rendezVous().values());
            list.forEach(this::enrichirAssociations);
            list.sort(Comparator.comparing(RendezVous::getDateHeureDebut));
            return list;
        }

        List<RendezVous> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous.", e);
        }
    }

    @Override
    public List<RendezVous> findByDentisteId(Integer dentisteId) {
        if (dentisteId == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.rendezVous().values().stream()
                    .filter(r -> Objects.equals(r.getDentisteId(), dentisteId))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(RendezVous::getDateHeureDebut))
                    .toList();
        }

        List<RendezVous> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_DENTISTE)) {
            ps.setInt(1, dentisteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération de l'agenda du dentiste #" + dentisteId, e);
        }
    }

    @Override
    public List<RendezVous> findByDate(LocalDate date) {
        if (date == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.rendezVous().values().stream()
                    .filter(r -> r.getDateHeureDebut() != null && r.getDateHeureDebut().toLocalDate().equals(date))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(RendezVous::getDateHeureDebut))
                    .toList();
        }

        List<RendezVous> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_DATE)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous du " + date, e);
        }
    }

    @Override
    public List<RendezVous> findByDentisteAndDate(Integer dentisteId, LocalDate date) {
        if (dentisteId == null || date == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.rendezVous().values().stream()
                    .filter(r -> Objects.equals(r.getDentisteId(), dentisteId)
                            && r.getDateHeureDebut() != null
                            && r.getDateHeureDebut().toLocalDate().equals(date))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(RendezVous::getDateHeureDebut))
                    .toList();
        }

        List<RendezVous> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_DENTISTE_AND_DATE)) {
            ps.setInt(1, dentisteId);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous du dentiste #" + dentisteId, e);
        }
    }

    @Override
    public List<RendezVous> findByPatientId(Integer patientId) {
        if (patientId == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.rendezVous().values().stream()
                    .filter(r -> Objects.equals(r.getPatientId(), patientId))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(RendezVous::getDateHeureDebut).reversed())
                    .toList();
        }

        List<RendezVous> list = new ArrayList<>();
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
            throw new DataAccessException("Erreur lors de la récupération des rendez-vous du patient #" + patientId, e);
        }
    }

    @Override
    public RendezVous update(RendezVous rdv) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            enrichirAssociations(rdv);
            InMemoryDataStore.rendezVous().put(rdv.getId(), rdv);
            return rdv;
        }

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
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.rendezVous().remove(id) != null;
        }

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
