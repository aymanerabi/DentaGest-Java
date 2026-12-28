package ma.emsi.dentagest.ui;

import com.formdev.flatlaf.FlatClientProperties;
import ma.emsi.dentagest.exception.DataAccessException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.*;
import ma.emsi.dentagest.service.AuthentificationService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Écran d'administration des comptes et de la sécurité RBAC :
 * - Tableau plein écran aéré (sans encombrement d'empreinte hexadécimale brute)
 * - Tiroir latéral d'actions réelles : Activer/Désactiver, Réinitialiser mot de passe (SHA-256), Supprimer
 * - Dialogue modal 2 colonnes pour la création de nouveaux comptes.
 */
public class AdminPanel extends JPanel {

    private static final DateTimeFormatter FMT_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AuthentificationService authService;
    private final Utilisateur utilisateurConnecte;
    private final Consumer<String> statusLogger;
    private final Runnable onDataChangedCallback;

    private final RoundedTextField txtRecherche = new RoundedTextField(20)
            .withPlaceholder("Nom, CIN, identifiant...")
            .withLeadingIcon(VectorIcons.of(VectorIcons.Type.SEARCH, 14, Theme.TEXT_MUTED))
            .withClearButton(true);
    private final JComboBox<String> cbFiltreRole = new JComboBox<>(
            new String[]{"Tous rôles", "ADMINISTRATEUR", "DENTISTE", "SECRETAIRE"});
    private final PillBadge lblCount = new PillBadge("0 compte", PillBadge.Tone.NEUTRAL);

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Utilisateur", "Rôle", "CIN", "Téléphone", "Email", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int col) {
            return false;
        }
    };
    private final JTable tableUsers = new JTable(model);

    private final RoundedPanel detailDrawer = new RoundedPanel(new BorderLayout(), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
    private final JPanel workspace = new JPanel(new BorderLayout(16, 0));

    private List<Utilisateur> cacheUsers = new ArrayList<>();
    private List<Utilisateur> filteredUsers = new ArrayList<>();
    private Utilisateur selectedUser = null;

    // Barre d'actions toujours visible au-dessus du tableau
    private final ActionBar actionBar = new ActionBar("Cliquez sur un compte dans la liste, puis choisissez une action");
    private RoundedButton btnBarToggle;
    private RoundedButton btnBarSupprimer;

    public AdminPanel(AuthentificationService authService, Utilisateur utilisateurConnecte,
                      Consumer<String> statusLogger, Runnable onDataChangedCallback) {
        this.authService = authService;
        this.utilisateurConnecte = utilisateurConnecte;
        this.statusLogger = statusLogger;
        this.onDataChangedCallback = onDataChangedCallback;

        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_LIGHT);
        setBorder(Theme.createPageBorder());

        initialiserInterface();
        rechargerUtilisateurs();
    }

    private void initialiserInterface() {
        RoundedPanel toolbar = new RoundedPanel(new BorderLayout(12, 0), Theme.RADIUS_LG, Theme.CARD_BG, Theme.BORDER_COLOR);
        toolbar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        txtRecherche.setPreferredSize(new Dimension(230, 34));
        cbFiltreRole.setPreferredSize(new Dimension(150, 34));
        left.add(txtRecherche);
        left.add(Theme.createFormLabel("Rôle"));
        left.add(cbFiltreRole);

        RoundedButton btnNouveau = new RoundedButton("Nouveau compte", VectorIcons.Type.PLUS, RoundedButton.Variant.PRIMARY)
                .withCompactPadding(7, 15);
        btnNouveau.addActionListener(e -> ouvrirDialogueCreation());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setOpaque(false);
        right.add(btnNouveau);

        toolbar.add(left, BorderLayout.CENTER);
        toolbar.add(right, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        Theme.styleTable(tableUsers);
        tableUsers.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        int[] prefs = {215, 165, 95, 115, 195, 105};
        for (int i = 0; i < prefs.length; i++) {
            tableUsers.getColumnModel().getColumn(i).setPreferredWidth(prefs[i]);
        }

        actionBar.addAction("Réinitialiser le mot de passe", VectorIcons.Type.KEY, RoundedButton.Variant.SECONDARY,
                () -> ouvrirDialogueResetMdp(selectedUser));
        btnBarToggle = actionBar.addAction("Désactiver", VectorIcons.Type.BAN, RoundedButton.Variant.SECONDARY,
                () -> basculerActif(selectedUser));
        btnBarSupprimer = actionBar.addAction("Supprimer le compte", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER,
                () -> supprimerUtilisateur(selectedUser));

        RoundedPanel tableCard = Theme.createSectionCard(
                "Comptes utilisateurs & droits d'accès",
                "1. Cliquez sur un compte   2. Utilisez les boutons juste en dessous",
                lblCount,
                ActionBar.wrap(actionBar, Theme.createScrollPane(tableUsers)),
                null
        );

        detailDrawer.setPreferredSize(new Dimension(350, 0));
        detailDrawer.setVisible(false);

        workspace.setOpaque(false);
        workspace.add(tableCard, BorderLayout.CENTER);
        workspace.add(detailDrawer, BorderLayout.EAST);
        add(workspace, BorderLayout.CENTER);

        Theme.onTextChanged(txtRecherche, this::appliquerFiltres);
        cbFiltreRole.addActionListener(e -> appliquerFiltres());

        tableUsers.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int r = tableUsers.getSelectedRow();
                if (r >= 0 && r < filteredUsers.size()) {
                    Utilisateur u = filteredUsers.get(r);
                    ouvrirTiroirUtilisateur(u);
                    actionBar.setSelection(u.getNomComplet() + " (@" + u.getUsername() + ")");
                    boolean isSelf = utilisateurConnecte != null && Objects.equals(utilisateurConnecte.getId(), u.getId());
                    btnBarToggle.setText(u.isActif() ? "Désactiver" : "Réactiver");
                    btnBarToggle.setEnabled(!isSelf);
                    btnBarSupprimer.setEnabled(!isSelf);
                    if (isSelf) {
                        btnBarToggle.setToolTipText("Vous ne pouvez pas désactiver votre propre compte");
                        btnBarSupprimer.setToolTipText("Vous ne pouvez pas supprimer votre propre compte");
                    } else {
                        btnBarToggle.setToolTipText(null);
                        btnBarSupprimer.setToolTipText(null);
                    }
                } else {
                    actionBar.setSelection(null);
                }
            }
        });
    }

    private void ouvrirTiroirUtilisateur(Utilisateur u) {
        this.selectedUser = u;
        detailDrawer.removeAll();

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        JLabel lblNom = new JLabel(u.getNomComplet());
        lblNom.setFont(Theme.FONT_SECTION_TITLE.deriveFont(15.5f));
        lblNom.setForeground(Theme.TEXT_DARK);
        JLabel lblLogin = new JLabel("@" + u.getUsername());
        lblLogin.setFont(Theme.FONT_META);
        lblLogin.setForeground(Theme.TEXT_MUTED);
        titles.add(lblNom);
        titles.add(lblLogin);

        RoundedButton btnClose = new RoundedButton("", VectorIcons.Type.CLOSE, RoundedButton.Variant.GHOST)
                .withCompactPadding(5, 7);
        btnClose.addActionListener(e -> fermerTiroir());

        top.add(new AvatarCircle(u.getNomComplet(), 40), BorderLayout.WEST);
        top.add(titles, BorderLayout.CENTER);
        top.add(btnClose, BorderLayout.EAST);
        content.add(top);
        content.add(Box.createVerticalStrut(12));

        JPanel pills = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pills.setOpaque(false);
        pills.setAlignmentX(Component.LEFT_ALIGNMENT);
        pills.add(new PillBadge(u.getRole().getLibelle(), PillBadge.Tone.PRIMARY, true));
        pills.add(new PillBadge(u.isActif() ? "Actif" : "Désactivé",
                u.isActif() ? PillBadge.Tone.SUCCESS : PillBadge.Tone.DANGER, true));
        content.add(pills);
        content.add(Box.createVerticalStrut(12));

        addRow(content, "N° CIN", u.getCin());
        addRow(content, "Téléphone", u.getTelephone());
        addRow(content, "Email", u.getEmail() != null && !u.getEmail().isBlank() ? u.getEmail() : "Non renseigné");
        if (u instanceof Dentiste d) {
            addRow(content, "Spécialité", d.getSpecialite());
            addRow(content, "N° Ordre ONMD", d.getNumeroOrdre());
        } else if (u instanceof Secretaire s) {
            addRow(content, "Poste", s.getPoste());
        }
        addRow(content, "Créé le", u.getDateCreation() != null ? u.getDateCreation().format(FMT_DT) : "-");
        addRow(content, "Sécurité mot de passe", "Empreinte SHA-256 protégée (RG-08)");

        content.add(Box.createVerticalStrut(16));

        boolean isSelf = utilisateurConnecte != null && Objects.equals(utilisateurConnecte.getId(), u.getId());

        RoundedButton btnResetPwd = new RoundedButton("Réinitialiser le mot de passe",
                VectorIcons.Type.KEY, RoundedButton.Variant.SECONDARY);
        btnResetPwd.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnResetPwd.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnResetPwd.addActionListener(e -> ouvrirDialogueResetMdp(u));
        content.add(btnResetPwd);
        content.add(Box.createVerticalStrut(8));

        if (!isSelf) {
            RoundedButton btnToggle = new RoundedButton(
                    u.isActif() ? "Désactiver le compte" : "Réactiver le compte",
                    u.isActif() ? VectorIcons.Type.BAN : VectorIcons.Type.CHECK,
                    u.isActif() ? RoundedButton.Variant.DANGER : RoundedButton.Variant.SOFT_PRIMARY
            );
            btnToggle.setAlignmentX(Component.LEFT_ALIGNMENT);
            btnToggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            btnToggle.addActionListener(e -> basculerActif(u));
            content.add(btnToggle);
            content.add(Box.createVerticalStrut(8));

            RoundedButton btnDel = new RoundedButton("Supprimer le compte", VectorIcons.Type.TRASH, RoundedButton.Variant.DANGER);
            btnDel.setAlignmentX(Component.LEFT_ALIGNMENT);
            btnDel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            btnDel.addActionListener(e -> supprimerUtilisateur(u));
            content.add(btnDel);
        }

        content.add(Box.createVerticalGlue());

        detailDrawer.add(Theme.createScrollPane(content), BorderLayout.CENTER);
        detailDrawer.setVisible(true);
        workspace.revalidate();
        workspace.repaint();
    }

    private void basculerActif(Utilisateur u) {
        if (u == null) return;
        try {
            authService.basculerStatutActif(u.getId(), !u.isActif());
            rechargerUtilisateurs(u.getId());
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void addRow(JPanel parent, String k, String v) {
        JPanel row = new JPanel(new BorderLayout(0, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.TABLE_GRID),
                BorderFactory.createEmptyBorder(7, 0, 7, 0)
        ));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        JLabel lk = new JLabel(k);
        lk.setFont(Theme.FONT_SMALL_MEDIUM);
        lk.setForeground(Theme.TEXT_MUTED);
        JLabel lv = new JLabel(v != null ? v : "");
        lv.setFont(Theme.FONT_UI_MEDIUM);
        lv.setForeground(Theme.TEXT_DARK);
        row.add(lk, BorderLayout.NORTH);
        row.add(lv, BorderLayout.CENTER);
        parent.add(row);
    }

    private void fermerTiroir() {
        selectedUser = null;
        tableUsers.clearSelection();
        detailDrawer.setVisible(false);
        workspace.revalidate();
        workspace.repaint();
    }

    private void ouvrirDialogueResetMdp(Utilisateur u) {
        ModernDialog dlg = new ModernDialog(
                this,
                "Réinitialiser le mot de passe",
                "Compte : " + u.getNomComplet() + " (@" + u.getUsername() + ")",
                420, 260
        );

        JPanel form = new JPanel(new BorderLayout(0, 8));
        form.setBackground(Color.WHITE);
        JPasswordField txtNewPass = new JPasswordField();
        txtNewPass.setPreferredSize(new Dimension(340, 38));
        txtNewPass.putClientProperty(FlatClientProperties.STYLE, "arc: 8; showRevealButton: true");
        form.add(Theme.createFormLabel("Nouveau mot de passe (minimum 4 caractères) *"), BorderLayout.NORTH);
        form.add(txtNewPass, BorderLayout.CENTER);
        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnOk = new RoundedButton("Mettre à jour", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnOk.addActionListener(e -> {
            try {
                authService.reinitialiserMotDePasse(u.getId(), new String(txtNewPass.getPassword()));
                dlg.dispose();
                if (statusLogger != null) statusLogger.accept("Mot de passe mis à jour pour @" + u.getUsername());
                JOptionPane.showMessageDialog(this, "Le mot de passe a été haché (SHA-256) et enregistré.",
                        "Mot de passe mis à jour", JOptionPane.INFORMATION_MESSAGE);
            } catch (ValidationException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnOk);
        dlg.setVisible(true);
    }

    private void ouvrirDialogueCreation() {
        ModernDialog dlg = new ModernDialog(
                this,
                "Nouveau compte utilisateur",
                "Le mot de passe sera automatiquement haché en SHA-256 avant stockage SQL.",
                620, 510
        );

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JComboBox<RoleUtilisateur> cbRole = new JComboBox<>(RoleUtilisateur.values());
        cbRole.setSelectedItem(RoleUtilisateur.DENTISTE);
        RoundedTextField txtNom = new RoundedTextField().withPlaceholder("Ex : BENALI");
        RoundedTextField txtPrenom = new RoundedTextField().withPlaceholder("Ex : Karim");
        RoundedTextField txtCin = new RoundedTextField().withPlaceholder("Ex : BK998877");
        RoundedTextField txtTel = new RoundedTextField("0661000000");
        RoundedTextField txtEmail = new RoundedTextField().withPlaceholder("prenom@dentagest.ma");
        RoundedTextField txtUser = new RoundedTextField().withPlaceholder("identifiant");
        JPasswordField txtPass = new JPasswordField();
        txtPass.putClientProperty(FlatClientProperties.STYLE, "arc: 8; showRevealButton: true");
        RoundedTextField txtSpec = new RoundedTextField("Chirurgie Dentaire Générale");
        RoundedTextField txtOrdre = new RoundedTextField("ONMD-4010");
        JLabel lblSpec = Theme.createFormLabel("Spécialité");
        JLabel lblOrdre = Theme.createFormLabel("N° Ordre ONMD");

        Runnable updateRoleFields = () -> {
            RoleUtilisateur sel = (RoleUtilisateur) cbRole.getSelectedItem();
            if (sel == RoleUtilisateur.DENTISTE) {
                lblSpec.setText("Spécialité");
                txtSpec.setEnabled(true);
                txtOrdre.setEnabled(true);
                lblOrdre.setForeground(Theme.TEXT_SECONDARY);
            } else if (sel == RoleUtilisateur.SECRETAIRE) {
                lblSpec.setText("Poste");
                if (txtSpec.getText().contains("Chirurgie")) txtSpec.setText("Secrétaire Médicale");
                txtSpec.setEnabled(true);
                txtOrdre.setEnabled(false);
                lblOrdre.setForeground(Theme.TEXT_MUTED);
            } else {
                lblSpec.setText("Spécialité / Poste (N/A)");
                txtSpec.setEnabled(false);
                txtOrdre.setEnabled(false);
                lblOrdre.setForeground(Theme.TEXT_MUTED);
            }
        };
        cbRole.addActionListener(e -> updateRoleFields.run());
        updateRoleFields.run();

        int r = 0;
        addPair(form, gbc, r++, "Rôle RBAC *", cbRole, "N° CIN *", txtCin);
        addPair(form, gbc, r++, "Nom *", txtNom, "Prénom *", txtPrenom);
        addPair(form, gbc, r++, "Téléphone *", txtTel, "Email", txtEmail);
        addPair(form, gbc, r++, "Identifiant *", txtUser, "Mot de passe *", txtPass);

        gbc.weightx = 0.5;
        gbc.gridy = r * 2;
        gbc.insets = new Insets(6, 6, 2, 6);
        gbc.gridx = 0; form.add(lblSpec, gbc);
        gbc.gridx = 1; form.add(lblOrdre, gbc);
        gbc.gridy = r * 2 + 1;
        gbc.insets = new Insets(0, 6, 6, 6);
        txtSpec.setPreferredSize(new Dimension(240, 36));
        txtOrdre.setPreferredSize(new Dimension(240, 36));
        gbc.gridx = 0; form.add(txtSpec, gbc);
        gbc.gridx = 1; form.add(txtOrdre, gbc);

        dlg.setBody(form);

        RoundedButton btnCancel = new RoundedButton("Annuler", RoundedButton.Variant.SECONDARY);
        btnCancel.addActionListener(e -> dlg.dispose());

        RoundedButton btnCreate = new RoundedButton("Créer le compte", VectorIcons.Type.CHECK, RoundedButton.Variant.PRIMARY);
        btnCreate.addActionListener(e -> {
            dlg.clearError();
            RoleUtilisateur role = (RoleUtilisateur) cbRole.getSelectedItem();
            String nom = txtNom.getText().trim().toUpperCase();
            String prenom = txtPrenom.getText().trim();
            String cin = txtCin.getText().trim().toUpperCase();
            String tel = txtTel.getText().trim();
            String email = txtEmail.getText().trim();
            String login = txtUser.getText().trim();
            String pwd = new String(txtPass.getPassword());

            Utilisateur nouveau = switch (role != null ? role : RoleUtilisateur.DENTISTE) {
                case DENTISTE -> new Dentiste(null, nom, prenom, cin, tel, email, "Casablanca",
                        login, "", txtSpec.getText().trim(), txtOrdre.getText().trim(), true, LocalDateTime.now());
                case SECRETAIRE -> new Secretaire(null, nom, prenom, cin, tel, email, "Casablanca",
                        login, "", txtSpec.getText().trim(), BigDecimal.ZERO, true, LocalDateTime.now());
                case ADMINISTRATEUR -> new Administrateur(null, nom, prenom, cin, tel, email, "Casablanca",
                        login, "", 3, true, LocalDateTime.now());
            };

            try {
                Utilisateur saved = authService.creerCompteUtilisateur(nouveau, pwd);
                dlg.dispose();
                rechargerUtilisateurs(saved.getId());
                if (statusLogger != null) statusLogger.accept("Compte @" + saved.getUsername() + " créé.");
                if (onDataChangedCallback != null) onDataChangedCallback.run();
            } catch (ValidationException | DataAccessException ex) {
                dlg.showError(ex.getMessage());
            }
        });

        dlg.addFooterButton(btnCancel);
        dlg.addFooterButton(btnCreate);
        dlg.setVisible(true);
    }

    private void addPair(JPanel form, GridBagConstraints gbc, int logicalRow,
                         String l1, JComponent c1, String l2, JComponent c2) {
        gbc.weightx = 0.5;
        gbc.gridy = logicalRow * 2;
        gbc.insets = new Insets(6, 6, 2, 6);
        gbc.gridx = 0; form.add(Theme.createFormLabel(l1), gbc);
        gbc.gridx = 1; form.add(Theme.createFormLabel(l2), gbc);

        gbc.gridy = logicalRow * 2 + 1;
        gbc.insets = new Insets(0, 6, 6, 6);
        c1.setPreferredSize(new Dimension(240, 36));
        c2.setPreferredSize(new Dimension(240, 36));
        gbc.gridx = 0; form.add(c1, gbc);
        gbc.gridx = 1; form.add(c2, gbc);
    }

    private void supprimerUtilisateur(Utilisateur u) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Supprimer définitivement le compte @" + u.getUsername() + " ?",
                "Confirmation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            authService.supprimerUtilisateur(u.getId());
            fermerTiroir();
            rechargerUtilisateurs();
            if (onDataChangedCallback != null) onDataChangedCallback.run();
        } catch (ValidationException | DataAccessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Suppression impossible", JOptionPane.WARNING_MESSAGE);
        }
    }

    public final void rechargerUtilisateurs() {
        rechargerUtilisateurs(selectedUser != null ? selectedUser.getId() : null);
    }

    private void rechargerUtilisateurs(Integer selectIdAfter) {
        SwingWorker<List<Utilisateur>, Void> w = new SwingWorker<>() {
            @Override
            protected List<Utilisateur> doInBackground() {
                return authService.listerTousLesUtilisateurs();
            }

            @Override
            protected void done() {
                try {
                    cacheUsers = get();
                    appliquerFiltres();
                    if (selectIdAfter != null) {
                        for (int i = 0; i < filteredUsers.size(); i++) {
                            if (Objects.equals(filteredUsers.get(i).getId(), selectIdAfter)) {
                                tableUsers.setRowSelectionInterval(i, i);
                                ouvrirTiroirUtilisateur(filteredUsers.get(i));
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        };
        w.execute();
    }

    private void appliquerFiltres() {
        String kw = txtRecherche.getText().trim().toLowerCase();
        String roleFiltre = (String) cbFiltreRole.getSelectedItem();

        filteredUsers = cacheUsers.stream()
                .filter(u -> roleFiltre == null || "Tous rôles".equals(roleFiltre) || u.getRole().name().equals(roleFiltre))
                .filter(u -> kw.isEmpty()
                        || u.getNomComplet().toLowerCase().contains(kw)
                        || (u.getUsername() != null && u.getUsername().toLowerCase().contains(kw))
                        || (u.getCin() != null && u.getCin().toLowerCase().contains(kw)))
                .toList();

        model.setRowCount(0);
        for (Utilisateur u : filteredUsers) {
            model.addRow(new Object[]{
                    new StatusBadgeRenderer.AvatarCell(u.getNomComplet(), "@" + u.getUsername()),
                    u.getRole().getLibelle(),
                    u.getCin(),
                    u.getTelephone(),
                    u.getEmail() != null ? u.getEmail() : "-",
                    u.isActif() ? "Actif" : "Désactivé"
            });
        }
        lblCount.setText(filteredUsers.size() + (filteredUsers.size() > 1 ? " comptes" : " compte"));
    }
}
