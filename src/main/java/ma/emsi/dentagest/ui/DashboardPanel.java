package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.AgendaService;
import ma.emsi.dentagest.service.CaisseService;
import ma.emsi.dentagest.service.ConsultationService;
import ma.emsi.dentagest.service.StatistiquesService;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.block.BlockBorder;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.RingPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Tableau de bord temps réel adapté au rôle connecté (RBAC) :
 * - Administrateur : pilotage global financier & opérationnel du cabinet
 * - Chirurgien-Dentiste : activité clinique personnelle (mon agenda du jour, mes consultations, mes actes)
 * - Secrétaire Médicale : accueil du jour multi-praticiens, encaissements et factures à régler.
 */
public class DashboardPanel extends JPanel {

    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final StatistiquesService statistiquesService = new StatistiquesService();
    private final AgendaService agendaService = new AgendaService();
    private final CaisseService caisseService = new CaisseService();
    private final ConsultationService consultationService = new ConsultationService();

    private final Utilisateur utilisateurConnecte;
    private final Consumer<String> statusLogger;
    private final Consumer<String> onNavigateModule;
    private final Consumer<Integer> onOpenFacture;

    private final JLabel lblKpi1 = new JLabel("—");
    private final JLabel lblKpi1Meta = new JLabel("Chargement...");
    private final JLabel lblKpi2 = new JLabel("—");
    private final JLabel lblKpi2Meta = new JLabel("Chargement...");
    private final JLabel lblKpi3 = new JLabel("—");
    private final JLabel lblKpi3Meta = new JLabel("Chargement...");
    private final JLabel lblKpi4 = new JLabel("—");
    private final JLabel lblKpi4Meta = new JLabel("Chargement...");

    private final JPanel barChartHolder = new JPanel(new BorderLayout());
    private final JPanel ringChartHolder = new JPanel(new BorderLayout());
    private final JPanel todayAgendaList = new ViewportListPanel();
    private final JPanel bottomRightList = new ViewportListPanel();

    private final JComboBox<String> chartSwitch = new JComboBox<>(new String[]{
            "Par spécialité", "Par règlement", "Recettes / jour", "Recettes / mois", "Actes les plus réalisés", "Activité / dentiste"
    });
    private DonneesDashboard lastData;

