package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.CaisseService;
import ma.emsi.dentagest.service.ConsultationService;
import ma.emsi.dentagest.service.StatistiquesService;
import ma.emsi.dentagest.util.PdfExportUtils;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interface moderne de Facturation et de Caisse :
 * - 3 indicateurs KPI avec taux de recouvrement réel
 * - Bascule segmentée Factures / Journal des encaissements (tableaux pleine hauteur sans empilement)
 * - Tiroir latéral d'encaissement transactionnel JDBC avec progression visuelle, historique des paiements de la facture,
 *   référence générée dynamiquement, export PDF ouvrable et annulation réelle.
 */
public class CaissePanel extends JPanel {

    private static final DateTimeFormatter FMT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final CaisseService caisseService = new CaisseService();
    private final ConsultationService consultationService = new ConsultationService();
    private final StatistiquesService statistiquesService = new StatistiquesService();
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private final JLabel lblTotalFacture = new JLabel("0.00 MAD");
    private final JLabel lblTotalFactureMeta = new JLabel("0 facture émise");
    private final JLabel lblTotalEncaisse = new JLabel("0.00 MAD");
    private final JLabel lblTotalEncaisseMeta = new JLabel("Taux de recouvrement : 0 %");
    private final JLabel lblTotalReste = new JLabel("0.00 MAD");
    private final JLabel lblTotalResteMeta = new JLabel("Soldes en attente");

    private final SegmentedControl viewSwitch = new SegmentedControl("Factures", "Journal des encaissements");
    private final RoundedTextField txtRecherche = new RoundedTextField(20)
            .withPlaceholder("N° facture, patient, référence...")
            .withLeadingIcon(VectorIcons.of(VectorIcons.Type.SEARCH, 14, Theme.TEXT_MUTED))
            .withClearButton(true);
    private final JComboBox<String> cbFiltreStatut = new JComboBox<>(
            new String[]{"Tous statuts", "NON_PAYEE", "PARTIELLEMENT_PAYEE", "PAYEE", "ANNULEE"});

    private final CardLayout centerCards = new CardLayout();
    private final JPanel centerDeck = new JPanel(centerCards);

