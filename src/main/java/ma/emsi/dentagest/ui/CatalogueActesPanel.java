package ma.emsi.dentagest.ui;

import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.CategorieActe;
import ma.emsi.dentagest.service.ConsultationService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Écran de gestion du catalogue des actes dentaires et tarifs (EF-16 / Section 4).
 * - Administrateur : création, modification, suppression
 * - Dentiste : consultation en lecture seule
 */
public class CatalogueActesPanel extends JPanel {

    private final ConsultationService consultationService = new ConsultationService();
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;
    private final boolean canEdit;

    private final RoundedTextField txtRecherche = new RoundedTextField(22)
            .withPlaceholder("Rechercher code, libellé...")
            .withLeadingIcon(VectorIcons.of(VectorIcons.Type.SEARCH, 14, Theme.TEXT_MUTED))
            .withClearButton(true);
    private final JComboBox<String> cbCategorie = new JComboBox<>();
    private final PillBadge lblCount = new PillBadge("0 acte", PillBadge.Tone.NEUTRAL);
    private final ActionBar actionBar = new ActionBar("Cliquez sur un acte dans la liste, puis choisissez une action");

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Code", "Libellé", "Catégorie", "Tarif de base (MAD)", "Description"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);

    private List<Acte> cacheActes = new ArrayList<>();
    private List<Acte> filteredActes = new ArrayList<>();
    private Acte selectedActe = null;

    public CatalogueActesPanel(Consumer<String> statusLogger, Runnable onDataChangedCallback, boolean canEdit) {
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;
        this.canEdit = canEdit;

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());

