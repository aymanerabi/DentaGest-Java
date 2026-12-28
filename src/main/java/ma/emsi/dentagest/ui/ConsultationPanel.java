package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Espace clinique moderne : Consultations (Motif + Observations), actes dentaires FDI,
 * alertes allergies patient en direct, historique réel des documents médicaux et export PDF.
 */
public class ConsultationPanel extends JPanel {

    private static final DateTimeFormatter FMT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ConsultationService consultationService = new ConsultationService();
    private final PatientService patientService = new PatientService();
    private final AgendaService agendaService = new AgendaService();
    private final CaisseService caisseService = new CaisseService();
    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;
    private final Consumer<Integer> onOpenFactureInCaisse;

    private final RoundedTextField txtRecherche = new RoundedTextField(22)
            .withPlaceholder("Rechercher patient, motif, observations...")
            .withLeadingIcon(VectorIcons.of(VectorIcons.Type.SEARCH, 14, Theme.TEXT_MUTED))
            .withClearButton(true);
    private final JComboBox<Object> cbFiltreDentiste = new JComboBox<>();
    private final PillBadge lblConsultCount = new PillBadge("0 visite", PillBadge.Tone.NEUTRAL);

    private final DefaultTableModel modelConsultations = new DefaultTableModel(
            new String[]{"Patient", "Motif", "Total"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableConsultations = new JTable(modelConsultations);

    private final RoundedPanel inspectorCard = new RoundedPanel(new BorderLayout(), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
    private final SegmentedControl inspectorTabs = new SegmentedControl("Observations & Actes", "Documents PDF");
    private final JPanel inspectorHeader = new JPanel(new BorderLayout(10, 6));
    private final JPanel inspectorBody = new JPanel(new BorderLayout());

    private List<Patient> cachePatients = new ArrayList<>();
    private List<Dentiste> cacheDentistes = new ArrayList<>();
    private List<RendezVous> cacheRdvs = new ArrayList<>();
    private List<Acte> cacheCatalogueActes = new ArrayList<>();
    private List<Consultation> cacheConsultations = new ArrayList<>();
    private List<Consultation> filteredConsultations = new ArrayList<>();

    private Consultation selectedConsultation = null;
    private List<DocumentMedical> currentDocuments = List.of();
    private Optional<Facture> currentFacture = Optional.empty();

    // Barre d'actions toujours visible au-dessus du tableau
    private final ActionBar actionBar = new ActionBar("Cliquez sur une consultation, puis choisissez une action");
    private RoundedButton btnBarActe;
    private RoundedButton btnBarFacturer;
    private RoundedButton btnBarVoirFacture;
    private RoundedButton btnBarSupprimer;
    private boolean updatingControls = false;

    public ConsultationPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                             Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this(authService, utilisateurConnecte, statusLogger, onDataChangedCallback, null);
    }

    public ConsultationPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                             Consumer<String> statusLogger, Runnable onDataChangedCallback,
                             Consumer<Integer> onOpenFactureInCaisse) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;
        this.onOpenFactureInCaisse = onOpenFactureInCaisse;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());

