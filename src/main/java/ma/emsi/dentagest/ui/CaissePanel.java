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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interface de Facturation et de Suivi Financier (Caisse).
 * Émission des factures, encaissement atomique JDBC et exportation PDF via {@link SwingWorker}.
 */
public class CaissePanel extends JPanel {

    private static final DateTimeFormatter FORMAT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final CaisseService caisseService = new CaisseService();
    private final ConsultationService consultationService = new ConsultationService();
    private final StatistiquesService statistiquesService = new StatistiquesService();
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private final JLabel lblTotalFacture = new JLabel("0.00 MAD");
    private final JLabel lblTotalEncaisse = new JLabel("0.00 MAD");
    private final JLabel lblTotalReste = new JLabel("0.00 MAD");

    private final DefaultTableModel modelFactures = new DefaultTableModel(
            new String[]{"ID", "N° Facture", "Date", "Patient", "Montant total", "Payé", "Reste à payer", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableFactures = new JTable(modelFactures);

    private final DefaultTableModel modelPaiements = new DefaultTableModel(
            new String[]{"ID", "Facture", "Date encaissement", "Montant", "Mode de règlement", "Référence"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePaiements = new JTable(modelPaiements);

    private final JComboBox<Consultation> cbConsultationsAFacturer = new JComboBox<>();
    private final JLabel lblFactureSelectionnee = new JLabel("Aucune facture sélectionnée");
    private final JTextField txtMontantPaiement = new JTextField("500.00");
    private final JComboBox<ModePaiement> cbModePaiement = new JComboBox<>(ModePaiement.values());
    private final JTextField txtReferenceTransaction = new JTextField("ENC-2026-01");

    private List<Facture> cacheFactures = new ArrayList<>();
    private Facture factureSelectionnee = null;

    public CaissePanel(Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;

        setLayout(new BorderLayout(14, 14));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        initialiserInterface();
        rechargerDonneesCaisse();
    }

    private void initialiserInterface() {
        JPanel kpiRow = new JPanel(new GridLayout(1, 3, 14, 14));
        kpiRow.setOpaque(false);
        kpiRow.add(UITheme.creerCarteKpi("Total facturé", lblTotalFacture, "Ensemble des factures émises", UITheme.PRIMARY));
        kpiRow.add(UITheme.creerCarteKpi("Solde encaissé", lblTotalEncaisse, "Espèces, Cartes, Chèques, Virements", UITheme.SUCCESS));
        kpiRow.add(UITheme.creerCarteKpi("Reste à recouvrer", lblTotalReste, "Soldes patients en attente", UITheme.WARNING));
        add(kpiRow, BorderLayout.NORTH);

        JPanel tablesPanel = new JPanel(new GridLayout(2, 1, 14, 14));
        tablesPanel.setOpaque(false);

        UITheme.styliserTable(tableFactures);
        tableFactures.getColumnModel().getColumn(0).setMaxWidth(45);
        JScrollPane scrollFactures = new JScrollPane(tableFactures);
        scrollFactures.setBorder(null);

        JPanel cardFactures = UITheme.creerCarteSection(
                "Factures patients",
                "Sélectionnez une facture pour enregistrer un règlement ou l'exporter en PDF",
                scrollFactures,
                null
        );

        UITheme.styliserTable(tablePaiements);
        tablePaiements.getColumnModel().getColumn(0).setMaxWidth(45);
        JScrollPane scrollPaiements = new JScrollPane(tablePaiements);
        scrollPaiements.setBorder(null);

        JPanel cardPaiements = UITheme.creerCarteSection(
                "Journal des encaissements",
                "Historique chronologique des règlements enregistrés en caisse",
                scrollPaiements,
                null
        );

        tablesPanel.add(cardFactures);
        tablesPanel.add(cardPaiements);

        JPanel actionsPanel = construirePanneauEncaissement();

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tablesPanel, actionsPanel);
        split.setResizeWeight(0.65);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        tableFactures.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tableFactures.getSelectedRow() >= 0) {
                Integer id = (Integer) modelFactures.getValueAt(tableFactures.getSelectedRow(), 0);
                cacheFactures.stream()
                        .filter(f -> f.getId().equals(id))
                        .findFirst()
                        .ifPresent(this::selectionnerFacture);
            }
        });
    }