        initialiserInterface();
        rechargerActes();
    }

    private void initialiserInterface() {
        RoundedPanel toolbar = new RoundedPanel(new BorderLayout(12, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        toolbar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        txtRecherche.setPreferredSize(new Dimension(240, 34));
        cbCategorie.addItem("Toutes catégories");
        for (CategorieActe c : CategorieActe.values()) {
            cbCategorie.addItem(c.name());
        }
        cbCategorie.setPreferredSize(new Dimension(180, 34));
        left.add(txtRecherche);
        left.add(Theme.createFormLabel("Catégorie"));
        left.add(cbCategorie);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        if (canEdit) {
            RoundedButton btnNouveau = new RoundedButton("Nouvel acte", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY)
                    .withCompactPadding(7, 15);
            btnNouveau.addActionListener(e -> ouvrirDialogueActe(null));
            right.add(btnNouveau);
        }

        toolbar.add(left, BorderLayout.CENTER);
        toolbar.add(right, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        Theme.styleTable(table);
        int[] widths = {95, 280, 155, 140, 260};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        if (canEdit) {
            actionBar.addAction("Modifier", VectorIcons.Type.EDIT, RoundedButton.Variant.SECONDARY,
                    () -> ouvrirDialogueActe(selectedActe));
            actionBar.addAction("Supprimer", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER,
                    () -> supprimerActe(selectedActe));
        }

        JComponent tableContent = canEdit
                ? ActionBar.wrap(actionBar, Theme.createScrollPane(table))
                : Theme.createScrollPane(table);

        RoundedPanel card = Theme.createSectionCard(
                "Catalogue des actes et des tarifs",
                canEdit ? "Gérez la nomenclature et les tarifs de référence du cabinet (RG-04)"
                        : "Consultation des actes et tarifs de référence du cabinet",
                lblCount,
                tableContent,
                null
        );
        add(card, BorderLayout.CENTER);

        Theme.onTextChanged(txtRecherche, this::appliquerFiltres);
        cbCategorie.addActionListener(e -> appliquerFiltres());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = table.getSelectedRow();
                if (row >= 0 && row < filteredActes.size()) {
                    selectedActe = filteredActes.get(row);
                    actionBar.setSelection(selectedActe.getCode() + " · " + selectedActe.getLibelle());
                } else {
                    selectedActe = null;
                    actionBar.setSelection(null);
                }
            }
        });
    }

    public final void rechargerActes() {
        SwingWorker<List<Acte>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Acte> doInBackground() {
                return consultationService.listerCatalogueActes();
            }

            @Override
            protected void done() {
                try {
                    cacheActes = get();
                    appliquerFiltres();
                    if (statusLogger != null) {
                        statusLogger.accept(cacheActes.size() + " acte(s) chargé(s) depuis la base SQL.");
                    }
                } catch (Exception ex) {
                    if (statusLogger != null) {
                        statusLogger.accept("Erreur chargement catalogue : " + ex.getMessage());
                    }
                }
            }
        };
        worker.execute();
    }

    private void appliquerFiltres() {
        String kw = txtRecherche.getText().trim().toLowerCase();
        String cat = (String) cbCategorie.getSelectedItem();
        filteredActes = cacheActes.stream()
                .filter(a -> kw.isEmpty()
                        || (a.getCode() != null && a.getCode().toLowerCase().contains(kw))
                        || (a.getLibelle() != null && a.getLibelle().toLowerCase().contains(kw))
                        || (a.getDescription() != null && a.getDescription().toLowerCase().contains(kw)))
                .filter(a -> cat == null || "Toutes catégories".equals(cat)
                        || (a.getCategorie() != null && a.getCategorie().name().equals(cat)))
                .toList();

        model.setRowCount(0);
        for (Acte a : filteredActes) {
            model.addRow(new Object[]{
                    a.getCode(),
                    a.getLibelle(),
                    a.getCategorie() != null ? a.getCategorie().getLibelle() : "",
                    Theme.formatMoney(a.getTarifBase()),
                    a.getDescription() != null ? a.getDescription() : ""
            });
        }
        lblCount.setText(filteredActes.size() + " acte" + (filteredActes.size() > 1 ? "s" : ""));
        selectedActe = null;
        actionBar.setSelection(null);
    }

    private void ouvrirDialogueActe(Acte existant) {
        if (!canEdit) return;
        boolean edition = existant != null;
        Window owner = SwingUtilities.getWindowAncestor(this);
        ModernDialog dlg = new ModernDialog(owner,
                edition ? "Modifier l'acte " + existant.getCode() : "Nouvel acte dentaire",
                "Le tarif est figé sur les consultations déjà réalisées (RG-04).", 520, 400);

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 8));
        form.setOpaque(false);

        RoundedTextField txtCode = new RoundedTextField(edition ? existant.getCode() : "");
        RoundedTextField txtLibelle = new RoundedTextField(edition ? existant.getLibelle() : "");
        JComboBox<CategorieActe> cbCat = new JComboBox<>(CategorieActe.values());
        if (edition && existant.getCategorie() != null) cbCat.setSelectedItem(existant.getCategorie());
        RoundedTextField txtTarif = new RoundedTextField(edition && existant.getTarifBase() != null
                ? existant.getTarifBase().toPlainString() : "0.00");
        RoundedTextField txtDesc = new RoundedTextField(edition && existant.getDescription() != null
                ? existant.getDescription() : "");

        form.add(labeled("Code *", txtCode));
        form.add(labeled("Libellé *", txtLibelle));
        form.add(labeled("Catégorie *", cbCat));
        form.add(labeled("Tarif de base (MAD) *", txtTarif));
        form.add(labeled("Description", txtDesc));

        dlg.setBody(form);
        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());
        RoundedButton btnSave = new RoundedButton(edition ? "Enregistrer" : "Créer l'acte", RoundedButton.Variant.PRIMARY);
        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnSave);
        btnSave.addActionListener(e -> {
            try {
                BigDecimal tarif = new BigDecimal(txtTarif.getText().trim().replace(",", "."));
                Acte a = edition ? existant : new Acte();
                a.setCode(txtCode.getText().trim().toUpperCase());
                a.setLibelle(txtLibelle.getText().trim());
                a.setCategorie((CategorieActe) cbCat.getSelectedItem());
                a.setTarifBase(tarif);
                a.setDescription(txtDesc.getText().trim());
                if (edition) {
                    consultationService.modifierActeCatalogue(a);
                } else {
                    consultationService.creerActeCatalogue(a);
                }
                dlg.dispose();
                rechargerActes();
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (NumberFormatException ex) {
                dlg.showError("Le tarif doit être un nombre valide.");
            } catch (ValidationException | DataAccessException ex) {
                dlg.showError(ex.getMessage());
            }
        });
        dlg.setVisible(true);
    }

    private void supprimerActe(Acte a) {
        if (!canEdit || a == null) return;
        int confirm = JOptionPane.showConfirmDialog(this,
                "Supprimer l'acte « " + a.getCode() + " · " + a.getLibelle() + " » ?",
                "Confirmation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            consultationService.supprimerActeCatalogue(a.getId());
            rechargerActes();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (DataAccessException ex) {
            JOptionPane.showMessageDialog(this,
                    "Impossible de supprimer cet acte car il est utilisé dans des consultations existantes.",
                    "Suppression impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static JPanel labeled(String label, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        p.add(Theme.createFormLabel(label), BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }
}
