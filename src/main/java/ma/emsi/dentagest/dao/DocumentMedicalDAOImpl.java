package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.util.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Implémentation JDBC pure de {@link DocumentMedicalDAO} pour la gestion des
 * {@link Ordonnance} et {@link Certificat} utilisant exclusivement {@link PreparedStatement}.
 */
public class DocumentMedicalDAOImpl implements DocumentMedicalDAO {

    private static final String SQL_INSERT = """
            INSERT INTO document_medical (consultation_id, patient_id, dentiste_id, type_document,
                                          date_emission, contenu_prescriptions, jours_repos, motif_certificat, chemin_pdf)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String SQL_SELECT_BY_ID = "SELECT * FROM document_medical WHERE id = ?";
    private static final String SQL_SELECT_BY_CONSULTATION = "SELECT * FROM document_medical WHERE consultation_id = ? ORDER BY date_emission DESC";
    private static final String SQL_SELECT_BY_PATIENT = "SELECT * FROM document_medical WHERE patient_id = ? ORDER BY date_emission DESC";
    private static final String SQL_SELECT_ALL = "SELECT * FROM document_medical ORDER BY date_emission DESC";
    private static final String SQL_DELETE = "DELETE FROM document_medical WHERE id = ?";

    private final PatientDAO patientDAO = new PatientDAOImpl();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAOImpl();

    @Override
    public DocumentMedical create(DocumentMedical doc) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            if (doc.getId() == null) {
                doc.setId(InMemoryDataStore.nextDocId());
            }
            enrichirAssociations(doc);
            InMemoryDataStore.documents().put(doc.getId(), doc);
            return doc;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, doc.getConsultationId());
            ps.setInt(2, doc.getPatientId());
            ps.setInt(3, doc.getDentisteId());
            ps.setString(4, doc.getTypeDocument().name());
            ps.setDate(5, Date.valueOf(doc.getDateEmission() != null ? doc.getDateEmission() : LocalDate.now()));

            if (doc instanceof Ordonnance ord) {
                ps.setString(6, ord.getContenuPrescriptions());
                ps.setInt(7, 0);
                ps.setNull(8, Types.VARCHAR);
            } else if (doc instanceof Certificat cert) {
                ps.setNull(6, Types.VARCHAR);
                ps.setInt(7, cert.getJoursRepos());
                ps.setString(8, cert.getMotifCertificat());
            } else {
                ps.setNull(6, Types.VARCHAR);
                ps.setInt(7, 0);
                ps.setNull(8, Types.VARCHAR);
            }
            ps.setString(9, doc.getCheminPdf());
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    doc.setId(rs.getInt(1));
                }
            }
            enrichirAssociations(doc);
            return doc;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de l'enregistrement du document médical : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<DocumentMedical> findById(Integer id) {
        if (id == null) return Optional.empty();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            DocumentMedical doc = InMemoryDataStore.documents().get(id);
            if (doc != null) enrichirAssociations(doc);
            return Optional.ofNullable(doc);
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
            throw new DataAccessException("Erreur lors de la recherche du document médical #" + id, e);
        }
    }

    @Override
    public List<DocumentMedical> findByConsultationId(Integer consultationId) {
        if (consultationId == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.documents().values().stream()
                    .filter(d -> Objects.equals(d.getConsultationId(), consultationId))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(DocumentMedical::getDateEmission).reversed())
                    .toList();
        }

        List<DocumentMedical> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_BY_CONSULTATION)) {
            ps.setInt(1, consultationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des documents de la consultation #" + consultationId, e);
        }
    }

    @Override
    public List<DocumentMedical> findByPatientId(Integer patientId) {
        if (patientId == null) return List.of();
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.documents().values().stream()
                    .filter(d -> Objects.equals(d.getPatientId(), patientId))
                    .peek(this::enrichirAssociations)
                    .sorted(Comparator.comparing(DocumentMedical::getDateEmission).reversed())
                    .toList();
        }

        List<DocumentMedical> list = new ArrayList<>();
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
            throw new DataAccessException("Erreur lors de la récupération des documents du patient #" + patientId, e);
        }
    }

    @Override
    public List<DocumentMedical> findAll() {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            List<DocumentMedical> list = new ArrayList<>(InMemoryDataStore.documents().values());
            list.forEach(this::enrichirAssociations);
            list.sort(Comparator.comparing(DocumentMedical::getDateEmission).reversed());
            return list;
        }

        List<DocumentMedical> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la récupération des documents médicaux.", e);
        }
    }

    @Override
    public DocumentMedical update(DocumentMedical entity) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            InMemoryDataStore.documents().put(entity.getId(), entity);
        }
        return entity;
    }

    @Override
    public boolean delete(Integer id) {
        if (!DatabaseConnection.isDatabaseAvailable() && DatabaseConnection.isFallbackInMemoryEnabled()) {
            return InMemoryDataStore.documents().remove(id) != null;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Erreur lors de la suppression du document #" + id, e);
        }
    }

    private DocumentMedical mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int consultId = rs.getInt("consultation_id");
        int patientId = rs.getInt("patient_id");
        int dentisteId = rs.getInt("dentiste_id");
        TypeDocumentMedical type = TypeDocumentMedical.valueOf(rs.getString("type_document"));
        Date dt = rs.getDate("date_emission");
        LocalDate dateEmission = dt != null ? dt.toLocalDate() : LocalDate.now();
        String cheminPdf = rs.getString("chemin_pdf");

        DocumentMedical doc = switch (type) {
            case ORDONNANCE -> new Ordonnance(id, consultId, patientId, dentisteId, dateEmission,
                    rs.getString("contenu_prescriptions"), cheminPdf);
            case CERTIFICAT_MEDICAL -> new Certificat(id, consultId, patientId, dentisteId, dateEmission,
                    rs.getInt("jours_repos"), rs.getString("motif_certificat"), cheminPdf);
        };
        enrichirAssociations(doc);
        return doc;
    }

    private void enrichirAssociations(DocumentMedical doc) {
        if (doc.getPatient() == null && doc.getPatientId() != null) {
            patientDAO.findById(doc.getPatientId()).ifPresent(doc::setPatient);
        }
        if (doc.getDentiste() == null && doc.getDentisteId() != null) {
            utilisateurDAO.findById(doc.getDentisteId()).ifPresent(u -> {
                if (u instanceof Dentiste d) {
                    doc.setDentiste(d);
                }
            });
        }
    }
}
