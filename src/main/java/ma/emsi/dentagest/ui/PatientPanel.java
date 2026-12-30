package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.AgendaService;
import ma.emsi.dentagest.service.CaisseService;
import ma.emsi.dentagest.service.ConsultationService;
import ma.emsi.dentagest.service.PatientService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Écran moderne des dossiers patients :
 * - Tableau plein écran aéré sans aucune troncature de colonnes
 * - Recherche en temps réel et filtres dynamiques alimentés depuis la base SQL
 * - Tiroir latéral contextuel (Fiche patient + onglets réels RDV / Consultations / Factures)
 * - Boîte de dialogue modale 2 colonnes pour la création et la modification.
 */
public class PatientPanel extends JPanel {

    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PatientService patientService = new PatientService();
    private final AgendaService agendaService = new AgendaService();
    private final ConsultationService consultationService = new ConsultationService();
    private final CaisseService caisseService = new CaisseService();

    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;
    private final Consumer<Patient> onScheduleForPatient;
    private final boolean canViewClinicalVisits;
    private final boolean canDeletePatient;
    private final boolean canEditPatient;

    // Barre d'actions toujours visible au-dessus du tableau
    private final ActionBar actionBar = new ActionBar("Cliquez sur un patient dans la liste, puis choisissez une action");

    private List<Patient> cachePatients = new ArrayList<>();
    private List<Patient> filteredPatients = new ArrayList<>();
    private Patient selectedPatient = null;
    private boolean updatingFilters = false;

