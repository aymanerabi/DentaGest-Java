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
 * Permet d'émettre des factures patients, d'enregistrer des encaissements au sein
 * d'une transaction JDBC atomique unique et d'exporter les factures en PDF via {@link SwingWorker}.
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
            new String[]{"ID", "N° Facture", "Date", "Patient", "Total (MAD)", "Payé (MAD)", "Reste à Payer", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tableFactures = new JTable(modelFactures);

    private final DefaultTableModel modelPaiements = new DefaultTableModel(
            new String[]{"ID Paiement", "Facture #", "Date Encaissement", "Montant (MAD)", "Mode de Paiement", "Référence"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePaiements = new JTable(modelPaiements);

    // Contrôles d'émission de facture et d'encaissement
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

        setLayout(new BorderLayout(12, 12));
        setBackground(UITheme.BG_LIGHT);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        initialiserInterface();
        rechargerDonneesCaisse();
    }

    private void initialiserInterface() {
        // 1. Cartes récapitulatives de la caisse en haut
        JPanel kpiRow = new JPanel(new GridLayout(1, 3, 14, 14));
        kpiRow.setOpaque(false);
        kpiRow.add(UITheme.creerCarteKpi("Total Facturé Clientèle", lblTotalFacture, "Ensemble des factures émises", UITheme.PRIMARY));
        kpiRow.add(UITheme.creerCarteKpi("Solde Caisse Encaissé", lblTotalEncaisse, "Espèces, Cartes, Chèques, Virements", UITheme.SUCCESS));
        kpiRow.add(UITheme.creerCarteKpi("Reste à Recouvrer", lblTotalReste, "Soldes patients en attente", UITheme.WARNING));
        add(kpiRow, BorderLayout.NORTH);

        // 2. Partie gauche : Table des Factures + Journal des Paiements
        JPanel tablesPanel = new JPanel(new GridLayout(2, 1, 10, 10));
        tablesPanel.setOpaque(false);

        UITheme.styliserTable(tableFactures);
        tableFactures.getColumnModel().getColumn(0).setMaxWidth(45);
        JPanel pFactures = new JPanel(new BorderLayout());
        pFactures.setBackground(Color.WHITE);
        pFactures.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                " Liste des Factures Patients "
        ));
        pFactures.add(new JScrollPane(tableFactures), BorderLayout.CENTER);

        UITheme.styliserTable(tablePaiements);
        JPanel pPaiements = new JPanel(new BorderLayout());
        pPaiements.setBackground(Color.WHITE);
        pPaiements.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
                " Journal de Caisse & Historique des Paiements "
        ));
        pPaiements.add(new JScrollPane(tablePaiements), BorderLayout.CENTER);

        tablesPanel.add(pFactures);
        tablesPanel.add(pPaiements);

        // 3. Partie droite : Émission de Facture + Encaissement Transactionnel JDBC
        JPanel actionsPanel = construirePanneauEncaissement();

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tablesPanel, actionsPanel);
        split.setResizeWeight(0.65);
        split.setBorder(null);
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
        JPanel container = new JPanel(new GridLayout(2, 1, 12, 12));
        container.setOpaque(false);

        // Bloc A : Émettre une facture à partir d'une consultation
        JPanel blocEmission = new JPanel(new GridBagLayout());
        blocEmission.setBackground(Color.WHITE);
        blocEmission.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.PRIMARY),
                " 1. Émission de Facture depuis une Consultation "
        ));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        gbc.gridy = 0;
        blocEmission.add(new JLabel("Sélectionner une consultation clinique :"), gbc);
        gbc.gridy = 1;
        blocEmission.add(cbConsultationsAFacturer, gbc);

        JButton btnGenererFacture = UITheme.creerBouton("Émettre la Facture", UITheme.PRIMARY);
        btnGenererFacture.addActionListener(e -> emettreNouvelleFacture());
        gbc.gridy = 2;
        blocEmission.add(btnGenererFacture, gbc);

        JButton btnExporterFacturePdf = UITheme.creerBouton("Exporter la Facture Sélectionnée en PDF", UITheme.ACCENT);
        btnExporterFacturePdf.addActionListener(e -> exporterFacturePdfAsynchrone());
        gbc.gridy = 3;
        blocEmission.add(btnExporterFacturePdf, gbc);

        // Bloc B : Enregistrer un paiement (Transaction JDBC atomique)
        JPanel blocPaiement = new JPanel(new GridBagLayout());
        blocPaiement.setBackground(Color.WHITE);
        blocPaiement.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(UITheme.SUCCESS),
                " 2. Encaissement & Règlement (Transaction JDBC Atomique) "
        ));

        GridBagConstraints gp = new GridBagConstraints();
        gp.insets = new Insets(5, 8, 5, 8);
        gp.fill = GridBagConstraints.HORIZONTAL;
        gp.weightx = 1.0;

        lblFactureSelectionnee.setFont(UITheme.FONT_BOLD);
        lblFactureSelectionnee.setForeground(UITheme.PRIMARY_DARK);

        gp.gridx = 0;
        gp.gridy = 0;
        gp.gridwidth = 2;
        blocPaiement.add(lblFactureSelectionnee, gp);

        gp.gridwidth = 1;
        gp.gridy = 1;
        blocPaiement.add(UITheme.creerLabelObligatoire("Montant à encaisser (MAD) :"), gp);
        gp.gridx = 1;
        txtMontantPaiement.setBorder(UITheme.bordureChampNormal());
        blocPaiement.add(txtMontantPaiement, gp);

        gp.gridx = 0;
        gp.gridy = 2;
        blocPaiement.add(UITheme.creerLabelObligatoire("Mode de paiement :"), gp);
        gp.gridx = 1;
        blocPaiement.add(cbModePaiement, gp);

        gp.gridx = 0;
        gp.gridy = 3;
        blocPaiement.add(new JLabel("Référence (TPE / Chèque / Reçu) :"), gp);
        gp.gridx = 1;
        txtReferenceTransaction.setBorder(UITheme.bordureChampNormal());
        blocPaiement.add(txtReferenceTransaction, gp);

        JButton btnValiderPaiement = UITheme.creerBouton("Valider l'Encaissement", UITheme.SUCCESS);
        btnValiderPaiement.addActionListener(e -> enregistrerPaiementTransactionnel());
        gp.gridx = 0;
        gp.gridy = 4;
        gp.gridwidth = 2;
        blocPaiement.add(btnValiderPaiement, gp);

        container.add(blocEmission);
        container.add(blocPaiement);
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
        lblFactureSelectionnee.setText("Facture : " + f.getNumeroFacture()
                + " | Reste à payer : " + f.getResteAPayer() + " MAD");
        txtMontantPaiement.setText(f.getResteAPayer().compareTo(BigDecimal.ZERO) > 0
                ? f.getResteAPayer().toString() : "0.00");
    }

    private void emettreNouvelleFacture() {
        Consultation c = (Consultation) cbConsultationsAFacturer.getSelectedItem();
        try {
            Facture f = caisseService.genererFactureDepuisConsultation(c);
            JOptionPane.showMessageDialog(this,
                    "Facture " + f.getNumeroFacture() + " émise avec succès (" + f.getMontantTotal() + " MAD).",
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
                    "Paiement de " + p.getMontant() + " MAD enregistré avec succès (Transaction validée).",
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
                            "Facture exportée avec succès en PDF :\n" + out.getAbsolutePath(),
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