    public DashboardPanel(Utilisateur utilisateurConnecte, Consumer<String> statusLogger,
                          Consumer<String> onNavigateModule, Consumer<Integer> onOpenFacture) {
        this.utilisateurConnecte = utilisateurConnecte;
        this.statusLogger = statusLogger;
        this.onNavigateModule = onNavigateModule;
        this.onOpenFacture = onOpenFacture;

        setLayout(new BorderLayout(0, 18));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());
        initialiserComposants();
        rafraichirDonneesAsynchrone();
    }

    public DashboardPanel(Consumer<String> statusLogger) {
        this(null, statusLogger, null, null);
    }

    private boolean isDentiste() {
        return utilisateurConnecte != null && utilisateurConnecte.getRole() == RoleUtilisateur.DENTISTE;
    }

    private boolean isSecretaire() {
        return utilisateurConnecte != null && utilisateurConnecte.getRole() == RoleUtilisateur.SECRETAIRE;
    }

    private void initialiserComposants() {
        // 1. Bandeau 4 KPI adapté au rôle
        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 16, 0));
        kpiGrid.setOpaque(false);

        if (isDentiste()) {
            kpiGrid.add(Theme.createKpiCard("Mes RDV du jour", lblKpi1, lblKpi1Meta, VectorIcons.Type.AGENDA, Theme.PRIMARY));
            kpiGrid.add(Theme.createKpiCard("Mes consultations", lblKpi2, lblKpi2Meta, VectorIcons.Type.CONSULTATION, Theme.ACCENT));
            kpiGrid.add(Theme.createKpiCard("Dossiers patients", lblKpi3, lblKpi3Meta, VectorIcons.Type.PATIENTS, Theme.SUCCESS));
            kpiGrid.add(Theme.createKpiCard("Actes réalisés", lblKpi4, lblKpi4Meta, VectorIcons.Type.CHECK, Theme.PRIMARY));
        } else if (isSecretaire()) {
            kpiGrid.add(Theme.createKpiCard("Accueil · RDV du jour", lblKpi1, lblKpi1Meta, VectorIcons.Type.AGENDA, Theme.PRIMARY));
            kpiGrid.add(Theme.createKpiCard("Total encaissé", lblKpi2, lblKpi2Meta, VectorIcons.Type.CHECK, Theme.SUCCESS));
            kpiGrid.add(Theme.createKpiCard("Reste à recouvrer", lblKpi3, lblKpi3Meta, VectorIcons.Type.ALERT, Theme.WARNING));
            kpiGrid.add(Theme.createKpiCard("Dossiers patients", lblKpi4, lblKpi4Meta, VectorIcons.Type.PATIENTS, Theme.ACCENT));
        } else {
            kpiGrid.add(Theme.createKpiCard("Chiffre d'affaires", lblKpi1, lblKpi1Meta, VectorIcons.Type.CAISSE, Theme.PRIMARY));
            kpiGrid.add(Theme.createKpiCard("Total encaissé", lblKpi2, lblKpi2Meta, VectorIcons.Type.CHECK, Theme.SUCCESS));
            kpiGrid.add(Theme.createKpiCard("Reste à recouvrer", lblKpi3, lblKpi3Meta, VectorIcons.Type.ALERT, Theme.WARNING));
            kpiGrid.add(Theme.createKpiCard("Agenda du jour", lblKpi4, lblKpi4Meta, VectorIcons.Type.AGENDA, Theme.ACCENT));
        }
        add(kpiGrid, BorderLayout.NORTH);

        // 2. Corps Bento
        JPanel bento = new JPanel(new GridBagLayout());
        bento.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;

        // Rangée 1 Gauche : Graphique barres
        barChartHolder.setOpaque(false);
        JPanel barHeaderRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        barHeaderRight.setOpaque(false);

        chartSwitch.setFont(Theme.FONT_META_SEMIBOLD);
        chartSwitch.setPreferredSize(new Dimension(176, 30));
        if (isSecretaire()) {
            chartSwitch.setSelectedIndex(1);
        }
        chartSwitch.addActionListener(e -> {
            if (lastData != null) {
                renderBarChart(lastData, chartSwitch.getSelectedIndex());
            }
        });

        RoundedButton btnRefresh = new RoundedButton("Actualiser", VectorIcons.Type.REFRESH, RoundedButton.Variant.GHOST)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(5, 10);
        btnRefresh.addActionListener(e -> rafraichirDonneesAsynchrone());

        if (!isDentiste()) {
            barHeaderRight.add(chartSwitch);
        }
        barHeaderRight.add(btnRefresh);

        String barTitle = isDentiste() ? "Activité par spécialité"
                : (isSecretaire() ? "Suivi des encaissements" : "Analyse financière");
        String barSub = isDentiste() ? "Actes réalisés par catégorie" : "Données en temps réel";

        RoundedPanel barCard = Theme.createSectionCard(barTitle, barSub, barHeaderRight, barChartHolder, null);

        // Rangée 1 Droite : Agenda du jour
        RoundedButton btnVoirAgenda = new RoundedButton("Voir l'agenda", VectorIcons.Type.ARROW_RIGHT, RoundedButton.Variant.GHOST)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(4, 8);
        btnVoirAgenda.setHorizontalTextPosition(SwingConstants.LEFT);
        btnVoirAgenda.addActionListener(e -> {
            if (onNavigateModule != null) onNavigateModule.accept("AGENDA");
        });

        JScrollPane spToday = Theme.createScrollPane(todayAgendaList);
        spToday.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        String agendaTitle = isDentiste() ? "Mon agenda d'aujourd'hui"
                : (isSecretaire() ? "Accueil · RDV du jour" : "Agenda d'aujourd'hui");
        String agendaSub = isDentiste() ? "Vos rendez-vous programmés ce jour" : "Rendez-vous du cabinet ce jour";
        RoundedPanel todayCard = Theme.createSectionCard(agendaTitle, agendaSub, btnVoirAgenda, spToday, null);

        // Rangée 2 Gauche : Répartition des rendez-vous
        ringChartHolder.setOpaque(false);
        RoundedPanel ringCard = Theme.createSectionCard(
                isDentiste() ? "Statut de mes rendez-vous" : "Statut des rendez-vous",
                "Répartition de l'agenda",
                ringChartHolder,
                null
        );

        // Rangée 2 Droite : Dernières consultations (Dentiste) OU Factures en attente (Admin / Secrétaire)
        String brTitle = isDentiste() ? "Mes dernières consultations" : "Factures en attente";
        String brSub = isDentiste() ? "Visites cliniques récemment enregistrées" : "Soldes patients restant à encaisser";
        String brCta = isDentiste() ? "Consultations" : "Ouvrir la caisse";
        String brTarget = isDentiste() ? "CONSULTATIONS" : "CAISSE";

        RoundedButton btnBottomRight = new RoundedButton(brCta, VectorIcons.Type.ARROW_RIGHT, RoundedButton.Variant.GHOST)
                .withFont(Theme.FONT_META_SEMIBOLD)
                .withCompactPadding(4, 8);
        btnBottomRight.setHorizontalTextPosition(SwingConstants.LEFT);
        btnBottomRight.addActionListener(e -> {
            if (onNavigateModule != null) onNavigateModule.accept(brTarget);
        });

        JScrollPane spBottomRight = Theme.createScrollPane(bottomRightList);
        spBottomRight.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        RoundedPanel bottomRightCard = Theme.createSectionCard(brTitle, brSub, btnBottomRight, spBottomRight, null);

        barCard.setPreferredSize(new Dimension(10, 10));
        todayCard.setPreferredSize(new Dimension(10, 10));
        ringCard.setPreferredSize(new Dimension(10, 10));
        bottomRightCard.setPreferredSize(new Dimension(10, 10));

        gbc.gridy = 0;
        gbc.weighty = 0.56;
        gbc.gridx = 0;
        gbc.weightx = 0.58;
        gbc.insets = new Insets(0, 0, 16, 16);
        bento.add(barCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 16, 0);
        bento.add(todayCard, gbc);

        gbc.gridy = 1;
        gbc.weighty = 0.44;
        gbc.gridx = 0;
        gbc.weightx = 0.40;
        gbc.insets = new Insets(0, 0, 0, 16);
        bento.add(ringCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.60;
        gbc.insets = new Insets(0, 0, 0, 0);
        bento.add(bottomRightCard, gbc);

        add(bento, BorderLayout.CENTER);
    }

    public final void rafraichirDonneesAsynchrone() {
        if (statusLogger != null) {
            statusLogger.accept("Actualisation du tableau de bord...");
        }

        SwingWorker<DonneesDashboard, Void> worker = new SwingWorker<>() {
            @Override
            protected DonneesDashboard doInBackground() {
                Integer myDentistId = isDentiste() && utilisateurConnecte != null ? utilisateurConnecte.getId() : null;
                LocalDate aujourdhui = LocalDate.now();

                // Charge chaque table UNE SEULE FOIS par rafraîchissement
                List<RendezVous> tousRdvs = agendaService.listerTousLesRendezVous();
                List<Consultation> toutesConsults = consultationService.listerToutesLesConsultations();
                List<Facture> toutesFactures = caisseService.listerToutesLesFactures();
                List<Paiement> tousPaiements = caisseService.listerTousLesPaiements();
                int nbPatients = statistiquesService.compterPatientsTotal();

                List<RendezVous> rdvsJour = tousRdvs.stream()
                        .filter(r -> r.getDateHeureDebut() != null
                                && r.getDateHeureDebut().toLocalDate().equals(aujourdhui))
                        .filter(r -> myDentistId == null || Objects.equals(r.getDentisteId(), myDentistId))
                        .sorted(Comparator.comparing(RendezVous::getDateHeureDebut))
                        .toList();

                List<Consultation> mesConsults = myDentistId != null
                        ? toutesConsults.stream().filter(c -> Objects.equals(c.getDentisteId(), myDentistId)).toList()
                        : toutesConsults;

                List<RendezVous> rdvsCible = myDentistId != null
                        ? tousRdvs.stream().filter(r -> Objects.equals(r.getDentisteId(), myDentistId)).toList()
                        : tousRdvs;

                Map<CategorieActe, BigDecimal> revenusCat =
                        StatistiquesService.grouperRevenusParCategorieActe(mesConsults);
                Map<StatutRendezVous, Long> rdvsStatut =
                        StatistiquesService.compterRendezVousParStatut(rdvsCible);

                BigDecimal myProduction = mesConsults.stream()
                        .map(Consultation::calculerMontantTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                List<Facture> impayees = toutesFactures.stream()
                        .filter(f -> f.getStatut() == StatutFacture.NON_PAYEE
                                || f.getStatut() == StatutFacture.PARTIELLEMENT_PAYEE)
                        .toList();

                return new DonneesDashboard(
                        StatistiquesService.calculerChiffreAffairesTotal(toutesFactures),
                        StatistiquesService.calculerTotalEncaisse(tousPaiements),
                        StatistiquesService.calculerTotalResteARecouvrer(toutesFactures),
                        StatistiquesService.calculerMontantMoyenFacture(toutesFactures),
                        nbPatients,
                        toutesConsults.size(),
                        StatistiquesService.grouperEncaissementsParMode(tousPaiements),
                        revenusCat,
                        StatistiquesService.grouperRecettesParJour(tousPaiements),
                        StatistiquesService.grouperRecettesParMois(tousPaiements),
                        StatistiquesService.compterActesLesPlusRealises(mesConsults),
                        StatistiquesService.grouperActiviteParDentiste(toutesConsults),
                        rdvsStatut,
                        rdvsJour,
                        impayees,
                        mesConsults,
                        myProduction
                );
            }

            @Override
            protected void done() {
                try {
                    DonneesDashboard d = get();
                    lastData = d;

                    long actifsJour = d.rdvsJour().stream()
                            .filter(r -> r.getStatut() != StatutRendezVous.ANNULE)
                            .count();
                    long confirmesJour = d.rdvsJour().stream()
                            .filter(r -> r.getStatut() == StatutRendezVous.CONFIRME)
                            .count();
                    int taux = 0;
                    if (d.caTotal().compareTo(BigDecimal.ZERO) > 0) {
                        taux = d.encaisse().multiply(BigDecimal.valueOf(100))
                                .divide(d.caTotal(), 0, RoundingMode.HALF_UP).intValue();
                    }

                    if (isDentiste()) {
                        lblKpi1.setText(actifsJour + " RDV");
                        lblKpi1Meta.setText(confirmesJour + " confirmé(s) aujourd'hui");

                        lblKpi2.setText(String.valueOf(d.mesConsultations().size()));
                        lblKpi2Meta.setText("Visites cliniques réalisées");

                        lblKpi3.setText(String.valueOf(d.nbPatients()));
                        lblKpi3Meta.setText("Patients enregistrés au cabinet");

                        lblKpi4.setText(Theme.formatMoney(d.maProduction()));
                        lblKpi4Meta.setText("Total de vos actes réalisés");
                    } else if (isSecretaire()) {
                        lblKpi1.setText(actifsJour + " RDV");
                        lblKpi1Meta.setText(confirmesJour + " confirmé(s) · " + (actifsJour - confirmesJour) + " à confirmer");

                        lblKpi2.setText(Theme.formatMoney(d.encaisse()));
                        lblKpi2Meta.setText("Taux de recouvrement : " + taux + " %");

                        lblKpi3.setText(Theme.formatMoney(d.reste()));
                        lblKpi3.setForeground(d.reste().compareTo(BigDecimal.ZERO) > 0 ? Theme.WARNING : Theme.SUCCESS);
                        lblKpi3Meta.setText(d.impayees().isEmpty()
                                ? "Toutes les factures sont soldées"
                                : d.impayees().size() + " facture(s) à encaisser");

                        lblKpi4.setText(String.valueOf(d.nbPatients()));
                        lblKpi4Meta.setText("Dossiers patients actifs");
                    } else {
                        lblKpi1.setText(Theme.formatMoney(d.caTotal()));
                        lblKpi1Meta.setText(d.nbConsultations() + " visites · Moy. "
                                + d.moyenneFacture().setScale(0, RoundingMode.HALF_UP) + " MAD");

                        lblKpi2.setText(Theme.formatMoney(d.encaisse()));
                        lblKpi2Meta.setText("Taux de recouvrement : " + taux + " %");

                        lblKpi3.setText(Theme.formatMoney(d.reste()));
                        lblKpi3.setForeground(d.reste().compareTo(BigDecimal.ZERO) > 0 ? Theme.WARNING : Theme.SUCCESS);
                        lblKpi3Meta.setText(d.impayees().isEmpty()
                                ? "Toutes les factures sont soldées"
                                : d.impayees().size() + " facture(s) en attente");

                        lblKpi4.setText(actifsJour + " RDV");
                        lblKpi4Meta.setText(d.nbPatients() + " dossiers patients enregistrés");
                    }

                    int modeIdx = isDentiste() ? 0 : chartSwitch.getSelectedIndex();
                    renderBarChart(d, modeIdx);
                    renderRingChart(d);
                    renderTodayAgenda(d.rdvsJour());
                    if (isDentiste()) {
                        renderRecentConsultations(d.mesConsultations());
                    } else {
                        renderUnpaidInvoices(d.impayees());
                    }

                    if (statusLogger != null) {
                        statusLogger.accept("Tableau de bord synchronisé avec la base SQL.");
                    }
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur tableau de bord : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    public static String abrevierCategorie(CategorieActe categorie) {
        if (categorie == null) return "";
        return switch (categorie) {
            case CONSULTATION -> "Consult.";
            case SOINS_CONSERVATEURS -> "Soins";
            case ENDODONTIE -> "Endo.";
            case CHIRURGIE -> "Chirurgie";
            case PROTHESE -> "Prothèse";
            case PARODONTOLOGIE -> "Paro.";
            case ORTHODONTIE -> "Ortho.";
            case RADIOLOGIE -> "Radio.";
        };
    }

    private void renderBarChart(DonneesDashboard d, int modeIdx) {
        barChartHolder.removeAll();

        DefaultCategoryDataset datasetBar = new DefaultCategoryDataset();
        switch (modeIdx) {
            case 1 -> d.parModePaiement().forEach((k, v) -> datasetBar.addValue(v, "Encaissements", k.getLibelle()));
            case 2 -> d.recettesParJour().forEach((k, v) -> datasetBar.addValue(v, "Recettes/jour", k));
            case 3 -> d.recettesParMois().forEach((k, v) -> datasetBar.addValue(v, "Recettes/mois", k));
            case 4 -> d.topActes().forEach((k, v) -> {
                String shortLabel = k.length() > 14 ? k.substring(0, 14) + "…" : k;
                datasetBar.addValue(v, "Actes", shortLabel);
            });
            case 5 -> d.activiteParDentiste().forEach((k, v) -> datasetBar.addValue(v, "Production", k));
            default -> d.revenusParCategorie().forEach((k, v) -> datasetBar.addValue(v, "Revenus", abrevierCategorie(k)));
        }

        JFreeChart barChart = ChartFactory.createBarChart(
                null, null, null, datasetBar,
                PlotOrientation.VERTICAL, false, true, false
        );
        barChart.setBackgroundPaint(Color.WHITE);
        barChart.setAntiAlias(true);
        barChart.setTextAntiAlias(true);

        CategoryPlot plot = barChart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setOutlineVisible(false);
        plot.setRangeGridlinePaint(Theme.BORDER_COLOR);
        plot.setRangeGridlineStroke(new BasicStroke(0.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{4f, 4f}, 0f));
        plot.setInsets(new RectangleInsets(12, 8, 6, 12));

        plot.getDomainAxis().setTickLabelFont(Theme.FONT_SMALL_MEDIUM);
        plot.getDomainAxis().setTickLabelPaint(Theme.TEXT_SECONDARY);
        plot.getDomainAxis().setAxisLinePaint(Theme.BORDER_COLOR);
        plot.getDomainAxis().setCategoryMargin(0.26);
        plot.getDomainAxis().setMaximumCategoryLabelWidthRatio(1.5f);

        plot.getRangeAxis().setTickLabelFont(Theme.FONT_SMALL);
        plot.getRangeAxis().setTickLabelPaint(Theme.TEXT_MUTED);
        plot.getRangeAxis().setAxisLineVisible(false);
        plot.getRangeAxis().setUpperMargin(0.18);

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setShadowVisible(false);
        renderer.setSeriesPaint(0, modeIdx == 0 ? Theme.PRIMARY : new Color(14, 116, 144));
        renderer.setMaximumBarWidth(0.11);
        renderer.setDefaultItemLabelsVisible(true);
        renderer.setDefaultItemLabelFont(Theme.FONT_SMALL_MEDIUM);
        renderer.setDefaultItemLabelPaint(Theme.TEXT_SECONDARY);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator("{2}", new DecimalFormat("#,##0")));

        ChartPanel cp = new ChartPanel(barChart);
        cp.setBackground(Color.WHITE);
        cp.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        cp.setMinimumDrawWidth(260);
        cp.setMinimumDrawHeight(150);
        barChartHolder.add(cp, BorderLayout.CENTER);
        barChartHolder.revalidate();
        barChartHolder.repaint();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void renderRingChart(DonneesDashboard d) {
        ringChartHolder.removeAll();

        DefaultPieDataset datasetPie = new DefaultPieDataset();
        for (Map.Entry<StatutRendezVous, Long> entry : d.rdvsParStatut().entrySet()) {
            datasetPie.setValue(entry.getKey().getLibelle() + " (" + entry.getValue() + ")", entry.getValue());
        }

        JFreeChart ringChart = ChartFactory.createRingChart(null, datasetPie, true, true, false);
        ringChart.setBackgroundPaint(Color.WHITE);
        ringChart.setAntiAlias(true);
        ringChart.setTextAntiAlias(true);

        if (ringChart.getLegend() != null) {
            ringChart.getLegend().setPosition(RectangleEdge.RIGHT);
            ringChart.getLegend().setFrame(BlockBorder.NONE);
            ringChart.getLegend().setBackgroundPaint(Color.WHITE);
            ringChart.getLegend().setItemFont(Theme.FONT_META);
            ringChart.getLegend().setItemPaint(Theme.TEXT_SECONDARY);
            ringChart.getLegend().setPadding(new RectangleInsets(4, 8, 4, 12));
        }

        RingPlot plot = (RingPlot) ringChart.getPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setOutlineVisible(false);
        plot.setShadowPaint(null);
        plot.setSectionDepth(0.36);
        plot.setSeparatorsVisible(true);
        plot.setSeparatorPaint(Color.WHITE);
        plot.setSeparatorStroke(new BasicStroke(2.4f));
        plot.setLabelGenerator(null);
        plot.setInsets(new RectangleInsets(6, 6, 6, 6));

        Color[] palette = {
                Theme.PRIMARY,
                Theme.SUCCESS,
                Theme.WARNING,
                new Color(14, 165, 233),
                Theme.DANGER
        };
        int idx = 0;
        for (Object key : datasetPie.getKeys()) {
            plot.setSectionPaint((Comparable) key, palette[idx % palette.length]);
            idx++;
        }

        ChartPanel cp = new ChartPanel(ringChart);
        cp.setBackground(Color.WHITE);
        cp.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        cp.setMinimumDrawWidth(200);
        cp.setMinimumDrawHeight(140);
        ringChartHolder.add(cp, BorderLayout.CENTER);
        ringChartHolder.revalidate();
        ringChartHolder.repaint();
    }

    private void renderTodayAgenda(List<RendezVous> rdvsJour) {
        todayAgendaList.removeAll();
        if (rdvsJour == null || rdvsJour.isEmpty()) {
            todayAgendaList.add(createEmptyRow("Aucun rendez-vous programmé aujourd'hui."));
        } else {
            for (RendezVous r : rdvsJour) {
                JPanel row = new JPanel(new BorderLayout(12, 0));
                row.setOpaque(false);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                        BorderFactory.createEmptyBorder(10, 2, 10, 2)
                ));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

                String time = r.getDateHeureDebut() != null ? r.getDateHeureDebut().toLocalTime().toString() : "--:--";
                JLabel timeLbl = new JLabel(time);
                timeLbl.setFont(Theme.FONT_META_SEMIBOLD);
                timeLbl.setForeground(Theme.PRIMARY);
                timeLbl.setPreferredSize(new Dimension(46, 20));

                JPanel info = new JPanel(new GridLayout(2, 1, 0, 1));
                info.setOpaque(false);
                String patName = r.getPatient() != null ? r.getPatient().getNomComplet() : "Patient #" + r.getPatientId();
                JLabel lblPat = new JLabel(patName);
                lblPat.setFont(Theme.FONT_UI_SEMIBOLD);
                lblPat.setForeground(Theme.TEXT_DARK);

                JLabel lblMotif = new JLabel(r.getMotif());
                lblMotif.setFont(Theme.FONT_SMALL);
                lblMotif.setForeground(Theme.TEXT_MUTED);
                info.add(lblPat);
                info.add(lblMotif);

                PillBadge.Tone tone = switch (r.getStatut()) {
                    case CONFIRME, TERMINE -> PillBadge.Tone.SUCCESS;
                    case PLANIFIE, EN_COURS -> PillBadge.Tone.WARNING;
                    case ANNULE, PATIENT_ABSENT -> PillBadge.Tone.DANGER;
                };
                PillBadge statusLbl = new PillBadge(r.getStatut().getLibelle(), tone);

                row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                row.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        if (onNavigateModule != null) onNavigateModule.accept("AGENDA");
                    }
                });

                row.add(timeLbl, BorderLayout.WEST);
                row.add(info, BorderLayout.CENTER);
                row.add(statusLbl, BorderLayout.EAST);
                todayAgendaList.add(row);
            }
        }
        todayAgendaList.revalidate();
        todayAgendaList.repaint();
    }

    private void renderRecentConsultations(List<Consultation> consults) {
        bottomRightList.removeAll();
        if (consults == null || consults.isEmpty()) {
            bottomRightList.add(createEmptyRow("Aucune consultation enregistrée."));
        } else {
            int max = Math.min(5, consults.size());
            for (int i = 0; i < max; i++) {
                Consultation c = consults.get(i);
                JPanel row = new JPanel(new BorderLayout(12, 0));
                row.setOpaque(false);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                        BorderFactory.createEmptyBorder(9, 2, 9, 2)
                ));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

                String patName = c.getPatient() != null ? c.getPatient().getNomComplet() : "Patient #" + c.getPatientId();
                String dt = c.getDateConsultation() != null ? c.getDateConsultation().toLocalDate().format(FMT_DATE) : "";

                JPanel info = new JPanel(new GridLayout(2, 1, 0, 1));
                info.setOpaque(false);
                JLabel lblPat = new JLabel(patName);
                lblPat.setFont(Theme.FONT_UI_SEMIBOLD);
                lblPat.setForeground(Theme.TEXT_DARK);
                JLabel lblSub = new JLabel(dt + " · " + c.getMotif());
                lblSub.setFont(Theme.FONT_SMALL);
                lblSub.setForeground(Theme.TEXT_MUTED);
                info.add(lblPat);
                info.add(lblSub);

                JLabel lblAmt = new JLabel(Theme.formatMoney(c.calculerMontantTotal()));
                lblAmt.setFont(Theme.FONT_UI_SEMIBOLD);
                lblAmt.setForeground(Theme.PRIMARY);

                row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                row.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        if (onNavigateModule != null) onNavigateModule.accept("CONSULTATIONS");
                    }
                });

                row.add(new AvatarCircle(patName, 32), BorderLayout.WEST);
                row.add(info, BorderLayout.CENTER);
                row.add(lblAmt, BorderLayout.EAST);
                bottomRightList.add(row);
            }
        }
        bottomRightList.revalidate();
        bottomRightList.repaint();
    }

    private void renderUnpaidInvoices(List<Facture> impayees) {
        bottomRightList.removeAll();
        if (impayees == null || impayees.isEmpty()) {
            bottomRightList.add(createEmptyRow("Aucune facture en attente de règlement."));
        } else {
            for (Facture f : impayees) {
                JPanel row = new JPanel(new BorderLayout(12, 0));
                row.setOpaque(false);
                row.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                        BorderFactory.createEmptyBorder(9, 2, 9, 2)
                ));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

                String patName = f.getPatient() != null ? f.getPatient().getNomComplet() : "Patient #" + f.getPatientId();
                JPanel info = new JPanel(new GridLayout(2, 1, 0, 1));
                info.setOpaque(false);
                JLabel lblNum = new JLabel(patName);
                lblNum.setFont(Theme.FONT_UI_SEMIBOLD);
                lblNum.setForeground(Theme.TEXT_DARK);
                JLabel lblSub = new JLabel(f.getNumeroFacture() + " · Total " + Theme.formatMoney(f.getMontantTotal()));
                lblSub.setFont(Theme.FONT_SMALL);
                lblSub.setForeground(Theme.TEXT_MUTED);
                info.add(lblNum);
                info.add(lblSub);

                JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
                right.setOpaque(false);
                JLabel lblResteRow = new JLabel(Theme.formatMoney(f.getResteAPayer()));
                lblResteRow.setFont(Theme.FONT_UI_SEMIBOLD);
                lblResteRow.setForeground(Theme.WARNING);

                PillBadge.Tone tone = f.getStatut() == StatutFacture.NON_PAYEE
                        ? PillBadge.Tone.DANGER : PillBadge.Tone.WARNING;
                PillBadge badge = new PillBadge(f.getStatut().getLibelle(), tone);

                right.add(lblResteRow);
                right.add(badge);

                row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                row.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        if (onOpenFacture != null) {
                            onOpenFacture.accept(f.getId());
                        } else if (onNavigateModule != null) {
                            onNavigateModule.accept("CAISSE");
                        }
                    }
                });

                row.add(new AvatarCircle(patName, 32), BorderLayout.WEST);
                row.add(info, BorderLayout.CENTER);
                row.add(right, BorderLayout.EAST);
                bottomRightList.add(row);
            }
        }
        bottomRightList.revalidate();
        bottomRightList.repaint();
    }

    private JPanel createEmptyRow(String text) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(28, 12, 28, 12));
        JLabel lbl = new JLabel(text);
        lbl.setFont(Theme.FONT_META);
        lbl.setForeground(Theme.TEXT_MUTED);
        p.add(lbl);
        return p;
    }

    private static final class ViewportListPanel extends JPanel implements Scrollable {
        ViewportListPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) { return 16; }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) { return 48; }

        @Override
        public boolean getScrollableTracksViewportWidth() { return true; }

        @Override
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private record DonneesDashboard(
            BigDecimal caTotal,
            BigDecimal encaisse,
            BigDecimal reste,
            BigDecimal moyenneFacture,
            int nbPatients,
            int nbConsultations,
            Map<ModePaiement, BigDecimal> parModePaiement,
            Map<CategorieActe, BigDecimal> revenusParCategorie,
            Map<String, BigDecimal> recettesParJour,
            Map<String, BigDecimal> recettesParMois,
            Map<String, Long> topActes,
            Map<String, BigDecimal> activiteParDentiste,
            Map<StatutRendezVous, Long> rdvsParStatut,
            List<RendezVous> rdvsJour,
            List<Facture> impayees,
            List<Consultation> mesConsultations,
            BigDecimal maProduction
    ) {
    }
}