    private final RoundedTextField txtRecherche = new RoundedTextField(22)
            .withPlaceholder("Rechercher nom, CIN, dossier, téléphone...")
            .withLeadingIcon(VectorIcons.of(VectorIcons.Type.SEARCH, 14, Theme.TEXT_MUTED))
            .withClearButton(true);
    private final JComboBox<String> cbFiltreAssurance = new JComboBox<>(new String[]{"Toutes"});
    private final JComboBox<String> cbFiltreGroupeSanguin = new JComboBox<>(
            new String[]{"Tous", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"});
    private final JComboBox<String> cbTri = new JComboBox<>(new String[]{
            "Nom (A → Z)", "Nom (Z → A)", "N° Dossier", "Âge croissant", "Âge décroissant"
    });
    private final JCheckBox chkAfficherArchives = new JCheckBox("Archivés");
    private final PillBadge lblCountBadge = new PillBadge("0 dossier", PillBadge.Tone.NEUTRAL);

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"Patient", "CIN", "Téléphone", "Âge / Sexe", "Assurance", "Allergies"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePatients = new JTable(tableModel);

    // Tiroir contextuel à droite (masqué tant qu'aucun patient n'est sélectionné)
    private final JPanel detailDrawer = new JPanel(new BorderLayout(0, 16));
    private final JPanel detailHeaderBox = new JPanel(new BorderLayout());
    private SegmentedControl detailTabs;
    private final JPanel detailBody = new JPanel(new BorderLayout());
    private final CardLayout workspaceCards = new CardLayout();
    private final JPanel workspacePanel = new JPanel(workspaceCards);

    private List<RendezVous> currentPatientRdvs = List.of();
    private List<Consultation> currentPatientConsults = List.of();
    private List<Facture> currentPatientFactures = List.of();

    public PatientPanel(Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this(statusLogger, onDataChangedCallback, null, true, true);
    }

    public PatientPanel(Consumer<String> statusLogger, Runnable onDataChangedCallback,
                        Consumer<Patient> onScheduleForPatient,
                        boolean canViewClinicalVisits, boolean canDeletePatient) {
        this(statusLogger, onDataChangedCallback, onScheduleForPatient,
                canViewClinicalVisits, canDeletePatient, true);
    }

    public PatientPanel(Consumer<String> statusLogger, Runnable onDataChangedCallback,
                        Consumer<Patient> onScheduleForPatient,
                        boolean canViewClinicalVisits, boolean canDeletePatient,
                        boolean canEditPatient) {
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;
        this.onScheduleForPatient = onScheduleForPatient;
        this.canViewClinicalVisits = canViewClinicalVisits;
        this.canDeletePatient = canDeletePatient;
        this.canEditPatient = canEditPatient;
        this.detailTabs = canViewClinicalVisits
                ? new SegmentedControl("Profil", "RDV", "Visites", "Factures")
                : new SegmentedControl("Profil", "RDV", "Factures");

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());

        initialiserInterface();
        chargerPatientsAsynchrone();
    }

    private void initialiserInterface() {
        // 1. Barre d'outils unifiée
        RoundedPanel toolbar = new RoundedPanel(new BorderLayout(12, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        toolbar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel leftFilters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftFilters.setOpaque(false);

        txtRecherche.setPreferredSize(new Dimension(250, 34));
        cbFiltreAssurance.setPreferredSize(new Dimension(138, 34));
        cbFiltreGroupeSanguin.setPreferredSize(new Dimension(76, 34));
        cbTri.setPreferredSize(new Dimension(142, 34));

        RoundedButton btnReset = new RoundedButton("Réinitialiser", RoundedButton.Variant.GHOST)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(6, 10);

        leftFilters.add(txtRecherche);
        leftFilters.add(Theme.createFormLabel("Assurance"));
        leftFilters.add(cbFiltreAssurance);
        leftFilters.add(Theme.createFormLabel("Sang"));
        leftFilters.add(cbFiltreGroupeSanguin);
        leftFilters.add(Theme.createFormLabel("Tri"));
        leftFilters.add(cbTri);
        chkAfficherArchives.setOpaque(false);
        chkAfficherArchives.setFont(Theme.FONT_SMALL_MEDIUM);
        chkAfficherArchives.setForeground(Theme.TEXT_SECONDARY);
        chkAfficherArchives.addActionListener(e -> appliquerFiltresEtTri());
        leftFilters.add(chkAfficherArchives);
        leftFilters.add(btnReset);

        RoundedButton btnCsv = new RoundedButton("CSV", VectorIcons.Type.PDF, RoundedButton.Variant.SECONDARY)
                .withCompactPadding(7, 11);
        btnCsv.setToolTipText("Exporter la liste des patients au format CSV (EF-27)");
        btnCsv.addActionListener(e -> exporterPatientsCsv());

        RoundedButton btnNouveau = new RoundedButton("Nouveau patient", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY)
                .withCompactPadding(7, 15);
        btnNouveau.addActionListener(e -> ouvrirDialoguePatient(null));

        JPanel rightCta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightCta.setOpaque(false);
        rightCta.add(btnCsv);
        if (canEditPatient) {
            rightCta.add(btnNouveau);
        }

        toolbar.add(leftFilters, BorderLayout.CENTER);
        toolbar.add(rightCta, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        // 2. Tableau plein écran
        Theme.styleTable(tablePatients);
        configurerColonnes();

        JScrollPane scrollTable = Theme.createScrollPane(tablePatients);
        if (canEditPatient) {
            actionBar.addAction("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY,
                    () -> ouvrirDialoguePatient(selectedPatient));
        }
        if (onScheduleForPatient != null) {
            actionBar.addAction("Planifier un RDV", VectorIcons.Type.AGENDA, RoundedButton.Variant.SOFT_PRIMARY,
                    () -> onScheduleForPatient.accept(selectedPatient));
        }
        if (!canViewClinicalVisits && canEditPatient) {
            actionBar.addAction("Imprimer ordonnance / certificat", VectorIcons.Type.PDF, RoundedButton.Variant.SECONDARY,
                    () -> ouvrirDialogueDocumentsImpression(selectedPatient));
        }
        if (canEditPatient) {
            actionBar.addAction("Archiver / Restaurer", VectorIcons.Type.BAN, RoundedButton.Variant.SECONDARY,
                    () -> basculerArchivage(selectedPatient));
        }
        if (canDeletePatient) {
            actionBar.addAction("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER,
                    () -> supprimerPatient(selectedPatient));
        }
        boolean hasAnyAction = canEditPatient || onScheduleForPatient != null || canDeletePatient;
        JComponent tableBody = hasAnyAction
                ? ActionBar.wrap(actionBar, scrollTable)
                : scrollTable;
        RoundedPanel tableCard = Theme.createSectionCard(
                "Répertoire des dossiers patients",
                hasAnyAction ? "1. Cliquez sur un patient   2. Utilisez les boutons juste en dessous"
                        : "Cliquez sur un patient pour consulter sa fiche",
                lblCountBadge,
                tableBody,
                null
        );

        // 3. Vue fiche complète plein écran (remplace la liste sans entassement côte à côte)
        construireTiroirDetail();

        workspacePanel.setOpaque(false);
        workspacePanel.add(tableCard, "LIST");
        workspacePanel.add(detailDrawer, "DETAIL");
        workspaceCards.show(workspacePanel, "LIST");
        add(workspacePanel, BorderLayout.CENTER);

        // Événements temps réel
        Theme.onTextChanged(txtRecherche, this::appliquerFiltresEtTri);
        cbFiltreAssurance.addActionListener(e -> {
            if (!updatingFilters) appliquerFiltresEtTri();
        });
        cbFiltreGroupeSanguin.addActionListener(e -> {
            if (!updatingFilters) appliquerFiltresEtTri();
        });
        cbTri.addActionListener(e -> {
            if (!updatingFilters) appliquerFiltresEtTri();
        });

        btnReset.addActionListener(e -> {
            updatingFilters = true;
            txtRecherche.setText("");
            cbFiltreAssurance.setSelectedIndex(0);
            cbFiltreGroupeSanguin.setSelectedIndex(0);
            cbTri.setSelectedIndex(0);
            updatingFilters = false;
            appliquerFiltresEtTri();
        });

        tablePatients.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = tablePatients.getSelectedRow();
                if (row >= 0 && row < filteredPatients.size()) {
                    Patient p = filteredPatients.get(row);
                    ouvrirTiroirPatient(p);
                    actionBar.setSelection(p.getNomComplet() + " · " + p.getNumeroDossier());
                } else {
                    actionBar.setSelection(null);
                }
            }
        });

        tablePatients.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tablePatients.getSelectedRow() >= 0) {
                    int row = tablePatients.getSelectedRow();
                    if (row < filteredPatients.size()) {
                        ouvrirDialoguePatient(filteredPatients.get(row));
                    }
                }
            }
        });
    }

    private void configurerColonnes() {
        tablePatients.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        int[] prefs = {230, 100, 120, 100, 130, 145};
        int[] mins = {180, 88, 105, 86, 105, 110};
        for (int i = 0; i < prefs.length; i++) {
            var col = tablePatients.getColumnModel().getColumn(i);
            col.setPreferredWidth(prefs[i]);
            col.setMinWidth(mins[i]);
        }
    }

    private void construireTiroirDetail() {
        detailDrawer.setOpaque(false);
        detailHeaderBox.setOpaque(false);

        JPanel tabsWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 12));
        tabsWrap.setOpaque(false);
        tabsWrap.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR));
        tabsWrap.add(detailTabs);
        detailTabs.addSelectionListener(idx -> afficherOngletDetail(idx));

        detailBody.setOpaque(false);

        RoundedPanel bodyCard = new RoundedPanel(new BorderLayout(), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        bodyCard.add(tabsWrap, BorderLayout.NORTH);
        bodyCard.add(detailBody, BorderLayout.CENTER);

        detailDrawer.add(detailHeaderBox, BorderLayout.NORTH);
        detailDrawer.add(bodyCard, BorderLayout.CENTER);
    }

    private void ouvrirTiroirPatient(Patient p) {
        this.selectedPatient = p;
        detailHeaderBox.removeAll();

        JPanel badges = DetailPageLayout.createBadgeRow(
                new PillBadge("Sang " + p.getGroupeSanguin(), PillBadge.Tone.PRIMARY),
                (p.getAssurance() != null && !p.getAssurance().isBlank() && !"Aucune".equalsIgnoreCase(p.getAssurance()))
                        ? new PillBadge(p.getAssurance(), PillBadge.Tone.NEUTRAL) : null,
                hasAllergy(p) ? new PillBadge("Allergie : " + p.getAllergies(), PillBadge.Tone.DANGER, true) : null,
                p.isArchive() ? new PillBadge("Archivé", PillBadge.Tone.WARNING, true) : null
        );

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightActions.setOpaque(false);
        if (canEditPatient) {
            RoundedButton btnModifier = new RoundedButton("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY)
                    .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(7, 12);
            btnModifier.addActionListener(e -> ouvrirDialoguePatient(p));
            rightActions.add(btnModifier);
        }
        if (onScheduleForPatient != null) {
            RoundedButton btnRdv = new RoundedButton("Planifier RDV", VectorIcons.Type.AGENDA, RoundedButton.Variant.SOFT_PRIMARY)
                    .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(7, 12);
            btnRdv.addActionListener(e -> onScheduleForPatient.accept(p));
            rightActions.add(btnRdv);
        }
        if (canDeletePatient) {
            RoundedButton btnSupprimer = new RoundedButton("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER)
                    .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(7, 12);
            btnSupprimer.addActionListener(e -> supprimerPatient(p));
            rightActions.add(btnSupprimer);
        }

        RoundedPanel header = DetailPageLayout.buildHeader(
                new AvatarCircle(p.getNomComplet(), 44),
                p.getNomComplet(),
                p.getNumeroDossier() + " · " + p.getAge() + " ans (" + p.getSexe() + ")",
                badges,
                rightActions,
                this::fermerTiroir
        );

        detailHeaderBox.add(header, BorderLayout.CENTER);
        workspaceCards.show(workspacePanel, "DETAIL");
        detailTabs.setSelectedIndex(0);
        afficherOngletDetail(0);
        chargerHistoriquePatientAsynchrone(p);
        workspacePanel.revalidate();
        workspacePanel.repaint();
    }

    private void fermerTiroir() {
        selectedPatient = null;
        tablePatients.clearSelection();
        workspaceCards.show(workspacePanel, "LIST");
        workspacePanel.revalidate();
        workspacePanel.repaint();
    }

    private void chargerHistoriquePatientAsynchrone(Patient p) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private List<RendezVous> rdvs;
            private List<Consultation> consults;
            private List<Facture> factures;

            @Override
            protected Void doInBackground() {
                rdvs = agendaService.listerParPatient(p.getId());
                consults = consultationService.listerParPatient(p.getId());
                factures = caisseService.listerFacturesParPatient(p.getId());
                return null;
            }

            @Override
            protected void done() {
                if (selectedPatient == null || !Objects.equals(selectedPatient.getId(), p.getId())) return;
                currentPatientRdvs = rdvs != null ? rdvs : List.of();
                currentPatientConsults = consults != null ? consults : List.of();
                currentPatientFactures = factures != null ? factures : List.of();
                if (detailTabs.getSelectedIndex() != 0) {
                    afficherOngletDetail(detailTabs.getSelectedIndex());
                }
            }
        };
        worker.execute();
    }

    private void afficherOngletDetail(int tabIndex) {
        detailBody.removeAll();
        if (selectedPatient == null) return;

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(Color.WHITE);
        content.setBorder(BorderFactory.createEmptyBorder(8, 18, 18, 18));

        int logicalTab = tabIndex;
        if (!canViewClinicalVisits && tabIndex == 2) {
            logicalTab = 3; // Factures
        }

        switch (logicalTab) {
            case 0 -> {
                Patient p = selectedPatient;
                if (hasAllergy(p)) {
                    RoundedPanel warn = new RoundedPanel(new BorderLayout(8, 2), Theme.RADIUS_MD, Theme.DANGER_BG, Theme.DANGER_BORDER);
                    warn.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
                    warn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
                    warn.setAlignmentX(Component.LEFT_ALIGNMENT);
                    JLabel lblW = new JLabel("Alerte allergie");
                    lblW.setFont(Theme.FONT_META_SEMIBOLD);
                    lblW.setForeground(Theme.DANGER);
                    lblW.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 14, Theme.DANGER));
                    JLabel lblVal = new JLabel("<html>" + p.getAllergies() + "</html>");
                    lblVal.setFont(Theme.FONT_UI_MEDIUM);
                    lblVal.setForeground(Theme.BADGE_DANGER_FG);
                    warn.add(lblW, BorderLayout.NORTH);
                    warn.add(lblVal, BorderLayout.CENTER);
                    content.add(warn);
                    content.add(Box.createVerticalStrut(12));
                }

                addDetailField(content, "N° CIN", p.getCin());
                addDetailField(content, "Date de naissance",
                        p.getDateNaissance() != null ? p.getDateNaissance().format(FMT_DATE) + " (" + p.getAge() + " ans)" : "-");
                addDetailField(content, "Téléphone", p.getTelephone());
                addDetailField(content, "Email", emptyFallback(p.getEmail(), "Non renseigné"));
                addDetailField(content, "Adresse", emptyFallback(p.getAdresse(), "Non renseignée"));
                addDetailField(content, "Assurance", emptyFallback(p.getAssurance(), "Aucune"));
                addDetailField(content, "Antécédents médicaux", emptyFallback(p.getAntecedentsMedicaux(), "Aucun antécédent déclaré"));
                addDetailField(content, "Date d'inscription",
                        p.getDateInscription() != null ? p.getDateInscription().format(FMT_DATE) : "-");
            }
            case 1 -> {
                if (currentPatientRdvs.isEmpty()) {
                    content.add(createEmptyNote("Aucun rendez-vous enregistré pour ce patient."));
                } else {
                    for (RendezVous r : currentPatientRdvs) {
                        PillBadge.Tone tone = switch (r.getStatut()) {
                            case CONFIRME, TERMINE -> PillBadge.Tone.SUCCESS;
                            case PLANIFIE, EN_COURS -> PillBadge.Tone.WARNING;
                            case ANNULE, PATIENT_ABSENT -> PillBadge.Tone.DANGER;
                        };
                        String dateStr = r.getDateHeureDebut() != null ? r.getDateHeureDebut().format(FMT_DT) : "";
                        addTimelineCard(content, dateStr + " (" + r.getDureeMinutes() + " min)",
                                r.getMotif(), r.getStatut().getLibelle(), tone);
                    }
                }
            }
            case 2 -> {
                if (currentPatientConsults.isEmpty()) {
                    content.add(createEmptyNote("Aucune consultation clinique enregistrée."));
                } else {
                    for (Consultation c : currentPatientConsults) {
                        String dateStr = c.getDateConsultation() != null ? c.getDateConsultation().format(FMT_DT) : "";
                        String acts = c.getActesRealises().size() + " acte(s) · " + Theme.formatMoney(c.calculerMontantTotal());
                        String obs = c.getObservations() != null && !c.getObservations().isBlank() ? c.getObservations() : "";
                        String desc = obs.isBlank() ? c.getMotif() : c.getMotif() + " — " + obs;
                        addTimelineCard(content, dateStr, desc, acts, PillBadge.Tone.PRIMARY);
                    }
                }
            }
            case 3 -> {
                if (currentPatientFactures.isEmpty()) {
                    content.add(createEmptyNote("Aucune facture émise pour ce patient."));
                } else {
                    for (Facture f : currentPatientFactures) {
                        PillBadge.Tone tone = switch (f.getStatut()) {
                            case PAYEE -> PillBadge.Tone.SUCCESS;
                            case PARTIELLEMENT_PAYEE -> PillBadge.Tone.WARNING;
                            case NON_PAYEE, ANNULEE -> PillBadge.Tone.DANGER;
                        };
                        String detail = "Total " + Theme.formatMoney(f.getMontantTotal())
                                + " · Reste " + Theme.formatMoney(f.getResteAPayer());
                        addTimelineCard(content, f.getNumeroFacture(), detail, f.getStatut().getLibelle(), tone);
                    }
                }
            }
        }

        detailBody.add(Theme.createScrollPane(content), BorderLayout.CENTER);
        detailBody.revalidate();
        detailBody.repaint();
    }

    private void addDetailField(JPanel parent, String label, String value) {
        JPanel row = new JPanel(new BorderLayout(0, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                BorderFactory.createEmptyBorder(8, 0, 8, 0)
        ));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        JLabel lblK = new JLabel(label);
        lblK.setFont(Theme.FONT_SMALL_MEDIUM);
        lblK.setForeground(Theme.TEXT_MUTED);

        JLabel lblV = new JLabel("<html>" + escapeHtml(value) + "</html>");
        lblV.setFont(Theme.FONT_UI_MEDIUM);
        lblV.setForeground(Theme.TEXT_DARK);

        row.add(lblK, BorderLayout.NORTH);
        row.add(lblV, BorderLayout.CENTER);
        parent.add(row);
    }

    private void addTimelineCard(JPanel parent, String title, String subtitle, String badgeText, PillBadge.Tone tone) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 5), Theme.RADIUS_MD, Theme.BG_LIGHT, Theme.BORDER_COLOR);
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel lblT = new JLabel(title);
        lblT.setFont(Theme.FONT_META_SEMIBOLD);
        lblT.setForeground(Theme.TEXT_DARK);
        top.add(lblT, BorderLayout.WEST);
        top.add(new PillBadge(badgeText, tone, true), BorderLayout.EAST);

        JLabel lblSub = new JLabel("<html>" + escapeHtml(subtitle) + "</html>");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_SECONDARY);

        card.add(top, BorderLayout.NORTH);
        card.add(lblSub, BorderLayout.CENTER);
        parent.add(card);
        parent.add(Box.createVerticalStrut(8));
    }

    private JLabel createEmptyNote(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(Theme.FONT_META);
        lbl.setForeground(Theme.TEXT_MUTED);
        lbl.setBorder(BorderFactory.createEmptyBorder(16, 0, 16, 0));
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    /**
     * Dialogue modal 2 colonnes pour créer ou modifier un patient (aucun défilement nécessaire).
     */
    private void ouvrirDialoguePatient(Patient existant) {
        boolean isEdit = existant != null;
        ModernDialog dlg = new ModernDialog(
                this,
                isEdit ? "Modifier le dossier patient" : "Nouveau dossier patient",
                isEdit ? "Dossier " + existant.getNumeroDossier() + " — " + existant.getNomComplet()
                        : "Les informations seront enregistrées immédiatement dans la base SQL.",
                700, 620
        );

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 6, 5, 6);

        RoundedTextField txtNom = new RoundedTextField(isEdit ? existant.getNom() : "").withPlaceholder("Ex : MANSOURI");
        RoundedTextField txtPrenom = new RoundedTextField(isEdit ? existant.getPrenom() : "").withPlaceholder("Ex : Amine");
        RoundedTextField txtCin = new RoundedTextField(isEdit ? existant.getCin() : "").withPlaceholder("Ex : BK512340");
        RoundedTextField txtDob = new RoundedTextField(
                isEdit && existant.getDateNaissance() != null ? existant.getDateNaissance().toString() : "1995-01-15")
                .withPlaceholder("AAAA-MM-JJ");
        JComboBox<String> cbSexe = new JComboBox<>(new String[]{"M", "F"});
        if (isEdit && existant.getSexe() != null) cbSexe.setSelectedItem(existant.getSexe());

        RoundedTextField txtTel = new RoundedTextField(isEdit ? existant.getTelephone() : "").withPlaceholder("Ex : 0661987654");
        RoundedTextField txtEmail = new RoundedTextField(isEdit && existant.getEmail() != null ? existant.getEmail() : "")
                .withPlaceholder("patient@email.ma");
        RoundedTextField txtAdresse = new RoundedTextField(isEdit && existant.getAdresse() != null ? existant.getAdresse() : "")
                .withPlaceholder("Adresse complète");

        JComboBox<String> cbSang = new JComboBox<>(new String[]{"O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"});
        if (isEdit && existant.getGroupeSanguin() != null) cbSang.setSelectedItem(existant.getGroupeSanguin());

        JComboBox<String> cbAssur = new JComboBox<>(new String[]{"Aucune", "CNOPS", "CNSS", "AXA Assurance", "RMA Watanya", "Sanlam", "Wafa Assurance"});
        cbAssur.setEditable(true);
        if (isEdit && existant.getAssurance() != null) cbAssur.setSelectedItem(existant.getAssurance());

        JTextArea txtAnt = Theme.createTextArea(2, 20);
        if (isEdit && existant.getAntecedentsMedicaux() != null) txtAnt.setText(existant.getAntecedentsMedicaux());
        JTextArea txtAll = Theme.createTextArea(2, 20);
        if (isEdit && existant.getAllergies() != null) txtAll.setText(existant.getAllergies());

        int r = 0;
        addPairRow(form, gbc, r++, "Nom *", txtNom, "Prénom *", txtPrenom);
        addPairRow(form, gbc, r++, "N° CIN *", txtCin, "Téléphone *", txtTel);
        addPairRow(form, gbc, r++, "Date de naissance (AAAA-MM-JJ) *", txtDob, "Sexe *", cbSexe);
        addPairRow(form, gbc, r++, "Groupe sanguin", cbSang, "Assurance", cbAssur);
        addPairRow(form, gbc, r++, "Email", txtEmail, "Adresse", txtAdresse);

        // Antécédents & Allergies côte à côte
        addPairRow(form, gbc, r, "Antécédents médicaux", Theme.wrapTextArea(txtAnt),
                "Allergies connues", Theme.wrapTextArea(txtAll));

        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnSave = new RoundedButton(isEdit ? "Enregistrer les modifications" : "Créer le dossier",
                VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnSave.addActionListener(e -> {
            dlg.clearError();
            txtNom.setError(false);
            txtPrenom.setError(false);
            txtCin.setError(false);
            txtTel.setError(false);
            txtDob.setError(false);

            LocalDate dob;
            try {
                dob = LocalDate.parse(txtDob.getText().trim());
            } catch (DateTimeParseException ex) {
                txtDob.setError(true);
                dlg.showError("Format de date invalide. Utilisez AAAA-MM-JJ (ex : 1992-08-30).");
                return;
            }

            Object assurObj = cbAssur.getSelectedItem();
            String assurance = assurObj != null && !assurObj.toString().isBlank() ? assurObj.toString().trim() : "Aucune";

            Patient p = new Patient(
                    isEdit ? existant.getId() : null,
                    isEdit ? existant.getNumeroDossier() : null,
                    txtNom.getText().trim().toUpperCase(),
                    txtPrenom.getText().trim(),
                    txtCin.getText().trim().toUpperCase(),
                    dob,
                    (String) cbSexe.getSelectedItem(),
                    txtTel.getText().trim(),
                    txtEmail.getText().trim(),
                    txtAdresse.getText().trim(),
                    (String) cbSang.getSelectedItem(),
                    assurance,
                    txtAnt.getText().trim(),
                    txtAll.getText().trim().isEmpty() ? "Aucune" : txtAll.getText().trim(),
                    isEdit && existant.getDateInscription() != null ? existant.getDateInscription() : LocalDate.now()
            );

            try {
                Patient saved = isEdit ? patientService.modifierPatient(p) : patientService.enregistrerPatient(p);
                dlg.dispose();
                chargerPatientsAsynchrone(saved.getId());
                if (statusLogger != null) {
                    statusLogger.accept((isEdit ? "Dossier mis à jour : " : "Nouveau dossier créé : ")
                            + saved.getNumeroDossier() + " (" + saved.getNomComplet() + ").");
                }
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (ValidationException | DataAccessException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnSave);
        dlg.setVisible(true);
    }

    private void addPairRow(JPanel form, GridBagConstraints gbc, int logicalRow,
                            String lbl1, JComponent c1, String lbl2, JComponent c2) {
        int labelRow = logicalRow * 2;
        int fieldRow = labelRow + 1;

        gbc.weightx = 0.5;
        gbc.gridy = labelRow;
        gbc.insets = new Insets(6, 6, 2, 6);
        gbc.gridx = 0;
        form.add(Theme.createFormLabel(lbl1), gbc);
        gbc.gridx = 1;
        form.add(Theme.createFormLabel(lbl2), gbc);

        gbc.gridy = fieldRow;
        gbc.insets = new Insets(0, 6, 6, 6);
        gbc.gridx = 0;
        if (c1 instanceof JTextField || c1 instanceof JComboBox) {
            c1.setPreferredSize(new Dimension(240, 36));
        }
        form.add(c1, gbc);

        gbc.gridx = 1;
        if (c2 instanceof JTextField || c2 instanceof JComboBox) {
            c2.setPreferredSize(new Dimension(240, 36));
        }
        form.add(c2, gbc);
    }

    private void exporterPatientsCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("patients_dentagest.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        java.io.File file = chooser.getSelectedFile();
        try {
            ma.emsi.dentagest.util.CsvExportUtils.exporterPatientsCsv(filteredPatients, file);
            if (statusLogger != null) {
                statusLogger.accept("Export CSV enregistré : " + file.getName());
            }
            JOptionPane.showMessageDialog(this, "Export CSV créé :\n" + file.getAbsolutePath(),
                    "Export réussi", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erreur export CSV : " + ex.getMessage(),
                    "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void basculerArchivage(Patient p) {
        if (p == null) return;
        boolean target = !p.isArchive();
        String verb = target ? "Archiver" : "Restaurer";
        int confirm = JOptionPane.showConfirmDialog(this,
                verb + " le dossier " + p.getNumeroDossier() + " (" + p.getNomComplet() + ") ?",
                verb + " le dossier", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            patientService.archiverPatient(p.getId(), target);
            chargerPatientsAsynchrone(target ? null : p.getId());
            if (onDataChangedCallback != null) onDataChangedCallback.run();
            if (statusLogger != null) {
                statusLogger.accept("Dossier " + (target ? "archivé" : "restauré") + " : " + p.getNomComplet());
            }
        } catch (ValidationException | DataAccessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void ouvrirDialogueDocumentsImpression(Patient p) {
        if (p == null) return;
        SwingWorker<List<DocumentMedical>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<DocumentMedical> doInBackground() {
                return consultationService.listerDocumentsParPatient(p.getId());
            }

            @Override
            protected void done() {
                try {
                    List<DocumentMedical> docs = get();
                    ModernDialog dlg = new ModernDialog(PatientPanel.this,
                            "Documents à imprimer · " + p.getNomComplet(),
                            "Accès impression uniquement (Section 4)", 520, 360);
                    JPanel listPanel = new JPanel();
                    listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
                    listPanel.setOpaque(false);
                    if (docs.isEmpty()) {
                        listPanel.add(new JLabel("Aucun document médical généré pour ce patient."));
                    } else {
                        for (DocumentMedical d : docs) {
                            RoundedPanel row = new RoundedPanel(new BorderLayout(10, 0), Theme.RADIUS_SM, Theme.BG_LIGHT, Theme.BORDER_COLOR);
                            row.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
                            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
                            String type = d instanceof Ordonnance ? "Ordonnance" : "Certificat médical";
                            String dt = d.getDateEmission() != null ? d.getDateEmission().format(FMT_DATE) : "";
                            JLabel info = new JLabel(type + " · " + dt);
                            info.setFont(Theme.FONT_UI_SEMIBOLD);
                            RoundedButton btnOpen = new RoundedButton("Ouvrir / Imprimer", VectorIcons.Type.PDF, RoundedButton.Variant.PRIMARY)
                                    .withFont(Theme.FONT_SMALL_MEDIUM).withCompactPadding(4, 10);
                            btnOpen.addActionListener(ev -> ouvrirPdf(d.getCheminPdf()));
                            row.add(info, BorderLayout.CENTER);
                            row.add(btnOpen, BorderLayout.EAST);
                            listPanel.add(row);
                            listPanel.add(Box.createVerticalStrut(8));
                        }
                    }
                    dlg.setBody(listPanel);
                    RoundedButton btnClose = new RoundedButton("Fermer", RoundedButton.Variant.SECONDARY);
                    btnClose.addActionListener(ev -> dlg.dispose());
                    dlg.addFooterButton(btnClose);
                    dlg.setVisible(true);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(PatientPanel.this, "Erreur chargement documents : " + ex.getMessage(),
                            "Erreur", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void ouvrirPdf(String chemin) {
        if (chemin == null || chemin.isBlank()) {
            JOptionPane.showMessageDialog(this, "Aucun fichier PDF associé à ce document.", "PDF introuvable", JOptionPane.WARNING_MESSAGE);
            return;
        }
        java.io.File f = new java.io.File(chemin);
        if (!f.exists()) {
            JOptionPane.showMessageDialog(this, "Fichier PDF introuvable sur le disque :\n" + f.getAbsolutePath(),
                    "PDF introuvable", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(f);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Impossible d'ouvrir le PDF : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void supprimerPatient(Patient p) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Supprimer définitivement le dossier " + p.getNumeroDossier() + " (" + p.getNomComplet() + ") ?\n"
                        + "Ses rendez-vous et consultations associés seront également supprimés.",
                "Confirmation de suppression", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            patientService.supprimerPatient(p.getId());
            fermerTiroir();
            chargerPatientsAsynchrone();
            if (statusLogger != null) {
                statusLogger.accept("Dossier patient supprimé : " + p.getNomComplet());
            }
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (DataAccessException ex) {
            int arch = JOptionPane.showConfirmDialog(this,
                    "Ce patient possède des factures ou consultations et ne peut pas être supprimé (RG-07).\n"
                            + "Voulez-vous l'archiver à la place ?",
                    "Archivage recommandé", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
            if (arch == JOptionPane.YES_OPTION) {
                basculerArchivage(p);
            }
        }
    }

    public final void chargerPatientsAsynchrone() {
        chargerPatientsAsynchrone(selectedPatient != null ? selectedPatient.getId() : null);
    }

    private void chargerPatientsAsynchrone(Integer selectIdAfterLoad) {
        SwingWorker<List<Patient>, Void> worker = new SwingWorker<>() {
            private Set<String> assurances;

            @Override
            protected List<Patient> doInBackground() {
                List<Patient> list = patientService.listerTousLesPatients();
                assurances = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (Patient p : list) {
                    if (p.getAssurance() != null && !p.getAssurance().isBlank()) {
                        assurances.add(p.getAssurance());
                    }
                }
                return list;
            }

            @Override
            protected void done() {
                try {
                    cachePatients = get();
                    rafraichirFiltreAssurances(assurances);
                    appliquerFiltresEtTri();
                    if (selectIdAfterLoad != null) {
                        for (int i = 0; i < filteredPatients.size(); i++) {
                            if (Objects.equals(filteredPatients.get(i).getId(), selectIdAfterLoad)) {
                                tablePatients.setRowSelectionInterval(i, i);
                                ouvrirTiroirPatient(filteredPatients.get(i));
                                break;
                            }
                        }
                    }
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur chargement patients : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    private void rafraichirFiltreAssurances(Set<String> assurances) {
        updatingFilters = true;
        Object current = cbFiltreAssurance.getSelectedItem();
        cbFiltreAssurance.removeAllItems();
        cbFiltreAssurance.addItem("Toutes");
        if (assurances != null) {
            for (String a : assurances) {
                cbFiltreAssurance.addItem(a);
            }
        }
        if (current != null) {
            cbFiltreAssurance.setSelectedItem(current);
        }
        updatingFilters = false;
    }

    private void appliquerFiltresEtTri() {
        boolean showArchived = chkAfficherArchives.isSelected();
        Predicate<Patient> pred = PatientService.predicatMotCle(txtRecherche.getText())
                .and(PatientService.predicatAssurance((String) cbFiltreAssurance.getSelectedItem()))
                .and(PatientService.predicatGroupeSanguin((String) cbFiltreGroupeSanguin.getSelectedItem()))
                .and(p -> showArchived || !p.isArchive());

        Comparator<Patient> comp = switch (cbTri.getSelectedIndex()) {
            case 1 -> PatientService.COMPARATEUR_NOM_DESC;
            case 2 -> PatientService.COMPARATEUR_DOSSIER_ASC;
            case 3 -> PatientService.COMPARATEUR_AGE_ASC;
            case 4 -> PatientService.COMPARATEUR_AGE_DESC;
            default -> PatientService.COMPARATEUR_NOM_ASC;
        };

        filteredPatients = patientService.filtrerEtTrier(cachePatients, pred, comp);
        tableModel.setRowCount(0);
        for (Patient p : filteredPatients) {
            tableModel.addRow(new Object[]{
                    new StatusBadgeRenderer.AvatarCell(p.getNomComplet(), p.getNumeroDossier()),
                    p.getCin(),
                    p.getTelephone(),
                    p.getAge() + " ans · " + p.getSexe(),
                    p.getAssurance() != null && !p.getAssurance().isBlank() ? p.getAssurance() : "Aucune",
                    hasAllergy(p) ? p.getAllergies() : "Aucune"
            });
        }

        lblCountBadge.setText(filteredPatients.size() + (filteredPatients.size() > 1 ? " dossiers" : " dossier"));
        if (statusLogger != null) {
            statusLogger.accept(filteredPatients.size() + " dossier(s) patient affiché(s).");
        }
    }

    private static boolean hasAllergy(Patient p) {
        if (p == null || p.getAllergies() == null) return false;
        String s = p.getAllergies().trim().toLowerCase();
        return !s.isEmpty() && !s.equals("aucune") && !s.equals("aucun") && !s.equals("ras") && !s.equals("-");
    }

    private static String emptyFallback(String val, String fallback) {
        return val != null && !val.isBlank() ? val : fallback;
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
