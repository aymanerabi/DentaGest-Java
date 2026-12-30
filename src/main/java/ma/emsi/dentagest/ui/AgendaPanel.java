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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interface moderne de planification et de suivi des rendez-vous :
 * - Barre d'outils unifiée avec sélecteur segmenté (Aujourd'hui / 7 jours / Tous) et recherche live
 * - Tableau plein écran avec détection des chevauchements horaires réels
 * - Tiroir contextuel permettant les transitions de statut en 1 clic et le passage direct en Consultation.
 */
public class AgendaPanel extends JPanel {

    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final AgendaService agendaService = new AgendaService();
    private final PatientService patientService = new PatientService();
    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;
    private final Consumer<RendezVous> onStartConsultation;
    private final boolean canEditAgenda;

    private final JComboBox<Object> cbDentisteAgenda = new JComboBox<>();
    private final SegmentedControl rangeSwitch = new SegmentedControl("Aujourd'hui", "7 jours", "Tous");
    private final JComboBox<String> cbFiltreStatut = new JComboBox<>(
            new String[]{"Tous statuts", "PLANIFIE", "CONFIRME", "EN_COURS", "TERMINE", "ANNULE", "PATIENT_ABSENT"});
    private final RoundedTextField txtRecherche = new RoundedTextField(18)
            .withPlaceholder("Patient ou motif...")
            .withLeadingIcon(VectorIcons.of(VectorIcons.Type.SEARCH, 14, Theme.TEXT_MUTED))
            .withClearButton(true);

    private final JLabel lblAgendaSummary = new JLabel("Chargement de l'agenda...");

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"Date", "Horaire", "Patient", "Praticien", "Motif", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableRdv = new JTable(tableModel);

    private final JPanel detailDrawer = new JPanel(new BorderLayout());
    private final CardLayout workspaceCards = new CardLayout();
    private final JPanel workspacePanel = new JPanel(workspaceCards);

    private List<Dentiste> cacheDentistes = new ArrayList<>();
    private List<Patient> cachePatients = new ArrayList<>();
    private List<RendezVous> rdvsAffiches = new ArrayList<>();
    private RendezVous selectedRdv = null;
    private boolean updatingControls = false;

    // Barre d'actions toujours visible au-dessus du tableau
    private final ActionBar actionBar = new ActionBar("Cliquez sur un rendez-vous dans la liste, puis choisissez une action");
    private RoundedButton btnBarConfirmer;
    private RoundedButton btnBarTerminer;
    private RoundedButton btnBarAnnuler;
    private RoundedButton btnBarAbsent;
    private RoundedButton btnBarConsultation;
    private final RoundedPanel alertBanner = new RoundedPanel(new BorderLayout(10, 0), Theme.RADIUS_MD, new Color(254, 243, 199), Theme.WARNING);
    private final JLabel lblAlertText = new JLabel();
    private javax.swing.Timer alertTimer;