    private final DefaultTableModel modelFactures = new DefaultTableModel(
            new String[]{"N° Facture", "Date", "Patient", "Total", "Payé", "Reste", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableFactures = new JTable(modelFactures);

    private final DefaultTableModel modelPaiements = new DefaultTableModel(
            new String[]{"Facture", "Patient", "Date encaissement", "Mode", "Référence", "Montant"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePaiements = new JTable(modelPaiements);

    private final RoundedPanel detailDrawer = new RoundedPanel(new BorderLayout(), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
    private final JPanel facturesWorkspace = new JPanel(new BorderLayout(16, 0));

    private List<Facture> cacheFactures = new ArrayList<>();
    private List<Facture> filteredFactures = new ArrayList<>();
    private List<Paiement> cachePaiements = new ArrayList<>();
    private List<Consultation> cacheConsultations = new ArrayList<>();
    private Facture selectedFacture = null;

    // Barre d'actions toujours visible au-dessus du tableau des factures
    private final ActionBar actionBar = new ActionBar("Cliquez sur une facture dans la liste, puis choisissez une action");
    private RoundedButton btnBarEncaisser;
    private RoundedButton btnBarAnnuler;
    private RoundedTextField champMontantTiroir;

    public CaissePanel(Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());

        initialiserInterface();
        rechargerDonneesCaisse();
    }

    private void initialiserInterface() {
        // 1. Bandeau 3 KPI + Toolbar
        JPanel northStack = new JPanel(new BorderLayout(0, 14));
        northStack.setOpaque(false);

        JPanel kpiRow = new JPanel(new GridLayout(1, 3, 14, 0));
        kpiRow.setOpaque(false);
        kpiRow.add(Theme.createKpiCard("Total facturé", lblTotalFacture, lblTotalFactureMeta, VectorIcons.Type.CAISSE, Theme.PRIMARY));
        kpiRow.add(Theme.createKpiCard("Total encaissé", lblTotalEncaisse, lblTotalEncaisseMeta, VectorIcons.Type.CHECK, Theme.SUCCESS));
        kpiRow.add(Theme.createKpiCard("Reste à recouvrer", lblTotalReste, lblTotalResteMeta, VectorIcons.Type.ALERT, Theme.WARNING));

        RoundedPanel toolbar = new RoundedPanel(new BorderLayout(12, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        toolbar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        txtRecherche.setPreferredSize(new Dimension(220, 34));
        cbFiltreStatut.setPreferredSize(new Dimension(150, 34));
        left.add(viewSwitch);
        left.add(txtRecherche);
        left.add(cbFiltreStatut);

        RoundedButton btnEmettre = new RoundedButton("Émettre une facture", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY)
                .withCompactPadding(7, 15);
        btnEmettre.addActionListener(e -> ouvrirDialogueEmissionFacture());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        right.add(btnEmettre);

        toolbar.add(left, BorderLayout.CENTER);
        toolbar.add(right, BorderLayout.EAST);

        northStack.add(kpiRow, BorderLayout.NORTH);
        northStack.add(toolbar, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        // 2. Vue Factures (tableau plein écran + tiroir contextuel encaissement)
        Theme.styleTable(tableFactures);
        tableFactures.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        int[] fPrefs = {120, 118, 195, 102, 102, 102, 162};
        int[] fMins = {105, 105, 145, 90, 90, 90, 152};
        for (int i = 0; i < fPrefs.length; i++) {
            var col = tableFactures.getColumnModel().getColumn(i);
            col.setPreferredWidth(fPrefs[i]);
            col.setMinWidth(fMins[i]);
        }

        btnBarEncaisser = actionBar.addAction("Encaisser un règlement", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY,
                this::allerAuChampEncaissement);
        actionBar.addAction("Exporter PDF", VectorIcons.Type.PDF, RoundedButton.Variant.SECONDARY,
                () -> exporterFacturePdfAsynchrone(selectedFacture));
        btnBarAnnuler = actionBar.addAction("Annuler la facture", VectorIcons.Type.BAN, RoundedButton.Variant.DANGER,
                () -> annulerFacture(selectedFacture));

        RoundedPanel facturesCard = Theme.createSectionCard(
                "Factures patients",
                "1. Cliquez sur une facture   2. Utilisez les boutons juste en dessous",
                ActionBar.wrap(actionBar, Theme.createScrollPane(tableFactures)),
                null
        );

        detailDrawer.setPreferredSize(new Dimension(375, 0));
        detailDrawer.setVisible(false);

        facturesWorkspace.setOpaque(false);
        facturesWorkspace.add(facturesCard, BorderLayout.CENTER);
        facturesWorkspace.add(detailDrawer, BorderLayout.EAST);

        // 3. Vue Journal des encaissements (plein écran, pleine hauteur)
        Theme.styleTable(tablePaiements);
        tablePaiements.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        int[] pPrefs = {130, 210, 135, 140, 165, 120};
        for (int i = 0; i < pPrefs.length; i++) {
            tablePaiements.getColumnModel().getColumn(i).setPreferredWidth(pPrefs[i]);
        }

        RoundedPanel paiementsCard = Theme.createSectionCard(
                "Journal des encaissements",
                "Historique chronologique complet des règlements enregistrés en caisse",
                Theme.createScrollPane(tablePaiements),
                null
        );

        centerDeck.setOpaque(false);
        centerDeck.add(facturesWorkspace, "FACTURES");
        centerDeck.add(paiementsCard, "PAIEMENTS");
        add(centerDeck, BorderLayout.CENTER);

        // Événements
        viewSwitch.addSelectionListener(idx -> {
            cbFiltreStatut.setVisible(idx == 0);
            centerCards.show(centerDeck, idx == 0 ? "FACTURES" : "PAIEMENTS");
        });
        Theme.onTextChanged(txtRecherche, this::appliquerFiltres);
        cbFiltreStatut.addActionListener(e -> appliquerFiltres());

        tableFactures.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = tableFactures.getSelectedRow();
                if (row >= 0 && row < filteredFactures.size()) {
                    Facture f = filteredFactures.get(row);
                    ouvrirTiroirFacture(f);
                    String pat = f.getPatient() != null ? f.getPatient().getNomComplet() : "";
                    actionBar.setSelection(f.getNumeroFacture() + (pat.isEmpty() ? "" : " · " + pat)
                            + " · reste " + Theme.formatMoney(f.getResteAPayer()));
                    btnBarEncaisser.setEnabled(f.getStatut() != StatutFacture.ANNULEE
                            && f.getResteAPayer().compareTo(BigDecimal.ZERO) > 0);
                    btnBarAnnuler.setEnabled(f.getStatut() == StatutFacture.NON_PAYEE);
                } else {
                    actionBar.setSelection(null);
                }
            }
        });
    }

    public void selectionnerFactureParId(Integer factureId) {
        viewSwitch.setSelectedIndex(0, true);
        rechargerDonneesCaisse(factureId);
    }

    private void ouvrirTiroirFacture(Facture f) {
        this.selectedFacture = f;
        this.champMontantTiroir = null;
        detailDrawer.removeAll();

        List<Paiement> paiementsFacture = caisseService.listerPaiementsParFacture(f.getId());

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // En-tête facture
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);

        String patName = f.getPatient() != null ? f.getPatient().getNomComplet() : "Patient #" + f.getPatientId();
        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        JLabel lblNum = new JLabel(f.getNumeroFacture());
        lblNum.setFont(Theme.FONT_SECTION_TITLE.deriveFont(15.5f));
        lblNum.setForeground(Theme.TEXT_DARK);
        JLabel lblPat = new JLabel(patName + " · " + (f.getDateFacture() != null ? f.getDateFacture().format(FMT_DT) : ""));
        lblPat.setFont(Theme.FONT_SMALL);
        lblPat.setForeground(Theme.TEXT_MUTED);
        titles.add(lblNum);
        titles.add(lblPat);

        RoundedButton btnClose = new RoundedButton("", VectorIcons.Type.CLOSE, RoundedButton.Variant.GHOST)
                .withCompactPadding(5, 7);
        btnClose.addActionListener(e -> fermerTiroir());

        top.add(titles, BorderLayout.CENTER);
        top.add(btnClose, BorderLayout.EAST);
        content.add(top);
        content.add(Box.createVerticalStrut(10));

        // Statut + Progression de paiement
        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        statusRow.setOpaque(false);
        statusRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        PillBadge.Tone tone = switch (f.getStatut()) {
            case PAYEE -> PillBadge.Tone.SUCCESS;
            case PARTIELLEMENT_PAYEE -> PillBadge.Tone.WARNING;
            case NON_PAYEE, ANNULEE -> PillBadge.Tone.DANGER;
        };
        statusRow.add(new PillBadge(f.getStatut().getLibelle(), tone, true));
        content.add(statusRow);
        content.add(Box.createVerticalStrut(12));

        // Carte résumé montants + barre de progression
        RoundedPanel summary = new RoundedPanel(new BorderLayout(0, 8), Theme.RADIUS_MD, Theme.BG_LIGHT, Theme.BORDER_COLOR);
        summary.setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
        summary.setAlignmentX(Component.LEFT_ALIGNMENT);
        summary.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JPanel nums = new JPanel(new GridLayout(1, 3, 8, 0));
        nums.setOpaque(false);
        nums.add(makeMiniStat("Total", Theme.formatMoney(f.getMontantTotal()), Theme.TEXT_DARK));
        nums.add(makeMiniStat("Payé", Theme.formatMoney(f.getMontantPaye()), Theme.SUCCESS));
        nums.add(makeMiniStat("Reste", Theme.formatMoney(f.getResteAPayer()),
                f.getResteAPayer().compareTo(BigDecimal.ZERO) > 0 ? Theme.WARNING : Theme.TEXT_MUTED));

        int pct = 0;
        if (f.getMontantTotal().compareTo(BigDecimal.ZERO) > 0) {
            pct = f.getMontantPaye().multiply(BigDecimal.valueOf(100))
                    .divide(f.getMontantTotal(), 0, RoundingMode.HALF_UP).intValue();
        }
        JProgressBar progress = new JProgressBar(0, 100);
        progress.setValue(Math.min(100, Math.max(0, pct)));
        progress.setPreferredSize(new Dimension(0, 7));
        progress.setForeground(f.getStatut() == StatutFacture.PAYEE ? Theme.SUCCESS : Theme.PRIMARY);
        progress.setBackground(Theme.BORDER_COLOR);
        progress.setBorderPainted(false);

        summary.add(nums, BorderLayout.CENTER);
        summary.add(progress, BorderLayout.SOUTH);
        content.add(summary);
        content.add(Box.createVerticalStrut(14));

        // Formulaire d'encaissement si solde restant > 0 et non annulée
        if (f.getStatut() != StatutFacture.ANNULEE && f.getResteAPayer().compareTo(BigDecimal.ZERO) > 0) {
            JLabel lblEncTitle = new JLabel("Enregistrer un règlement (Transaction JDBC)");
            lblEncTitle.setFont(Theme.FONT_UI_SEMIBOLD);
            lblEncTitle.setForeground(Theme.TEXT_DARK);
            lblEncTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.add(lblEncTitle);
            content.add(Box.createVerticalStrut(8));

            RoundedTextField txtMontant = new RoundedTextField(f.getResteAPayer().toString());
            champMontantTiroir = txtMontant;
            txtMontant.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            txtMontant.setAlignmentX(Component.LEFT_ALIGNMENT);

            JComboBox<ModePaiement> cbMode = new JComboBox<>(ModePaiement.values());
            cbMode.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            cbMode.setAlignmentX(Component.LEFT_ALIGNMENT);

            RoundedTextField txtRef = new RoundedTextField(CaisseService.genererReferencePaiement(ModePaiement.ESPECES));
            txtRef.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            txtRef.setAlignmentX(Component.LEFT_ALIGNMENT);
            cbMode.addActionListener(e -> txtRef.setText(CaisseService.genererReferencePaiement((ModePaiement) cbMode.getSelectedItem())));

            // Raccourcis 50% / Solde intégral
            JPanel quickChips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            quickChips.setOpaque(false);
            quickChips.setAlignmentX(Component.LEFT_ALIGNMENT);
            BigDecimal half = f.getResteAPayer().divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            RoundedButton btnHalf = new RoundedButton("50 % (" + half + ")", RoundedButton.Variant.SUBTLE)
                    .withFont(Theme.FONT_SMALL_MEDIUM).withCompactPadding(3, 8);
            btnHalf.addActionListener(e -> txtMontant.setText(half.toString()));
            RoundedButton btnFull = new RoundedButton("Solde complet", RoundedButton.Variant.SOFT_PRIMARY)
                    .withFont(Theme.FONT_SMALL_MEDIUM).withCompactPadding(3, 8);
            btnFull.addActionListener(e -> txtMontant.setText(f.getResteAPayer().toString()));
            quickChips.add(btnHalf);
            quickChips.add(btnFull);

            content.add(alignLeft(Theme.createFormLabel("Montant à encaisser (MAD)")));
            content.add(Box.createVerticalStrut(4));
            content.add(txtMontant);
            content.add(Box.createVerticalStrut(5));
            content.add(quickChips);
            content.add(Box.createVerticalStrut(9));
            content.add(alignLeft(Theme.createFormLabel("Mode de règlement")));
            content.add(Box.createVerticalStrut(4));
            content.add(cbMode);
            content.add(Box.createVerticalStrut(9));
            content.add(alignLeft(Theme.createFormLabel("Référence pièce")));
            content.add(Box.createVerticalStrut(4));
            content.add(txtRef);
            content.add(Box.createVerticalStrut(12));

            RoundedButton btnValider = new RoundedButton("Encaisser le règlement", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
            btnValider.setAlignmentX(Component.LEFT_ALIGNMENT);
            btnValider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            btnValider.addActionListener(e -> encaisserPaiement(f, txtMontant, cbMode, txtRef));
            content.add(btnValider);
            content.add(Box.createVerticalStrut(16));
        }

        // Historique réel des règlements de cette facture
        JLabel lblHist = new JLabel("Règlements enregistrés (" + paiementsFacture.size() + ")");
        lblHist.setFont(Theme.FONT_UI_SEMIBOLD);
        lblHist.setForeground(Theme.TEXT_DARK);
        lblHist.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(lblHist);
        content.add(Box.createVerticalStrut(8));

        if (paiementsFacture.isEmpty()) {
            JLabel none = new JLabel("Aucun règlement encaissé pour le moment.");
            none.setFont(Theme.FONT_SMALL);
            none.setForeground(Theme.TEXT_MUTED);
            none.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.add(none);
        } else {
            for (Paiement p : paiementsFacture) {
                RoundedPanel pRow = new RoundedPanel(new BorderLayout(8, 2), Theme.RADIUS_SM, Theme.BG_LIGHT, Theme.BORDER_COLOR);
                pRow.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
                pRow.setAlignmentX(Component.LEFT_ALIGNMENT);
                pRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));

                JLabel l1 = new JLabel(Theme.formatMoney(p.getMontant()) + " · " + p.getModePaiement().getLibelle());
                l1.setFont(Theme.FONT_META_SEMIBOLD);
                l1.setForeground(Theme.TEXT_DARK);
                JLabel l2 = new JLabel((p.getDatePaiement() != null ? p.getDatePaiement().format(FMT_DT) : "")
                        + " · Réf. " + p.getReferenceTransaction());
                l2.setFont(Theme.FONT_SMALL);
                l2.setForeground(Theme.TEXT_MUTED);
                pRow.add(l1, BorderLayout.NORTH);
                pRow.add(l2, BorderLayout.SOUTH);
                content.add(pRow);
                content.add(Box.createVerticalStrut(6));
            }
        }

        content.add(Box.createVerticalGlue());

        // Footer du tiroir : PDF + Annuler
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)
        ));