    private JPanel construirePanneauEncaissement() {
        JPanel container = new JPanel(new GridLayout(2, 1, 14, 14));
        container.setOpaque(false);

        // Carte 1 : Émission de facture
        JPanel emissionBody = new JPanel(new GridBagLayout());
        emissionBody.setBackground(Color.WHITE);
        emissionBody.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        gbc.gridy = 0;
        emissionBody.add(UITheme.creerLabelChamp("Consultation clinique à facturer"), gbc);
        gbc.gridy = 1;
        emissionBody.add(cbConsultationsAFacturer, gbc);

        JPanel emissionFooter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton btnExporterFacturePdf = UITheme.creerBoutonAvecIcone("Facture PDF", VectorIcons.Type.PDF, UITheme.TEXT_MUTED);
        JButton btnGenererFacture = UITheme.creerBoutonAvecIcone("Émettre la facture", VectorIcons.Type.PLUS, UITheme.PRIMARY);
        btnExporterFacturePdf.addActionListener(e -> exporterFacturePdfAsynchrone());
        btnGenererFacture.addActionListener(e -> emettreNouvelleFacture());
        emissionFooter.add(btnExporterFacturePdf);
        emissionFooter.add(btnGenererFacture);

        JPanel cardEmission = UITheme.creerCarteSection(
                "Émission de facture",
                "Calcul automatique du total à partir des actes réalisés",
                emissionBody,
                emissionFooter
        );

        // Carte 2 : Encaissement transactionnel JDBC
        JPanel paiementBody = new JPanel(new GridBagLayout());
        paiementBody.setBackground(Color.WHITE);
        paiementBody.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        GridBagConstraints gp = new GridBagConstraints();
        gp.insets = new Insets(6, 4, 6, 4);
        gp.fill = GridBagConstraints.HORIZONTAL;
        gp.weightx = 1.0;

        lblFactureSelectionnee.setFont(UITheme.FONT_BOLD);
        lblFactureSelectionnee.setForeground(UITheme.PRIMARY);

        gp.gridx = 0;
        gp.gridy = 0;
        gp.gridwidth = 2;
        paiementBody.add(lblFactureSelectionnee, gp);

        gp.gridwidth = 1;
        gp.gridy = 1;
        gp.weightx = 0.4;
        paiementBody.add(UITheme.creerLabelObligatoire("Montant (MAD)"), gp);
        gp.gridx = 1;
        gp.weightx = 0.6;
        txtMontantPaiement.setBorder(UITheme.bordureChampNormal());
        paiementBody.add(txtMontantPaiement, gp);

        gp.gridx = 0;
        gp.gridy = 2;
        gp.weightx = 0.4;
        paiementBody.add(UITheme.creerLabelObligatoire("Mode de règlement"), gp);
        gp.gridx = 1;
        gp.weightx = 0.6;
        paiementBody.add(cbModePaiement, gp);

        gp.gridx = 0;
        gp.gridy = 3;
        gp.weightx = 0.4;
        paiementBody.add(UITheme.creerLabelChamp("Référence pièce"), gp);
        gp.gridx = 1;
        gp.weightx = 0.6;
        txtReferenceTransaction.setBorder(UITheme.bordureChampNormal());
        paiementBody.add(txtReferenceTransaction, gp);

        JPanel paiementFooter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        JButton btnValiderPaiement = UITheme.creerBoutonAvecIcone(
                "Enregistrer l'encaissement", VectorIcons.Type.CHECK, UITheme.PRIMARY);
        btnValiderPaiement.addActionListener(e -> enregistrerPaiementTransactionnel());
        paiementFooter.add(btnValiderPaiement);

        JPanel cardPaiement = UITheme.creerCarteSection(
                "Encaissement patient",
                "Opération enregistrée dans une transaction JDBC atomique unique",
                paiementBody,
                paiementFooter
        );

        container.add(cardEmission);
        container.add(cardPaiement);
        return container;
    }

