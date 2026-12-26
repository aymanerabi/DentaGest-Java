package ma.emsi.dentagest.util;

import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.model.Patient;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Utilitaire de génération de documents PDF (Ordonnances médicales, Certificats médicaux et Factures)
 * reposant sur Apache PDFBox.
 */
public final class PdfExportUtils {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color PRIMARY_COLOR = new Color(15, 118, 110);
    private static final Color ACCENT_COLOR = new Color(240, 253, 250);
    private static final Color DARK_TEXT = new Color(33, 37, 41);

    private PdfExportUtils() {
    }

    /**
     * Génère un fichier PDF d'ordonnance médicale pour un patient donné.
     */
    public static File genererOrdonnancePdf(Ordonnance ordonnance, Patient patient,
                                            Dentiste dentiste, File fichierSortie) throws IOException {
        assurerDossierParent(fichierSortie);

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float pageWidth = page.getMediaBox().getWidth();
                float pageHeight = page.getMediaBox().getHeight();

                dessinerEnteteCabinet(cs, pageWidth, pageHeight, dentiste, "ORDONNANCE MEDICALE");

                float y = pageHeight - 165;
                dessinerBlocPatient(cs, pageWidth, y, patient,
                        ordonnance.getDateEmission() != null ? ordonnance.getDateEmission().format(DATE_FORMATTER) : "");

                y -= 85;
                cs.setNonStrokingColor(PRIMARY_COLOR);
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 13);
                cs.newLineAtOffset(50, y);
                cs.showText("PRESCRIPTIONS MEDICALES (Rx) :");
                cs.endText();

                y -= 10;
                cs.setStrokingColor(PRIMARY_COLOR);
                cs.setLineWidth(1.2f);
                cs.moveTo(50, y);
                cs.lineTo(pageWidth - 50, y);
                cs.stroke();

                y -= 28;
                cs.setNonStrokingColor(DARK_TEXT);
                String contenu = ordonnance.getContenuPrescriptions() != null
                        ? ordonnance.getContenuPrescriptions()
                        : "Aucune prescription specifiee.";

