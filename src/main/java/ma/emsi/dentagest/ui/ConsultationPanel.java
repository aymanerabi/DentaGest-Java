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
 * Écran dédié aux Chirurgiens-Dentistes pour la saisie des consultations cliniques,
 * l'ajout des actes dentaires réalisés (avec numérotation FDI) et l'exportation PDF
 * d'ordonnances médicales et de certificats médicaux via {@link SwingWorker}.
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

    // Liste des consultations
    private final DefaultTableModel modelConsultations = new DefaultTableModel(
            new String[]{"ID", "Date", "Patient", "Dentiste", "Motif", "Diagnostic", "Total Actes (MAD)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableConsultations = new JTable(modelConsultations);

    // Table des actes réalisés de la consultation courante
    private final DefaultTableModel modelActes = new DefaultTableModel(
            new String[]{"Code Acte", "Libellé de l'Acte", "Dent (FDI)", "Qté", "Prix Unitaire", "Sous-Total (MAD)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableActes = new JTable(modelActes);

    // Formulaire Consultation
    private final JComboBox<Patient> cbPatient = new JComboBox<>();
    private final JComboBox<Dentiste> cbDentiste = new JComboBox<>();
    private final JComboBox<RendezVous> cbRendezVous = new JComboBox<>();
    private final JTextField txtMotif = new JTextField();
    private final JTextArea txtDiagnostic = new JTextArea(2, 20);
    private final JTextArea txtObservations = new JTextArea(2, 20);

    // Ajout d'acte dentaire
    private final JComboBox<Acte> cbCatalogueActe = new JComboBox<>();
    private final JSpinner spNumeroDent = new JSpinner(new SpinnerNumberModel(11, 0, 48, 1));
    private final JSpinner spQuantite = new JSpinner(new SpinnerNumberModel(1, 1, 10, 1));
    private final JTextField txtPrixApplique = new JTextField("200.00", 8);

    // Exportation PDF (Ordonnance / Certificat)
    private final JTextArea txtPrescriptionOrdonnance = new JTextArea(4, 24);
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

        setLayout(new BorderLayout(12, 12));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        initialiserInterface();
        rechargerDonnees();
    }

    private void initialiserInterface() {
        // Partie gauche : Historique des consultations + Actes réalisés
        JPanel leftPanel = new JPanel(new GridLayout(2, 1, 10, 10));
        leftPanel.setOpaque(false);

        UITheme.styliserTable(tableConsultations);
        tableConsultations.getColumnModel().getColumn(0).setMaxWidth(45);
        JPanel consultTableWrapper = new JPanel(new BorderLayout(4, 4));
        consultTableWrapper.setBackground(Color.WHITE);
        consultTableWrapper.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                " Historique des Consultations Cliniques "
        ));
        consultTableWrapper.add(new JScrollPane(tableConsultations), BorderLayout.CENTER);

        UITheme.styliserTable(tableActes);
        JPanel actesTableWrapper = new JPanel(new BorderLayout(4, 4));
        actesTableWrapper.setBackground(Color.WHITE);
        actesTableWrapper.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                " Actes Dentaires Réalisés durant la Consultation "
        ));
        actesTableWrapper.add(new JScrollPane(tableActes), BorderLayout.CENTER);

        leftPanel.add(consultTableWrapper);
        leftPanel.add(actesTableWrapper);

        // Partie droite : Onglets (1. Saisie Clinique & Actes | 2. Ordonnance & Certificat PDF)
        JTabbedPane rightTabs = new JTabbedPane();
        rightTabs.setFont(UITheme.FONT_BOLD);
        rightTabs.addTab("1. Saisie Consultation & Actes", construireOngletSaisieClinique());
        rightTabs.addTab("2. Ordonnance & Certificat (Export PDF)", construireOngletDocumentsPdf());

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, rightTabs);
        split.setResizeWeight(0.56);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        // Événements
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
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        txtMotif.setBorder(UITheme.bordureChampNormal());

        int r = 0;
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Patient :"), cbPatient);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Dentiste :"), cbDentiste);
        ajouterLigne(form, gbc, r++, new JLabel("Rendez-vous associé :"), cbRendezVous);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Motif de visite :"), txtMotif);
        ajouterLigne(form, gbc, r++, UITheme.creerLabelObligatoire("Diagnostic clinique :"), new JScrollPane(txtDiagnostic));
        ajouterLigne(form, gbc, r++, new JLabel("Observations / Plan :"), new JScrollPane(txtObservations));

        // Sous-panneau d'ajout d'actes dentaires
        JPanel acteBox = new JPanel(new GridBagLayout());
        acteBox.setBackground(new Color(245, 250, 252));
        acteBox.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                " Ajouter un Acte Dentaire Réalisé "
        ));
        GridBagConstraints ga = new GridBagConstraints();
        ga.insets = new Insets(4, 4, 4, 4);
        ga.fill = GridBagConstraints.HORIZONTAL;
        ga.weightx = 1.0;

        ajouterLigne(acteBox, ga, 0, new JLabel("Acte du Catalogue :"), cbCatalogueActe);
        ajouterLigne(acteBox, ga, 1, new JLabel("N° Dent FDI (0=Global, 11-48) :"), spNumeroDent);
        ajouterLigne(acteBox, ga, 2, new JLabel("Quantité :"), spQuantite);
        ajouterLigne(acteBox, ga, 3, new JLabel("Prix appliqué (MAD) :"), txtPrixApplique);

        JButton btnAjouterActe = UITheme.creerBouton("+ Ajouter l'Acte à la Consultation", UITheme.ACCENT);
        btnAjouterActe.addActionListener(e -> ajouterActeDansListeCourante());
        ga.gridx = 0;
        ga.gridy = 4;
        ga.gridwidth = 2;
        acteBox.add(btnAjouterActe, ga);

        gbc.gridx = 0;
        gbc.gridy = r;
        gbc.gridwidth = 2;
        form.add(acteBox, gbc);

        panel.add(new JScrollPane(form), BorderLayout.CENTER);

        JPanel bottomBtns = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
        bottomBtns.setBackground(Color.WHITE);
        JButton btnNouvelle = UITheme.creerBouton("Nouvelle Consultation", UITheme.PRIMARY);
        JButton btnEnregistrer = UITheme.creerBouton("Enregistrer la Consultation", UITheme.SUCCESS);

        btnNouvelle.addActionListener(e -> preparerNouvelleConsultation());
        btnEnregistrer.addActionListener(e -> enregistrerConsultation());

        bottomBtns.add(btnNouvelle);
        bottomBtns.add(btnEnregistrer);
        panel.add(bottomBtns, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel construireOngletDocumentsPdf() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // 1. Bloc Ordonnance Médicale
        JPanel ordPanel = new JPanel(new BorderLayout(8, 8));
        ordPanel.setBackground(Color.WHITE);
        ordPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.PRIMARY),
                " Prescription & Exportation d'Ordonnance Médicale (PDFBox) "
        ));

        txtPrescriptionOrdonnance.setText(
                "1. Amoxicilline 1g : 1 comprimé matin et soir pendant 6 jours.\n"
                        + "2. Paracétamol 1000 mg : 1 comprimé toutes les 6h en cas de douleur.\n"
                        + "3. Bain de bouche Chlorhexidine 0,12% : 2 fois/jour après les repas pendant 7 jours."
        );
        ordPanel.add(new JScrollPane(txtPrescriptionOrdonnance), BorderLayout.CENTER);

        JButton btnExporterOrdonnance = UITheme.creerBouton("Générer l'Ordonnance en PDF", UITheme.PRIMARY);
        btnExporterOrdonnance.addActionListener(e -> exporterOrdonnancePdfAsynchrone());
        ordPanel.add(btnExporterOrdonnance, BorderLayout.SOUTH);

        // 2. Bloc Certificat Médical
        JPanel certPanel = new JPanel(new BorderLayout(8, 8));
        certPanel.setBackground(Color.WHITE);
        certPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.ACCENT),
                " Émission & Exportation de Certificat Médical de Repos (PDFBox) "
        ));

        JPanel certFields = new JPanel(new GridBagLayout());
        certFields.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        ajouterLigne(certFields, gbc, 0, UITheme.creerLabelObligatoire("Jours de repos prescrits :"), spJoursRepos);
        ajouterLigne(certFields, gbc, 1, UITheme.creerLabelObligatoire("Motif / Justification :"), txtMotifCertificat);

        certPanel.add(certFields, BorderLayout.CENTER);

        JButton btnExporterCertificat = UITheme.creerBouton("Générer le Certificat Médical en PDF", UITheme.ACCENT);
        btnExporterCertificat.addActionListener(e -> exporterCertificatPdfAsynchrone());
        certPanel.add(btnExporterCertificat, BorderLayout.SOUTH);

        panel.add(ordPanel);
        panel.add(certPanel);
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
                    "Consultation enregistrée avec succès (Montant total des actes : "
                            + enregistree.calculerMontantTotal() + " MAD).",
                    "Consultation enregistrée", JOptionPane.INFORMATION_MESSAGE);
            rechargerDonnees();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Champs obligatoires manquants", JOptionPane.WARNING_MESSAGE);
        }
    }

    /**
     * Génère le fichier PDF de l'ordonnance dans un thread d'arrière-plan {@link SwingWorker}.
     */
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
            statusLogger.accept("Génération asynchrone de l'ordonnance PDF via SwingWorker...");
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
                            "Ordonnance médicale exportée avec succès en PDF :\n" + f.getAbsolutePath(),
                            "Exportation PDF réussie", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ConsultationPanel.this,
                            "Erreur lors de la génération de l'ordonnance PDF : " + cause.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    /**
     * Génère le fichier PDF du certificat médical dans un thread d'arrière-plan {@link SwingWorker}.
     */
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
            statusLogger.accept("Génération asynchrone du certificat médical PDF via SwingWorker...");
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
                            "Certificat médical exporté avec succès en PDF :\n" + f.getAbsolutePath(),
                            "Exportation PDF réussie", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ConsultationPanel.this,
                            "Erreur lors de la génération du certificat PDF : " + cause.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }
}