        initialiserInterface();
        rechargerDonnees();
    }

    private void initialiserInterface() {
        // 1. Barre d'outils
        RoundedPanel toolbar = new RoundedPanel(new BorderLayout(12, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        toolbar.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        txtRecherche.setPreferredSize(new Dimension(265, 36));
        cbFiltreDentiste.setPreferredSize(new Dimension(185, 36));
        cbFiltreDentiste.setRenderer(Theme.createDentisteComboRenderer());
        left.add(txtRecherche);
        left.add(Theme.createFormLabel("Praticien"));
        left.add(cbFiltreDentiste);

        RoundedButton btnNouvelle = new RoundedButton("Nouvelle consultation", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY)
                .withCompactPadding(8, 16);
        btnNouvelle.addActionListener(e -> ouvrirDialogueNouvelleConsultation(null));

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        right.add(btnNouvelle);

        toolbar.add(left, BorderLayout.CENTER);
        toolbar.add(right, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        // 2. Liste des consultations (gauche) + Inspecteur clinique (droite)
        Theme.styleTable(tableConsultations);
        tableConsultations.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        int[] prefs = {185, 148, 126};
        int[] mins = {150, 110, 118};
        for (int i = 0; i < prefs.length; i++) {
            var col = tableConsultations.getColumnModel().getColumn(i);
            col.setPreferredWidth(prefs[i]);
            col.setMinWidth(mins[i]);
        }

        construireBarreActions();

        RoundedPanel leftCard = Theme.createSectionCard(
                "Historique des consultations",
                "1. Cliquez sur une visite   2. Utilisez les boutons juste en dessous",
                lblConsultCount,
                ActionBar.wrap(actionBar, Theme.createScrollPane(tableConsultations)),
                null
        );

        // Inspecteur clinique
        inspectorHeader.setOpaque(false);
        inspectorHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 18, 12, 18)
        ));

        JPanel tabsBar = new JPanel(new BorderLayout());
        tabsBar.setOpaque(false);
        tabsBar.setBorder(BorderFactory.createEmptyBorder(10, 18, 6, 18));
        tabsBar.add(inspectorTabs, BorderLayout.WEST);
        inspectorTabs.addSelectionListener(idx -> renderInspectorBody(idx));

        inspectorBody.setOpaque(false);
        JPanel inspectorCenter = new JPanel(new BorderLayout());
        inspectorCenter.setOpaque(false);
        inspectorCenter.add(tabsBar, BorderLayout.NORTH);
        inspectorCenter.add(inspectorBody, BorderLayout.CENTER);

        inspectorCard.add(inspectorHeader, BorderLayout.NORTH);
        inspectorCard.add(inspectorCenter, BorderLayout.CENTER);
        renderEmptyInspector();

        JPanel mainGrid = new JPanel(new GridBagLayout());
        mainGrid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.43;
        gbc.insets = new Insets(0, 0, 0, 16);
        mainGrid.add(leftCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.57;
        gbc.insets = new Insets(0, 0, 0, 0);
        mainGrid.add(inspectorCard, gbc);

        add(mainGrid, BorderLayout.CENTER);

        Theme.onTextChanged(txtRecherche, this::appliquerFiltres);
        cbFiltreDentiste.addActionListener(e -> {
            if (!updatingControls) appliquerFiltres();
        });

        tableConsultations.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = tableConsultations.getSelectedRow();
                if (row >= 0 && row < filteredConsultations.size()) {
                    Consultation c = filteredConsultations.get(row);
                    selectionnerConsultation(c);
                    String patName = c.getPatient() != null ? c.getPatient().getNomComplet() : "Patient #" + c.getPatientId();
                    String dt = c.getDateConsultation() != null ? " · " + c.getDateConsultation().format(FMT_DT) : "";
                    actionBar.setSelection(patName + dt);
                    // Ces boutons dépendent de la facture : ils s'activent quand elle est chargée
                    btnBarActe.setEnabled(false);
                    btnBarFacturer.setEnabled(false);
                    if (btnBarVoirFacture != null) btnBarVoirFacture.setEnabled(false);
                    btnBarSupprimer.setEnabled(false);
                } else {
                    actionBar.setSelection(null);
                }
            }
        });
    }

    /**
     * Boutons toujours visibles : ils agissent sur la consultation sélectionnée dans le tableau.
     */
    private void construireBarreActions() {
        actionBar.addAction("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY,
                () -> ouvrirDialogueEditionConsultation(selectedConsultation));
        btnBarActe = actionBar.addAction("Ajouter un acte", VectorIcons.Type.PLUS, RoundedButton.Variant.SOFT_PRIMARY,
                () -> ouvrirDialogueAjoutActe(selectedConsultation));
        actionBar.addAction("Ordonnance / Certificat", VectorIcons.Type.PDF, RoundedButton.Variant.SECONDARY,
                () -> inspectorTabs.setSelectedIndex(1, true));
        btnBarFacturer = actionBar.addAction("Émettre la facture", VectorIcons.Type.CAISSE, RoundedButton.Variant.SOFT_PRIMARY,
                () -> emettreFacturePourConsultation(selectedConsultation));
        if (onOpenFactureInCaisse != null) {
            btnBarVoirFacture = actionBar.addAction("Voir la facture", VectorIcons.Type.ARROW_RIGHT, RoundedButton.Variant.SECONDARY,
                    () -> currentFacture.ifPresent(f -> onOpenFactureInCaisse.accept(f.getId())));
        }
        btnBarSupprimer = actionBar.addAction("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER,
                () -> supprimerConsultation(selectedConsultation));
    }

    /** Active les boutons qui dépendent de la facture, une fois celle-ci chargée. */
    private void mettreAJourBarreFacture() {
        if (!actionBar.hasSelection() || selectedConsultation == null) return;
        boolean facturee = currentFacture.isPresent();
        btnBarActe.setEnabled(!facturee);
        btnBarFacturer.setEnabled(!facturee);
        if (btnBarVoirFacture != null) btnBarVoirFacture.setEnabled(facturee);
        btnBarSupprimer.setEnabled(!facturee);
    }

    /**
     * Ouvre la boîte de saisie clinique pré-remplie à partir d'un rendez-vous de l'agenda.
     */
    public void ouvrirNouvelleConsultationPourRdv(RendezVous rdv) {
        cachePatients = patientService.listerTousLesPatients();
        cacheDentistes = authService.listerDentistes();
        cacheRdvs = agendaService.listerTousLesRendezVous();
        cacheCatalogueActes = consultationService.listerCatalogueActes();
        cacheConsultations = consultationService.listerToutesLesConsultations();
        ouvrirDialogueNouvelleConsultation(rdv);
    }

    private void renderEmptyInspector() {
        inspectorHeader.removeAll();
        JLabel title = new JLabel("Détails de consultation");
        title.setFont(Theme.FONT_SECTION_TITLE);
        title.setForeground(Theme.TEXT_DARK);
        inspectorHeader.add(title, BorderLayout.WEST);

        inspectorBody.removeAll();
        JPanel empty = new JPanel(new GridBagLayout());
        empty.setOpaque(false);
        JLabel msg = new JLabel("Sélectionnez une consultation à gauche ou créez-en une nouvelle.");
        msg.setFont(Theme.FONT_META);
        msg.setForeground(Theme.TEXT_MUTED);
        empty.add(msg);
        inspectorBody.add(empty, BorderLayout.CENTER);
        inspectorCard.revalidate();
        inspectorCard.repaint();
    }

    private void selectionnerConsultation(Consultation c) {
        this.selectedConsultation = c;
        SwingWorker<Void, Void> w = new SwingWorker<>() {
            private List<DocumentMedical> docs;
            private Optional<Facture> fac;

            @Override
            protected Void doInBackground() {
                docs = consultationService.listerDocumentsParConsultation(c.getId());
                fac = caisseService.trouverParConsultationId(c.getId());
                return null;
            }

            @Override
            protected void done() {
                if (selectedConsultation == null || !Objects.equals(selectedConsultation.getId(), c.getId())) return;
                currentDocuments = docs != null ? docs : List.of();
                currentFacture = fac != null ? fac : Optional.empty();
                renderInspectorHeader(c);
                renderInspectorBody(inspectorTabs.getSelectedIndex());
                mettreAJourBarreFacture();
            }
        };
        w.execute();
    }

    private void renderInspectorHeader(Consultation c) {
        inspectorHeader.removeAll();
        String patName = c.getPatient() != null ? c.getPatient().getNomComplet() : "Patient #" + c.getPatientId();
        String dentName = c.getDentiste() != null ? "Dr. " + c.getDentiste().getNomComplet() : "Praticien";
        String dt = c.getDateConsultation() != null ? c.getDateConsultation().format(FMT_DT) : "";

        JPanel left = new JPanel(new BorderLayout(10, 0));
        left.setOpaque(false);
        left.add(new AvatarCircle(patName, 38), BorderLayout.WEST);

        JPanel text = new JPanel(new GridLayout(2, 1, 0, 2));
        text.setOpaque(false);
        JLabel lblNom = new JLabel(patName);
        lblNom.setFont(Theme.FONT_SECTION_TITLE.deriveFont(15.5f));
        lblNom.setForeground(Theme.TEXT_DARK);
        JLabel lblSub = new JLabel(dt + " · " + dentName);
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);
        text.add(lblNom);
        text.add(lblSub);
        left.add(text, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);
        if (currentFacture.isPresent()) {
            Facture f = currentFacture.get();
            PillBadge facBadge = new PillBadge(f.getNumeroFacture() + " · " + f.getStatut().getLibelle(),
                    f.getStatut() == StatutFacture.PAYEE ? PillBadge.Tone.SUCCESS : PillBadge.Tone.WARNING);
            right.add(facBadge);
            if (onOpenFactureInCaisse != null) {
                RoundedButton btnVoir = new RoundedButton("Voir caisse", VectorIcons.Type.ARROW_RIGHT, RoundedButton.Variant.GHOST)
                        .withFont(Theme.FONT_META_SEMIBOLD)
                        .withCompactPadding(4, 8);
                btnVoir.setHorizontalTextPosition(SwingConstants.LEFT);
                btnVoir.addActionListener(e -> onOpenFactureInCaisse.accept(f.getId()));
                right.add(btnVoir);
            }
        } else {
            RoundedButton btnFacturer = new RoundedButton("Émettre facture", VectorIcons.Type.CAISSE, RoundedButton.Variant.SOFT_PRIMARY)
                    .withFont(Theme.FONT_META_SEMIBOLD)
                    .withCompactPadding(6, 11);
            btnFacturer.addActionListener(e -> emettreFacturePourConsultation(c));
            right.add(btnFacturer);
        }

        RoundedButton btnEditConsult = new RoundedButton("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(5, 10);
        btnEditConsult.setToolTipText("Modifier le motif ou les observations");
        btnEditConsult.addActionListener(e -> ouvrirDialogueEditionConsultation(c));
        right.add(btnEditConsult);

        if (currentFacture.isEmpty()) {
            RoundedButton btnDelConsult = new RoundedButton("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER)
                    .withFont(Theme.FONT_META_SEMIBOLD)
                    .withCompactPadding(5, 10);
            btnDelConsult.setToolTipText("Supprimer cette consultation non facturée");
            btnDelConsult.addActionListener(e -> supprimerConsultation(c));
            right.add(btnDelConsult);
        }

        inspectorHeader.add(left, BorderLayout.CENTER);
        inspectorHeader.add(right, BorderLayout.EAST);
        inspectorHeader.revalidate();
        inspectorHeader.repaint();
    }

    private void renderInspectorBody(int tabIndex) {
        inspectorBody.removeAll();
        if (selectedConsultation == null) {
            renderEmptyInspector();
            return;
        }
        if (tabIndex == 0) {
            inspectorBody.add(buildObservationsAndActsTab(selectedConsultation), BorderLayout.CENTER);
        } else {
            inspectorBody.add(buildDocumentsPdfTab(selectedConsultation), BorderLayout.CENTER);
        }
        inspectorBody.revalidate();
        inspectorBody.repaint();
    }

    private JComponent buildObservationsAndActsTab(Consultation c) {
        JPanel wrap = new JPanel(new BorderLayout(0, 14));
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(8, 18, 16, 18));

        JPanel topInfo = new JPanel();
        topInfo.setOpaque(false);
        topInfo.setLayout(new BoxLayout(topInfo, BoxLayout.Y_AXIS));

        if (c.getPatient() != null && hasAllergy(c.getPatient())) {
            RoundedPanel warn = new RoundedPanel(new BorderLayout(8, 0), Theme.RADIUS_MD, Theme.DANGER_BG, Theme.DANGER_BORDER);
            warn.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            warn.setAlignmentX(Component.LEFT_ALIGNMENT);
            warn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            JLabel lblW = new JLabel("Allergie connue : " + c.getPatient().getAllergies());
            lblW.setFont(Theme.FONT_META_SEMIBOLD);
            lblW.setForeground(Theme.DANGER);
            lblW.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 14, Theme.DANGER));
            lblW.setIconTextGap(8);
            warn.add(lblW, BorderLayout.CENTER);
            topInfo.add(warn);
            topInfo.add(Box.createVerticalStrut(10));
        }

        RoundedPanel clinCard = new RoundedPanel(new GridLayout(0, 1, 0, 10), Theme.RADIUS_MD, Theme.BG_LIGHT, Theme.BORDER_COLOR);
        clinCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        clinCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        clinCard.add(makeClinicalBlock("Motif", c.getMotif()));

        String obsText = resolveObservations(c);
        clinCard.add(makeClinicalBlock("Observations",
                !obsText.isBlank() ? obsText : "Aucune observation enregistrée."));
        topInfo.add(clinCard);
        wrap.add(topInfo, BorderLayout.NORTH);

        // Tableau des actes réalisés
        DefaultTableModel actesModel = new DefaultTableModel(
                new String[]{"Code", "Acte dentaire", "Dent FDI", "Qté", "Sous-total"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (ActeRealise ar : c.getActesRealises()) {
            String code = ar.getActe() != null ? ar.getActe().getCode() : "ACT";
            String lib = ar.getActe() != null ? ar.getActe().getLibelle() : "Acte #" + ar.getActeId();
            actesModel.addRow(new Object[]{
                    code,
                    lib,
                    ar.getNumeroDent() > 0 ? "Dent " + ar.getNumeroDent() : "Global",
                    ar.getQuantite(),
                    Theme.formatMoney(ar.getSousTotal())
            });
        }

        JTable tableActes = new JTable(actesModel);
        Theme.styleTable(tableActes);
        tableActes.setRowHeight(38);
        int[] widths = {75, 220, 76, 44, 110};
        for (int i = 0; i < widths.length; i++) {
            tableActes.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        JPanel actesActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actesActions.setOpaque(false);

        JLabel lblTotal = new JLabel("Total : " + Theme.formatMoney(c.calculerMontantTotal()));
        lblTotal.setFont(Theme.FONT_UI_SEMIBOLD);
        lblTotal.setForeground(Theme.PRIMARY);

        boolean alreadyBilled = currentFacture.isPresent();
        RoundedButton btnRemoveAct = new RoundedButton("Retirer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(5, 10);
        btnRemoveAct.setEnabled(!alreadyBilled);
        if (alreadyBilled) btnRemoveAct.setToolTipText("Consultation déjà facturée — actes verrouillés");
        btnRemoveAct.addActionListener(e -> {
            int r = tableActes.getSelectedRow();
            if (r < 0 || r >= c.getActesRealises().size()) {
                JOptionPane.showMessageDialog(this, "Sélectionnez un acte dans le tableau pour le retirer.",
                        "Aucune sélection", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            ActeRealise ar = c.getActesRealises().get(r);
            if (ar.getId() != null) {
                consultationService.supprimerActeRealise(ar.getId());
            }
            rechargerDonnees(c.getId());
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        });

        RoundedButton btnAddAct = new RoundedButton("Ajouter acte", VectorIcons.Type.PLUS, RoundedButton.Variant.SOFT_PRIMARY)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(5, 10);
        btnAddAct.setEnabled(!alreadyBilled);
        if (alreadyBilled) btnAddAct.setToolTipText("Consultation déjà facturée — actes verrouillés");
        btnAddAct.addActionListener(e -> ouvrirDialogueAjoutActe(c));

        actesActions.add(lblTotal);
        actesActions.add(Box.createHorizontalStrut(6));
        actesActions.add(btnRemoveAct);
        actesActions.add(btnAddAct);

        RoundedPanel actesCard = Theme.createSectionCard(
                "Actes réalisés (" + c.getActesRealises().size() + ")",
                null,
                actesActions,
                Theme.createScrollPane(tableActes),
                null
        );
        wrap.add(actesCard, BorderLayout.CENTER);
        return wrap;
    }

    private JComponent buildDocumentsPdfTab(Consultation c) {
        JPanel wrap = new JPanel(new BorderLayout(0, 14));
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(8, 18, 16, 18));

        JPanel docsList = new JPanel();
        docsList.setLayout(new BoxLayout(docsList, BoxLayout.Y_AXIS));
        docsList.setBackground(Color.WHITE);
        docsList.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));

        if (currentDocuments.isEmpty()) {
            JLabel none = new JLabel("Aucun document PDF émis pour cette consultation.");
            none.setFont(Theme.FONT_META);
            none.setForeground(Theme.TEXT_MUTED);
            none.setBorder(BorderFactory.createEmptyBorder(8, 2, 8, 2));
            docsList.add(none);
        } else {
            for (DocumentMedical doc : currentDocuments) {
                JPanel row = new JPanel(new BorderLayout(10, 0));
                row.setOpaque(false);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                        BorderFactory.createEmptyBorder(8, 2, 8, 2)
                ));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

                boolean isOrd = doc instanceof Ordonnance;
                PillBadge typeLbl = new PillBadge(isOrd ? "Ordonnance" : "Certificat",
                        isOrd ? PillBadge.Tone.PRIMARY : PillBadge.Tone.WARNING);
                String dateStr = doc.getDateEmission() != null ? doc.getDateEmission().format(FMT_DATE) : "";
                String pathStr = doc.getCheminPdf() != null ? new File(doc.getCheminPdf()).getName() : "";

                JPanel info = new JPanel(new GridLayout(2, 1, 0, 1));
                info.setOpaque(false);
                JLabel l1 = new JLabel(pathStr.isBlank() ? doc.getTypeDocument().getLibelle() : pathStr);
                l1.setFont(Theme.FONT_META_SEMIBOLD);
                l1.setForeground(Theme.TEXT_DARK);
                JLabel l2 = new JLabel("Émis le " + dateStr);
                l2.setFont(Theme.FONT_SMALL);
                l2.setForeground(Theme.TEXT_MUTED);
                info.add(l1);
                info.add(l2);

                RoundedButton btnOpen = new RoundedButton("Ouvrir", VectorIcons.Type.EXTERNAL_LINK, RoundedButton.Variant.SECONDARY)
                        .withFont(Theme.FONT_SMALL_MEDIUM)
                        .withCompactPadding(4, 9);
                btnOpen.addActionListener(e -> {
                    if (doc.getCheminPdf() != null) {
                        Theme.openFileInViewer(this, new File(doc.getCheminPdf()));
                    }
                });

                row.add(typeLbl, BorderLayout.WEST);
                row.add(info, BorderLayout.CENTER);
                row.add(btnOpen, BorderLayout.EAST);
                docsList.add(row);
            }
        }

        RoundedPanel issuedCard = Theme.createSectionCard(
                "Documents émis (" + currentDocuments.size() + ")",
                null,
                Theme.createScrollPane(docsList),
                null
        );
        issuedCard.setPreferredSize(new Dimension(0, 150));
        wrap.add(issuedCard, BorderLayout.NORTH);

        SegmentedControl docSwitch = new SegmentedControl("Ordonnance", "Certificat médical");
        JPanel genBody = new JPanel(new CardLayout());
        genBody.setOpaque(false);

        JTextArea txtPresc = Theme.createTextArea(5, 24);
        txtPresc.setText(suggestSafePrescription(c.getPatient()));
        JPanel ordPanel = new JPanel(new BorderLayout(0, 10));
        ordPanel.setOpaque(false);
        ordPanel.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 14));
        if (c.getPatient() != null && hasAllergy(c.getPatient())) {
            JLabel lblAll = new JLabel("Attention : allergie déclarée (" + c.getPatient().getAllergies() + ") — vérifiez la posologie.");
            lblAll.setFont(Theme.FONT_SMALL_MEDIUM);
            lblAll.setForeground(Theme.DANGER);
            lblAll.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 13, Theme.DANGER));
            ordPanel.add(lblAll, BorderLayout.NORTH);
        }
        ordPanel.add(Theme.wrapTextArea(txtPresc), BorderLayout.CENTER);

        JPanel ordFoot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        ordFoot.setOpaque(false);
        RoundedButton btnGenOrd = new RoundedButton("Générer & enregistrer l'ordonnance PDF",
                VectorIcons.Type.PDF, RoundedButton.Variant.PRIMARY).withCompactPadding(7, 14);
        btnGenOrd.addActionListener(e -> exporterOrdonnancePdf(c, txtPresc.getText().trim()));
        ordFoot.add(btnGenOrd);
        ordPanel.add(ordFoot, BorderLayout.SOUTH);

        JPanel certPanel = new JPanel(new GridBagLayout());
        certPanel.setOpaque(false);
        certPanel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(5, 4, 5, 4);
        gc.weightx = 1.0;

        JSpinner spJours = new JSpinner(new SpinnerNumberModel(2, 1, 30, 1));
        spJours.setPreferredSize(new Dimension(120, 36));
        RoundedTextField txtMotifCert = new RoundedTextField("Soins bucco-dentaires nécessitant un repos médical.");
        txtMotifCert.setPreferredSize(new Dimension(260, 36));

        gc.gridx = 0; gc.gridy = 0;
        certPanel.add(Theme.createFormLabel("Durée de repos (jours)"), gc);
        gc.gridy = 1;
        certPanel.add(spJours, gc);
        gc.gridy = 2;
        certPanel.add(Theme.createFormLabel("Motif médical"), gc);
        gc.gridy = 3;
        certPanel.add(txtMotifCert, gc);

        JPanel certFoot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        certFoot.setOpaque(false);
        RoundedButton btnGenCert = new RoundedButton("Générer & enregistrer le certificat PDF",
                VectorIcons.Type.PDF, RoundedButton.Variant.PRIMARY).withCompactPadding(7, 14);
        btnGenCert.addActionListener(e -> exporterCertificatPdf(c, (Integer) spJours.getValue(), txtMotifCert.getText().trim()));
        certFoot.add(btnGenCert);

        gc.gridy = 4; gc.insets = new Insets(14, 4, 0, 4);
        certPanel.add(certFoot, gc);

        genBody.add(ordPanel, "ORD");
        genBody.add(certPanel, "CERT");

        docSwitch.addSelectionListener(idx -> {
            CardLayout cl = (CardLayout) genBody.getLayout();
            cl.show(genBody, idx == 0 ? "ORD" : "CERT");
        });

        RoundedPanel genCard = Theme.createSectionCard(
                "Émettre un nouveau document PDF",
                null,
                docSwitch,
                genBody,
                null
        );
        wrap.add(genCard, BorderLayout.CENTER);
        return wrap;
    }

    private String suggestSafePrescription(Patient p) {
        String allergies = p != null && p.getAllergies() != null ? p.getAllergies().toLowerCase() : "";
        boolean peniAllergy = allergies.contains("pénicilline") || allergies.contains("penicilline") || allergies.contains("amoxicilline");
        boolean ainsAllergy = allergies.contains("aspirine") || allergies.contains("ains");

        StringBuilder sb = new StringBuilder();
        if (peniAllergy) {
            sb.append("1. Spiramycine / Métronidazole (Birodogyl) : 1 cp 3 fois/jour pendant 6 jours (alternative sans bêta-lactamine).\n");
        } else {
            sb.append("1. Amoxicilline 1g : 1 comprimé matin et soir pendant 6 jours.\n");
        }
        if (ainsAllergy) {
            sb.append("2. Paracétamol 1000 mg : 1 comprimé toutes les 6h si douleur (sans AINS).\n");
        } else {
            sb.append("2. Paracétamol 1000 mg : 1 comprimé toutes les 6h si douleur (max 4g/j).\n");
        }
        sb.append("3. Bain de bouche Chlorhexidine 0,12 % : 2 fois/jour après brossage pendant 7 jours.");
        return sb.toString();
    }

    private JPanel makeClinicalBlock(String label, String value) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        JLabel k = new JLabel(label);
        k.setFont(Theme.FONT_SMALL_MEDIUM);
        k.setForeground(Theme.TEXT_MUTED);
        JLabel v = new JLabel("<html>" + (value != null ? value : "") + "</html>");
        v.setFont(Theme.FONT_UI_REGULAR);
        v.setForeground(Theme.TEXT_DARK);
        p.add(k, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    private void ouvrirDialogueAjoutActe(Consultation c) {
        ModernDialog dlg = new ModernDialog(
                this,
                "Ajouter un acte dentaire",
                "L'acte sera immédiatement enregistré dans la consultation #" + c.getId(),
                500, 370
        );

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.weightx = 1.0;

        JComboBox<Acte> cbActe = new JComboBox<>(cacheCatalogueActes.toArray(new Acte[0]));
        cbActe.setRenderer(Theme.createActeComboRenderer());
        JSpinner spDent = new JSpinner(new SpinnerNumberModel(0, 0, 48, 1));
        JSpinner spQte = new JSpinner(new SpinnerNumberModel(1, 1, 10, 1));
        RoundedTextField txtPrix = new RoundedTextField();
        if (cbActe.getSelectedItem() instanceof Acte a && a.getTarifBase() != null) {
            txtPrix.setText(a.getTarifBase().toString());
        }
        cbActe.addActionListener(e -> {
            if (cbActe.getSelectedItem() instanceof Acte a && a.getTarifBase() != null) {
                txtPrix.setText(a.getTarifBase().toString());
            }
        });

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        form.add(Theme.createFormLabel("Acte du catalogue *"), gbc);
        gbc.gridy = 1;
        cbActe.setPreferredSize(new Dimension(420, 38));
        form.add(cbActe, gbc);

        gbc.gridwidth = 1; gbc.weightx = 0.5;
        gbc.gridy = 2; gbc.gridx = 0;
        form.add(Theme.createFormLabel("Dent FDI (0 = Global, 11–48)"), gbc);
        gbc.gridx = 1;
        form.add(Theme.createFormLabel("Quantité"), gbc);

        gbc.gridy = 3; gbc.gridx = 0;
        spDent.setPreferredSize(new Dimension(190, 38));
        form.add(spDent, gbc);
        gbc.gridx = 1;
        spQte.setPreferredSize(new Dimension(190, 38));
        form.add(spQte, gbc);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        form.add(Theme.createFormLabel("Tarif appliqué (MAD) *"), gbc);
        gbc.gridy = 5;
        txtPrix.setPreferredSize(new Dimension(420, 38));
        form.add(txtPrix, gbc);

        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnAdd = new RoundedButton("Ajouter l'acte", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnAdd.addActionListener(e -> {
            dlg.clearError();
            Acte a = (Acte) cbActe.getSelectedItem();
            if (a == null) {
                dlg.showError("Veuillez sélectionner un acte du catalogue.");
                return;
            }
            BigDecimal prix;
            try {
                prix = new BigDecimal(txtPrix.getText().trim().replace(",", "."));
                if (prix.compareTo(BigDecimal.ZERO) < 0) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                dlg.showError("Veuillez saisir un tarif valide (ex : 450.00).");
                return;
            }
            try {
                ActeRealise ar = new ActeRealise(null, c.getId(), a.getId(),
                        (Integer) spDent.getValue(), (Integer) spQte.getValue(), prix, a.getLibelle());
                ar.setActe(a);
                consultationService.ajouterActeAConsultation(ar);
                dlg.dispose();
                rechargerDonnees(c.getId());
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (ValidationException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnAdd);
        dlg.setVisible(true);
    }

    /**
     * Dialogue spacieux de saisie d'une nouvelle consultation (Motif + Observations uniquement, aucun écrasement).
     */
    private void ouvrirDialogueNouvelleConsultation(RendezVous linkedRdv) {
        ModernDialog dlg = new ModernDialog(
                this,
                "Nouvelle consultation",
                "Renseignez le motif, vos observations et les actes dentaires réalisés.",
                760, 690
        );

        JPanel form = new JPanel();
        form.setBackground(Color.WHITE);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        JComboBox<Patient> cbPat = new JComboBox<>(cachePatients.toArray(new Patient[0]));
        cbPat.setRenderer(Theme.createPatientComboRenderer());
        JComboBox<Dentiste> cbDent = new JComboBox<>(cacheDentistes.toArray(new Dentiste[0]));
        cbDent.setRenderer(Theme.createDentisteComboRenderer());

        JComboBox<RendezVous> cbRdv = new JComboBox<>();
        cbRdv.setRenderer(Theme.createRdvComboRenderer());
        cbRdv.addItem(null);
        Set<Integer> usedRdvIds = new HashSet<>();
        for (Consultation ex : cacheConsultations) {
            if (ex.getRendezVousId() != null) usedRdvIds.add(ex.getRendezVousId());
        }
        for (RendezVous r : cacheRdvs) {
            if (r.getStatut() != StatutRendezVous.ANNULE && !usedRdvIds.contains(r.getId())) {
                cbRdv.addItem(r);
            }
        }

        if (linkedRdv != null) {
            if (linkedRdv.getPatient() != null) cbPat.setSelectedItem(linkedRdv.getPatient());
            if (linkedRdv.getDentiste() != null) cbDent.setSelectedItem(linkedRdv.getDentiste());
            if (!usedRdvIds.contains(linkedRdv.getId())) cbRdv.setSelectedItem(linkedRdv);
        } else if (utilisateurConnecte instanceof Dentiste d) {
            cbDent.setSelectedItem(d);
        }

        RoundedPanel allergyWarn = new RoundedPanel(new BorderLayout(8, 0), Theme.RADIUS_MD, Theme.DANGER_BG, Theme.DANGER_BORDER);
        allergyWarn.setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));
        allergyWarn.setAlignmentX(Component.LEFT_ALIGNMENT);
        allergyWarn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        JLabel lblAllergy = new JLabel();
        lblAllergy.setFont(Theme.FONT_META_SEMIBOLD);
        lblAllergy.setForeground(Theme.DANGER);
        lblAllergy.setIcon(VectorIcons.of(VectorIcons.Type.ALERT, 14, Theme.DANGER));
        lblAllergy.setIconTextGap(8);
        allergyWarn.add(lblAllergy, BorderLayout.CENTER);

        Runnable syncAllergy = () -> {
            Patient p = (Patient) cbPat.getSelectedItem();
            if (p != null && hasAllergy(p)) {
                lblAllergy.setText("Alerte allergie patient : " + p.getAllergies());
                allergyWarn.setVisible(true);
            } else {
                allergyWarn.setVisible(false);
            }
            form.revalidate();
        };
        cbPat.addActionListener(e -> syncAllergy.run());
        syncAllergy.run();

        RoundedTextField txtMotif = new RoundedTextField(linkedRdv != null ? linkedRdv.getMotif() : "")
                .withPlaceholder("Ex : Douleur molaire, détartrage, contrôle annuel...");

        cbRdv.addActionListener(e -> {
            if (cbRdv.getSelectedItem() instanceof RendezVous r) {
                if (r.getPatient() != null) cbPat.setSelectedItem(r.getPatient());
                if (r.getDentiste() != null) cbDent.setSelectedItem(r.getDentiste());
                if (txtMotif.getText().trim().isEmpty() && r.getMotif() != null) {
                    txtMotif.setText(r.getMotif());
                }
            }
        });

        JTextArea txtObs = Theme.createTextArea(4, 30);
        JScrollPane spObs = Theme.wrapTextArea(txtObs);
        spObs.setPreferredSize(new Dimension(680, 104));
        spObs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 114));

        // 1. Alerte allergie
        form.add(allergyWarn);
        form.add(Box.createVerticalStrut(10));

        // 2. Grille 2 colonnes (Patient / Praticien, RDV lié / Motif)
        JPanel topGrid = new JPanel(new GridLayout(2, 2, 16, 12));
        topGrid.setOpaque(false);
        topGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        topGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 134));
        topGrid.add(labeledField("Patient *", cbPat));
        topGrid.add(labeledField("Praticien *", cbDent));
        topGrid.add(labeledField("Rendez-vous lié (optionnel)", cbRdv));
        topGrid.add(labeledField("Motif de la visite *", txtMotif));
        form.add(topGrid);
        form.add(Box.createVerticalStrut(14));

        // 3. Champ unique Observations (pleine largeur, spacieux)
        JPanel obsBlock = new JPanel(new BorderLayout(0, 6));
        obsBlock.setOpaque(false);
        obsBlock.setAlignmentX(Component.LEFT_ALIGNMENT);
        obsBlock.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        obsBlock.add(Theme.createFormLabel("Observations"), BorderLayout.NORTH);
        obsBlock.add(spObs, BorderLayout.CENTER);
        form.add(obsBlock);
        form.add(Box.createVerticalStrut(16));

        // 4. Section Actes dentaires réalisés
        List<ActeRealise> draftActs = new ArrayList<>();
        DefaultTableModel draftModel = new DefaultTableModel(
                new String[]{"Acte", "Dent FDI", "Qté", "Sous-total"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        JTable draftTable = new JTable(draftModel);
        Theme.styleTable(draftTable);
        draftTable.setRowHeight(34);

        JLabel lblDraftTotal = new JLabel("Total : 0.00 MAD");
        lblDraftTotal.setFont(Theme.FONT_UI_SEMIBOLD);
        lblDraftTotal.setForeground(Theme.PRIMARY);

        JComboBox<Acte> cbAct = new JComboBox<>(cacheCatalogueActes.toArray(new Acte[0]));
        cbAct.setRenderer(Theme.createActeComboRenderer());
        JSpinner spDent = new JSpinner(new SpinnerNumberModel(0, 0, 48, 1));
        JSpinner spQte = new JSpinner(new SpinnerNumberModel(1, 1, 10, 1));
        RoundedTextField txtPrix = new RoundedTextField();
        if (cbAct.getSelectedItem() instanceof Acte a && a.getTarifBase() != null) {
            txtPrix.setText(a.getTarifBase().toString());
        }
        cbAct.addActionListener(e -> {
            if (cbAct.getSelectedItem() instanceof Acte a && a.getTarifBase() != null) {
                txtPrix.setText(a.getTarifBase().toString());
            }
        });

        Runnable refreshDraft = () -> {
            draftModel.setRowCount(0);
            BigDecimal sum = BigDecimal.ZERO;
            for (ActeRealise ar : draftActs) {
                sum = sum.add(ar.getSousTotal());
                draftModel.addRow(new Object[]{
                        ar.getActe() != null ? ar.getActe().getCode() + " · " + ar.getActe().getLibelle() : "Acte",
                        ar.getNumeroDent() > 0 ? "Dent " + ar.getNumeroDent() : "Global",
                        ar.getQuantite(),
                        Theme.formatMoney(ar.getSousTotal())
                });
            }
            lblDraftTotal.setText("Total : " + Theme.formatMoney(sum));
        };

        RoundedButton btnAddDraft = new RoundedButton("Ajouter l'acte", VectorIcons.Type.PLUS, RoundedButton.Variant.SOFT_PRIMARY)
                .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(7, 13);
        btnAddDraft.addActionListener(e -> {
            dlg.clearError();
            Acte a = (Acte) cbAct.getSelectedItem();
            if (a == null) return;
            try {
                BigDecimal prix = new BigDecimal(txtPrix.getText().trim().replace(",", "."));
                ActeRealise ar = new ActeRealise(null, null, a.getId(),
                        (Integer) spDent.getValue(), (Integer) spQte.getValue(), prix, a.getLibelle());
                ar.setActe(a);
                draftActs.add(ar);
                refreshDraft.run();
            } catch (NumberFormatException ex) {
                dlg.showError("Tarif d'acte invalide.");
            }
        });

        RoundedButton btnDelDraft = new RoundedButton("Retirer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER)
                .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(5, 10);
        btnDelDraft.addActionListener(e -> {
            int row = draftTable.getSelectedRow();
            if (row >= 0 && row < draftActs.size()) {
                draftActs.remove(row);
                refreshDraft.run();
            }
        });

        // Sélecteur d'acte aéré sur 2 lignes propres
        JPanel pickerWrap = new JPanel(new BorderLayout(0, 8));
        pickerWrap.setOpaque(false);
        pickerWrap.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        cbAct.setPreferredSize(new Dimension(640, 36));
        pickerWrap.add(cbAct, BorderLayout.NORTH);

        JPanel pickerRow2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        pickerRow2.setOpaque(false);
        spDent.setPreferredSize(new Dimension(72, 34));
        spQte.setPreferredSize(new Dimension(62, 34));
        txtPrix.setPreferredSize(new Dimension(110, 34));
        pickerRow2.add(Theme.createFormLabel("Dent FDI (0 = Global)"));
        pickerRow2.add(spDent);
        pickerRow2.add(Theme.createFormLabel("Qté"));
        pickerRow2.add(spQte);
        pickerRow2.add(Theme.createFormLabel("Tarif (MAD)"));
        pickerRow2.add(txtPrix);
        pickerRow2.add(btnAddDraft);
        pickerWrap.add(pickerRow2, BorderLayout.SOUTH);

        JPanel draftHeaderRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        draftHeaderRight.setOpaque(false);
        draftHeaderRight.add(lblDraftTotal);
        draftHeaderRight.add(btnDelDraft);

        JPanel draftBody = new JPanel(new BorderLayout(0, 6));
        draftBody.setOpaque(false);
        draftBody.add(pickerWrap, BorderLayout.NORTH);
        JScrollPane spDraft = Theme.createScrollPane(draftTable);
        spDraft.setPreferredSize(new Dimension(660, 130));
        draftBody.add(spDraft, BorderLayout.CENTER);

        RoundedPanel actsSection = Theme.createSectionCard("Actes dentaires réalisés", null, draftHeaderRight, draftBody, null);
        actsSection.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(actsSection);

        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnSave = new RoundedButton("Enregistrer la consultation", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnSave.addActionListener(e -> {
            dlg.clearError();
            Patient p = (Patient) cbPat.getSelectedItem();
            Dentiste d = (Dentiste) cbDent.getSelectedItem();
            RendezVous rdv = (RendezVous) cbRdv.getSelectedItem();
            String motif = txtMotif.getText().trim();
            String obs = txtObs.getText().trim();

            Consultation nouvelle = new Consultation(
                    null,
                    rdv != null ? rdv.getId() : null,
                    p != null ? p.getId() : null,
                    d != null ? d.getId() : null,
                    LocalDateTime.now(),
                    motif,
                    !obs.isBlank() ? obs : motif,
                    obs
            );
            nouvelle.setPatient(p);
            nouvelle.setDentiste(d);
            nouvelle.setActesRealises(new ArrayList<>(draftActs));

            try {
                Consultation saved = consultationService.enregistrerConsultation(nouvelle);
                dlg.dispose();
                rechargerDonnees(saved.getId());
                if (statusLogger != null) {
                    statusLogger.accept("Consultation enregistrée (" + Theme.formatMoney(saved.calculerMontantTotal()) + ").");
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

    private JPanel labeledField(String label, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 5));
        p.setOpaque(false);
        p.add(Theme.createFormLabel(label), BorderLayout.NORTH);
        field.setPreferredSize(new Dimension(280, 38));
        field.setMinimumSize(new Dimension(160, 36));
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void ouvrirDialogueEditionConsultation(Consultation c) {
        ModernDialog dlg = new ModernDialog(
                this,
                "Modifier la consultation",
                "Patient : " + (c.getPatient() != null ? c.getPatient().getNomComplet() : "#" + c.getPatientId()),
                560, 380
        );

        JPanel form = new JPanel();
        form.setBackground(Color.WHITE);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        RoundedTextField txtMotif = new RoundedTextField(c.getMotif() != null ? c.getMotif() : "");
        JPanel motifWrap = labeledField("Motif de la visite *", txtMotif);
        motifWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        motifWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        JTextArea txtObs = Theme.createTextArea(5, 28);
        txtObs.setText(resolveObservations(c));
        JScrollPane spObs = Theme.wrapTextArea(txtObs);
        spObs.setPreferredSize(new Dimension(480, 130));

        JPanel obsWrap = new JPanel(new BorderLayout(0, 6));
        obsWrap.setOpaque(false);
        obsWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        obsWrap.add(Theme.createFormLabel("Observations"), BorderLayout.NORTH);
        obsWrap.add(spObs, BorderLayout.CENTER);

        form.add(motifWrap);
        form.add(Box.createVerticalStrut(14));
        form.add(obsWrap);

        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnSave = new RoundedButton("Enregistrer", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnSave.addActionListener(e -> {
            dlg.clearError();
            String motif = txtMotif.getText().trim();
            String obs = txtObs.getText().trim();
            c.setMotif(motif);
            c.setObservations(obs);
            c.setDiagnostic(!obs.isBlank() ? obs : motif);
            try {
                consultationService.modifierConsultation(c);
                dlg.dispose();
                rechargerDonnees(c.getId());
                if (statusLogger != null) statusLogger.accept("Consultation #" + c.getId() + " mise à jour.");
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (ValidationException | DataAccessException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnSave);
        dlg.setVisible(true);
    }

    private void supprimerConsultation(Consultation c) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Supprimer définitivement cette consultation et ses actes associés ?",
                "Confirmation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            consultationService.supprimerConsultation(c.getId());
            selectedConsultation = null;
            renderEmptyInspector();
            rechargerDonnees(null);
            if (statusLogger != null) statusLogger.accept("Consultation supprimée.");
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (DataAccessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Suppression impossible", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void emettreFacturePourConsultation(Consultation c) {
        try {
            Facture f = caisseService.genererFactureDepuisConsultation(c);
            if (statusLogger != null) {
                statusLogger.accept("Facture " + f.getNumeroFacture() + " émise (" + Theme.formatMoney(f.getMontantTotal()) + ").");
            }
            if (onDataChangedCallback != null) onDataChangedCallback.run();
            selectionnerConsultation(c);
            if (onOpenFactureInCaisse != null) {
                int open = JOptionPane.showConfirmDialog(this,
                        "Facture " + f.getNumeroFacture() + " émise (" + Theme.formatMoney(f.getMontantTotal()) + ").\n"
                                + "Voulez-vous l'ouvrir dans la caisse pour encaisser le règlement ?",
                        "Facture émise", JOptionPane.YES_NO_OPTION);
                if (open == JOptionPane.YES_OPTION) {
                    onOpenFactureInCaisse.accept(f.getId());
                }
            }
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Information Facturation", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void exporterOrdonnancePdf(Consultation c, String prescriptions) {
        Patient patient = c.getPatient();
        Dentiste dentiste = c.getDentiste();
        if (patient == null || dentiste == null) return;

        File destination = new File("exports/Ordonnance_" + patient.getNumeroDossier() + "_" + System.currentTimeMillis() % 10000 + ".pdf");
        Ordonnance ord = new Ordonnance(null, c.getId(), patient.getId(), dentiste.getId(),
                LocalDate.now(), prescriptions, destination.getPath());
        ord.setPatient(patient);
        ord.setDentiste(dentiste);

        if (statusLogger != null) statusLogger.accept("Génération de l'ordonnance PDF...");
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
                    selectionnerConsultation(c);
                    if (statusLogger != null) statusLogger.accept("Ordonnance PDF enregistrée : " + f.getName());
                    int open = JOptionPane.showConfirmDialog(ConsultationPanel.this,
                            "Ordonnance enregistrée en base et exportée en PDF :\n" + f.getAbsolutePath() + "\n\nOuvrir le PDF maintenant ?",
                            "Ordonnance PDF prête", JOptionPane.YES_NO_OPTION);
                    if (open == JOptionPane.YES_OPTION) {
                        Theme.openFileInViewer(ConsultationPanel.this, f);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ConsultationPanel.this, cause.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void exporterCertificatPdf(Consultation c, int jours, String motif) {
        Patient patient = c.getPatient();
        Dentiste dentiste = c.getDentiste();
        if (patient == null || dentiste == null) return;

        File destination = new File("exports/Certificat_" + patient.getNumeroDossier() + "_" + System.currentTimeMillis() % 10000 + ".pdf");
        Certificat cert = new Certificat(null, c.getId(), patient.getId(), dentiste.getId(),
                LocalDate.now(), jours, motif, destination.getPath());
        cert.setPatient(patient);
        cert.setDentiste(dentiste);

        if (statusLogger != null) statusLogger.accept("Génération du certificat médical PDF...");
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
                    selectionnerConsultation(c);
                    if (statusLogger != null) statusLogger.accept("Certificat PDF enregistré : " + f.getName());
                    int open = JOptionPane.showConfirmDialog(ConsultationPanel.this,
                            "Certificat enregistré en base et exporté en PDF :\n" + f.getAbsolutePath() + "\n\nOuvrir le PDF maintenant ?",
                            "Certificat PDF prêt", JOptionPane.YES_NO_OPTION);
                    if (open == JOptionPane.YES_OPTION) {
                        Theme.openFileInViewer(ConsultationPanel.this, f);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(ConsultationPanel.this, cause.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    public final void rechargerDonnees() {
        rechargerDonnees(selectedConsultation != null ? selectedConsultation.getId() : null);
    }

    private void rechargerDonnees(Integer selectIdAfter) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() {
                cachePatients = patientService.listerTousLesPatients();
                cacheDentistes = authService.listerDentistes();
                cacheRdvs = agendaService.listerTousLesRendezVous();
                cacheCatalogueActes = consultationService.listerCatalogueActes();
                cacheConsultations = consultationService.listerToutesLesConsultations();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    updatingControls = true;
                    Object prev = cbFiltreDentiste.getSelectedItem();
                    cbFiltreDentiste.removeAllItems();
                    cbFiltreDentiste.addItem("Tous les praticiens");
                    cacheDentistes.forEach(cbFiltreDentiste::addItem);
                    if (prev != null) {
                        cbFiltreDentiste.setSelectedItem(prev);
                    } else if (utilisateurConnecte instanceof Dentiste d) {
                        cbFiltreDentiste.setSelectedItem(d);
                    }
                    updatingControls = false;

                    appliquerFiltres();
                    if (selectIdAfter != null) {
                        for (int i = 0; i < filteredConsultations.size(); i++) {
                            if (Objects.equals(filteredConsultations.get(i).getId(), selectIdAfter)) {
                                tableConsultations.setRowSelectionInterval(i, i);
                                selectionnerConsultation(filteredConsultations.get(i));
                                break;
                            }
                        }
                    } else if (!filteredConsultations.isEmpty() && selectedConsultation == null) {
                        tableConsultations.setRowSelectionInterval(0, 0);
                        selectionnerConsultation(filteredConsultations.get(0));
                    }
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void appliquerFiltres() {
        String kw = txtRecherche.getText().trim().toLowerCase();
        Object selDent = cbFiltreDentiste.getSelectedItem();
        Integer dentId = selDent instanceof Dentiste d ? d.getId() : null;

        filteredConsultations = cacheConsultations.stream()
                .filter(c -> dentId == null || Objects.equals(c.getDentisteId(), dentId))
                .filter(c -> kw.isEmpty()
                        || (c.getPatient() != null && c.getPatient().getNomComplet().toLowerCase().contains(kw))
                        || (c.getMotif() != null && c.getMotif().toLowerCase().contains(kw))
                        || resolveObservations(c).toLowerCase().contains(kw))
                .toList();

        modelConsultations.setRowCount(0);
        for (Consultation c : filteredConsultations) {
            String pat = c.getPatient() != null ? c.getPatient().getNomComplet() : "Patient #" + c.getPatientId();
            String dtStr = c.getDateConsultation() != null ? c.getDateConsultation().format(FMT_DATE) : "";
            String sub = dtStr + " · " + c.getActesRealises().size() + " acte(s)";
            modelConsultations.addRow(new Object[]{
                    new StatusBadgeRenderer.AvatarCell(pat, sub),
                    c.getMotif(),
                    Theme.formatMoney(c.calculerMontantTotal())
            });
        }
        lblConsultCount.setText(filteredConsultations.size() + (filteredConsultations.size() > 1 ? " visites" : " visite"));
    }

    private static String resolveObservations(Consultation c) {
        if (c == null) return "";
        if (c.getObservations() != null && !c.getObservations().isBlank()) return c.getObservations().trim();
        if (c.getDiagnostic() != null && !c.getDiagnostic().isBlank()) return c.getDiagnostic().trim();
        return "";
    }

    private static boolean hasAllergy(Patient p) {
        if (p == null || p.getAllergies() == null) return false;
        String s = p.getAllergies().trim().toLowerCase();
        return !s.isEmpty() && !s.equals("aucune") && !s.equals("aucun") && !s.equals("ras") && !s.equals("-");
    }
}
