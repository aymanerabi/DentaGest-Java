package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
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
 * Écran de gestion des dossiers patients (CRUD, recherche, filtrage {@link Predicate}, tri {@link Comparator}).
 * Présentation sobre par cartes sans bordures héritées.
 */
public class PatientPanel extends JPanel {

    private final PatientService patientService = new PatientService();
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private List<Patient> cachePatients = new ArrayList<>();
    private Integer patientSelectionneId = null;

    private final RoundedTextField txtRecherche = new RoundedTextField(26);
    private final JComboBox<String> cbFiltreAssurance = new JComboBox<>(
            new String[]{"Toutes", "CNOPS", "CNSS", "AXA Assurance", "RMA Watanya", "Sanlam", "Aucune"});
    private final JComboBox<String> cbFiltreGroupeSanguin = new JComboBox<>(
            new String[]{"Tous", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"});
    private final JComboBox<String> cbTri = new JComboBox<>(new String[]{
            "Nom (A -> Z)",
            "Nom (Z -> A)",
            "Numéro de dossier",
            "Âge (Croissant)",
            "Âge (Décroissant)"
    });

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"ID", "N° Dossier", "Patient", "CIN", "Naissance (Âge)", "Sexe", "Téléphone", "Sang", "Assurance", "Allergies"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePatients = new JTable(tableModel);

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
        setLayout(new BorderLayout(14, 14));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        initialiserInterface();
        chargerPatientsAsynchrone();
    }

    private void initialiserInterface() {
        // Barre de recherche et de filtrage sobre
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        filterBar.setBackground(Color.WHITE);
        filterBar.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1));

        txtRecherche.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nom, CIN, dossier, téléphone");
        txtRecherche.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Type.SEARCH, 14, UITheme.TEXT_MUTED));
        txtRecherche.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        filterBar.add(txtRecherche);

        filterBar.add(UITheme.creerLabelChamp("Assurance"));
        filterBar.add(cbFiltreAssurance);

        filterBar.add(UITheme.creerLabelChamp("Groupe sanguin"));
        filterBar.add(cbFiltreGroupeSanguin);

        filterBar.add(UITheme.creerLabelChamp("Tri"));
        filterBar.add(cbTri);

        JButton btnReinitialiser = UITheme.creerBouton("Réinitialiser", UITheme.TEXT_MUTED);
        filterBar.add(btnReinitialiser);

        add(filterBar, BorderLayout.NORTH);

        // Carte de gauche : Tableau des patients
        UITheme.styliserTable(tablePatients);
        configurerColonnesTable();
        JScrollPane scrollTable = new JScrollPane(tablePatients);
        scrollTable.setBorder(null);

        JPanel tableCard = UITheme.creerCarteSection(
                "Répertoire des dossiers patients",
                null,
                scrollTable,
                null
        );

        // Carte de droite : Formulaire patient
        JPanel formCard = construireFormulairePatient();

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tableCard, formCard);
        splitPane.setResizeWeight(0.65);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);
        add(splitPane, BorderLayout.CENTER);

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

    /**
     * Masque les colonnes secondaires (ID, Naissance, Sexe, Sang) déjà visibles dans la fiche détaillée
     * et répartit la largeur sur les colonnes à forte valeur. Les données restent dans le modèle.
     */
    private void configurerColonnesTable() {
        for (String nom : new String[]{"ID", "Naissance (Âge)", "Sexe", "Sang"}) {
            tablePatients.removeColumn(tablePatients.getColumn(nom));
        }
        tablePatients.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] largeurs = {110, 190, 90, 110, 120, 150};
        for (int i = 0; i < largeurs.length; i++) {
            var col = tablePatients.getColumnModel().getColumn(i);
            col.setPreferredWidth(largeurs[i]);
            col.setMinWidth(largeurs[i] - 20);
        }
    }

    private JPanel construireFormulairePatient() {
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Color.WHITE);
        fields.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        txtDossier.setEditable(false);
        txtDossier.setBackground(UITheme.SUBTLE_BG);
        txtDossier.setText("Attribution automatique");

        reinitialiserBorduresChamps();

        int row = 0;
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelChamp("N° Dossier"), txtDossier);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Nom"), txtNom);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Prénom"), txtPrenom);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("CIN"), txtCin);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Naissance (AAAA-MM-JJ)"), txtDateNaissance);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Sexe"), cbSexe);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelObligatoire("Téléphone"), txtTelephone);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelChamp("Email"), txtEmail);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelChamp("Adresse"), txtAdresse);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelChamp("Groupe sanguin"), cbGroupeSanguin);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelChamp("Assurance"), cbAssurance);
        ajouterChamp(fields, gbc, row++, UITheme.creerLabelChamp("Antécédents"), new JScrollPane(txtAntecedents));
        ajouterChamp(fields, gbc, row, UITheme.creerLabelChamp("Allergies"), new JScrollPane(txtAllergies));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton btnNouveau = UITheme.creerBouton("Nouveau", UITheme.TEXT_MUTED);
        JButton btnSupprimer = UITheme.creerBoutonAvecIcone("Supprimer", VectorIcons.Type.TRASH, UITheme.DANGER);
        JButton btnEnregistrer = UITheme.creerBoutonAvecIcone("Enregistrer", VectorIcons.Type.CHECK, UITheme.PRIMARY);

        btnNouveau.addActionListener(e -> viderFormulaire());
        btnEnregistrer.addActionListener(e -> sauvegarderPatient());
        btnSupprimer.addActionListener(e -> supprimerPatientSelectionne());

        actions.add(btnNouveau);
        actions.add(btnSupprimer);
        actions.add(btnEnregistrer);

        JScrollPane scrollFields = new JScrollPane(fields);
        scrollFields.setBorder(null);

        return UITheme.creerCarteSection(
                "Fiche patient",
                null,
                scrollFields,
                actions
        );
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

        LocalDate dateNaissance;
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
                txtDossier.getText().startsWith("Attribution") ? null : txtDossier.getText().trim(),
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
                        "Le dossier patient " + p.getNumeroDossier() + " a été créé.",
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
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un patient dans le tableau.",
                    "Aucune sélection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Voulez-vous supprimer définitivement ce dossier patient ?",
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
        txtDossier.setText("Attribution automatique");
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
