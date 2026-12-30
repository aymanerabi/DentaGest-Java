package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link ConsultationDAO}.
 */
public class ConsultationDAOImpl implements ConsultationDAO {

    private static final String SQL_INSERT = """
            INSERT INTO consultation (rendez_vous_id, patient_id, dentiste_id, date_consultation, motif, diagnostic, observations)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_INSERT_ACTE_REALISE = """
            INSERT INTO acte_realise (consultation_id, acte_id, numero_dent, quantite, prix_applique, remarque)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_DELETE_ACTE_REALISE = "DELETE FROM acte_realise WHERE id = ?";

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM consultation WHERE id = ?";
    private static final String SQL_SELECT_ALL = "SELECT * FROM consultation ORDER BY date_consultation DESC";
    private static final String SQL_SELECT_BY_PATIENT = "SELECT * FROM consultation WHERE patient_id = ? ORDER BY date_consultation DESC";
    private static final String SQL_SELECT_BY_DENTISTE = "SELECT * FROM consultation WHERE dentiste_id = ? ORDER BY date_consultation DESC";
    private static final String SQL_SELECT_ACTES_REALISES = "SELECT * FROM acte_realise WHERE consultation_id = ? ORDER BY id ASC";
    private static final String SQL_SELECT_ALL_ACTES_REALISES = "SELECT * FROM acte_realise ORDER BY id ASC";

    private static final String SQL_UPDATE = """
            UPDATE consultation SET rendez_vous_id = ?, patient_id = ?, dentiste_id = ?,
                                    date_consultation = ?, motif = ?, diagnostic = ?, observations = ?
            WHERE id = ?
            """;

    private static final String SQL_DELETE = "DELETE FROM consultation WHERE id = ?";

    private final PatientDAO patientDAO = new PatientDAOImpl();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAOImpl();
    private final ActeDAO acteDAO = new ActeDAOImpl();