    public final void rechargerDonneesCaisse() {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private List<Consultation> consultations;
            private List<Paiement> paiements;
            private BigDecimal totalFacture;
            private BigDecimal totalEncaisse;
            private BigDecimal totalReste;

            @Override
            protected Void doInBackground() {
                cacheFactures = caisseService.listerToutesLesFactures();
                consultations = consultationService.listerToutesLesConsultations();
                paiements = caisseService.listerTousLesPaiements();
                totalFacture = statistiquesService.calculerChiffreAffairesTotal();
                totalEncaisse = statistiquesService.calculerTotalEncaisse();
                totalReste = statistiquesService.calculerTotalResteARecouvrer();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    lblTotalFacture.setText(totalFacture + " MAD");
                    lblTotalEncaisse.setText(totalEncaisse + " MAD");
                    lblTotalReste.setText(totalReste + " MAD");

                    cbConsultationsAFacturer.removeAllItems();
                    for (Consultation c : consultations) {
                        cbConsultationsAFacturer.addItem(c);
                    }

                    modelFactures.setRowCount(0);
                    for (Facture f : cacheFactures) {
                        modelFactures.addRow(new Object[]{
                                f.getId(),
                                f.getNumeroFacture(),
                                f.getDateFacture() != null ? f.getDateFacture().format(FORMAT_DT) : "",
                                f.getPatient() != null ? f.getPatient().getNomComplet() : "Patient #" + f.getPatientId(),
                                f.getMontantTotal() + " MAD",
                                f.getMontantPaye() + " MAD",
                                f.getResteAPayer() + " MAD",
                                f.getStatut().getLibelle()
                        });
                    }

                    modelPaiements.setRowCount(0);
                    for (Paiement p : paiements) {
                        modelPaiements.addRow(new Object[]{
                                p.getId(),
                                "Facture #" + p.getFactureId(),
                                p.getDatePaiement() != null ? p.getDatePaiement().format(FORMAT_DT) : "",
                                p.getMontant() + " MAD",
                                p.getModePaiement().getLibelle(),
                                p.getReferenceTransaction()
                        });
                    }

                    if (!cacheFactures.isEmpty()) {
                        tableFactures.setRowSelectionInterval(0, 0);
                    }
                } catch (Exception ignored) {
                }
            }
        };
        worker.execute();
    }

    private void selectionnerFacture(Facture f) {
        this.factureSelectionnee = f;
        lblFactureSelectionnee.setText("Facture " + f.getNumeroFacture()
                + "  —  Reste à payer : " + f.getResteAPayer() + " MAD");
        txtMontantPaiement.setText(f.getResteAPayer().compareTo(BigDecimal.ZERO) > 0
                ? f.getResteAPayer().toString() : "0.00");
    }

    private void emettreNouvelleFacture() {
        Consultation c = (Consultation) cbConsultationsAFacturer.getSelectedItem();
        try {
            Facture f = caisseService.genererFactureDepuisConsultation(c);
            JOptionPane.showMessageDialog(this,
                    "Facture " + f.getNumeroFacture() + " émise (" + f.getMontantTotal() + " MAD).",
                    "Facture créée", JOptionPane.INFORMATION_MESSAGE);
            rechargerDonneesCaisse();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Information Facturation", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void enregistrerPaiementTransactionnel() {
        if (factureSelectionnee == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner une facture dans le tableau.",
                    "Aucune facture sélectionnée", JOptionPane.WARNING_MESSAGE);
            return;
        }

        BigDecimal montant;
        try {
            montant = new BigDecimal(txtMontantPaiement.getText().trim());
        } catch (NumberFormatException ex) {
            txtMontantPaiement.setBorder(UITheme.bordureChampErreur());
            JOptionPane.showMessageDialog(this,
                    "Veuillez saisir un montant numérique valide (ex: 500.00).",
                    "Montant invalide", JOptionPane.WARNING_MESSAGE);
            return;
        }
        txtMontantPaiement.setBorder(UITheme.bordureChampNormal());

        try {
            Paiement p = caisseService.enregistrerPaiement(
                    factureSelectionnee.getId(),
                    montant,
                    (ModePaiement) cbModePaiement.getSelectedItem(),
                    txtReferenceTransaction.getText().trim()
            );
            JOptionPane.showMessageDialog(this,
                    "Paiement de " + p.getMontant() + " MAD enregistré.",
                    "Encaissement réussi", JOptionPane.INFORMATION_MESSAGE);
            rechargerDonneesCaisse();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (PaiementInvalideException ex) {
            JOptionPane.showMessageDialog(this,
                    ex.getMessage(),
                    "Transaction refusée", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exporterFacturePdfAsynchrone() {
        if (factureSelectionnee == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner une facture à exporter.",
                    "Aucune sélection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Facture f = factureSelectionnee;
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
                    if (statusLogger != null) {
                        statusLogger.accept("Facture PDF générée : " + out.getAbsolutePath());
                    }
                    JOptionPane.showMessageDialog(CaissePanel.this,
                            "Facture exportée en PDF :\n" + out.getAbsolutePath(),
                            "Exportation PDF réussie", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CaissePanel.this,
                            "Erreur lors de l'exportation PDF : " + ex.getMessage(),
                            "Erreur PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }
}
