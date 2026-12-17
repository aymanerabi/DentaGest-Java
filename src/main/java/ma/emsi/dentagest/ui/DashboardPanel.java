package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.CategorieActe;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.service.StatistiquesService;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.block.BlockBorder;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.RingPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Écran du Tableau de bord (Dashboard) de DentaGest.
 * - Sans sous-titre redondant ("Vue d'ensemble...")
 * - Étiquettes X concises sur l'histogramme sans troncature ("Consult.", "Soins", "Endo.", "Prothèse", "Paro.", "Radio.")
 * - Anneau RingPlot dé-dupliqué (légende inférieure seule, sans étiquettes redondantes autour de l'anneau)
 * - Cartes KPI compactes sans pastilles décoratives parasites et ajustement vertical complet sur écran portable.
 */
public class DashboardPanel extends JPanel {

    private final StatistiquesService statistiquesService = new StatistiquesService();
    private final Consumer<String> statusLogger;

    private final JLabel lblCaTotal = new JLabel("0.00 MAD");
    private final JLabel lblEncaisse = new JLabel("0.00 MAD");
    private final JLabel lblReste = new JLabel("0.00 MAD");
    private final JLabel lblMoyenneFacture = new JLabel("0.00 MAD");
    private final JLabel lblTotalPatients = new JLabel("0");
    private final JLabel lblTotalConsultations = new JLabel("0");

    private final JComponent resteAlertDot = new JComponent() {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);
            g2.setColor(Theme.WARNING);
            g2.fillOval(1, 3, 7, 7);
            g2.dispose();
        }
    };

    private final JPanel chartsContainer = new JPanel(new GridBagLayout());
    private final RoundedButton btnActualiser = new RoundedButton(
            "Actualiser",
            VectorIcons.Type.REFRESH,
            RoundedButton.Variant.SECONDARY
    ).withFont(Theme.FONT_META_SEMIBOLD).withCompactPadding(5, 11);

    public DashboardPanel(Consumer<String> statusLogger) {
        this.statusLogger = statusLogger;
        setLayout(new BorderLayout(12, 12));
        setBackground(Theme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(14, 24, 14, 24));
        initialiserComposants();
        rafraichirDonneesAsynchrone();
    }

    private void initialiserComposants() {
        resteAlertDot.setPreferredSize(new Dimension(10, 12));
        resteAlertDot.setToolTipText("Soldes patients en attente de recouvrement");
        resteAlertDot.setVisible(false);

        btnActualiser.addActionListener(e -> rafraichirDonneesAsynchrone());

        JPanel kpiGrid = new JPanel(new GridLayout(1, 3, 14, 0));
        kpiGrid.setOpaque(false);
        kpiGrid.add(Theme.createKpiCard("Chiffre d'affaires facturé", lblCaTotal, "Hors factures annulées"));
        kpiGrid.add(Theme.createKpiCard("Total encaissé", lblEncaisse, "Recettes perçues en caisse"));
        kpiGrid.add(Theme.createKpiCard("Reste à recouvrer", lblReste, "Soldes patients en attente", resteAlertDot));

        JPanel contextGrid = new JPanel(new GridLayout(1, 3, 14, 0));
        contextGrid.setOpaque(false);
        contextGrid.add(Theme.createKpiCard("Panier moyen", lblMoyenneFacture, "Moyenne par facture"));
        contextGrid.add(Theme.createKpiCard("Dossiers patients", lblTotalPatients, "Patients inscrits"));
        contextGrid.add(Theme.createKpiCard("Consultations", lblTotalConsultations, "Visites enregistrées"));

        chartsContainer.setOpaque(false);

        add(kpiGrid, BorderLayout.NORTH);
        add(chartsContainer, BorderLayout.CENTER);
        add(contextGrid, BorderLayout.SOUTH);
    }

    public final void rafraichirDonneesAsynchrone() {
        if (statusLogger != null) {
            statusLogger.accept("Actualisation des indicateurs en cours...");
        }

        SwingWorker<DonneesDashboard, Void> worker = new SwingWorker<>() {
            @Override
            protected DonneesDashboard doInBackground() {
                return new DonneesDashboard(
                        statistiquesService.calculerChiffreAffairesTotal(),
                        statistiquesService.calculerTotalEncaisse(),
                        statistiquesService.calculerTotalResteARecouvrer(),
                        statistiquesService.calculerMontantMoyenFacture(),
                        statistiquesService.compterPatientsTotal(),
                        statistiquesService.compterConsultationsTotal(),
                        statistiquesService.grouperEncaissementsParMode(),
                        statistiquesService.grouperRevenusParCategorieActe(),
                        statistiquesService.compterRendezVousParStatut()
                );
            }

            @Override
            protected void done() {
                try {
                    DonneesDashboard d = get();
                    lblCaTotal.setText(d.caTotal() + " MAD");
                    lblEncaisse.setText(d.encaisse() + " MAD");
                    lblReste.setText(d.reste() + " MAD");
                    lblMoyenneFacture.setText(d.moyenneFacture() + " MAD");
                    lblTotalPatients.setText(String.valueOf(d.nbPatients()));
                    lblTotalConsultations.setText(String.valueOf(d.nbConsultations()));

                    // Point d'alerte affiché uniquement s'il existe réellement un impayé à recouvrer
                    resteAlertDot.setVisible(d.reste() != null && d.reste().compareTo(BigDecimal.ZERO) > 0);

                    construireGraphiquesJFreeChart(d);
                    if (statusLogger != null) {
                        statusLogger.accept("Tableau de bord à jour.");
                    }
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    /**
     * Retourne une étiquette courte et lisible garantissant zéro troncature ("...") sur l'axe X.
     */
    public static String abrevierCategorie(CategorieActe categorie) {
        if (categorie == null) {
            return "";
        }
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void construireGraphiquesJFreeChart(DonneesDashboard d) {
        chartsContainer.removeAll();

        // 1. Histogramme plat (BarChart) avec étiquettes X concises non tronquées
        DefaultCategoryDataset datasetBar = new DefaultCategoryDataset();
        for (Map.Entry<CategorieActe, BigDecimal> entry : d.revenusParCategorie().entrySet()) {
            datasetBar.addValue(entry.getValue(), "Revenus (MAD)", abrevierCategorie(entry.getKey()));
        }
        if (d.revenusParCategorie().isEmpty()) {
            for (Map.Entry<ModePaiement, BigDecimal> entry : d.parModePaiement().entrySet()) {
                datasetBar.addValue(entry.getValue(), "Encaissements (MAD)", entry.getKey().getLibelle());
            }
        }

        JFreeChart barChart = ChartFactory.createBarChart(
                null,
                null,
                "MAD",
                datasetBar,
                PlotOrientation.VERTICAL,
                false,
                true,
                false
        );
        barChart.setBackgroundPaint(Color.WHITE);
        barChart.setAntiAlias(true);
        barChart.setTextAntiAlias(true);

        CategoryPlot barPlot = barChart.getCategoryPlot();
        barPlot.setBackgroundPaint(Color.WHITE);
        barPlot.setOutlineVisible(false);
        barPlot.setRangeGridlinePaint(Theme.TABLE_GRID);
        barPlot.setInsets(new RectangleInsets(8, 4, 4, 8));

        barPlot.getDomainAxis().setTickLabelFont(Theme.FONT_SMALL);
        barPlot.getDomainAxis().setTickLabelPaint(Theme.TEXT_SECONDARY);
        barPlot.getDomainAxis().setAxisLinePaint(Theme.BORDER_COLOR);
        barPlot.getDomainAxis().setCategoryMargin(0.22);
        barPlot.getDomainAxis().setMaximumCategoryLabelWidthRatio(1.45f);
        barPlot.getDomainAxis().setMaximumCategoryLabelLines(1);

        barPlot.getRangeAxis().setTickLabelFont(Theme.FONT_SMALL);
        barPlot.getRangeAxis().setTickLabelPaint(Theme.TEXT_MUTED);
        barPlot.getRangeAxis().setAxisLineVisible(false);
        barPlot.getRangeAxis().setLabelFont(Theme.FONT_SMALL_MEDIUM);
        barPlot.getRangeAxis().setLabelPaint(Theme.TEXT_MUTED);

        BarRenderer renderer = (BarRenderer) barPlot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setShadowVisible(false);
        renderer.setSeriesPaint(0, Theme.PRIMARY);
        renderer.setMaximumBarWidth(0.10);

        ChartPanel barChartPanel = new ChartPanel(barChart);
        barChartPanel.setBackground(Color.WHITE);
        barChartPanel.setPreferredSize(new Dimension(480, 230));
        barChartPanel.setMinimumDrawWidth(260);
        barChartPanel.setMinimumDrawHeight(160);
        barChartPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JPanel barCard = Theme.createSectionCard(
                "Chiffre d'affaires par spécialité",
                null,
                btnActualiser,
                barChartPanel,
                null
        );

        // 2. Graphique en anneau dé-dupliqué : légende inférieure seule, sans callouts autour de l'anneau
        DefaultPieDataset datasetPie = new DefaultPieDataset();
        for (Map.Entry<StatutRendezVous, Long> entry : d.rdvsParStatut().entrySet()) {
            datasetPie.setValue(entry.getKey().getLibelle() + " (" + entry.getValue() + ")", entry.getValue());
        }

        JFreeChart ringChart = ChartFactory.createRingChart(
                null,
                datasetPie,
                true,
                true,
                false
        );
        ringChart.setBackgroundPaint(Color.WHITE);
        ringChart.setAntiAlias(true);
        ringChart.setTextAntiAlias(true);

        if (ringChart.getLegend() != null) {
            ringChart.getLegend().setFrame(BlockBorder.NONE);
            ringChart.getLegend().setBackgroundPaint(Color.WHITE);
            ringChart.getLegend().setItemFont(Theme.FONT_META);
            ringChart.getLegend().setItemPaint(Theme.TEXT_DARK);
            ringChart.getLegend().setPadding(new RectangleInsets(4, 8, 6, 8));
        }

        RingPlot ringPlot = (RingPlot) ringChart.getPlot();
        ringPlot.setBackgroundPaint(Color.WHITE);
        ringPlot.setOutlineVisible(false);
        ringPlot.setShadowPaint(null);
        ringPlot.setSectionDepth(0.38);
        ringPlot.setSeparatorsVisible(true);
        ringPlot.setSeparatorPaint(Color.WHITE);
        ringPlot.setSeparatorStroke(new BasicStroke(2.2f));
        // Suppression stricte des callouts redondants autour de l'anneau (légende conservée)
        ringPlot.setLabelGenerator(null);
        ringPlot.setInsets(new RectangleInsets(8, 8, 4, 8));

        Color[] palette = {
                Theme.PRIMARY,
                Theme.SUCCESS,
                Theme.ACCENT,
                Theme.WARNING,
                new Color(148, 163, 184)
        };
        int idx = 0;
        for (Object key : datasetPie.getKeys()) {
            ringPlot.setSectionPaint((Comparable) key, palette[idx % palette.length]);
            idx++;
        }

        ChartPanel ringChartPanel = new ChartPanel(ringChart);
        ringChartPanel.setBackground(Color.WHITE);
        ringChartPanel.setPreferredSize(new Dimension(280, 230));
        ringChartPanel.setMinimumDrawWidth(200);
        ringChartPanel.setMinimumDrawHeight(160);
        ringChartPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JPanel ringCard = Theme.createSectionCard(
                "Répartition des rendez-vous",
                null,
                ringChartPanel,
                null
        );

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;
        gbc.insets = new Insets(0, 0, 0, 14);
        gbc.gridx = 0;
        gbc.weightx = 0.64;
        chartsContainer.add(barCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.36;
        gbc.insets = new Insets(0, 0, 0, 0);
        chartsContainer.add(ringCard, gbc);

        chartsContainer.revalidate();
        chartsContainer.repaint();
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
            Map<StatutRendezVous, Long> rdvsParStatut
    ) {
    }
}
