package ma.emsi.dentagest.util;

import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Patient;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Utilitaire d'export CSV (UTF-8 avec BOM pour Excel) des dossiers patients et factures (EF-27).
 */
public final class CsvExportUtils {

    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private CsvExportUtils() {
    }

    public static void exporterPatientsCsv(List<Patient> patients, File targetFile) throws IOException {
        try (BufferedWriter writer = openUtf8BomWriter(targetFile)) {
            writer.write("NumeroDossier;Nom;Prenom;CIN;DateNaissance;Sexe;Telephone;Email;Assurance;GroupeSanguin;Allergies;Archive");
            writer.newLine();
            for (Patient p : patients) {
                writer.write(String.join(";",
                        esc(p.getNumeroDossier()),
                        esc(p.getNom()),
                        esc(p.getPrenom()),
                        esc(p.getCin()),
                        esc(p.getDateNaissance() != null ? p.getDateNaissance().format(FMT_DATE) : ""),
                        esc(p.getSexe()),
                        esc(p.getTelephone()),
                        esc(p.getEmail()),
                        esc(p.getAssurance()),
                        esc(p.getGroupeSanguin()),
                        esc(p.getAllergies()),
                        p.isArchive() ? "Oui" : "Non"
                ));
                writer.newLine();
            }
        }
    }

    public static void exporterFacturesCsv(List<Facture> factures, File targetFile) throws IOException {
        try (BufferedWriter writer = openUtf8BomWriter(targetFile)) {
            writer.write("NumeroFacture;Date;Patient;MontantTotal;MontantPaye;ResteAPayer;Statut");
            writer.newLine();
            for (Facture f : factures) {
                String patientNom = f.getPatient() != null ? f.getPatient().getNomComplet() : "Patient #" + f.getPatientId();
                writer.write(String.join(";",
                        esc(f.getNumeroFacture()),
                        esc(f.getDateFacture() != null ? f.getDateFacture().format(FMT_DT) : ""),
                        esc(patientNom),
                        esc(f.getMontantTotal() != null ? f.getMontantTotal().toPlainString() : "0.00"),
                        esc(f.getMontantPaye() != null ? f.getMontantPaye().toPlainString() : "0.00"),
                        esc(f.getResteAPayer() != null ? f.getResteAPayer().toPlainString() : "0.00"),
                        esc(f.getStatut() != null ? f.getStatut().getLibelle() : "")
                ));
                writer.newLine();
            }
        }
    }

    private static BufferedWriter openUtf8BomWriter(File file) throws IOException {
        FileOutputStream fos = new FileOutputStream(file);
        fos.write(0xEF);
        fos.write(0xBB);
        fos.write(0xBF);
        return new BufferedWriter(new OutputStreamWriter(fos, StandardCharsets.UTF_8));
    }

    private static String esc(String value) {
        if (value == null) return "";
        String clean = value.replace("\r", " ").replace("\n", " ").replace("\"", "\"\"");
        if (clean.contains(";") || clean.contains("\"")) {
            return "\"" + clean + "\"";
        }
        return clean;
    }
}
