package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.service.PatientService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Écran de gestion des dossiers patients (CRUD complet, recherche dynamique,
 * filtrage via {@link Predicate} et tri via {@link Comparator}).
 * Indique clairement les champs obligatoires (*) et signale visuellement les erreurs de saisie.
 */
public class PatientPanel extends JPanel {

    private final PatientService patientService = new PatientService();
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private List<Patient> cachePatients = new ArrayList<>();
    private Integer patientSelectionneId = null;

    // Contrôles de recherche, filtrage et tri
    private final JTextField txtRecherche = new JTextField(16);
    private final JComboBox<String> cbFiltreAssurance = new JComboBox<>(
            new String[]{"Toutes", "CNOPS", "CNSS", "AXA Assurance", "RMA Watanya", "Sanlam", "Aucune"});
    private final JComboBox<String> cbFiltreGroupeSanguin = new JComboBox<>(
            new String[]{"Tous", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"});
    private final JComboBox<String> cbTri = new JComboBox<>(new String[]{
            "Nom (A -> Z)",
            "Nom (Z -> A)",
            "Numéro de Dossier",
            "Âge (Croissant)",
            "Âge (Décroissant)"
    });

    // Tableau des patients
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"ID", "N° Dossier", "Nom Complet", "CIN", "Naissance (Âge)", "Sexe", "Téléphone", "Sang", "Assurance", "Allergies"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePatients = new JTable(tableModel);

    // Champs du formulaire Patient
    private final JTextField txtDossier = new JTextField();
    private final JTextField txtNom = new JTextField();
    private final JTextField txtPrenom = new JTextField();
    private final JTextField txtCin = new JTextField();
    private final JTextField txtDateNaissance = new JTextField("1995-01-15");
    private final JComboBox<String> cbSexe = new JComboBox<>(new String[]{"M", "F"});
    private final JTextField txtTelephone = new JTextField();
    private final JTextField txtEmail = new JTextField();
    private final JTextField txtAdresse = new JTextField();
    private final JComboBox<String> cbGroupeSanguin = new JComboBox<>(
            new String[]{"O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"});
    private final JComboBox<String> cbAssurance = new JComboBox<>(
            new String[]{"Aucune", "CNOPS", "CNSS", "AXA Assurance", "RMA Watanya", "Sanlam"});
    private final JTextArea txtAntecedents = new JTextArea(2, 18);
    private final JTextArea txtAllergies = new JTextArea(2, 18);

    public PatientPanel(Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;
        setLayout(new BorderLayout(12, 12));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        initialiserInterface();
        chargerPatientsAsynchrone();
    }

    private void initialiserInterface() {
        // 1. Barre de filtres et de tri en haut
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        filterBar.setBackground(Color.WHITE);
        filterBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));

        filterBar.add(new JLabel("Rechercher :"));
        txtRecherche.setBorder(UITheme.bordureChampNormal());
        filterBar.add(txtRecherche);

        filterBar.add(new JLabel("Assurance :"));
        filterBar.add(cbFiltreAssurance);

        filterBar.add(new JLabel("Groupe Sanguin :"));
        filterBar.add(cbFiltreGroupeSanguin);

        filterBar.add(new JLabel("Trier par :"));
        filterBar.add(cbTri);

        JButton btnFiltrer = UITheme.creerBouton("Appliquer", UITheme.PRIMARY);
        JButton btnReinitialiser = UITheme.creerBouton("Réinitialiser", UITheme.TEXT_MUTED);
        filterBar.add(btnFiltrer);
        filterBar.add(btnReinitialiser);

        add(filterBar, BorderLayout.NORTH);

        // 2. Tableau central des dossiers patients
        UITheme.styliserTable(tablePatients);
        tablePatients.getColumnModel().getColumn(0).setMaxWidth(45);
        JScrollPane scrollTable = new JScrollPane(tablePatients);
        scrollTable.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR));

        // 3. Formulaire latéral droit de saisie / édition
        JPanel formPanel = construireFormulairePatient();

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, scrollTable, formPanel);
        splitPane.setResizeWeight(0.64);
        splitPane.setBorder(null);
        add(splitPane, BorderLayout.CENTER);

        // Écouteurs d'événements
        btnFiltrer.addActionListener(e -> appliquerFiltresEtTri());
        txtRecherche.addActionListener(e -> appliquerFiltresEtTri());
        cbFiltreAssurance.addActionListener(e -> appliquerFiltresEtTri());
        cbFiltreGroupeSanguin.addActionListener(e -> appliquerFiltresEtTri());
        cbTri.addActionListener(e -> appliquerFiltresEtTri());

        btnReinitialiser.addActionListener(e -> {
            txtRecherche.setText("");
            cbFiltreAssurance.setSelectedIndex(0);
            cbFiltreGroupeSanguin.setSelectedIndex(0);
            cbTri.setSelectedIndex(0);
            appliquerFiltresEtTri();
        });

        tablePatients.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tablePatients.getSelectedRow() >= 0) {
                Integer id = (Integer) tableModel.getValueAt(tablePatients.getSelectedRow(), 0);
                cachePatients.stream()
                        .filter(p -> p.getId().equals(id))
                        .findFirst()
                        .ifPresent(this::remplirFormulaireDepuisPatient);
            }
        });
    }

    private JPanel construireFormulairePatient() {
        JPanel container = new JPanel(new BorderLayout(8, 8));
        container.setBackground(Color.WHITE);
        container.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblFormTitre = new JLabel("Fiche Dossier Patient (* Champs obligatoires)");
        lblFormTitre.setFont(UITheme.FONT_SUBTITLE);
        lblFormTitre.setForeground(UITheme.PRIMARY_DARK);
        container.add(lblFormTitre, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        txtDossier.setEditable(false);
        txtDossier.setBackground(new Color(240, 244, 248));
        txtDossier.setText("Auto-généré");

        reinitialiserBorduresChamps();

        int row = 0;
        ajouterChamp(fields, gbc, row++, new JLabel("N° Dossier :"), txtDossier);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Nom :"), txtNom);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Prénom :"), txtPrenom);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("N° CIN (ex: BK512340) :"), txtCin);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Date Naissance (AAAA-MM-JJ) :"), txtDateNaissance);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Sexe :"), cbSexe);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Téléphone :"), txtTelephone);
        ajouterChamp(fields, gbc, row++, new JLabel("Email :"), txtEmail);
        ajouterChamp(fields, gbc, row++, new JLabel("Adresse :"), txtAdresse);
        ajouterChamp(fields, gbc, row++, new JLabel("Groupe Sanguin :"), cbGroupeSanguin);
        ajouterChamp(fields, gbc, row++, new JLabel("Organisme d'Assurance :"), cbAssurance);
        ajouterChamp(fields, gbc, row++, new JLabel("Antécédents Médicaux :"), new JScrollPane(txtAntecedents));
        ajouterChamp(fields, gbc, row, new JLabel("Allergies Connues :"), new JScrollPane(txtAllergies));

        container.add(new JScrollPane(fields), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
        actions.setBackground(Color.WHITE);

        JButton btnNouveau = UITheme.creerBouton("Nouveau", UITheme.ACCENT);
        JButton btnEnregistrer = UITheme.creerBouton("Enregistrer", UITheme.SUCCESS);
        JButton btnSupprimer = UITheme.creerBouton("Supprimer", UITheme.DANGER);

        btnNouveau.addActionListener(e -> viderFormulaire());
        btnEnregistrer.addActionListener(e -> sauvegarderPatient());
        btnSupprimer.addActionListener(e -> supprimerPatientSelectionne());

        actions.add(btnNouveau);
        actions.add(btnEnregistrer);
        actions.add(btnSupprimer);
        container.add(actions, BorderLayout.SOUTH);

        return container;
    }

    private void ajouterChamp(JPanel panel, GridBagConstraints gbc, int row, JComponent label, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.38;
        panel.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.62;
        panel.add(field, gbc);
    }

    public final void chargerPatientsAsynchrone() {
        SwingWorker<List<Patient>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Patient> doInBackground() {
                return patientService.listerTousLesPatients();
            }

            @Override
            protected void done() {
                try {
                    cachePatients = get();
                    appliquerFiltresEtTri();
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur chargement patients : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    private void appliquerFiltresEtTri() {
        Predicate<Patient> predicatCombine = PatientService.predicatMotCle(txtRecherche.getText())
                .and(PatientService.predicatAssurance((String) cbFiltreAssurance.getSelectedItem()))
                .and(PatientService.predicatGroupeSanguin((String) cbFiltreGroupeSanguin.getSelectedItem()));

        Comparator<Patient> comparateur = switch (cbTri.getSelectedIndex()) {
            case 1 -> PatientService.COMPARATEUR_NOM_DESC;
            case 2 -> PatientService.COMPARATEUR_DOSSIER_ASC;
            case 3 -> PatientService.COMPARATEUR_AGE_ASC;
            case 4 -> PatientService.COMPARATEUR_AGE_DESC;
            default -> PatientService.COMPARATEUR_NOM_ASC;
        };

        List<Patient> resultats = patientService.filtrerEtTrier(cachePatients, predicatCombine, comparateur);
        tableModel.setRowCount(0);
        for (Patient p : resultats) {
            tableModel.addRow(new Object[]{
                    p.getId(),
                    p.getNumeroDossier(),
                    p.getNomComplet(),
                    p.getCin(),
                    (p.getDateNaissance() != null ? p.getDateNaissance() : "") + " (" + p.getAge() + " ans)",
                    p.getSexe(),
                    p.getTelephone(),
                    p.getGroupeSanguin(),
                    p.getAssurance(),
                    p.getAllergies() != null && !p.getAllergies().isBlank() ? p.getAllergies() : "Aucune"
            });
        }

        if (statusLogger != null) {
            statusLogger.accept(resultats.size() + " dossier(s) patient affiché(s).");
        }
    }

    private void sauvegarderPatient() {
        reinitialiserBorduresChamps();

        boolean erreurVisuelle = false;
        if (txtNom.getText().trim().length() < 2) {
            txtNom.setBorder(UITheme.bordureChampErreur());
            erreurVisuelle = true;
        }
        if (txtPrenom.getText().trim().length() < 2) {
            txtPrenom.setBorder(UITheme.bordureChampErreur());
            erreurVisuelle = true;
        }
        if (!txtCin.getText().trim().matches("^[A-Za-z]{1,2}[0-9]{4,8}$")) {
            txtCin.setBorder(UITheme.bordureChampErreur());
            erreurVisuelle = true;
        }
        if (!txtTelephone.getText().trim().matches("^[0-9+\\s-]{8,15}$")) {
            txtTelephone.setBorder(UITheme.bordureChampErreur());
            erreurVisuelle = true;
        }

        LocalDate dateNaissance = null;
        try {
            dateNaissance = LocalDate.parse(txtDateNaissance.getText().trim());
        } catch (DateTimeParseException ex) {
            txtDateNaissance.setBorder(UITheme.bordureChampErreur());
            JOptionPane.showMessageDialog(this,
                    "Format de date de naissance invalide. Utilisez le format AAAA-MM-JJ (ex: 1992-08-30).",
                    "Erreur de validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (erreurVisuelle) {
            JOptionPane.showMessageDialog(this,
                    "Veuillez corriger les champs obligatoires encadrés en rouge (Nom, Prénom, CIN valide, Téléphone).",
                    "Champs obligatoires invalides", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Patient p = new Patient(
                patientSelectionneId,
                "Auto-généré".equals(txtDossier.getText()) ? null : txtDossier.getText().trim(),
                txtNom.getText().trim().toUpperCase(),
                txtPrenom.getText().trim(),
                txtCin.getText().trim().toUpperCase(),
                dateNaissance,
                (String) cbSexe.getSelectedItem(),
                txtTelephone.getText().trim(),
                txtEmail.getText().trim(),
                txtAdresse.getText().trim(),
                (String) cbGroupeSanguin.getSelectedItem(),
                (String) cbAssurance.getSelectedItem(),
                txtAntecedents.getText().trim(),
                txtAllergies.getText().trim(),
                LocalDate.now()
        );

        try {
            if (patientSelectionneId == null) {
                patientService.enregistrerPatient(p);
                JOptionPane.showMessageDialog(this,
                        "Le dossier patient " + p.getNumeroDossier() + " a été créé avec succès.",
                        "Enregistrement réussi", JOptionPane.INFORMATION_MESSAGE);
            } else {
                patientService.modifierPatient(p);
                JOptionPane.showMessageDialog(this,
                        "Le dossier patient " + p.getNumeroDossier() + " a été mis à jour.",
                        "Modification réussie", JOptionPane.INFORMATION_MESSAGE);
            }
            viderFormulaire();
            chargerPatientsAsynchrone();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur de validation métier", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void supprimerPatientSelectionne() {
        if (patientSelectionneId == null) {
            JOptionPane.showMessageDialog(this, "Veuillez d'abord sélectionner un patient dans le tableau.",
                    "Aucune sélection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Êtes-vous sûr de vouloir supprimer ce dossier patient ?",
                "Confirmation de suppression", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            patientService.supprimerPatient(patientSelectionneId);
            viderFormulaire();
            chargerPatientsAsynchrone();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        }
    }

    private void remplirFormulaireDepuisPatient(Patient p) {
        reinitialiserBorduresChamps();
        patientSelectionneId = p.getId();
        txtDossier.setText(p.getNumeroDossier());
        txtNom.setText(p.getNom());
        txtPrenom.setText(p.getPrenom());
        txtCin.setText(p.getCin());
        txtDateNaissance.setText(p.getDateNaissance() != null ? p.getDateNaissance().toString() : "1990-01-01");
        cbSexe.setSelectedItem(p.getSexe());
        txtTelephone.setText(p.getTelephone());
        txtEmail.setText(p.getEmail() != null ? p.getEmail() : "");
        txtAdresse.setText(p.getAdresse() != null ? p.getAdresse() : "");
        cbGroupeSanguin.setSelectedItem(p.getGroupeSanguin());
        cbAssurance.setSelectedItem(p.getAssurance());
        txtAntecedents.setText(p.getAntecedentsMedicaux() != null ? p.getAntecedentsMedicaux() : "");
        txtAllergies.setText(p.getAllergies() != null ? p.getAllergies() : "");
    }

    private void viderFormulaire() {
        patientSelectionneId = null;
        tablePatients.clearSelection();
        txtDossier.setText("Auto-généré");
        txtNom.setText("");
        txtPrenom.setText("");
        txtCin.setText("");
        txtDateNaissance.setText("1995-01-15");
        cbSexe.setSelectedIndex(0);
        txtTelephone.setText("");
        txtEmail.setText("");
        txtAdresse.setText("");
        cbGroupeSanguin.setSelectedIndex(0);
        cbAssurance.setSelectedIndex(0);
        txtAntecedents.setText("");
        txtAllergies.setText("");
        reinitialiserBorduresChamps();
    }

    private void reinitialiserBorduresChamps() {
        txtNom.setBorder(UITheme.bordureChampNormal());
        txtPrenom.setBorder(UITheme.bordureChampNormal());
        txtCin.setBorder(UITheme.bordureChampNormal());
        txtDateNaissance.setBorder(UITheme.bordureChampNormal());
        txtTelephone.setBorder(UITheme.bordureChampNormal());
        txtEmail.setBorder(UITheme.bordureChampNormal());
        txtAdresse.setBorder(UITheme.bordureChampNormal());
    }
}