        if (f.getStatut() == StatutFacture.NON_PAYEE) {
            RoundedButton btnAnnuler = new RoundedButton("Annuler facture", VectorIcons.Type.BAN, RoundedButton.Variant.DANGER)
                    .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(6, 10);
            btnAnnuler.addActionListener(e -> annulerFacture(f));
            footer.add(btnAnnuler);
        }

        RoundedButton btnPdf = new RoundedButton("Exporter PDF", VectorIcons.Type.PDF, RoundedButton.Variant.SECONDARY)
                .withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(6, 12);
        btnPdf.addActionListener(e -> exporterFacturePdfAsynchrone(f));
        footer.add(btnPdf);

        detailDrawer.add(Theme.createScrollPane(content), BorderLayout.CENTER);
        detailDrawer.add(footer, BorderLayout.SOUTH);
        detailDrawer.setVisible(true);
        facturesWorkspace.revalidate();
        facturesWorkspace.repaint();
    }

    private JPanel makeMiniStat(String label, String value, Color fg) {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 2));
        p.setOpaque(false);
        JLabel k = new JLabel(label);
        k.setFont(Theme.FONT_SMALL);
        k.setForeground(Theme.TEXT_MUTED);
        JLabel v = new JLabel(value);
        v.setFont(Theme.FONT_META_SEMIBOLD);
        v.setForeground(fg);
        p.add(k);
        p.add(v);
        return p;
    }

    /** Amène l'utilisateur directement au champ « Montant à encaisser » du volet de droite. */
    private void allerAuChampEncaissement() {
        if (champMontantTiroir == null) return;
        SwingUtilities.invokeLater(() -> {
            champMontantTiroir.scrollRectToVisible(new Rectangle(0, 0, champMontantTiroir.getWidth(),
                    champMontantTiroir.getHeight() + 260));
            champMontantTiroir.requestFocusInWindow();
            champMontantTiroir.selectAll();
        });
    }

    private JComponent alignLeft(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    private void fermerTiroir() {
        selectedFacture = null;
        tableFactures.clearSelection();
        detailDrawer.setVisible(false);
        facturesWorkspace.revalidate();
        facturesWorkspace.repaint();
    }

    private void ouvrirDialogueEmissionFacture() {
        List<Consultation> nonFacturees = caisseService.listerConsultationsNonFacturees(cacheConsultations);
        if (nonFacturees.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Toutes les consultations enregistrées disposent déjà d'une facture.\n"
                            + "Enregistrez d'abord une nouvelle consultation clinique pour émettre une facture.",
                    "Aucune consultation à facturer", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        ModernDialog dlg = new ModernDialog(
                this,
                "Émettre une facture patient",
                "Seules les consultations cliniques non encore facturées apparaissent ci-dessous.",
                540, 320
        );

        JPanel form = new JPanel(new BorderLayout(0, 12));
        form.setBackground(Color.WHITE);

        JComboBox<Consultation> cbConsult = new JComboBox<>(nonFacturees.toArray(new Consultation[0]));
        cbConsult.setPreferredSize(new Dimension(460, 38));
        cbConsult.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, sel, focus);
                if (value instanceof Consultation c) {
                    String pat = c.getPatient() != null ? c.getPatient().getNomComplet() : "Patient #" + c.getPatientId();
                    lbl.setText(pat + " — " + c.getMotif() + " (" + Theme.formatMoney(c.calculerMontantTotal()) + ")");
                }
                return lbl;
            }
        });

        RoundedPanel preview = new RoundedPanel(new BorderLayout(0, 4), Theme.RADIUS_MD, Theme.BG_LIGHT, Theme.BORDER_COLOR);
        preview.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JLabel lblPreviewTitle = new JLabel();
        lblPreviewTitle.setFont(Theme.FONT_UI_SEMIBOLD);
        lblPreviewTitle.setForeground(Theme.TEXT_DARK);
        JLabel lblPreviewDetail = new JLabel();
        lblPreviewDetail.setFont(Theme.FONT_META);
        lblPreviewDetail.setForeground(Theme.TEXT_MUTED);
        preview.add(lblPreviewTitle, BorderLayout.NORTH);
        preview.add(lblPreviewDetail, BorderLayout.CENTER);

        Runnable updatePreview = () -> {
            if (cbConsult.getSelectedItem() instanceof Consultation c) {
                BigDecimal total = c.calculerMontantTotal();
                if (total.compareTo(BigDecimal.ZERO) <= 0) total = new BigDecimal("200.00");
                lblPreviewTitle.setText("Montant à facturer : " + Theme.formatMoney(total));
                String obs = c.getObservations() != null && !c.getObservations().isBlank() ? c.getObservations() : c.getMotif();
                lblPreviewDetail.setText(c.getActesRealises().size() + " acte(s) réalisé(s) · " + obs);
            }
        };
        cbConsult.addActionListener(e -> updatePreview.run());
        updatePreview.run();

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(Theme.createFormLabel("Consultation clinique à facturer *"), BorderLayout.NORTH);
        top.add(cbConsult, BorderLayout.CENTER);

        form.add(top, BorderLayout.NORTH);
        form.add(preview, BorderLayout.CENTER);
        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnCreate = new RoundedButton("Émettre la facture", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnCreate.addActionListener(e -> {
            Consultation c = (Consultation) cbConsult.getSelectedItem();
            try {
                Facture f = caisseService.genererFactureDepuisConsultation(c);
                dlg.dispose();
                rechargerDonneesCaisse(f.getId());
                if (statusLogger != null) {
                    statusLogger.accept("Facture " + f.getNumeroFacture() + " émise (" + Theme.formatMoney(f.getMontantTotal()) + ").");
                }
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (ValidationException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnCreate);
        dlg.setVisible(true);
    }

    private void encaisserPaiement(Facture f, RoundedTextField txtMontant, JComboBox<ModePaiement> cbMode, RoundedTextField txtRef) {
        txtMontant.setError(false);
        BigDecimal montant;
        try {
            montant = new BigDecimal(txtMontant.getText().trim().replace(",", "."));
        } catch (NumberFormatException ex) {
            txtMontant.setError(true);
            JOptionPane.showMessageDialog(this, "Montant invalide. Exemple : 500.00",
                    "Saisie invalide", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            Paiement p = caisseService.enregistrerPaiement(
                    f.getId(),
                    montant,
                    (ModePaiement) cbMode.getSelectedItem(),
                    txtRef.getText().trim()
            );
            rechargerDonneesCaisse(f.getId());
            if (statusLogger != null) {
                statusLogger.accept("Paiement de " + Theme.formatMoney(p.getMontant()) + " enregistré sur " + f.getNumeroFacture());
            }
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (PaiementInvalideException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Transaction refusée", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void annulerFacture(Facture f) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Annuler définitivement la facture " + f.getNumeroFacture() + " ?",
                "Confirmation d'annulation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            caisseService.annulerFacture(f.getId());
            rechargerDonneesCaisse(f.getId());
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Annulation impossible", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void exporterFacturePdfAsynchrone(Facture f) {
        File fichierSortie = new File("exports/Facture_" + f.getNumeroFacture() + ".pdf");
        SwingWorker<File, Void> worker = new SwingWorker<>() {
            @Override
            protected File doInBackground() throws Exception {
                Consultation c = f.getConsultation();
                Dentiste d = c != null ? c.getDentiste() : null;
                return PdfExportUtils.genererFacturePdf(f, f.getPatient(), c, d, fichierSortie);
            }

            @Override
            protected void done() {
                try {
                    File out = get();
                    if (statusLogger != null) statusLogger.accept("Facture PDF générée : " + out.getName());
                    int open = JOptionPane.showConfirmDialog(CaissePanel.this,
                            "Facture exportée en PDF :\n" + out.getAbsolutePath() + "\n\nOuvrir le PDF maintenant ?",
                            "Facture PDF prête", JOptionPane.YES_NO_OPTION);
                    if (open == JOptionPane.YES_OPTION) {
                        Theme.openFileInViewer(CaissePanel.this, out);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CaissePanel.this,
                            "Erreur PDF : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    public final void rechargerDonneesCaisse() {
        rechargerDonneesCaisse(selectedFacture != null ? selectedFacture.getId() : null);
    }

    private void rechargerDonneesCaisse(Integer selectFactureId) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private BigDecimal totalFacture;
            private BigDecimal totalEncaisse;
            private BigDecimal totalReste;

            @Override
            protected Void doInBackground() {
                cacheFactures = caisseService.listerToutesLesFactures();
                cacheConsultations = consultationService.listerToutesLesConsultations();
                cachePaiements = caisseService.listerTousLesPaiements();
                totalFacture = statistiquesService.calculerChiffreAffairesTotal();
                totalEncaisse = statistiquesService.calculerTotalEncaisse();
                totalReste = statistiquesService.calculerTotalResteARecouvrer();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    lblTotalFacture.setText(Theme.formatMoney(totalFacture));
                    long actives = cacheFactures.stream().filter(f -> f.getStatut() != StatutFacture.ANNULEE).count();
                    lblTotalFactureMeta.setText(actives + " facture(s) active(s)");

                    lblTotalEncaisse.setText(Theme.formatMoney(totalEncaisse));
                    int taux = 0;
                    if (totalFacture.compareTo(BigDecimal.ZERO) > 0) {
                        taux = totalEncaisse.multiply(BigDecimal.valueOf(100))
                                .divide(totalFacture, 0, RoundingMode.HALF_UP).intValue();
                    }
                    lblTotalEncaisseMeta.setText("Taux de recouvrement : " + taux + " %");

                    lblTotalReste.setText(Theme.formatMoney(totalReste));
                    lblTotalReste.setForeground(totalReste.compareTo(BigDecimal.ZERO) > 0 ? Theme.WARNING : Theme.SUCCESS);
                    long enAttente = cacheFactures.stream()
                            .filter(f -> f.getStatut() == StatutFacture.NON_PAYEE || f.getStatut() == StatutFacture.PARTIELLEMENT_PAYEE)
                            .count();
                    lblTotalResteMeta.setText(enAttente + " facture(s) en attente");

                    appliquerFiltres();
                    if (selectFactureId != null) {
                        for (int i = 0; i < filteredFactures.size(); i++) {
                            if (Objects.equals(filteredFactures.get(i).getId(), selectFactureId)) {
                                tableFactures.setRowSelectionInterval(i, i);
                                ouvrirTiroirFacture(filteredFactures.get(i));
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void appliquerFiltres() {
        String kw = txtRecherche.getText().trim().toLowerCase();
        String statutFiltre = (String) cbFiltreStatut.getSelectedItem();

        Map<Integer, Facture> factureById = new HashMap<>();
        for (Facture f : cacheFactures) {
            factureById.put(f.getId(), f);
        }

        filteredFactures = cacheFactures.stream()
                .filter(f -> statutFiltre == null || "Tous statuts".equals(statutFiltre)
                        || f.getStatut().name().equals(statutFiltre))
                .filter(f -> kw.isEmpty()
                        || (f.getNumeroFacture() != null && f.getNumeroFacture().toLowerCase().contains(kw))
                        || (f.getPatient() != null && f.getPatient().getNomComplet().toLowerCase().contains(kw)))
                .toList();

        modelFactures.setRowCount(0);
        for (Facture f : filteredFactures) {
            String pat = f.getPatient() != null ? f.getPatient().getNomComplet() : "Patient #" + f.getPatientId();
            String dossier = f.getPatient() != null ? f.getPatient().getNumeroDossier() : "";
            modelFactures.addRow(new Object[]{
                    f.getNumeroFacture(),
                    f.getDateFacture() != null ? f.getDateFacture().format(FMT_DT) : "",
                    new StatusBadgeRenderer.AvatarCell(pat, dossier),
                    Theme.formatMoney(f.getMontantTotal()),
                    Theme.formatMoney(f.getMontantPaye()),
                    Theme.formatMoney(f.getResteAPayer()),
                    f.getStatut().getLibelle()
            });
        }

        modelPaiements.setRowCount(0);
        for (Paiement p : cachePaiements) {
            Facture fac = factureById.get(p.getFactureId());
            String numFac = fac != null ? fac.getNumeroFacture() : "Facture #" + p.getFactureId();
            String patName = fac != null && fac.getPatient() != null ? fac.getPatient().getNomComplet() : "-";

            boolean match = kw.isEmpty()
                    || numFac.toLowerCase().contains(kw)
                    || patName.toLowerCase().contains(kw)
                    || (p.getReferenceTransaction() != null && p.getReferenceTransaction().toLowerCase().contains(kw));
            if (!match) continue;

            modelPaiements.addRow(new Object[]{
                    numFac,
                    new StatusBadgeRenderer.AvatarCell(patName, ""),
                    p.getDatePaiement() != null ? p.getDatePaiement().format(FMT_DT) : "",
                    p.getModePaiement().getLibelle(),
                    p.getReferenceTransaction(),
                    Theme.formatMoney(p.getMontant())
            });
        }
    }
}
