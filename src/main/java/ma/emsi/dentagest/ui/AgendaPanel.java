package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.RendezVousChevauchementException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.AgendaService;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.service.PatientService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Interface de planification et de suivi des rendez-vous séparée par l'agenda de chaque dentiste
 * ({@code Map<LocalDate, List<RendezVous>>}).
 */
public class AgendaPanel extends JPanel {

    private static final DateTimeFormatter FORMAT_DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AgendaService agendaService = new AgendaService();
    private final PatientService patientService = new PatientService();
    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private final JComboBox<Dentiste> cbDentisteAgenda = new JComboBox<>();
    private final JCheckBox chkUniquementAujourdhui = new JCheckBox("Rendez-vous du jour uniquement (" + LocalDate.now() + ")", true);
    private final JComboBox<String> cbFiltreStatut = new JComboBox<>(
            new String[]{"Tous les statuts", "PLANIFIE", "CONFIRME", "EN_COURS", "TERMINE", "ANNULE"});
    private final JLabel lblAlerteRdv = new JLabel("Vérification de l'agenda du jour...");

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"ID", "Date", "Créneau", "Durée", "Patient", "Praticien", "Motif", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableRdv = new JTable(tableModel);

    private Integer rdvSelectionneId = null;
    private final JComboBox<Patient> cbPatientForm = new JComboBox<>();
    private final JComboBox<Dentiste> cbDentisteForm = new JComboBox<>();
    private final JTextField txtDateRdv = new JTextField(LocalDate.now().toString());
    private final JTextField txtHeureRdv = new JTextField("10:00");
    private final JSpinner spDuree = new JSpinner(new SpinnerNumberModel(30, 15, 180, 15));
    private final JTextField txtMotif = new JTextField();
    private final JComboBox<StatutRendezVous> cbStatutForm = new JComboBox<>(StatutRendezVous.values());
    private final JTextArea txtNotes = new JTextArea(3, 18);

    private List<RendezVous> rdvsAffiches = new ArrayList<>();

    public AgendaPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                       Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;

