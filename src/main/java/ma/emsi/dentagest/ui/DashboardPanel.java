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
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Écran du Tableau de bord (Dashboard) de DentaGest.
 * Présente les indicateurs financiers et les graphiques JFreeChart (Histogramme plat et Anneau RingPlot)
 * calculés de manière asynchrone via {@link SwingWorker} et les Streams Java.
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

    private final JPanel chartsContainer = new JPanel(new GridLayout(1, 2, 16, 16));

    public DashboardPanel(Consumer<String> statusLogger) {
        this.statusLogger = statusLogger;
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        initialiserComposants();
        rafraichirDonneesAsynchrone();
    }

    private void initialiserComposants() {
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);

        JLabel lblSousTitre = new JLabel("Vue d'ensemble des indicateurs financiers et de l'activité clinique");
        lblSousTitre.setFont(UITheme.FONT_REGULAR);
        lblSousTitre.setForeground(UITheme.TEXT_MUTED);

        JButton btnActualiser = UITheme.creerBoutonAvecIcone("Actualiser", VectorIcons.Type.REFRESH, UITheme.TEXT_MUTED);
        btnActualiser.addActionListener(e -> rafraichirDonneesAsynchrone());

        topBar.add(lblSousTitre, BorderLayout.WEST);
        topBar.add(btnActualiser, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 14, 14));
        kpiGrid.setOpaque(false);
        kpiGrid.add(UITheme.creerCarteKpi("Chiffre d'affaires facturé", lblCaTotal, "Cumul hors factures annulées", UITheme.PRIMARY));
        kpiGrid.add(UITheme.creerCarteKpi("Total encaissé", lblEncaisse, "Recettes perçues en caisse", UITheme.SUCCESS));
        kpiGrid.add(UITheme.creerCarteKpi("Reste à recouvrer", lblReste, "Soldes patients en attente", UITheme.WARNING));
        kpiGrid.add(UITheme.creerCarteKpi("Panier moyen par facture", lblMoyenneFacture, "Moyenne calculée via Java Stream", UITheme.ACCENT));
        kpiGrid.add(UITheme.creerCarteKpi("Dossiers patients", lblTotalPatients, "Patients inscrits au cabinet", UITheme.PRIMARY));
        kpiGrid.add(UITheme.creerCarteKpi("Consultations réalisées", lblTotalConsultations, "Visites cliniques enregistrées", UITheme.SUCCESS));

        chartsContainer.setOpaque(false);

        JPanel centerPanel = new JPanel(new BorderLayout(16, 16));
        centerPanel.setOpaque(false);
        centerPanel.add(kpiGrid, BorderLayout.NORTH);
        centerPanel.add(chartsContainer, BorderLayout.CENTER);

        add(centerPanel, BorderLayout.CENTER);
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void construireGraphiquesJFreeChart(DonneesDashboard d) {
        chartsContainer.removeAll();

        // 1. Histogramme plat (BarChart)
        DefaultCategoryDataset datasetBar = new DefaultCategoryDataset();
        for (Map.Entry<CategorieActe, BigDecimal> entry : d.revenusParCategorie().entrySet()) {
            datasetBar.addValue(entry.getValue(), "Revenus (MAD)", entry.getKey().getLibelle());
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

        CategoryPlot barPlot = barChart.getCategoryPlot();
        barPlot.setBackgroundPaint(Color.WHITE);
        barPlot.setOutlineVisible(false);
        barPlot.setRangeGridlinePaint(new Color(241, 245, 249));
        barPlot.getDomainAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 11));
        barPlot.getDomainAxis().setTickLabelPaint(UITheme.TEXT_MUTED);
        barPlot.getDomainAxis().setAxisLinePaint(UITheme.BORDER_COLOR);
        barPlot.getRangeAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 11));
        barPlot.getRangeAxis().setTickLabelPaint(UITheme.TEXT_MUTED);
        barPlot.getRangeAxis().setAxisLineVisible(false);
        barPlot.getRangeAxis().setLabelFont(new Font("Segoe UI", Font.BOLD, 11));

        BarRenderer renderer = (BarRenderer) barPlot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setShadowVisible(false);
        renderer.setSeriesPaint(0, UITheme.PRIMARY);
        renderer.setMaximumBarWidth(0.11);

        ChartPanel barChartPanel = new ChartPanel(barChart);
        barChartPanel.setBackground(Color.WHITE);
        barChartPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel barCard = UITheme.creerCarteSection(
                "Chiffre d'affaires par spécialité",
                "Répartition des actes réalisés en dirhams (MAD)",
                barChartPanel,
                null
        );

        // 2. Graphique en anneau moderne (RingChart / Donut)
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
        if (ringChart.getLegend() != null) {
            ringChart.getLegend().setFrame(BlockBorder.NONE);
            ringChart.getLegend().setItemFont(new Font("Segoe UI", Font.PLAIN, 12));
            ringChart.getLegend().setItemPaint(UITheme.TEXT_DARK);
        }

        RingPlot ringPlot = (RingPlot) ringChart.getPlot();
        ringPlot.setBackgroundPaint(Color.WHITE);
        ringPlot.setOutlineVisible(false);
        ringPlot.setShadowPaint(null);
        ringPlot.setSectionDepth(0.38);
        ringPlot.setSeparatorsVisible(true);
        ringPlot.setSeparatorPaint(Color.WHITE);
        ringPlot.setSeparatorStroke(new BasicStroke(2f));
        ringPlot.setLabelFont(new Font("Segoe UI", Font.PLAIN, 11));
        ringPlot.setLabelBackgroundPaint(new Color(248, 250, 252));
        ringPlot.setLabelOutlinePaint(UITheme.BORDER_COLOR);
        ringPlot.setLabelShadowPaint(null);

        Color[] palette = {
                UITheme.PRIMARY,
                UITheme.SUCCESS,
                UITheme.ACCENT,
                UITheme.WARNING,
                new Color(148, 163, 184)
        };
        int idx = 0;
        for (Object key : datasetPie.getKeys()) {
            ringPlot.setSectionPaint((Comparable) key, palette[idx % palette.length]);
            idx++;
        }

        ChartPanel ringChartPanel = new ChartPanel(ringChart);
        ringChartPanel.setBackground(Color.WHITE);
        ringChartPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel ringCard = UITheme.creerCarteSection(
                "Répartition des rendez-vous",
                "État de planification et de réalisation sur l'agenda",
                ringChartPanel,
                null
        );

        chartsContainer.add(barCard);
        chartsContainer.add(ringCard);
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