                for (String paragraphe : contenu.split("\\r?\\n")) {
                    List<String> lignes = decouperTexte(paragraphe, 82);
                    for (String ligne : lignes) {
                        if (y < 140) break;
                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA, 11);
                        cs.newLineAtOffset(60, y);
                        cs.showText(nettoyerTextePdf(ligne));
                        cs.endText();
                        y -= 18;
                    }
                    y -= 6;
                }

                dessinerPiedDePageEtSignature(cs, pageWidth, dentiste);
            }

            document.save(fichierSortie);
        }
        return fichierSortie;
    }

    /**
     * Génère un fichier PDF de certificat médical de repos.
     */
    public static File genererCertificatPdf(Certificat certificat, Patient patient,
                                            Dentiste dentiste, File fichierSortie) throws IOException {
        assurerDossierParent(fichierSortie);

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float pageWidth = page.getMediaBox().getWidth();
                float pageHeight = page.getMediaBox().getHeight();

                dessinerEnteteCabinet(cs, pageWidth, pageHeight, dentiste, "CERTIFICAT MEDICAL");

                float y = pageHeight - 165;
                String dateStr = certificat.getDateEmission() != null
                        ? certificat.getDateEmission().format(DATE_FORMATTER) : "";
                dessinerBlocPatient(cs, pageWidth, y, patient, dateStr);

                y -= 100;
                String nomDentiste = dentiste != null ? "Dr. " + dentiste.getNomComplet() : "Chirurgien-Dentiste";
                String nomPatient = patient != null ? patient.getNomComplet() : "Patient";
                String cinPatient = patient != null && patient.getCin() != null ? patient.getCin() : "N/A";
                int jours = Math.max(1, certificat.getJoursRepos());

                String[] lignesCorps = new String[]{
                        "Je soussigne(e), " + nomDentiste + ", Docteur en Chirurgie Dentaire,",
                        "certifie avoir examine ce jour le(la) patient(e) : " + nomPatient + " (CIN : " + cinPatient + ").",
                        "",
                        "Son etat de sante bucco-dentaire necessite un repos medical avec arret de travail",
                        "d'une duree de : " + jours + " jour(s), sauf complications, a compter du " + dateStr + ".",
                        "",
                        "Motif / Observations cliniques :",
                        certificat.getMotifCertificat() != null && !certificat.getMotifCertificat().isBlank()
                                ? certificat.getMotifCertificat()
                                : "Soins chirurgicaux / dentaires necessitant un repos post-operatoire.",
                        "",
                        "Ce certificat est delivre a l'interesse(e) pour servir et valoir ce que de droit."
                };

                cs.setNonStrokingColor(DARK_TEXT);
                for (String para : lignesCorps) {
                    if (para.isEmpty()) {
                        y -= 14;
                        continue;
                    }
                    for (String l : decouperTexte(para, 80)) {
                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA, 11.5f);
                        cs.newLineAtOffset(55, y);
                        cs.showText(nettoyerTextePdf(l));
                        cs.endText();
                        y -= 20;
                    }
                }

                dessinerPiedDePageEtSignature(cs, pageWidth, dentiste);
            }

            document.save(fichierSortie);
        }
        return fichierSortie;
    }

    /**
     * Génère un fichier PDF de facture détaillée pour un patient.
     */
    public static File genererFacturePdf(Facture facture, Patient patient,
                                         Consultation consultation, Dentiste dentiste,
                                         File fichierSortie) throws IOException {
        assurerDossierParent(fichierSortie);

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float pageWidth = page.getMediaBox().getWidth();
                float pageHeight = page.getMediaBox().getHeight();

                dessinerEnteteCabinet(cs, pageWidth, pageHeight, dentiste,
                        "FACTURE N° " + (facture.getNumeroFacture() != null ? facture.getNumeroFacture() : facture.getId()));

                float y = pageHeight - 165;
                String dateStr = facture.getDateFacture() != null
                        ? facture.getDateFacture().toLocalDate().format(DATE_FORMATTER) : "";
                dessinerBlocPatient(cs, pageWidth, y, patient, dateStr);

                y -= 90;
                // En-tête du tableau des actes
                cs.setNonStrokingColor(PRIMARY_COLOR);
                cs.addRect(50, y - 5, pageWidth - 100, 22);
                cs.fill();

                cs.setNonStrokingColor(Color.WHITE);
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 10);
                cs.newLineAtOffset(58, y + 2);
                cs.showText("Acte Dentaire / Prestation");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 10);
                cs.newLineAtOffset(340, y + 2);
                cs.showText("Dent");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 10);
                cs.newLineAtOffset(395, y + 2);
                cs.showText("Qte");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 10);
                cs.newLineAtOffset(455, y + 2);
                cs.showText("Sous-total (MAD)");
                cs.endText();

                y -= 25;
                cs.setNonStrokingColor(DARK_TEXT);
                if (consultation != null && consultation.getActesRealises() != null
                        && !consultation.getActesRealises().isEmpty()) {
                    for (ActeRealise ar : consultation.getActesRealises()) {
                        String lib = ar.getActe() != null ? ar.getActe().getLibelle() : "Acte #" + ar.getActeId();
                        if (lib.length() > 48) lib = lib.substring(0, 48) + "...";

                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA, 10);
                        cs.newLineAtOffset(58, y);
                        cs.showText(nettoyerTextePdf(lib));
                        cs.endText();

                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA, 10);
                        cs.newLineAtOffset(340, y);
                        cs.showText(ar.getNumeroDent() > 0 ? String.valueOf(ar.getNumeroDent()) : "Global");
                        cs.endText();

                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA, 10);
                        cs.newLineAtOffset(398, y);
                        cs.showText(String.valueOf(ar.getQuantite()));
                        cs.endText();

                        cs.beginText();
                        cs.setFont(PDType1Font.HELVETICA_BOLD, 10);
                        cs.newLineAtOffset(460, y);
                        cs.showText(ar.getSousTotal() + " MAD");
                        cs.endText();

                        y -= 20;
                    }
                } else {
                    cs.beginText();
                    cs.setFont(PDType1Font.HELVETICA, 10);
                    cs.newLineAtOffset(58, y);
                    cs.showText("Forfait consultation et soins dentaires");
                    cs.endText();
                    y -= 20;
                }

                y -= 20;
                cs.setStrokingColor(Color.LIGHT_GRAY);
                cs.moveTo(320, y + 10);
                cs.lineTo(pageWidth - 50, y + 10);
                cs.stroke();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 11);
                cs.newLineAtOffset(330, y - 5);
                cs.showText("Montant Total : " + facture.getMontantTotal() + " MAD");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 11);
                cs.newLineAtOffset(330, y - 23);
                cs.showText("Montant Paye  : " + facture.getMontantPaye() + " MAD");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 11);
                cs.newLineAtOffset(330, y - 41);
                cs.showText("Reste a Payer : " + facture.getResteAPayer() + " MAD");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_OBLIQUE, 10);
                cs.newLineAtOffset(330, y - 59);
                cs.showText("Statut : " + (facture.getStatut() != null ? nettoyerTextePdf(facture.getStatut().getLibelle()) : ""));
                cs.endText();

                dessinerPiedDePageEtSignature(cs, pageWidth, dentiste);
            }

            document.save(fichierSortie);
        }
        return fichierSortie;
    }

    private static void dessinerEnteteCabinet(PDPageContentStream cs, float pageWidth, float pageHeight,
                                              Dentiste dentiste, String titreDocument) throws IOException {
        cs.setNonStrokingColor(PRIMARY_COLOR);
        cs.addRect(0, pageHeight - 95, pageWidth, 95);
        cs.fill();

        cs.setNonStrokingColor(Color.WHITE);
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 18);
        cs.newLineAtOffset(50, pageHeight - 40);
        cs.showText("CABINET DENTAIRE DENTAGEST");
        cs.endText();

        String nomDoc = dentiste != null ? "Dr. " + dentiste.getNomComplet() : "Chirurgien-Dentiste";
        String specDoc = dentiste != null && dentiste.getSpecialite() != null
                ? dentiste.getSpecialite() : "Chirurgie Dentaire & Implantologie";
        String ordreDoc = dentiste != null && dentiste.getNumeroOrdre() != null
                ? "Inscription ONMD : " + dentiste.getNumeroOrdre() : "";

        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, 10.5f);
        cs.newLineAtOffset(50, pageHeight - 60);
        cs.showText(nettoyerTextePdf(nomDoc + " - " + specDoc));
        cs.endText();

        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, 9.5f);
        cs.newLineAtOffset(50, pageHeight - 76);
        cs.showText(nettoyerTextePdf(ordreDoc + " | Casablanca, Maroc | Tel: 05 22 00 11 22"));
        cs.endText();

        // Titre centré sous la bannière
        cs.setNonStrokingColor(PRIMARY_COLOR);
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 15);
        cs.newLineAtOffset(50, pageHeight - 130);
        cs.showText(nettoyerTextePdf(titreDocument));
        cs.endText();
    }

    private static void dessinerBlocPatient(PDPageContentStream cs, float pageWidth, float y,
                                            Patient patient, String dateEmission) throws IOException {
        cs.setNonStrokingColor(ACCENT_COLOR);
        cs.addRect(50, y - 55, pageWidth - 100, 62);
        cs.fill();

        cs.setNonStrokingColor(DARK_TEXT);
        String nom = patient != null ? patient.getNomComplet() : "N/A";
        String dossier = patient != null && patient.getNumeroDossier() != null ? patient.getNumeroDossier() : "N/A";
        String cin = patient != null && patient.getCin() != null ? patient.getCin() : "N/A";
        String assurance = patient != null && patient.getAssurance() != null ? patient.getAssurance() : "Aucune";

        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 10.5f);
        cs.newLineAtOffset(62, y - 15);
        cs.showText(nettoyerTextePdf("Patient(e) : " + nom + "   (Dossier : " + dossier + ")"));
        cs.endText();

        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, 10);
        cs.newLineAtOffset(62, y - 34);
        cs.showText(nettoyerTextePdf("CIN : " + cin + "   |   Assurance : " + assurance + "   |   Date : " + dateEmission));
        cs.endText();
    }

    private static void dessinerPiedDePageEtSignature(PDPageContentStream cs, float pageWidth,
                                                      Dentiste dentiste) throws IOException {
        cs.setNonStrokingColor(DARK_TEXT);
        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA_BOLD, 10.5f);
        cs.newLineAtOffset(pageWidth - 230, 130);
        cs.showText("Signature et Cachet du Praticien :");
        cs.endText();

        if (dentiste != null) {
            cs.beginText();
            cs.setFont(PDType1Font.HELVETICA_OBLIQUE, 10);
            cs.newLineAtOffset(pageWidth - 230, 112);
            cs.showText(nettoyerTextePdf("Dr. " + dentiste.getNomComplet()));
            cs.endText();
        }

        cs.setStrokingColor(Color.LIGHT_GRAY);
        cs.setLineWidth(0.8f);
        cs.moveTo(50, 55);
        cs.lineTo(pageWidth - 50, 55);
        cs.stroke();

        cs.beginText();
        cs.setFont(PDType1Font.HELVETICA, 8.5f);
        cs.newLineAtOffset(50, 38);
        cs.showText("DentaGest - Systeme Informatise de Gestion de Cabinet Dentaire - Document officiel genere electroniquement.");
        cs.endText();
    }

    private static void assurerDossierParent(File fichier) {
        if (fichier != null && fichier.getParentFile() != null && !fichier.getParentFile().exists()) {
            fichier.getParentFile().mkdirs();
        }
    }

    private static List<String> decouperTexte(String texte, int maxLongueur) {
        List<String> lignes = new ArrayList<>();
        if (texte == null || texte.isEmpty()) {
            lignes.add("");
            return lignes;
        }
        String[] mots = texte.split("\\s+");
        StringBuilder courant = new StringBuilder();
        for (String mot : mots) {
            if (courant.length() + mot.length() + 1 > maxLongueur) {
                lignes.add(courant.toString());
                courant = new StringBuilder(mot);
            } else {
                if (!courant.isEmpty()) courant.append(" ");
                courant.append(mot);
            }
        }
        if (!courant.isEmpty()) {
            lignes.add(courant.toString());
        }
        return lignes;
    }

    /**
     * Nettoie les caractères hors jeu WinAnsiEncoding pour éviter toute erreur PDFBox avec les polices standard.
     */
    private static String nettoyerTextePdf(String input) {
        if (input == null) return "";
        String cleaned = input
                .replace("œ", "oe")
                .replace("Œ", "OE")
                .replace("’", "'")
                .replace("–", "-")
                .replace("—", "-");
        StringBuilder sb = new StringBuilder(cleaned.length());
        for (char c : cleaned.toCharArray()) {
            if (c >= 32 && c <= 255) {
                sb.append(c);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }
}
