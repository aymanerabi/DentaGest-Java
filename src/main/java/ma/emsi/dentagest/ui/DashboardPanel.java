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
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.PlotOrientation;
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
 * Écran central du Tableau de Bord (Dashboard) de DentaGest.
 * Affiche les cartes KPI arrondies et les graphiques JFreeChart au style plat moderne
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

    private final JPanel chartsContainer = new JPanel(new GridLayout(1, 2, 18, 18));

    public DashboardPanel(Consumer<String> statusLogger) {
        this.statusLogger = statusLogger;
        setLayout(new BorderLayout(16, 16));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        initialiserComposants();
        rafraichirDonneesAsynchrone();
    }

    private void initialiserComposants() {
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);

        JLabel lblSousTitre = new JLabel("Synthèse financière et activité clinique en temps réel (Java Streams & JFreeChart)");
        lblSousTitre.setFont(UITheme.FONT_REGULAR);
        lblSousTitre.setForeground(UITheme.TEXT_MUTED);

        JButton btnActualiser = UITheme.creerBouton("↻  Actualiser les données", UITheme.PRIMARY);
        btnActualiser.addActionListener(e -> rafraichirDonneesAsynchrone());

        topBar.add(lblSousTitre, BorderLayout.WEST);
        topBar.add(btnActualiser, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // Grille supérieure de 6 cartes KPI modernes
        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 16, 16));
        kpiGrid.setOpaque(false);
        kpiGrid.add(UITheme.creerCarteKpi("Chiffre d'Affaires Facturé", lblCaTotal, "Cumul hors factures annulées", UITheme.PRIMARY));
        kpiGrid.add(UITheme.creerCarteKpi("Total Encaissé (Caisse)", lblEncaisse, "Recettes effectivement perçues", UITheme.SUCCESS));
        kpiGrid.add(UITheme.creerCarteKpi("Reste à Recouvrer", lblReste, "Factures en attente de règlement", UITheme.WARNING));
        kpiGrid.add(UITheme.creerCarteKpi("Panier Moyen / Facture", lblMoyenneFacture, "Calculé via Stream.average()", UITheme.ACCENT));
        kpiGrid.add(UITheme.creerCarteKpi("Dossiers Patients Actifs", lblTotalPatients, "Patients inscrits au cabinet", new Color(99, 102, 241)));
        kpiGrid.add(UITheme.creerCarteKpi("Consultations Réalisées", lblTotalConsultations, "Visites cliniques enregistrées", new Color(14, 165, 233)));

        chartsContainer.setOpaque(false);

        JPanel centerPanel = new JPanel(new BorderLayout(18, 18));
        centerPanel.setOpaque(false);
        centerPanel.add(kpiGrid, BorderLayout.NORTH);
        centerPanel.add(chartsContainer, BorderLayout.CENTER);

        add(centerPanel, BorderLayout.CENTER);
    }

    public final void rafraichirDonneesAsynchrone() {
        if (statusLogger != null) {
            statusLogger.accept("Calcul asynchrone des statistiques et graphiques JFreeChart en cours...");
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
                        statusLogger.accept("Tableau de bord actualisé avec succès.");
                    }
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur lors du chargement des statistiques : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void construireGraphiquesJFreeChart(DonneesDashboard d) {
        chartsContainer.removeAll();

        // 1. Histogramme plat (Flat BarChart) : Chiffre d'affaires par catégorie d'acte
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
                "Chiffre d'Affaires par Spécialité Dentaire (MAD)",
                null,
                "Montant (MAD)",
                datasetBar,
                PlotOrientation.VERTICAL,
                false,
                true,
                false
        );
        barChart.setBackgroundPaint(Color.WHITE);
        barChart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 15));
        barChart.getTitle().setPaint(UITheme.TEXT_DARK);

        CategoryPlot barPlot = barChart.getCategoryPlot();
        barPlot.setBackgroundPaint(Color.WHITE);
        barPlot.setOutlineVisible(false);
        barPlot.setRangeGridlinePaint(new Color(226, 232, 240));
        barPlot.getDomainAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 11));
        barPlot.getRangeAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 11));
        barPlot.getRangeAxis().setLabelFont(new Font("Segoe UI", Font.BOLD, 12));

        BarRenderer renderer = (BarRenderer) barPlot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter()); // Style plat moderne sans reflet 3D daté
        renderer.setShadowVisible(false);
        renderer.setSeriesPaint(0, UITheme.PRIMARY);
        renderer.setMaximumBarWidth(0.14);

        ChartPanel barChartPanel = new ChartPanel(barChart);
        barChartPanel.setBackground(Color.WHITE);
        barChartPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)
        ));

        // 2. Graphique circulaire épuré (Flat PieChart) : Répartition des Rendez-vous par Statut
        DefaultPieDataset datasetPie = new DefaultPieDataset();
        for (Map.Entry<StatutRendezVous, Long> entry : d.rdvsParStatut().entrySet()) {
            datasetPie.setValue(entry.getKey().getLibelle() + " (" + entry.getValue() + ")", entry.getValue());
        }

        JFreeChart pieChart = ChartFactory.createPieChart(
                "Répartition des Rendez-vous par Statut",
                datasetPie,
                true,
                true,
                false
        );
        pieChart.setBackgroundPaint(Color.WHITE);
        pieChart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 15));
        pieChart.getTitle().setPaint(UITheme.TEXT_DARK);
        if (pieChart.getLegend() != null) {
            pieChart.getLegend().setFrame(BlockBorder.NONE);
            pieChart.getLegend().setItemFont(new Font("Segoe UI", Font.PLAIN, 12));
        }

        PiePlot piePlot = (PiePlot) pieChart.getPlot();
        piePlot.setBackgroundPaint(Color.WHITE);
        piePlot.setOutlineVisible(false);
        piePlot.setShadowPaint(null);
        piePlot.setLabelFont(new Font("Segoe UI", Font.BOLD, 11));
        piePlot.setLabelBackgroundPaint(new Color(248, 250, 252));
        piePlot.setLabelOutlinePaint(UITheme.BORDER_COLOR);
        piePlot.setLabelShadowPaint(null);

        ChartPanel pieChartPanel = new ChartPanel(pieChart);
        pieChartPanel.setBackground(Color.WHITE);
        pieChartPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR, 1, true),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)
        ));

        chartsContainer.add(barChartPanel);
        chartsContainer.add(pieChartPanel);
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
