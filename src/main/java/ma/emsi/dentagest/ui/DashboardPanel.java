package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.model.CategorieActe;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.service.StatistiquesService;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Écran central du Tableau de Bord (Dashboard) de DentaGest.
 * Affiche les indicateurs clés de performance (KPI) et les graphiques JFreeChart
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
        setLayout(new BorderLayout(15, 15));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        initialiserComposants();
        rafraichirDonneesAsynchrone();
    }

    private void initialiserComposants() {
        // Barre supérieure avec titre et bouton d'actualisation
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);

        JLabel lblTitre = new JLabel("Tableau de Bord & Statistiques du Cabinet");
        lblTitre.setFont(UITheme.FONT_TITLE);
        lblTitre.setForeground(UITheme.PRIMARY_DARK);

        JButton btnActualiser = UITheme.creerBouton("Actualiser les statistiques", UITheme.PRIMARY);
        btnActualiser.addActionListener(e -> rafraichirDonneesAsynchrone());

        topBar.add(lblTitre, BorderLayout.WEST);
        topBar.add(btnActualiser, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // Grille supérieure de 6 cartes KPI
        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 14, 14));
        kpiGrid.setOpaque(false);
        kpiGrid.add(UITheme.creerCarteKpi("Chiffre d'Affaires Facturé", lblCaTotal, "Cumul hors factures annulées", UITheme.PRIMARY));
        kpiGrid.add(UITheme.creerCarteKpi("Total Encaissé (Caisse)", lblEncaisse, "Recettes effectivement perçues", UITheme.SUCCESS));
        kpiGrid.add(UITheme.creerCarteKpi("Reste à Recouvrer (Créances)", lblReste, "Factures en attente de solde", UITheme.WARNING));
        kpiGrid.add(UITheme.creerCarteKpi("Panier Moyen / Facture", lblMoyenneFacture, "Moyenne calculée via Java Stream", UITheme.ACCENT));
        kpiGrid.add(UITheme.creerCarteKpi("Dossiers Patients Actifs", lblTotalPatients, "Patients inscrits au cabinet", UITheme.PRIMARY_DARK));
        kpiGrid.add(UITheme.creerCarteKpi("Consultations Réalisées", lblTotalConsultations, "Visites cliniques enregistrées", UITheme.ACCENT));

        chartsContainer.setOpaque(false);

        JPanel centerPanel = new JPanel(new BorderLayout(15, 15));
        centerPanel.setOpaque(false);
        centerPanel.add(kpiGrid, BorderLayout.NORTH);
        centerPanel.add(chartsContainer, BorderLayout.CENTER);

        add(centerPanel, BorderLayout.CENTER);
    }

    /**
     * Charge les agrégations financières et opérationnelles dans un thread d'arrière-plan
     * {@link SwingWorker} afin de maintenir une fluidité parfaite de l'interface.
     */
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

        // 1. Histogramme (BarChart) : Chiffre d'affaires par catégorie d'acte dentaire
        DefaultCategoryDataset datasetBar = new DefaultCategoryDataset();
        for (Map.Entry<CategorieActe, BigDecimal> entry : d.revenusParCategorie().entrySet()) {
            datasetBar.addValue(entry.getValue(), "Revenus (MAD)", entry.getKey().getLibelle());
        }
        if (d.revenusParCategorie().isEmpty()) {
            for ( Map.Entry<ModePaiement, BigDecimal> entry : d.parModePaiement().entrySet()) {
                datasetBar.addValue(entry.getValue(), "Encaissements (MAD)", entry.getKey().getLibelle());
            }
        }

        JFreeChart barChart = ChartFactory.createBarChart(
                "Répartition du Chiffre d'Affaires par Spécialité (MAD)",
                "Catégorie d'Acte",
                "Montant (MAD)",
                datasetBar,
                PlotOrientation.VERTICAL,
                false,
                true,
                false
        );
        barChart.setBackgroundPaint(Color.WHITE);
        CategoryPlot barPlot = barChart.getCategoryPlot();
        barPlot.setBackgroundPaint(new Color(248, 250, 252));
        barPlot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        BarRenderer renderer = (BarRenderer) barPlot.getRenderer();
        renderer.setSeriesPaint(0, UITheme.PRIMARY);

        ChartPanel barChartPanel = new ChartPanel(barChart);
        barChartPanel.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR));

        // 2. Graphique circulaire (PieChart) : Répartition des Rendez-vous par Statut & Encaissements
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
        PiePlot piePlot = (PiePlot) pieChart.getPlot();
        piePlot.setBackgroundPaint(new Color(248, 250, 252));
        piePlot.setOutlineVisible(false);

        ChartPanel pieChartPanel = new ChartPanel(pieChart);
        pieChartPanel.setBorder(BorderFactory.createLineBorder(UITheme.BORDER_COLOR));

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