    @Override
    public Consultation create(Consultation consultation) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
                remplirParametres(ps, consultation);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        consultation.setId(rs.getInt(1));
                    }
                }

                if (consultation.getActesRealises() != null && !consultation.getActesRealises().isEmpty()) {
                    try (PreparedStatement psAr = conn.prepareStatement(SQL_INSERT_ACTE_REALISE, Statement.RETURN_GENERATED_KEYS)) {
                        for (ActeRealise ar : consultation.getActesRealises()) {
                            ar.setConsultationId(consultation.getId());
                            psAr.setInt(1, ar.getConsultationId());
                            psAr.setInt(2, ar.getActeId());
                            psAr.setInt(3, ar.getNumeroDent());
                            psAr.setInt(4, ar.getQuantite());
                            psAr.setBigDecimal(5, ar.getPrixApplique());
                            psAr.setString(6, ar.getRemarque());
                            psAr.executeUpdate();
                            try (ResultSet rsAr = psAr.getGeneratedKeys()) {
                                if (rsAr.next()) {
                                    ar.setId(rsAr.getInt(1));
                                }
                            }
                            if (ar.getActe() == null && ar.getActeId() != null) {
                                acteDAO.findById(ar.getActeId()).ifPresent(ar::setActe);
                            }
                        }
                    }
                }
                conn.commit();
                enrichirAssociations(consultation);
                return consultation;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("23")) {
                throw new DataAccessException("Ce rendez-vous est déjà associé à une consultation existante.", e);
            }
            throw new DataAccessException("Erreur lors de l'enregistrement de la consultation : " + e.getMessage(), e);
        }
    }

    @Override
    public ActeRealise addActeRealise(ActeRealise ar) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_ACTE_REALISE, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, ar.getConsultationId());
            ps.setInt(2, ar.getActeId());
            ps.setInt(3, ar.getNumeroDent());
            ps.setInt(4, ar.getQuantite());
            ps.setBigDecimal(5, ar.getPrixApplique());
            ps.setString(6, ar.getRemarque());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    ar.setId(rs.getInt(1));
                }
            }
            if (ar.getActe() == null && ar.getActeId() != null) {
                acteDAO.findById(ar.getActeId()).ifPresent(ar::setActe);
            }
            return ar;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de l'ajout de l'acte réalisé.", e);
        }
    }

    @Override
    public boolean deleteActeRealise(Integer acteRealiseId) {
        if (acteRealiseId == null) return false;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_ACTE_REALISE)) {
            ps.setInt(1, acteRealiseId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la suppression de l'acte réalisé #" + acteRealiseId, e);
        }
    }

    @Override
    public Optional<Consultation> findById(Integer id) {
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
            throw new DataAccessException("Erreur lors de la recherche de la consultation #" + id, e);
        }
    }

    @Override
    public List<Consultation> findAll() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_ALL, null);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des consultations.", e);
        }
    }

    @Override
    public List<Consultation> findByPatientId(Integer patientId) {
        if (patientId == null) return List.of();
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_BY_PATIENT, patientId);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des consultations du patient #" + patientId, e);
        }
    }

    @Override
    public List<Consultation> findByDentisteId(Integer dentisteId) {
        if (dentisteId == null) return List.of();
        try (Connection conn = DatabaseConnection.getConnection()) {
            return queryListBatched(conn, SQL_SELECT_BY_DENTISTE, dentisteId);
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des consultations du dentiste #" + dentisteId, e);
        }
    }

    static Map<Integer, Consultation> loadMap(Connection conn, Map<Integer, Patient> patients) throws SQLException {
        Map<Integer, Dentiste> dentistes = UtilisateurDAOImpl.loadDentistesMap(conn);
        Map<Integer, Acte> actes = ActeDAOImpl.loadMap(conn);
        Map<Integer, List<ActeRealise>> actesByConsult = loadActesRealisesByConsultationMap(conn, actes);
        Map<Integer, Consultation> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Consultation c = mapBaseRow(rs);
                wireAssociations(c, patients, dentistes, actesByConsult);
                map.put(c.getId(), c);
            }
        }
        return map;
    }

    private List<Consultation> queryListBatched(Connection conn, String sql, Integer param) throws SQLException {
        List<Consultation> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) {
                ps.setInt(1, param);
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
        Map<Integer, Acte> actes = ActeDAOImpl.loadMap(conn);
        Map<Integer, List<ActeRealise>> actesByConsult = loadActesRealisesByConsultationMap(conn, actes);
        for (Consultation c : list) {
            wireAssociations(c, patients, dentistes, actesByConsult);
        }
        return list;
    }

    private static Map<Integer, List<ActeRealise>> loadActesRealisesByConsultationMap(
            Connection conn, Map<Integer, Acte> actes) throws SQLException {
        Map<Integer, List<ActeRealise>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL_ACTES_REALISES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ActeRealise ar = new ActeRealise(
                        rs.getInt("id"),
                        rs.getInt("consultation_id"),
                        rs.getInt("acte_id"),
                        rs.getInt("numero_dent"),
                        rs.getInt("quantite"),
                        rs.getBigDecimal("prix_applique"),
                        rs.getString("remarque")
                );
                Acte a = actes.get(ar.getActeId());
                if (a != null) {
                    ar.setActe(a);
                }
                map.computeIfAbsent(ar.getConsultationId(), k -> new ArrayList<>()).add(ar);
            }
        }
        return map;
    }

    private static Consultation mapBaseRow(ResultSet rs) throws SQLException {
        int rdvId = rs.getInt("rendez_vous_id");
        Integer rdvIdObj = rs.wasNull() ? null : rdvId;
        Timestamp ts = rs.getTimestamp("date_consultation");
        return new Consultation(
                rs.getInt("id"),
                rdvIdObj,
                rs.getInt("patient_id"),
                rs.getInt("dentiste_id"),
                ts != null ? ts.toLocalDateTime() : LocalDateTime.now(),
                rs.getString("motif"),
                rs.getString("diagnostic"),
                rs.getString("observations")
        );
    }

    private static void wireAssociations(Consultation c,
                                         Map<Integer, Patient> patients,
                                         Map<Integer, Dentiste> dentistes,
                                         Map<Integer, List<ActeRealise>> actesByConsult) {
        if (c.getPatientId() != null) {
            c.setPatient(patients.get(c.getPatientId()));
        }
        if (c.getDentisteId() != null) {
            c.setDentiste(dentistes.get(c.getDentisteId()));
        }
        List<ActeRealise> actes = actesByConsult.get(c.getId());
        c.setActesRealises(actes != null ? new ArrayList<>(actes) : new ArrayList<>());
    }

    @Override
    public List<ActeRealise> findActesRealisesByConsultationId(Integer consultationId) {
        if (consultationId == null) return List.of();
        List<ActeRealise> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection()) {
            Map<Integer, Acte> actes = ActeDAOImpl.loadMap(conn);
            try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ACTES_REALISES)) {
                ps.setInt(1, consultationId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ActeRealise ar = new ActeRealise(
                                rs.getInt("id"),
                                rs.getInt("consultation_id"),
                                rs.getInt("acte_id"),
                                rs.getInt("numero_dent"),
                                rs.getInt("quantite"),
                                rs.getBigDecimal("prix_applique"),
                                rs.getString("remarque")
                        );
                        Acte a = actes.get(ar.getActeId());
                        if (a != null) {
                            ar.setActe(a);
                        }
                        list.add(ar);
                    }
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des actes réalisés.", e);
        }
    }

    @Override
    public Consultation update(Consultation consultation) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            remplirParametres(ps, consultation);
            ps.setInt(8, consultation.getId());
            ps.executeUpdate();
            enrichirAssociations(consultation);
            return consultation;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la mise à jour de la consultation #" + consultation.getId(), e);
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
                        "Impossible de supprimer cette consultation car une facture y est associée.", e);
            }
            throw new DataAccessException("Erreur lors de la suppression de la consultation #" + id, e);
        }
    }

    private void remplirParametres(PreparedStatement ps, Consultation c) throws SQLException {
        if (c.getRendezVousId() != null) {
            ps.setInt(1, c.getRendezVousId());
        } else {
            ps.setNull(1, Types.INTEGER);
        }
        ps.setInt(2, c.getPatientId());
        ps.setInt(3, c.getDentisteId());
        ps.setTimestamp(4, Timestamp.valueOf(
                c.getDateConsultation() != null ? c.getDateConsultation() : LocalDateTime.now()));
        ps.setString(5, c.getMotif());
        ps.setString(6, c.getDiagnostic());
        ps.setString(7, c.getObservations());
    }

    private Consultation mapRow(ResultSet rs) throws SQLException {
        int rdvId = rs.getInt("rendez_vous_id");
        Integer rdvIdObj = rs.wasNull() ? null : rdvId;
        Timestamp ts = rs.getTimestamp("date_consultation");
        Consultation c = new Consultation(
                rs.getInt("id"),
                rdvIdObj,
                rs.getInt("patient_id"),
                rs.getInt("dentiste_id"),
                ts != null ? ts.toLocalDateTime() : LocalDateTime.now(),
                rs.getString("motif"),
                rs.getString("diagnostic"),
                rs.getString("observations")
        );
        enrichirAssociations(c);
        c.setActesRealises(new ArrayList<>(findActesRealisesByConsultationId(c.getId())));
        return c;
    }

    private void enrichirAssociations(Consultation c) {
        if (c.getPatient() == null && c.getPatientId() != null) {
            patientDAO.findById(c.getPatientId()).ifPresent(c::setPatient);
        }
        if (c.getDentiste() == null && c.getDentisteId() != null) {
            utilisateurDAO.findById(c.getDentisteId()).ifPresent(u -> {
                if (u instanceof Dentiste d) {
                    c.setDentiste(d);
                }
            });
        }
    }
}