    public AgendaPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                       Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this(authService, utilisateurConnecte, statusLogger, onDataChangedCallback, null);
    }

    public AgendaPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                       Consumer<String> statusLogger, Runnable onDataChangedCallback,
                       Consumer<RendezVous> onStartConsultation) {
        this(authService, utilisateurConnecte, statusLogger, onDataChangedCallback,
                onStartConsultation, true);
    }

    public AgendaPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                       Consumer<String> statusLogger, Runnable onDataChangedCallback,
                       Consumer<RendezVous> onStartConsultation,
                       boolean canEditAgenda) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;
        this.onStartConsultation = onStartConsultation;
        this.canEditAgenda = canEditAgenda;

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());

        initialiserComposants();
        rechargerReferentielsEtAgenda();
        demarrerAlerteRendezVousProches();
    }

    private void demarrerAlerteRendezVousProches() {
        verifierRendezVousProches();
        alertTimer = new javax.swing.Timer(60_000, e -> verifierRendezVousProches());
        alertTimer.start();
    }

    private void verifierRendezVousProches() {
        Integer myId = utilisateurConnecte instanceof Dentiste d ? d.getId() : null;
        SwingWorker<List<RendezVous>, Void> w = new SwingWorker<>() {
            @Override
            protected List<RendezVous> doInBackground() {
                return agendaService.detecterRendezVousProches(myId, 15);
            }

            @Override
            protected void done() {
                try {
                    List<RendezVous> proches = get();
                    if (proches.isEmpty()) {
                        alertBanner.setVisible(false);
                    } else {
                        RendezVous r = proches.get(0);
                        String pat = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
                        String heure = r.getDateHeureDebut() != null ? r.getDateHeureDebut().toLocalTime().format(FMT_TIME) : "";
                        lblAlertText.setText("Rendez-vous imminent (≤ 15 min) : " + pat + " à " + heure
                                + " — " + r.getMotif()
                                + (proches.size() > 1 ? " (+" + (proches.size() - 1) + " autre(s))" : ""));
                        alertBanner.setVisible(true);
                    }
                    revalidate();
                    repaint();
                } catch (Exception ignored) {
                }
            }
        };
        w.execute();
    }

    private void initialiserComposants() {
        // 1. Barre d'outils unifiée
        RoundedPanel toolbar = new RoundedPanel(new BorderLayout(12, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        toolbar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);

        cbDentisteAgenda.setPreferredSize(new Dimension(175, 36));
        cbDentisteAgenda.setRenderer(Theme.createDentisteComboRenderer());
        cbFiltreStatut.setPreferredSize(new Dimension(130, 36));
        txtRecherche.setPreferredSize(new Dimension(195, 36));

        left.add(rangeSwitch);
        left.add(cbDentisteAgenda);
        left.add(cbFiltreStatut);
        left.add(txtRecherche);

        RoundedButton btnNouveau = new RoundedButton("Nouveau RDV", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY)
                .withCompactPadding(7, 15);
        btnNouveau.addActionListener(e -> ouvrirDialogueRdv(null, null));

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);
        if (canEditAgenda) {
            right.add(btnNouveau);
        }

        toolbar.add(left, BorderLayout.CENTER);
        toolbar.add(right, BorderLayout.EAST);

        alertBanner.setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
        lblAlertText.setFont(Theme.FONT_META_SEMIBOLD);
        lblAlertText.setForeground(Theme.TEXT_DARK);
        lblAlertText.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 15, Theme.WARNING));
        lblAlertText.setIconTextGap(8);
        alertBanner.add(lblAlertText, BorderLayout.CENTER);
        alertBanner.setVisible(false);

        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);
        northStack.add(toolbar, BorderLayout.NORTH);
        northStack.add(alertBanner, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        // 2. Tableau plein écran
        Theme.styleTable(tableRdv);
        tableRdv.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        int[] prefs = {95, 118, 210, 130, 230, 128};
        int[] mins = {88, 108, 170, 110, 160, 118};
        for (int i = 0; i < prefs.length; i++) {
            var col = tableRdv.getColumnModel().getColumn(i);
            col.setPreferredWidth(prefs[i]);
            col.setMinWidth(mins[i]);
        }

        lblAgendaSummary.setFont(Theme.FONT_META_SEMIBOLD);
        lblAgendaSummary.setForeground(Theme.PRIMARY);

        construireBarreActions();

        boolean hasAnyAction = canEditAgenda
                || (onStartConsultation != null && authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS"));
        JComponent tableBody = hasAnyAction
                ? ActionBar.wrap(actionBar, Theme.createScrollPane(tableRdv))
                : Theme.createScrollPane(tableRdv);
        RoundedPanel tableCard = Theme.createSectionCard(
                "Planning des rendez-vous",
                hasAnyAction ? "1. Cliquez sur un rendez-vous   2. Utilisez les boutons juste en dessous"
                        : "Cliquez sur un rendez-vous pour consulter les détails",
                lblAgendaSummary,
                tableBody,
                null
        );

        workspacePanel.setOpaque(false);
        workspacePanel.add(tableCard, "LIST");
        workspacePanel.add(detailDrawer, "DETAIL");
        workspaceCards.show(workspacePanel, "LIST");
        add(workspacePanel, BorderLayout.CENTER);

        // Événements
        rangeSwitch.addSelectionListener(idx -> rafraichirTableAgenda());
        cbDentisteAgenda.addActionListener(e -> {
            if (!updatingControls) rafraichirTableAgenda();
        });
        cbFiltreStatut.addActionListener(e -> {
            if (!updatingControls) rafraichirTableAgenda();
        });
        Theme.onTextChanged(txtRecherche, this::rafraichirTableAgenda);

        tableRdv.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = tableRdv.getSelectedRow();
                if (row >= 0 && row < rdvsAffiches.size()) {
                    RendezVous r = rdvsAffiches.get(row);
                    ouvrirTiroirRdv(r);
                    mettreAJourBarreActions(r);
                } else {
                    mettreAJourBarreActions(null);
                }
            }
        });

        tableRdv.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (canEditAgenda && e.getClickCount() == 2 && tableRdv.getSelectedRow() >= 0) {
                    int row = tableRdv.getSelectedRow();
                    if (row < rdvsAffiches.size()) {
                        ouvrirDialogueRdv(rdvsAffiches.get(row), null);
                    }
                }
            }
        });
    }

    /**
     * Boutons toujours visibles : ils agissent sur le rendez-vous sélectionné dans le tableau.
     */
    private void construireBarreActions() {
        if (canEditAgenda) {
            actionBar.addAction("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY,
                    () -> ouvrirDialogueRdv(selectedRdv, null));
            btnBarConfirmer = actionBar.addAction("Confirmer", VectorIcons.Type.CHECK, RoundedButton.Variant.SOFT_PRIMARY,
                    () -> changerStatut(selectedRdv, StatutRendezVous.CONFIRME));
            btnBarTerminer = actionBar.addAction("Terminer", VectorIcons.Type.CHECK, RoundedButton.Variant.SOFT_PRIMARY,
                    () -> changerStatut(selectedRdv, StatutRendezVous.TERMINE));
            btnBarAnnuler = actionBar.addAction("Annuler le RDV", VectorIcons.Type.BAN, RoundedButton.Variant.DANGER,
                    () -> changerStatut(selectedRdv, StatutRendezVous.ANNULE));
            btnBarAbsent = actionBar.addAction("Patient absent", VectorIcons.Type.ALERT, RoundedButton.Variant.SECONDARY,
                    () -> changerStatut(selectedRdv, StatutRendezVous.PATIENT_ABSENT));
        }
        if (onStartConsultation != null && authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")) {
            btnBarConsultation = actionBar.addAction("Ouvrir en consultation", VectorIcons.Type.CONSULTATION,
                    RoundedButton.Variant.PRIMARY, () -> onStartConsultation.accept(selectedRdv));
        }
        if (canEditAgenda) {
            actionBar.addAction("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER,
                    () -> supprimerRdv(selectedRdv));
        }
    }

    private void mettreAJourBarreActions(RendezVous r) {
        if (r == null) {
            actionBar.setSelection(null);
            return;
        }
        String patName = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
        String quand = r.getDateHeureDebut() != null
                ? r.getDateHeureDebut().toLocalDate().format(FMT_DATE) + " à " + r.getDateHeureDebut().toLocalTime().format(FMT_TIME)
                : "";
        actionBar.setSelection(patName + (quand.isEmpty() ? "" : " · " + quand));
        StatutRendezVous st = r.getStatut();
        if (btnBarConfirmer != null) {
            btnBarConfirmer.setEnabled(st == StatutRendezVous.PLANIFIE);
        }
        if (btnBarTerminer != null) {
            btnBarTerminer.setEnabled(st != StatutRendezVous.TERMINE && st != StatutRendezVous.ANNULE);
        }
        if (btnBarAnnuler != null) {
            btnBarAnnuler.setEnabled(st != StatutRendezVous.TERMINE && st != StatutRendezVous.ANNULE);
        }
        if (btnBarAbsent != null) {
            btnBarAbsent.setEnabled(st == StatutRendezVous.PLANIFIE || st == StatutRendezVous.CONFIRME);
        }
        if (btnBarConsultation != null) {
            btnBarConsultation.setEnabled(st != StatutRendezVous.ANNULE);
        }
    }

    private void changerStatut(RendezVous r, StatutRendezVous target) {
        if (r == null) return;
        try {
            RendezVous updated = agendaService.changerStatut(r.getId(), target);
            rafraichirTableAgenda(updated.getId());
            if (statusLogger != null) {
                statusLogger.accept("Statut du rendez-vous passé à : " + target.getLibelle());
            }
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Permet d'ouvrir directement la boîte de planification pré-remplie pour un patient donné.
     */
    public void ouvrirNouveauRdvPourPatient(Patient patient) {
        cacheDentistes = authService.listerDentistes();
        cachePatients = patientService.listerTousLesPatients();
        ouvrirDialogueRdv(null, patient);
    }

    private void ouvrirTiroirRdv(RendezVous r) {
        this.selectedRdv = r;
        detailDrawer.removeAll();
        detailDrawer.setOpaque(false);

        String patName = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
        String dateStr = r.getDateHeureDebut() != null ? r.getDateHeureDebut().toLocalDate().format(FMT_DATE) : "—";
        String horaireStr = r.getDateHeureDebut() != null
                ? r.getDateHeureDebut().toLocalTime().format(FMT_TIME) + " – " + r.getDateHeureFin().toLocalTime().format(FMT_TIME)
                : "—";

        PillBadge.Tone tone = switch (r.getStatut()) {
            case CONFIRME, TERMINE -> PillBadge.Tone.SUCCESS;
            case PLANIFIE, EN_COURS -> PillBadge.Tone.WARNING;
            case ANNULE, PATIENT_ABSENT -> PillBadge.Tone.DANGER;
        };
        JPanel badges = DetailPageLayout.createBadgeRow(
                new PillBadge(r.getStatut().getLibelle(), tone, true),
                r.getDentiste() != null ? new PillBadge("Dr. " + r.getDentiste().getNomComplet(), PillBadge.Tone.PRIMARY) : null
        );

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightActions.setOpaque(false);
        if (onStartConsultation != null && authService.aAccesAuModule(utilisateurConnecte, "CONSULTATIONS")
                && r.getStatut() != StatutRendezVous.ANNULE) {
            RoundedButton btnConsult = new RoundedButton("Ouvrir en consultation",
                    VectorIcons.Type.CONSULTATION, RoundedButton.Variant.PRIMARY).withCompactPadding(7, 13);
            btnConsult.addActionListener(e -> onStartConsultation.accept(r));
            rightActions.add(btnConsult);
        }
        if (canEditAgenda) {
            RoundedButton btnEdit = new RoundedButton("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY)
                    .withCompactPadding(7, 12);
            btnEdit.addActionListener(e -> ouvrirDialogueRdv(r, null));
            RoundedButton btnDel = new RoundedButton("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER)
                    .withCompactPadding(7, 12);
            btnDel.addActionListener(e -> supprimerRdv(r));
            rightActions.add(btnEdit);
            rightActions.add(btnDel);
        }

        RoundedPanel header = DetailPageLayout.buildHeader(
                new AvatarCircle(patName, 44),
                patName,
                dateStr + " · " + horaireStr + " (" + r.getDureeMinutes() + " min)",
                badges,
                rightActions,
                this::fermerTiroir
        );

        // Colonne gauche : informations structurées
        JPanel leftBody = new JPanel(new BorderLayout(0, 14));
        leftBody.setOpaque(false);
        if (r.getPatient() != null && hasAllergy(r.getPatient())) {
            RoundedPanel alert = new RoundedPanel(new BorderLayout(8, 0), Theme.RADIUS_MD, Theme.DANGER_BG, Theme.DANGER_BORDER);
            alert.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            JLabel lblA = new JLabel("Allergie patient : " + r.getPatient().getAllergies());
            lblA.setFont(Theme.FONT_META_SEMIBOLD);
            lblA.setForeground(Theme.DANGER);
            lblA.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 15, Theme.DANGER));
            lblA.setIconTextGap(8);
            alert.add(lblA, BorderLayout.CENTER);
            leftBody.add(alert, BorderLayout.NORTH);
        }
        JPanel kvGrid = DetailPageLayout.createKeyValueGrid(new String[][]{
                {"Motif de la visite", r.getMotif()},
                {"Praticien", r.getDentiste() != null ? "Dr. " + r.getDentiste().getNomComplet() : "—"},
                {"Date", dateStr},
                {"Horaire", horaireStr + " (" + r.getDureeMinutes() + " min)"},
                {"Téléphone patient", r.getPatient() != null ? r.getPatient().getTelephone() : "—"},
                {"Notes pratiques", r.getNotes() != null && !r.getNotes().isBlank() ? r.getNotes() : "Aucune note particulière."}
        });
        leftBody.add(kvGrid, BorderLayout.CENTER);
        RoundedPanel leftCard = DetailPageLayout.createInfoCard(
                "Détails du rendez-vous",
                "Planification et informations patient",
                Theme.createScrollPane(leftBody)
        );

        // Colonne droite : actions rapides de statut (si autorisé) ou résumé lecture seule
        JPanel rightInner = new JPanel();
        rightInner.setOpaque(false);
        rightInner.setLayout(new BoxLayout(rightInner, BoxLayout.Y_AXIS));
        rightInner.setBorder(BorderFactory.createEmptyBorder(16, 18, 18, 18));
        if (canEditAgenda) {
            JPanel wfGrid = new JPanel(new GridLayout(0, 2, 10, 10));
            wfGrid.setOpaque(false);
            wfGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 126));
            wfGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
            wfGrid.add(createStatusButton("Confirmer", StatutRendezVous.CONFIRME, r));
            wfGrid.add(createStatusButton("En cours", StatutRendezVous.EN_COURS, r));
            wfGrid.add(createStatusButton("Terminer", StatutRendezVous.TERMINE, r));
            wfGrid.add(createStatusButton("Annuler", StatutRendezVous.ANNULE, r));
            wfGrid.add(createStatusButton("Patient absent", StatutRendezVous.PATIENT_ABSENT, r));
            rightInner.add(wfGrid);
        } else {
            JLabel lblRo = new JLabel("<html><body style='width:240px;'>Consultation uniquement pour votre profil. Les modifications de planning sont gérées par la secrétaire ou le chirurgien-dentiste.</body></html>");
            lblRo.setFont(Theme.FONT_META);
            lblRo.setForeground(Theme.TEXT_MUTED);
            lblRo.setAlignmentX(Component.LEFT_ALIGNMENT);
            rightInner.add(lblRo);
        }
        rightInner.add(Box.createVerticalGlue());

        RoundedPanel rightCard = DetailPageLayout.createInfoCard(
                canEditAgenda ? "Statut du rendez-vous" : "Suivi du créneau",
                canEditAgenda ? "Transitions en un clic" : "Statut actuel : " + r.getStatut().getLibelle(),
                rightInner
        );

        detailDrawer.add(DetailPageLayout.buildPage(header, DetailPageLayout.buildTwoColumnBody(leftCard, rightCard)), BorderLayout.CENTER);
        workspaceCards.show(workspacePanel, "DETAIL");
        workspacePanel.revalidate();
        workspacePanel.repaint();
    }

    private RoundedButton createStatusButton(String label, StatutRendezVous target, RendezVous r) {
        boolean isCurrent = r.getStatut() == target;
        RoundedButton.Variant variant = target == StatutRendezVous.ANNULE
                ? RoundedButton.Variant.DANGER
                : (isCurrent ? RoundedButton.Variant.SOFT_PRIMARY : RoundedButton.Variant.SECONDARY);
        RoundedButton btn = new RoundedButton(label, variant)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(6, 8);
        btn.setEnabled(!isCurrent);
        btn.addActionListener(e -> changerStatut(r, target));
        return btn;
    }

    private void addInfoBlock(JPanel parent, String label, String value) {
        JPanel block = new JPanel(new BorderLayout(0, 3));
        block.setOpaque(false);
        block.setAlignmentX(Component.LEFT_ALIGNMENT);
        block.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                BorderFactory.createEmptyBorder(7, 0, 7, 0)
        ));
        block.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        JLabel k = new JLabel(label);
        k.setFont(Theme.FONT_SMALL_MEDIUM);
        k.setForeground(Theme.TEXT_MUTED);
        JLabel v = new JLabel("<html>" + (value != null ? value : "") + "</html>");
        v.setFont(Theme.FONT_UI_MEDIUM);
        v.setForeground(Theme.TEXT_DARK);
        block.add(k, BorderLayout.NORTH);
        block.add(v, BorderLayout.CENTER);
        parent.add(block);
    }

    private void fermerTiroir() {
        selectedRdv = null;
        tableRdv.clearSelection();
        workspaceCards.show(workspacePanel, "LIST");
        workspacePanel.revalidate();
        workspacePanel.repaint();
    }

    private void ouvrirDialogueRdv(RendezVous existant, Patient preselectedPatient) {
        boolean isEdit = existant != null;
        ModernDialog dlg = new ModernDialog(
                this,
                isEdit ? "Modifier le rendez-vous" : "Planifier un rendez-vous",
                "Contrôle automatique des chevauchements horaires sur l'agenda du praticien.",
                600, 540
        );

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JComboBox<Patient> cbPat = new JComboBox<>(cachePatients.toArray(new Patient[0]));
        cbPat.setRenderer(Theme.createPatientComboRenderer());
        JComboBox<Dentiste> cbDent = new JComboBox<>(cacheDentistes.toArray(new Dentiste[0]));
        cbDent.setRenderer(Theme.createDentisteComboRenderer());

        if (isEdit && existant.getPatient() != null) {
            cbPat.setSelectedItem(existant.getPatient());
        } else if (preselectedPatient != null) {
            cbPat.setSelectedItem(preselectedPatient);
        }

        if (isEdit && existant.getDentiste() != null) {
            cbDent.setSelectedItem(existant.getDentiste());
        } else if (utilisateurConnecte instanceof Dentiste d) {
            cbDent.setSelectedItem(d);
        }

        RoundedTextField txtDate = new RoundedTextField(
                isEdit && existant.getDateHeureDebut() != null
                        ? existant.getDateHeureDebut().toLocalDate().toString()
                        : LocalDate.now().toString()).withPlaceholder("AAAA-MM-JJ");
        RoundedTextField txtHeure = new RoundedTextField(
                isEdit && existant.getDateHeureDebut() != null
                        ? existant.getDateHeureDebut().toLocalTime().format(FMT_TIME)
                        : "11:30").withPlaceholder("HH:MM");
        JSpinner spDuree = new JSpinner(new SpinnerNumberModel(
                isEdit ? existant.getDureeMinutes() : 30, 15, 240, 15));
        JComboBox<StatutRendezVous> cbStatut = new JComboBox<>(StatutRendezVous.values());
        cbStatut.setSelectedItem(isEdit ? existant.getStatut() : StatutRendezVous.PLANIFIE);

        RoundedTextField txtMotif = new RoundedTextField(isEdit ? existant.getMotif() : "")
                .withPlaceholder("Ex : Détartrage, bilan clinique, soin composite...");
        JTextArea txtNotes = Theme.createTextArea(3, 20);
        if (isEdit && existant.getNotes() != null) txtNotes.setText(existant.getNotes());

        int r = 0;
        addPair(form, gbc, r++, "Patient *", cbPat, "Chirurgien-dentiste *", cbDent);
        addPair(form, gbc, r++, "Date (AAAA-MM-JJ) *", txtDate, "Heure début (HH:MM) *", txtHeure);
        addPair(form, gbc, r++, "Durée (minutes) *", spDuree, "Statut", cbStatut);

        // Motif pleine largeur
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.gridy = r * 2;
        gbc.insets = new Insets(6, 6, 2, 6);
        form.add(Theme.createFormLabel("Motif de consultation *"), gbc);

        gbc.gridy = r * 2 + 1;
        gbc.insets = new Insets(0, 6, 6, 6);
        txtMotif.setPreferredSize(new Dimension(480, 36));
        form.add(txtMotif, gbc);
        r++;

        // Notes pleine largeur
        gbc.gridy = r * 2;
        gbc.insets = new Insets(6, 6, 2, 6);
        form.add(Theme.createFormLabel("Notes cliniques / précautions"), gbc);

        gbc.gridy = r * 2 + 1;
        gbc.insets = new Insets(0, 6, 4, 6);
        form.add(Theme.wrapTextArea(txtNotes), gbc);

        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnSave = new RoundedButton(isEdit ? "Enregistrer" : "Planifier le rendez-vous",
                VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnSave.addActionListener(e -> {
            dlg.clearError();
            Patient p = (Patient) cbPat.getSelectedItem();
            Dentiste d = (Dentiste) cbDent.getSelectedItem();

            LocalDate date;
            LocalTime heure;
            try {
                date = LocalDate.parse(txtDate.getText().trim());
                heure = LocalTime.parse(txtHeure.getText().trim());
            } catch (Exception ex) {
                dlg.showError("Format de date (AAAA-MM-JJ) ou d'heure (HH:MM) invalide.");
                return;
            }

            RendezVous rdv = new RendezVous(
                    isEdit ? existant.getId() : null,
                    p != null ? p.getId() : null,
                    d != null ? d.getId() : null,
                    LocalDateTime.of(date, heure),
                    (Integer) spDuree.getValue(),
                    txtMotif.getText().trim(),
                    (StatutRendezVous) cbStatut.getSelectedItem(),
                    txtNotes.getText().trim()
            );
            rdv.setPatient(p);
            rdv.setDentiste(d);

            try {
                RendezVous saved = isEdit
                        ? agendaService.modifierRendezVous(rdv)
                        : agendaService.planifierRendezVous(rdv);
                dlg.dispose();
                rafraichirTableAgenda(saved.getId());
                if (statusLogger != null) {
                    statusLogger.accept((isEdit ? "Rendez-vous modifié : " : "Rendez-vous planifié : ")
                            + saved.getDateHeureDebut().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
                }
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (RendezVousChevauchementException | ValidationException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnSave);
        dlg.setVisible(true);
    }

    private void addPair(JPanel form, GridBagConstraints gbc, int logicalRow,
                         String l1, JComponent c1, String l2, JComponent c2) {
        gbc.gridwidth = 1;
        gbc.weightx = 0.5;
        gbc.gridy = logicalRow * 2;
        gbc.insets = new Insets(6, 6, 2, 6);
        gbc.gridx = 0;
        form.add(Theme.createFormLabel(l1), gbc);
        gbc.gridx = 1;
        form.add(Theme.createFormLabel(l2), gbc);

        gbc.gridy = logicalRow * 2 + 1;
        gbc.insets = new Insets(0, 6, 6, 6);
        c1.setPreferredSize(new Dimension(220, 36));
        c2.setPreferredSize(new Dimension(220, 36));
        gbc.gridx = 0;
        form.add(c1, gbc);
        gbc.gridx = 1;
        form.add(c2, gbc);
    }

    private void supprimerRdv(RendezVous r) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Supprimer définitivement ce rendez-vous de l'agenda ?",
                "Confirmation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;
        agendaService.supprimerRendezVous(r.getId());
        fermerTiroir();
        rafraichirTableAgenda();
        if (onDataChangedCallback != null) onDataChangedCallback.run();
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
                    cacheDentistes = dentistes;
                    cachePatients = patients;
                    updatingControls = true;
                    Object prev = cbDentisteAgenda.getSelectedItem();
                    cbDentisteAgenda.removeAllItems();
                    if (utilisateurConnecte instanceof Dentiste dConnecte) {
                        cbDentisteAgenda.addItem(dConnecte);
                        cbDentisteAgenda.setSelectedItem(dConnecte);
                        cbDentisteAgenda.setEnabled(false);
                    } else {
                        cbDentisteAgenda.addItem("Tous les praticiens");
                        for (Dentiste d : dentistes) {
                            cbDentisteAgenda.addItem(d);
                        }
                        if (prev != null) {
                            cbDentisteAgenda.setSelectedItem(prev);
                        }
                        cbDentisteAgenda.setEnabled(true);
                    }
                    updatingControls = false;
                    rafraichirTableAgenda();
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void rafraichirTableAgenda() {
        rafraichirTableAgenda(selectedRdv != null ? selectedRdv.getId() : null);
    }

    private void rafraichirTableAgenda(Integer selectIdAfter) {
        Object selDent = cbDentisteAgenda.getSelectedItem();
        Integer dentisteId = selDent instanceof Dentiste d ? d.getId() : null;
        int range = rangeSwitch.getSelectedIndex();
        String statutFiltre = (String) cbFiltreStatut.getSelectedItem();
        String search = txtRecherche.getText();

        SwingWorker<List<RendezVous>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<RendezVous> doInBackground() {
                Map<LocalDate, List<RendezVous>> agendaMap = agendaService.construireAgendaDentiste(dentisteId);
                List<RendezVous> list = new ArrayList<>();
                LocalDate today = LocalDate.now();
                if (range == 0) {
                    list.addAll(agendaMap.getOrDefault(today, List.of()));
                } else if (range == 1) {
                    LocalDate end = today.plusDays(7);
                    agendaMap.forEach((d, rdvs) -> {
                        if (!d.isBefore(today) && !d.isAfter(end)) {
                            list.addAll(rdvs);
                        }
                    });
                } else {
                    agendaMap.values().forEach(list::addAll);
                }

                StatutRendezVous st = null;
                if (statutFiltre != null && !"Tous statuts".equals(statutFiltre)) {
                    st = StatutRendezVous.valueOf(statutFiltre);
                }
                return agendaService.filtrerEtTrier(
                        list,
                        AgendaService.predicatParStatut(st).and(AgendaService.predicatRecherche(search)),
                        AgendaService.COMPARATEUR_CHRONOLOGIQUE
                );
            }

            @Override
            protected void done() {
                try {
                    rdvsAffiches = get();
                    tableModel.setRowCount(0);
                    for (RendezVous r : rdvsAffiches) {
                        String dateStr = r.getDateHeureDebut() != null ? r.getDateHeureDebut().toLocalDate().format(FMT_DATE) : "";
                        String horaire = r.getDateHeureDebut() != null
                                ? r.getDateHeureDebut().toLocalTime().format(FMT_TIME) + " – "
                                + r.getDateHeureFin().toLocalTime().format(FMT_TIME)
                                : "";
                        String pat = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
                        String patSub = r.getPatient() != null ? r.getPatient().getTelephone() : "";
                        String dent = r.getDentiste() != null ? "Dr. " + r.getDentiste().getNomComplet() : "Dentiste #" + r.getDentisteId();

                        tableModel.addRow(new Object[]{
                                dateStr,
                                horaire,
                                new StatusBadgeRenderer.AvatarCell(pat, patSub),
                                dent,
                                r.getMotif(),
                                r.getStatut().getLibelle()
                        });
                    }

                    mettreAJourResume();
                    if (selectIdAfter != null) {
                        for (int i = 0; i < rdvsAffiches.size(); i++) {
                            if (Objects.equals(rdvsAffiches.get(i).getId(), selectIdAfter)) {
                                tableRdv.setRowSelectionInterval(i, i);
                                ouvrirTiroirRdv(rdvsAffiches.get(i));
                                break;
                            }
                        }
                    }
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur chargement agenda : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    private void mettreAJourResume() {
        long actifs = rdvsAffiches.stream()
                .filter(r -> r.getStatut() == StatutRendezVous.PLANIFIE
                        || r.getStatut() == StatutRendezVous.CONFIRME
                        || r.getStatut() == StatutRendezVous.EN_COURS)
                .count();
        if (rdvsAffiches.isEmpty()) {
            lblAgendaSummary.setText("Aucun rendez-vous sur cette période");
        } else {
            RendezVous next = rdvsAffiches.stream()
                    .filter(r -> r.getStatut() == StatutRendezVous.PLANIFIE || r.getStatut() == StatutRendezVous.CONFIRME)
                    .findFirst()
                    .orElse(null);
            if (next != null) {
                String pat = next.getPatient() != null ? next.getPatient().getNomComplet() : "Patient";
                lblAgendaSummary.setText(actifs + " actif(s) · Prochain : " + pat
                        + " à " + next.getDateHeureDebut().toLocalTime().format(FMT_TIME));
            } else {
                lblAgendaSummary.setText(rdvsAffiches.size() + " rendez-vous affiché(s)");
            }
        }
    }

    private static boolean hasAllergy(Patient p) {
        if (p == null || p.getAllergies() == null) return false;
        String s = p.getAllergies().trim().toLowerCase();
        return !s.isEmpty() && !s.equals("aucune") && !s.equals("aucun") && !s.equals("ras") && !s.equals("-");
    }
}