        setLayout(new BorderLayout(14, 14));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        initialiserComposants();
        rechargerReferentielsEtAgenda();
        demarrerEcouteurNotificationsRdv();
    }

    private void initialiserComposants() {
        JPanel northContainer = new JPanel(new BorderLayout(0, 10));
        northContainer.setOpaque(false);

        // Bannière sobre d'information sur les prochains rendez-vous
        JPanel alertBanner = new JPanel(new BorderLayout(12, 0));
        alertBanner.setBackground(new Color(239, 246, 255));
        alertBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(191, 219, 254), 1),
                BorderFactory.createEmptyBorder(9, 14, 9, 14)
        ));
        lblAlerteRdv.setIcon(VectorIcons.of(VectorIcons.Type.BELL, 15, UITheme.PRIMARY));
        lblAlerteRdv.setIconTextGap(10);
        lblAlerteRdv.setFont(UITheme.FONT_BOLD);
        lblAlerteRdv.setForeground(UITheme.PRIMARY);

        JButton btnVerifierAlertes = UITheme.creerBouton("Planning du jour", UITheme.TEXT_MUTED);
        btnVerifierAlertes.addActionListener(e -> afficherPopupRendezVousImminents());
        alertBanner.add(lblAlerteRdv, BorderLayout.CENTER);
        alertBanner.add(btnVerifierAlertes, BorderLayout.EAST);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 10));
        toolbar.setBackground(Color.WHITE);
        toolbar.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1));

        toolbar.add(UITheme.creerLabelChamp("Praticien"));
        toolbar.add(cbDentisteAgenda);

        chkUniquementAujourdhui.setOpaque(false);
        chkUniquementAujourdhui.setFont(UITheme.FONT_REGULAR);
        toolbar.add(chkUniquementAujourdhui);

        toolbar.add(UITheme.creerLabelChamp("Statut"));
        toolbar.add(cbFiltreStatut);

        JButton btnActualiser = UITheme.creerBoutonAvecIcone("Actualiser", VectorIcons.Type.REFRESH, UITheme.TEXT_MUTED);
        toolbar.add(btnActualiser);

        northContainer.add(alertBanner, BorderLayout.NORTH);
        northContainer.add(toolbar, BorderLayout.SOUTH);
        add(northContainer, BorderLayout.NORTH);

        UITheme.styliserTable(tableRdv);
        configurerColonnesAgenda();
        JScrollPane scrollTable = new JScrollPane(tableRdv);
        scrollTable.setBorder(null);

        JPanel tableCard = UITheme.creerCarteSection(
                "Créneaux planifiés",
                null,
                scrollTable,
                null
        );

        JPanel formPanel = construireFormulaireRdv();

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tableCard, formPanel);
        split.setResizeWeight(0.65);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        cbDentisteAgenda.addActionListener(e -> rafraichirTableAgenda());
        chkUniquementAujourdhui.addActionListener(e -> {
            appliquerColonnesAgenda();
            rafraichirTableAgenda();
        });
        cbFiltreStatut.addActionListener(e -> rafraichirTableAgenda());
        btnActualiser.addActionListener(e -> rechargerReferentielsEtAgenda());

        tableRdv.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tableRdv.getSelectedRow() >= 0) {
                Integer id = (Integer) tableModel.getValueAt(tableRdv.getSelectedRow(), 0);
                rdvsAffiches.stream()
                        .filter(r -> r.getId().equals(id))
                        .findFirst()
                        .ifPresent(this::chargerRdvDansFormulaire);
            }
        });
    }

    private final java.util.Map<String, javax.swing.table.TableColumn> colonnesAgenda = new java.util.LinkedHashMap<>();

    private void configurerColonnesAgenda() {
        var cm = tableRdv.getColumnModel();
        for (int i = 0; i < cm.getColumnCount(); i++) {
            var col = cm.getColumn(i);
            colonnesAgenda.put(String.valueOf(col.getHeaderValue()), col);
        }
        tableRdv.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        appliquerColonnesAgenda();
    }

    /** ID et Durée masqués; Date masquée si RDV du jour; Statut à largeur fixe (pastilles jamais rognées). */
    private void appliquerColonnesAgenda() {
        if (colonnesAgenda.isEmpty()) return;
        var cm = tableRdv.getColumnModel();
        while (cm.getColumnCount() > 0) {
            cm.removeColumn(cm.getColumn(0));
        }
        boolean masquerDate = chkUniquementAujourdhui.isSelected();
        String[] ordre = {"Date", "Créneau", "Patient", "Praticien", "Motif", "Statut"};
        int[] largeurs = {95, 130, 150, 120, 200, 125};
        for (int i = 0; i < ordre.length; i++) {
            if (masquerDate && "Date".equals(ordre[i])) continue;
            var col = colonnesAgenda.get(ordre[i]);
            col.setMinWidth(0);
            col.setMaxWidth(Integer.MAX_VALUE);
            col.setPreferredWidth(largeurs[i]);
            col.setMinWidth(largeurs[i] - 15);
            if ("Statut".equals(ordre[i])) {
                col.setMinWidth(125);
                col.setMaxWidth(135);
            }
            cm.addColumn(col);
        }
    }

    private JPanel construireFormulaireRdv() {
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Color.WHITE);
        fields.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        txtDateRdv.setBorder(UITheme.bordureChampNormal());
        txtHeureRdv.setBorder(UITheme.bordureChampNormal());
        txtMotif.setBorder(UITheme.bordureChampNormal());

        int r = 0;
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelObligatoire("Patient"), cbPatientForm);
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelObligatoire("Dentiste"), cbDentisteForm);
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelObligatoire("Date (AAAA-MM-JJ)"), txtDateRdv);
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelObligatoire("Heure (HH:MM)"), txtHeureRdv);
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelObligatoire("Durée (minutes)"), spDuree);
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelObligatoire("Motif"), txtMotif);
        ajouterLigne(fields, gbc, r++, UITheme.creerLabelChamp("Statut"), cbStatutForm);
        ajouterLigne(fields, gbc, r, UITheme.creerLabelChamp("Notes"), new JScrollPane(txtNotes));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton btnNouveau = UITheme.creerBouton("Nouveau", UITheme.TEXT_MUTED);
        JButton btnAnnulerRdv = UITheme.creerBouton("Annuler RDV", UITheme.DANGER);
        JButton btnPlanifier = UITheme.creerBoutonAvecIcone("Enregistrer", VectorIcons.Type.CHECK, UITheme.PRIMARY);

        btnNouveau.addActionListener(e -> reinitialiserFormulaire());
        btnPlanifier.addActionListener(e -> enregistrerRendezVous());
        btnAnnulerRdv.addActionListener(e -> annulerRendezVousSelectionne());

        btns.add(btnNouveau);
        btns.add(btnAnnulerRdv);
        btns.add(btnPlanifier);

        JScrollPane scrollFields = new JScrollPane(fields);
        scrollFields.setBorder(null);

        return UITheme.creerCarteSection(
                "Planification d'un rendez-vous",
                null,
                scrollFields,
                btns
        );
    }

    private void ajouterLigne(JPanel p, GridBagConstraints gbc, int row, JComponent lbl, JComponent comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.38;
        p.add(lbl, gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.62;
        p.add(comp, gbc);
    }

    public final void rechargerReferentielsEtAgenda() {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private List<Dentiste> dentistes;
            private List<Patient> patients;

            @Override
            protected Void doInBackground() {
                dentistes = authService.listerDentistes();
                patients = patientService.listerTousLesPatients();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    Dentiste dentisteActuel = (Dentiste) cbDentisteAgenda.getSelectedItem();
                    cbDentisteAgenda.removeAllItems();
                    cbDentisteForm.removeAllItems();
                    for (Dentiste d : dentistes) {
                        cbDentisteAgenda.addItem(d);
                        cbDentisteForm.addItem(d);
                    }
                    if (utilisateurConnecte instanceof Dentiste dConnecte) {
                        cbDentisteAgenda.setSelectedItem(dConnecte);
                        cbDentisteForm.setSelectedItem(dConnecte);
                    } else if (dentisteActuel != null) {
                        cbDentisteAgenda.setSelectedItem(dentisteActuel);
                    }

                    cbPatientForm.removeAllItems();
                    for (Patient p : patients) {
                        cbPatientForm.addItem(p);
                    }

                    rafraichirTableAgenda();
                    mettreAJourBanniereNotifications();
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void rafraichirTableAgenda() {
        Dentiste dentiste = (Dentiste) cbDentisteAgenda.getSelectedItem();
        if (dentiste == null) return;

        SwingWorker<Map<LocalDate, List<RendezVous>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Map<LocalDate, List<RendezVous>> doInBackground() {
                return agendaService.construireAgendaDentiste(dentiste.getId());
            }

            @Override
            protected void done() {
                try {
                    Map<LocalDate, List<RendezVous>> agendaMap = get();
                    rdvsAffiches = new ArrayList<>();

                    if (chkUniquementAujourdhui.isSelected()) {
                        rdvsAffiches.addAll(agendaMap.getOrDefault(LocalDate.now(), List.of()));
                    } else {
                        agendaMap.values().forEach(rdvsAffiches::addAll);
                    }

                    String statutFiltre = (String) cbFiltreStatut.getSelectedItem();
                    if (statutFiltre != null && !"Tous les statuts".equals(statutFiltre)) {
                        StatutRendezVous st = StatutRendezVous.valueOf(statutFiltre);
                        rdvsAffiches = agendaService.filtrerEtTrier(
                                rdvsAffiches,
                                AgendaService.predicatParStatut(st),
                                AgendaService.COMPARATEUR_CHRONOLOGIQUE
                        );
                    }

                    appliquerColonnesAgenda();
                    tableModel.setRowCount(0);
                    for (RendezVous r : rdvsAffiches) {
                        LocalDate date = r.getDateHeureDebut().toLocalDate();
                        String creneau = r.getDateHeureDebut().toLocalTime() + " – " + r.getDateHeureFin().toLocalTime();
                        String patientStr = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
                        String dentisteStr = r.getDentiste() != null ? "Dr. " + r.getDentiste().getNomComplet() : "Dentiste #" + r.getDentisteId();

                        tableModel.addRow(new Object[]{
                                r.getId(),
                                date,
                                creneau,
                                r.getDureeMinutes() + " min",
                                patientStr,
                                dentisteStr,
                                r.getMotif(),
                                r.getStatut().getLibelle()
                        });
                    }
                    mettreAJourBanniereNotifications();
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur chargement agenda : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    private void enregistrerRendezVous() {
        Patient patient = (Patient) cbPatientForm.getSelectedItem();
        Dentiste dentiste = (Dentiste) cbDentisteForm.getSelectedItem();

        LocalDate date;
        LocalTime heure;
        try {
            date = LocalDate.parse(txtDateRdv.getText().trim());
            heure = LocalTime.parse(txtHeureRdv.getText().trim());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Format de date (AAAA-MM-JJ) ou d'heure (HH:MM) invalide.",
                    "Format invalide", JOptionPane.WARNING_MESSAGE);
            return;
        }

        RendezVous rdv = new RendezVous(
                rdvSelectionneId,
                patient != null ? patient.getId() : null,
                dentiste != null ? dentiste.getId() : null,
                LocalDateTime.of(date, heure),
                (Integer) spDuree.getValue(),
                txtMotif.getText().trim(),
                (StatutRendezVous) cbStatutForm.getSelectedItem(),
                txtNotes.getText().trim()
        );
        rdv.setPatient(patient);
        rdv.setDentiste(dentiste);

        try {
            if (rdvSelectionneId == null) {
                agendaService.planifierRendezVous(rdv);
                JOptionPane.showMessageDialog(this,
                        "Rendez-vous planifié pour le " + rdv.getDateHeureDebut().format(FORMAT_DATE_HEURE),
                        "Rendez-vous enregistré", JOptionPane.INFORMATION_MESSAGE);
            } else {
                agendaService.modifierRendezVous(rdv);
                JOptionPane.showMessageDialog(this,
                        "Le rendez-vous a été mis à jour.",
                        "Modification enregistrée", JOptionPane.INFORMATION_MESSAGE);
            }
            reinitialiserFormulaire();
            rafraichirTableAgenda();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (RendezVousChevauchementException ex) {
            JOptionPane.showMessageDialog(this,
                    ex.getMessage(),
                    "Chevauchement d'agenda détecté", JOptionPane.ERROR_MESSAGE);
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this,
                    ex.getMessage(),
                    "Données incomplètes", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void annulerRendezVousSelectionne() {
        if (rdvSelectionneId == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un rendez-vous dans la liste.",
                    "Aucune sélection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            agendaService.changerStatut(rdvSelectionneId, StatutRendezVous.ANNULE);
            rafraichirTableAgenda();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void chargerRdvDansFormulaire(RendezVous r) {
        rdvSelectionneId = r.getId();
        if (r.getPatient() != null) cbPatientForm.setSelectedItem(r.getPatient());
        if (r.getDentiste() != null) cbDentisteForm.setSelectedItem(r.getDentiste());
        if (r.getDateHeureDebut() != null) {
            txtDateRdv.setText(r.getDateHeureDebut().toLocalDate().toString());
            txtHeureRdv.setText(r.getDateHeureDebut().toLocalTime().toString());
        }
        spDuree.setValue(r.getDureeMinutes());
        txtMotif.setText(r.getMotif());
        cbStatutForm.setSelectedItem(r.getStatut());
        txtNotes.setText(r.getNotes() != null ? r.getNotes() : "");
    }

    private void reinitialiserFormulaire() {
        rdvSelectionneId = null;
        tableRdv.clearSelection();
        txtDateRdv.setText(LocalDate.now().toString());
        txtHeureRdv.setText("10:00");
        spDuree.setValue(30);
        txtMotif.setText("");
        cbStatutForm.setSelectedItem(StatutRendezVous.PLANIFIE);
        txtNotes.setText("");
    }

    private void demarrerEcouteurNotificationsRdv() {
        Timer timerNotifications = new Timer(60_000, e -> mettreAJourBanniereNotifications());
        timerNotifications.setInitialDelay(1000);
        timerNotifications.start();
    }

    private void mettreAJourBanniereNotifications() {
        Dentiste d = (Dentiste) cbDentisteAgenda.getSelectedItem();
        Integer dId = d != null ? d.getId() : null;
        List<RendezVous> rdvsJour = agendaService.obtenirRendezVousDuJour(dId).stream()
                .filter(r -> r.getStatut() == StatutRendezVous.PLANIFIE || r.getStatut() == StatutRendezVous.CONFIRME)
                .toList();

        if (rdvsJour.isEmpty()) {
            lblAlerteRdv.setText("Aucun rendez-vous en attente aujourd'hui pour ce praticien.");
        } else {
            RendezVous prochain = rdvsJour.get(0);
            String nomPat = prochain.getPatient() != null ? prochain.getPatient().getNomComplet() : "Patient";
            lblAlerteRdv.setText(String.format(
                    "%d rendez-vous prévu(s) aujourd'hui  —  Prochain : %s à %s (%s)",
                    rdvsJour.size(),
                    nomPat,
                    prochain.getDateHeureDebut().toLocalTime(),
                    prochain.getMotif()
            ));
        }
    }

    private void afficherPopupRendezVousImminents() {
        List<RendezVous> rdvsJour = agendaService.obtenirRendezVousDuJour(null);
        StringBuilder sb = new StringBuilder("Rendez-vous programmés aujourd'hui (" + LocalDate.now() + ") :\n\n");
        for (RendezVous r : rdvsJour) {
            if (r.getStatut() == StatutRendezVous.ANNULE) continue;
            sb.append("• ")
                    .append(r.getDateHeureDebut().toLocalTime())
                    .append(" — ")
                    .append(r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient")
                    .append(" avec ")
                    .append(r.getDentiste() != null ? r.getDentiste().toString() : "Dentiste")
                    .append(" [").append(r.getStatut().getLibelle()).append("]\n");
        }
        JOptionPane.showMessageDialog(this, sb.toString(),
                "Planning du jour", JOptionPane.INFORMATION_MESSAGE);
    }
}
