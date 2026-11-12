package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.AgendaService;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.service.ConsultationService;
import ma.emsi.dentagest.service.PatientService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Écran des consultations cliniques, actes dentaires (numérotation FDI) et export PDF
 * d'ordonnances et certificats médicaux via {@link SwingWorker}.
 */
public class ConsultationPanel extends JPanel {

    private static final DateTimeFormatter FORMAT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ConsultationService consultationService = new ConsultationService();
    private final PatientService patientService = new PatientService();
    private final AgendaService agendaService = new AgendaService();
    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private final DefaultTableModel modelConsultations = new DefaultTableModel(
            new String[]{"ID", "Date", "Patient", "Praticien", "Motif", "Diagnostic", "Montant actes"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableConsultations = new JTable(modelConsultations);

    private final DefaultTableModel modelActes = new DefaultTableModel(
            new String[]{"Code", "Acte dentaire", "Dent (FDI)", "Qté", "Prix unitaire", "Sous-total"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableActes = new JTable(modelActes);

    private final JComboBox<Patient> cbPatient = new JComboBox<>();
    private final JComboBox<Dentiste> cbDentiste = new JComboBox<>();
    private final JComboBox<RendezVous> cbRendezVous = new JComboBox<>();
    private final JTextField txtMotif = new JTextField();
    private final JTextArea txtDiagnostic = new JTextArea(2, 20);
    private final JTextArea txtObservations = new JTextArea(2, 20);

    private final JComboBox<Acte> cbCatalogueActe = new JComboBox<>();
    private final JSpinner spNumeroDent = new JSpinner(new SpinnerNumberModel(11, 0, 48, 1));
    private final JSpinner spQuantite = new JSpinner(new SpinnerNumberModel(1, 1, 10, 1));
    private final JTextField txtPrixApplique = new JTextField("200.00", 8);

    private final JTextArea txtPrescriptionOrdonnance = new JTextArea(5, 24);
    private final JSpinner spJoursRepos = new JSpinner(new SpinnerNumberModel(2, 1, 30, 1));
    private final JTextField txtMotifCertificat = new JTextField("Soins chirurgicaux bucco-dentaires nécessitant un repos médical.");

    private List<Consultation> cacheConsultations = new ArrayList<>();
    private final List<ActeRealise> actesEnCoursDeSaisie = new ArrayList<>();
    private Consultation consultationSelectionnee = null;

    public ConsultationPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                             Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;

        setLayout(new BorderLayout(14, 14));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        initialiserInterface();
        rechargerDonnees();
    }

    private void initialiserInterface() {
        JPanel leftPanel = new JPanel(new GridLayout(2, 1, 14, 14));
        leftPanel.setOpaque(false);

        UITheme.styliserTable(tableConsultations);
        tableConsultations.getColumnModel().getColumn(0).setMaxWidth(45);
        JScrollPane scrollConsults = new JScrollPane(tableConsultations);
        scrollConsults.setBorder(null);

        JPanel consultCard = UITheme.creerCarteSection(
                "Historique des consultations",
                "Sélectionnez une visite pour afficher ses actes ou émettre un document PDF",
                scrollConsults,
                null
        );

        UITheme.styliserTable(tableActes);
        JScrollPane scrollActes = new JScrollPane(tableActes);
        scrollActes.setBorder(null);

        JPanel actesCard = UITheme.creerCarteSection(
                "Actes dentaires réalisés",
                "Prestations associées à la consultation sélectionnée",
                scrollActes,
                null
        );

        leftPanel.add(consultCard);
        leftPanel.add(actesCard);

        JTabbedPane rightTabs = new JTabbedPane();
        rightTabs.setFont(UITheme.FONT_BOLD);
        rightTabs.addTab("Saisie clinique & Actes", construireOngletSaisieClinique());
        rightTabs.addTab("Ordonnance & Certificat PDF", construireOngletDocumentsPdf());

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, rightTabs);
        split.setResizeWeight(0.56);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        cbCatalogueActe.addActionListener(e -> {
            Acte acte = (Acte) cbCatalogueActe.getSelectedItem();
            if (acte != null && acte.getTarifBase() != null) {
                txtPrixApplique.setText(acte.getTarifBase().toString());
            }
        });

        tableConsultations.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tableConsultations.getSelectedRow() >= 0) {
                Integer id = (Integer) modelConsultations.getValueAt(tableConsultations.getSelectedRow(), 0);
                cacheConsultations.stream()
                        .filter(c -> c.getId().equals(id))
                        .findFirst()
                        .ifPresent(this::afficherDetailsConsultation);
            }
        });
    }

    private JPanel construireOngletSaisieClinique() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        txtMotif.setBorder(UITheme.bordureChampNormal());

        int r = 0;
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Patient"), cbPatient);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Dentiste"), cbDentiste);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelChamp("Rendez-vous lié"), cbRendezVous);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Motif"), txtMotif);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Diagnostic"), new JScrollPane(txtDiagnostic));
        ajouterLigne(form, gbc, r++, UITheme.creerLabelChamp("Observations"), new JScrollPane(txtObservations));

        JPanel acteFields = new JPanel(new GridBagLayout());
        acteFields.setBackground(Color.WHITE);
        acteFields.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints ga = new GridBagConstraints();
        ga.insets = new Insets(4, 4, 4, 4);
        ga.fill = GridBagConstraints.HORIZONTAL;
        ga.weightx = 1.0;

        ajouterLigne(acteFields, ga, 0, UITheme.creerLabelChamp("Acte du catalogue"), cbCatalogueActe);
        ajouterLigne(acteFields, ga, 1, UITheme.creerLabelChamp("Dent FDI (0=Global)"), spNumeroDent);
        ajouterLigne(acteFields, ga, 2, UITheme.creerLabelChamp("Quantité"), spQuantite);
        ajouterLigne(acteFields, ga, 3, UITheme.creerLabelChamp("Tarif appliqué (MAD)"), txtPrixApplique);

        JPanel acteFooter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        JButton btnAjouterActe = UITheme.creerBoutonAvecIcone("Ajouter l'acte", VectorIcons.Type.PLUS, UITheme.TEXT_MUTED);
        btnAjouterActe.addActionListener(e -> ajouterActeDansListeCourante());
        acteFooter.add(btnAjouterActe);

        JPanel acteCard = UITheme.creerCarteSection(
                "Ajout d'un acte dentaire",
                "Sélectionnez l'acte réalisé et le numéro de dent FDI (11 à 48)",
                acteFields,
                acteFooter
        );

        gbc.gridx = 0;
        gbc.gridy = r;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(12, 0, 4, 0);
        form.add(acteCard, gbc);

        JPanel bottomBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton btnNouvelle = UITheme.creerBouton("Nouvelle saisie", UITheme.TEXT_MUTED);
        JButton btnEnregistrer = UITheme.creerBoutonAvecIcone("Enregistrer la consultation", VectorIcons.Type.CHECK, UITheme.PRIMARY);

        btnNouvelle.addActionListener(e -> preparerNouvelleConsultation());
        btnEnregistrer.addActionListener(e -> enregistrerConsultation());

        bottomBtns.add(btnNouvelle);
        bottomBtns.add(btnEnregistrer);

        JScrollPane scrollForm = new JScrollPane(form);
        scrollForm.setBorder(null);

        return UITheme.creerCarteSection(
                "Dossier de consultation clinique",
                "Enregistrement du diagnostic et des soins réalisés",
                scrollForm,
                bottomBtns
        );
    }

    private JPanel construireOngletDocumentsPdf() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 14, 14));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        txtPrescriptionOrdonnance.setText(
                "1. Amoxicilline 1g : 1 comprimé matin et soir pendant 6 jours.\n"
                        + "2. Paracétamol 1000 mg : 1 comprimé toutes les 6h en cas de douleur.\n"
                        + "3. Bain de bouche Chlorhexidine 0,12% : 2 fois/jour après les repas pendant 7 jours."
        );
        txtPrescriptionOrdonnance.setFont(UITheme.FONT_REGULAR);

        JPanel ordBody = new JPanel(new BorderLayout());
        ordBody.setBackground(Color.WHITE);
        ordBody.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        ordBody.add(new JScrollPane(txtPrescriptionOrdonnance), BorderLayout.CENTER);

        JPanel ordFooter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        JButton btnExporterOrdonnance = UITheme.creerBoutonAvecIcone(
                "Exporter l'ordonnance en PDF", VectorIcons.Type.PDF, UITheme.PRIMARY);
        btnExporterOrdonnance.addActionListener(e -> exporterOrdonnancePdfAsynchrone());
        ordFooter.add(btnExporterOrdonnance);

        JPanel ordCard = UITheme.creerCarteSection(
                "Ordonnance médicale",
                "Rédigez les prescriptions médicamenteuses et générez le document PDF officiel",
                ordBody,
                ordFooter
        );

        JPanel certFields = new JPanel(new GridBagLayout());
        certFields.setBackground(Color.WHITE);
        certFields.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        ajouterLigne(certFields, gbc, 0, UITheme.creerLabelObligatoire("Jours de repos"), spJoursRepos);
        ajouterLigne(certFields, gbc, 1, UITheme.creerLabelObligatoire("Motif médical"), txtMotifCertificat);

        JPanel certFooter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        JButton btnExporterCertificat = UITheme.creerBoutonAvecIcone(
                "Exporter le certificat en PDF", VectorIcons.Type.PDF, UITheme.PRIMARY);
        btnExporterCertificat.addActionListener(e -> exporterCertificatPdfAsynchrone());
        certFooter.add(btnExporterCertificat);

        JPanel certCard = UITheme.creerCarteSection(
                "Certificat médical de repos",
                "Génération d'un certificat d'arrêt de travail signé par le praticien",
                certFields,
                certFooter
        );

        panel.add(ordCard);
        panel.add(certCard);
        return panel;
    }

    private void ajouterLigne(JPanel p, GridBagConstraints gbc, int row, JComponent lbl, JComponent comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.weightx = 0.36;
        p.add(lbl, gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.64;
        p.add(comp, gbc);
    }

    public final void rechargerDonnees() {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private List<Patient> patients;
            private List<Dentiste> dentistes;
            private List<RendezVous> rdvs;
            private List<Acte> actes;

            @Override
            protected Void doInBackground() {
                patients = patientService.listerTousLesPatients();
                dentistes = authService.listerDentistes();
                rdvs = agendaService.listerTousLesRendezVous();
                actes = consultationService.listerCatalogueActes();
                cacheConsultations = consultationService.listerToutesLesConsultations();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    cbPatient.removeAllItems();
                    patients.forEach(cbPatient::addItem);

                    cbDentiste.removeAllItems();
                    dentistes.forEach(cbDentiste::addItem);
                    if (utilisateurConnecte instanceof Dentiste d) {
                        cbDentiste.setSelectedItem(d);
                    }

                    cbRendezVous.removeAllItems();
                    cbRendezVous.addItem(null);
                    rdvs.stream()
                            .filter(r -> r.getStatut() != StatutRendezVous.ANNULE)
                            .forEach(cbRendezVous::addItem);

                    cbCatalogueActe.removeAllItems();
                    actes.forEach(cbCatalogueActe::addItem);

                    rafraichirTableConsultations();
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void rafraichirTableConsultations() {
        modelConsultations.setRowCount(0);
        for (Consultation c : cacheConsultations) {
            modelConsultations.addRow(new Object[]{
                    c.getId(),
                    c.getDateConsultation() != null ? c.getDateConsultation().format(FORMAT_DT) : "",
                    c.getPatient() != null ? c.getPatient().getNomComplet() : "Patient #" + c.getPatientId(),
                    c.getDentiste() != null ? "Dr. " + c.getDentiste().getNomComplet() : "Dentiste #" + c.getDentisteId(),
                    c.getMotif(),
                    c.getDiagnostic(),
                    c.calculerMontantTotal() + " MAD"
            });
        }
        if (!cacheConsultations.isEmpty() && consultationSelectionnee == null) {
            tableConsultations.setRowSelectionInterval(0, 0);
        }
    }

    private void afficherDetailsConsultation(Consultation c) {
        this.consultationSelectionnee = c;
        if (c.getPatient() != null) cbPatient.setSelectedItem(c.getPatient());
        if (c.getDentiste() != null) cbDentiste.setSelectedItem(c.getDentiste());
        txtMotif.setText(c.getMotif());
        txtDiagnostic.setText(c.getDiagnostic());
        txtObservations.setText(c.getObservations() != null ? c.getObservations() : "");

        actesEnCoursDeSaisie.clear();
        actesEnCoursDeSaisie.addAll(c.getActesRealises());
        rafraichirTableActes();
    }

    private void preparerNouvelleConsultation() {
        consultationSelectionnee = null;
        tableConsultations.clearSelection();
        txtMotif.setText("");
        txtDiagnostic.setText("");
        txtObservations.setText("");
        actesEnCoursDeSaisie.clear();
        rafraichirTableActes();
    }

    private void ajouterActeDansListeCourante() {
        Acte acte = (Acte) cbCatalogueActe.getSelectedItem();
        if (acte == null) return;

        BigDecimal prix;
        try {
            prix = new BigDecimal(txtPrixApplique.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Le prix appliqué est invalide.", "Erreur", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ActeRealise ar = new ActeRealise(
                null,
                consultationSelectionnee != null ? consultationSelectionnee.getId() : null,
                acte.getId(),
                (Integer) spNumeroDent.getValue(),
                (Integer) spQuantite.getValue(),
                prix,
                acte.getLibelle()
        );
        ar.setActe(acte);

        if (consultationSelectionnee != null && consultationSelectionnee.getId() != null) {
            try {
                consultationService.ajouterActeAConsultation(ar);
                consultationSelectionnee.ajouterActeRealise(ar);
            } catch (ValidationException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        actesEnCoursDeSaisie.add(ar);
        rafraichirTableActes();
        rafraichirTableConsultations();
    }

    private void rafraichirTableActes() {
        modelActes.setRowCount(0);
        for (ActeRealise ar : actesEnCoursDeSaisie) {
            String code = ar.getActe() != null ? ar.getActe().getCode() : "ACT";
            String lib = ar.getActe() != null ? ar.getActe().getLibelle() : "Acte #" + ar.getActeId();
            modelActes.addRow(new Object[]{
                    code,
                    lib,
                    ar.getNumeroDent() > 0 ? "Dent " + ar.getNumeroDent() : "Global",
                    ar.getQuantite(),
                    ar.getPrixApplique() + " MAD",
                    ar.getSousTotal() + " MAD"
            });
        }
    }

    private void enregistrerConsultation() {
        Patient patient = (Patient) cbPatient.getSelectedItem();
        Dentiste dentiste = (Dentiste) cbDentiste.getSelectedItem();
        RendezVous rdv = (RendezVous) cbRendezVous.getSelectedItem();

        Consultation nouvelle = new Consultation(
                null,
                rdv != null ? rdv.getId() : null,
                patient != null ? patient.getId() : null,
                dentiste != null ? dentiste.getId() : null,
                LocalDateTime.now(),
                txtMotif.getText().trim(),
                txtDiagnostic.getText().trim(),
                txtObservations.getText().trim()
        );
        nouvelle.setPatient(patient);
        nouvelle.setDentiste(dentiste);
        nouvelle.setActesRealises(new ArrayList<>(actesEnCoursDeSaisie));

        try {
            Consultation enregistree = consultationService.enregistrerConsultation(nouvelle);
            this.consultationSelectionnee = enregistree;
            JOptionPane.showMessageDialog(this,
                    "Consultation enregistrée (Total des actes : "
                            + enregistree.calculerMontantTotal() + " MAD).",
                    "Consultation enregistrée", JOptionPane.INFORMATION_MESSAGE);
            rechargerDonnees();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Champs obligatoires manquants", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void exporterOrdonnancePdfAsynchrone() {
        Patient patient = consultationSelectionnee != null && consultationSelectionnee.getPatient() != null
                ? consultationSelectionnee.getPatient() : (Patient) cbPatient.getSelectedItem();
        Dentiste dentiste = consultationSelectionnee != null && consultationSelectionnee.getDentiste() != null
                ? consultationSelectionnee.getDentiste() : (Dentiste) cbDentiste.getSelectedItem();
        Integer consultId = consultationSelectionnee != null ? consultationSelectionnee.getId() : 1;

        if (patient == null || dentiste == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un patient et un dentiste.",
                    "Information manquante", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String nomFichier = "exports/Ordonnance_" + patient.getNumeroDossier() + "_" + System.currentTimeMillis() % 10000 + ".pdf";
        File destination = new File(nomFichier);

        Ordonnance ord = new Ordonnance(
                null, consultId, patient.getId(), dentiste.getId(),
                LocalDate.now(), txtPrescriptionOrdonnance.getText().trim(), destination.getPath()
        );
        ord.setPatient(patient);
        ord.setDentiste(dentiste);

        if (statusLogger != null) {
            statusLogger.accept("Génération de l'ordonnance PDF en arrière-plan...");
        }

        SwingWorker<File, Void> worker = new SwingWorker<>() {
            @Override
            protected File doInBackground() throws Exception {
                consultationService.genererEtEnregistrerOrdonnance(ord, destination);
                return destination;
            }

            @Override
            protected void done() {
                try {
                    File f = get();
                    if (statusLogger != null) {
                        statusLogger.accept("Ordonnance PDF générée : " + f.getAbsolutePath());
                    }
                    JOptionPane.showMessageDialog(ConsultationPanel.this,
                            "Ordonnance exportée en PDF :\n" + f.getAbsolutePath(),
                            "Exportation PDF réussie", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ConsultationPanel.this,
                            "Erreur lors de la génération PDF : " + cause.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void exporterCertificatPdfAsynchrone() {
        Patient patient = consultationSelectionnee != null && consultationSelectionnee.getPatient() != null
                ? consultationSelectionnee.getPatient() : (Patient) cbPatient.getSelectedItem();
        Dentiste dentiste = consultationSelectionnee != null && consultationSelectionnee.getDentiste() != null
                ? consultationSelectionnee.getDentiste() : (Dentiste) cbDentiste.getSelectedItem();
        Integer consultId = consultationSelectionnee != null ? consultationSelectionnee.getId() : 1;

        if (patient == null || dentiste == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un patient et un dentiste.",
                    "Information manquante", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String nomFichier = "exports/Certificat_" + patient.getNumeroDossier() + "_" + System.currentTimeMillis() % 10000 + ".pdf";
        File destination = new File(nomFichier);

        Certificat cert = new Certificat(
                null, consultId, patient.getId(), dentiste.getId(),
                LocalDate.now(), (Integer) spJoursRepos.getValue(),
                txtMotifCertificat.getText().trim(), destination.getPath()
        );
        cert.setPatient(patient);
        cert.setDentiste(dentiste);

        if (statusLogger != null) {
            statusLogger.accept("Génération du certificat médical PDF en arrière-plan...");
        }

        SwingWorker<File, Void> worker = new SwingWorker<>() {
            @Override
            protected File doInBackground() throws Exception {
                consultationService.genererEtEnregistrerCertificat(cert, destination);
                return destination;
            }

            @Override
            protected void done() {
                try {
                    File f = get();
                    if (statusLogger != null) {
                        statusLogger.accept("Certificat médical PDF généré : " + f.getAbsolutePath());
                    }
                    JOptionPane.showMessageDialog(ConsultationPanel.this,
                            "Certificat médical exporté en PDF :\n" + f.getAbsolutePath(),
                            "Exportation PDF réussie", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ConsultationPanel.this,
                            "Erreur lors de la génération PDF : " + cause.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }
}
