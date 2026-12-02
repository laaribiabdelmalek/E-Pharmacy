package com.epharmacy.ui.panels;

import com.epharmacy.dao.FournisseurDAO;
import com.epharmacy.dao.MedicamentDAO;
import com.epharmacy.dao.ParametresSocieteDAO;
import com.epharmacy.exception.BusinessException;
import com.epharmacy.model.*;
import com.epharmacy.print.BonCommandePrintable;
import com.epharmacy.print.PrintPreviewDialog;
import com.epharmacy.service.ApprovisionnementService;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.scrollbar.AppScrollPane;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import com.epharmacy.util.SessionManager;
import com.epharmacy.util.ValidationUtils;
import com.formdev.flatlaf.FlatClientProperties;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Panneau de gestion des Approvisionnements en 2 étapes avec formulaire rétractable hidemode 3.
 * Étape 1 : Commande en attente (Bon de commande imprimable).
 * Étape 2 : Réception avec quantités ajustables, saisie des lots & péremptions et mise à jour des stocks.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class ApprovisionnementPanel extends JPanel implements SearchablePage {

    private final ApprovisionnementService service = new ApprovisionnementService();
    private final FournisseurDAO fournisseurDAO = new FournisseurDAO();
    private final MedicamentDAO medicamentDAO = new MedicamentDAO();
    private final ParametresSocieteDAO parametresDAO = new ParametresSocieteDAO();

    // Composants principaux
    private AppTable styledTable;
    private JPanel formPanel;
    private JLabel formTitle;
    private AppButton btnReception;
    private AppButton btnPrintBC;
    private AppButton btnAnnulerCmd;

    // Formulaire Étape 1 (Nouvelle commande)
    private JComboBox<FournisseurItem> cbFournisseur;
    private JComboBox<MedicamentItem> cbMedicament;
    private AppInput<JTextField> inQteCmd;
    private AppInput<JTextField> inPrixAchat;
    private DefaultTableModel orderLinesModel;
    private AppTable orderLinesAppTable;
    private JLabel lblTotalEstime;
    private final List<LigneApprovisionnement> tempOrderLines = new ArrayList<>();
    private boolean refreshingCombos = false;
    private String globalSearchQuery = "";

    public ApprovisionnementPanel() {
        initUI();
        chargerDonnees();
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Approvisionnements",
                "Gérez les commandes fournisseurs et la réception des livraisons.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]16[grow, fill]")
        );

        // ==========================================
        // 1. TOOLBAR SUPÉRIEURE (wrapping responsive, zéro troncature)
        // ==========================================
        AppButton btnNouveau = new AppButton("+ Nouvel Approvisionnement", AppButton.Type.PRIMARY);
        btnNouveau.addActionListener(e -> ouvrirFormulaireNouvelleCommande());

        btnReception = new AppButton("Réceptionner la livraison", AppButton.Type.SECONDARY);
        btnReception.setEnabled(false);
        btnReception.addActionListener(e -> ouvrirDialogueReception());

        btnPrintBC = new AppButton("Imprimer Bon de Commande", AppButton.Type.SECONDARY);
        btnPrintBC.setEnabled(false);
        btnPrintBC.addActionListener(e -> imprimerBonCommandeSelectionne());

        btnAnnulerCmd = AppUIUtils.createDangerButton("Annuler la commande");
        btnAnnulerCmd.setEnabled(false);
        btnAnnulerCmd.addActionListener(e -> annulerCommandeSelectionnee());

        JPanel actionButtons = AppUIUtils.createWrappingToolbar(btnNouveau, btnReception, btnPrintBC, btnAnnulerCmd);
        body.add(actionButtons, "growx, wmin 0, wrap");

        // ==========================================
        // 2. FORMULAIRE INLINE COLLAPSIBLE (hidemode 3, 2 lignes équilibrées)
        // ==========================================
        formPanel = AppUIUtils.createCardPanel(new MigLayout("fillx, insets 14 16 14 16", "[grow, fill, 0::]", "[]10[]8[]10[]10[]"));
        formPanel.setVisible(false);

        formTitle = new JLabel("Étape 1 : Nouveau Bon de Commande Fournisseur");
        formTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        formTitle.setForeground(AppColors.mainColor());
        formPanel.add(formTitle, "growx, wrap");

        // Ligne 1 : Fournisseur & Médicament
        JPanel formRow1 = new JPanel(new MigLayout("insets 0, fillx", "[grow, fill, 0::]12[grow, fill, 0::]", "[]"));
        formRow1.setOpaque(false);

        cbFournisseur = new JComboBox<>();
        AppUIUtils.styleComboBox(cbFournisseur);
        formRow1.add(wrapLabeledCombo("Fournisseur *", cbFournisseur), "growx, wmin 110, hmin 54");

        cbMedicament = new JComboBox<>();
        AppUIUtils.styleComboBox(cbMedicament);
        cbMedicament.addActionListener(e -> {
            if (refreshingCombos) return;
            MedicamentItem sel = (MedicamentItem) cbMedicament.getSelectedItem();
            if (sel != null && (inPrixAchat.getInput().getText() == null || inPrixAchat.getInput().getText().isBlank())) {
                double prixEstime = sel.medicament.getPrixVentePublic() * 0.70;
                inPrixAchat.getInput().setText(String.format(Locale.US, "%.2f", prixEstime));
            }
        });
        formRow1.add(wrapLabeledCombo("Médicament", cbMedicament), "growx, wmin 110, hmin 54");
        formPanel.add(formRow1, "growx, wmin 0, wrap");

        // Ligne 2 : Qté, P.U. Achat, Bouton Ajouter
        JPanel formRow2 = new JPanel(new MigLayout("insets 0, fillx", "[grow, fill, 110::]12[grow, fill, 110::]12[]", "[]"));
        formRow2.setOpaque(false);

        inQteCmd = AppInput.textField("Qté *", "100");
        inQteCmd.getInput().setText("100");
        formRow2.add(inQteCmd, "growx, wmin 110, hmin 54");

        inPrixAchat = AppInput.textField("P.U. Achat (DH) *", "0.00");
        formRow2.add(inPrixAchat, "growx, wmin 110, hmin 54");

        AppButton btnAddLine = new AppButton("+ Ajouter", AppButton.Type.PRIMARY);
        btnAddLine.addActionListener(e -> ajouterLigneCommande());
        formRow2.add(btnAddLine, "bottom, h 34!");

        formPanel.add(formRow2, "growx, wmin 0, wrap");

        // Tableau des articles commandés
        orderLinesModel = AppUIUtils.createReadOnlyModel(
                "Médicament", "ID Méd.", "Qté Commandée", "P.U. Achat (DH)", "Sous-Total (DH)"
        );
        orderLinesAppTable = new AppTable(orderLinesModel);
        AppUIUtils.setColumnWidths(orderLinesAppTable, 210, 75, 110, 120, 120);
        AppUIUtils.preserveSelectionOnClicks(orderLinesAppTable);
        formPanel.add(orderLinesAppTable, "growx, wmin 0, h 110:132:155, wrap");

        // Pied du formulaire avec Total et Boutons d'action
        JPanel formBottom = new JPanel(new MigLayout("insets 2 0 0 0, fillx", "[]12[grow, 0::][]", "[center]"));
        formBottom.setOpaque(false);

        AppButton btnSupprLigne = new AppButton("Retirer la ligne", AppButton.Type.SECONDARY);
        btnSupprLigne.addActionListener(e -> retirerLigneCommande());
        formBottom.add(btnSupprLigne, "aligny center");

        lblTotalEstime = new JLabel("Total Estimé : 0.00 DH");
        lblTotalEstime.setFont(AppFonts.get(AppFonts.Weight.BOLD, 14f));
        lblTotalEstime.setForeground(AppColors.mainColor());
        formBottom.add(lblTotalEstime, "growx, wmin 0, aligny center");

        AppButton btnCancelOrder = new AppButton("Annuler", AppButton.Type.SECONDARY);
        btnCancelOrder.addActionListener(e -> fermerFormulaire());

        AppButton btnSaveOrder = new AppButton("Enregistrer la Commande (En attente)", AppButton.Type.PRIMARY);
        btnSaveOrder.addActionListener(e -> validerNouvelleCommande());

        JPanel formActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        formActions.setOpaque(false);
        formActions.add(btnCancelOrder);
        formActions.add(btnSaveOrder);
        formBottom.add(formActions, "right, aligny center");

        formPanel.add(formBottom, "growx, wmin 0");
        body.add(formPanel, "growx, wmin 0, wrap");

        // ==========================================
        // 3. TABLE DES APPROVISIONNEMENTS
        // ==========================================
        styledTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Date", "Fournisseur", "Utilisateur", "Montant (DH)", "Statut"
        ));
        AppUIUtils.setColumnWidths(styledTable, 55, 145, 200, 145, 120, 155);
        AppUIUtils.installBadgeColumn(styledTable, 5, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(styledTable, btnReception, btnPrintBC, btnAnnulerCmd, btnNouveau);

        styledTable.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mettreAJourBoutonsActions();
            }
        });
        body.add(styledTable, "grow, push, wmin 0, h 0::");
    }

    private JPanel wrapLabeledCombo(String labelText, JComboBox<?> combo) {
        JPanel wrapper = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 4px", "[grow, fill, 110::]"));
        wrapper.setOpaque(false);
        wrapper.setMinimumSize(new Dimension(110, 54));
        wrapper.setPreferredSize(new Dimension(200, 54));
        JLabel label = new JLabel(labelText);
        label.putClientProperty(FlatClientProperties.STYLE_CLASS, "eph-input-label");
        label.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 12f));
        label.setForeground(AppColors.secondaryText());
        wrapper.add(label, "growx");
        wrapper.add(combo, "growx, wmin 110, h 34!");
        return wrapper;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getColor("EPharmacy.mainColor") == null) {
            return;
        }
        if (formTitle != null) {
            formTitle.setForeground(AppColors.mainColor());
        }
        if (lblTotalEstime != null) {
            lblTotalEstime.setForeground(AppColors.mainColor());
        }
    }

    private void chargerFournisseursEtMedicaments() {
        refreshingCombos = true;
        try {
            cbFournisseur.removeAllItems();
            List<Fournisseur> fournisseurs = fournisseurDAO.findActifs();
            for (Fournisseur f : fournisseurs) {
                cbFournisseur.addItem(new FournisseurItem(f));
            }

            cbMedicament.removeAllItems();
            List<Medicament> meds = medicamentDAO.findAll();
            for (Medicament m : meds) {
                cbMedicament.addItem(new MedicamentItem(m));
            }
        } finally {
            refreshingCombos = false;
        }
    }

    private void ouvrirFormulaireNouvelleCommande() {
        chargerFournisseursEtMedicaments();
        tempOrderLines.clear();
        orderLinesModel.setRowCount(0);
        inQteCmd.getInput().setText("100");
        inPrixAchat.getInput().setText("");
        majTotalEstime();

        formPanel.setVisible(true);
        revalidate();
        repaint();
    }

    private void fermerFormulaire() {
        formPanel.setVisible(false);
        tempOrderLines.clear();
        orderLinesModel.setRowCount(0);
        revalidate();
        repaint();
    }

    private void ajouterLigneCommande() {
        MedicamentItem selMed = (MedicamentItem) cbMedicament.getSelectedItem();
        if (selMed == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un médicament.", "Attention", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String qteStr = inQteCmd.getInput().getText().trim();
        String prixStr = inPrixAchat.getInput().getText().trim().replace(',', '.');

        if (!ValidationUtils.isPositiveInteger(qteStr)) {
            JOptionPane.showMessageDialog(this, "La quantité commandée doit être un entier positif.", "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!ValidationUtils.isPositiveNumber(prixStr)) {
            JOptionPane.showMessageDialog(this, "Le prix d'achat doit être un nombre positif.", "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int qte = Integer.parseInt(qteStr);
        double pu = Double.parseDouble(prixStr);
        double st = qte * pu;

        LigneApprovisionnement la = new LigneApprovisionnement();
        la.setIdMedicament(selMed.medicament.getIdMedicament());
        la.setNomMedicament(selMed.medicament.getNomCommercial());
        la.setQuantiteCommandee(qte);
        la.setPrixAchatUnitaire(pu);
        tempOrderLines.add(la);

        orderLinesModel.addRow(new Object[]{
                selMed.medicament.getNomCommercial(),
                selMed.medicament.getIdMedicament(),
                qte,
                String.format(Locale.US, "%.2f", pu),
                String.format(Locale.US, "%.2f", st)
        });

        majTotalEstime();
        inPrixAchat.getInput().setText("");
    }

    private void retirerLigneCommande() {
        int row = orderLinesAppTable.getTable().getSelectedRow();
        if (row >= 0 && row < tempOrderLines.size()) {
            tempOrderLines.remove(row);
            orderLinesModel.removeRow(row);
            majTotalEstime();
        }
    }

    private void majTotalEstime() {
        BigDecimal total = tempOrderLines.stream()
                .map(l -> l.getPrixAchatUnitaireBD()
                        .multiply(BigDecimal.valueOf(l.getQuantiteCommandee()))
                        .setScale(2, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        lblTotalEstime.setText("Total Estimé : " + String.format(Locale.US, "%.2f", total.doubleValue()) + " DH");
    }

    private void validerNouvelleCommande() {
        FournisseurItem selFour = (FournisseurItem) cbFournisseur.getSelectedItem();
        if (selFour == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un fournisseur.", "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (tempOrderLines.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Veuillez ajouter au moins un médicament à la commande.", "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }

        Approvisionnement appro = new Approvisionnement();
        appro.setIdFournisseur(selFour.fournisseur.getIdFournisseur());
        appro.setNomFournisseur(selFour.fournisseur.getRaisonSociale());
        Utilisateur user = SessionManager.getInstance().getUtilisateurConnecte();
        appro.setIdUtilisateur(user != null ? user.getIdUtilisateur() : 1);
        appro.setDateApprovisionnement(LocalDateTime.now());
        appro.setStatut("En attente");

        try {
            boolean ok = service.creerCommande(appro, new ArrayList<>(tempOrderLines));
            if (ok) {
                JOptionPane.showMessageDialog(this, "Bon de commande N° " + appro.getIdApprovisionnement() + " créé avec succès (Statut: En attente) !", "Succès", JOptionPane.INFORMATION_MESSAGE);

                int printChoice = JOptionPane.showConfirmDialog(
                        this,
                        "Souhaitez-vous imprimer le Bon de Commande maintenant ?",
                        "Impression Bon de Commande",
                        JOptionPane.YES_NO_OPTION
                );
                if (printChoice == JOptionPane.YES_OPTION) {
                    imprimerBonCommande(appro, tempOrderLines, selFour.fournisseur);
                }

                fermerFormulaire();
                chargerDonnees();
            } else {
                JOptionPane.showMessageDialog(this, "Erreur lors de la création de la commande.", "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        } catch (BusinessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Règle de Gestion", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erreur lors de la création : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void mettreAJourBoutonsActions() {
        int idAppro = AppUIUtils.getSelectedId(styledTable);
        if (idAppro <= 0) {
            btnReception.setEnabled(false);
            btnPrintBC.setEnabled(false);
            btnAnnulerCmd.setEnabled(false);
            return;
        }

        Approvisionnement a = service.getParId(idAppro);
        if (a != null) {
            boolean isEnAttente = "En attente".equalsIgnoreCase(a.getStatut());
            btnReception.setEnabled(isEnAttente);
            btnAnnulerCmd.setEnabled(isEnAttente);
            btnPrintBC.setEnabled(true);
        } else {
            btnReception.setEnabled(false);
            btnPrintBC.setEnabled(false);
            btnAnnulerCmd.setEnabled(false);
        }
    }

    private void imprimerBonCommandeSelectionne() {
        int idAppro = AppUIUtils.getSelectedId(styledTable);
        if (idAppro <= 0) return;
        Approvisionnement a = service.getParId(idAppro);
        if (a == null) return;
        List<LigneApprovisionnement> lignes = service.getLignes(idAppro);
        Fournisseur f = fournisseurDAO.findById(a.getIdFournisseur());
        imprimerBonCommande(a, lignes, f);
    }

    private void imprimerBonCommande(Approvisionnement appro, List<LigneApprovisionnement> lignes, Fournisseur f) {
        ParametresSociete params = parametresDAO.find();
        BonCommandePrintable printable = new BonCommandePrintable(appro, lignes, params, f);
        Window parent = SwingUtilities.getWindowAncestor(this);
        PrintPreviewDialog dialog = new PrintPreviewDialog(parent, "Bon de Commande Fournisseur (A4)", printable, PrintPreviewDialog.createA4PageFormat());
        dialog.setVisible(true);
    }

    private void annulerCommandeSelectionnee() {
        int idAppro = AppUIUtils.getSelectedId(styledTable);
        if (idAppro <= 0) return;

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Êtes-vous sûr de vouloir annuler la commande N° " + idAppro + " ?",
                "Confirmation d'annulation",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (choice == JOptionPane.YES_OPTION) {
            boolean ok = service.annulerCommande(idAppro);
            if (ok) {
                JOptionPane.showMessageDialog(this, "Commande N° " + idAppro + " annulée.", "Confirmation", JOptionPane.INFORMATION_MESSAGE);
                chargerDonnees();
            } else {
                JOptionPane.showMessageDialog(this, "Impossible d'annuler cette commande.", "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // ==========================================
    // ÉTAPE 2 : RÉCEPTION DE LA LIVRAISON
    // ==========================================
    private void ouvrirDialogueReception() {
        int idAppro = AppUIUtils.getSelectedId(styledTable);
        if (idAppro <= 0) return;

        Approvisionnement a = service.getParId(idAppro);
        if (a == null || !"En attente".equalsIgnoreCase(a.getStatut())) {
            JOptionPane.showMessageDialog(this, "Seules les commandes 'En attente' peuvent être réceptionnées.", "Attention", JOptionPane.WARNING_MESSAGE);
            return;
        }

        List<LigneApprovisionnement> lignesOriginales = service.getLignes(idAppro);
        if (lignesOriginales == null || lignesOriginales.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Cette commande ne contient aucun article à réceptionner.",
                    "Commande vide", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Window parentWindow = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(parentWindow, "Réception de Livraison — Commande N° " + a.getIdApprovisionnement(), Dialog.ModalityType.APPLICATION_MODAL);
        Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int dlgW = Math.min(1040, (int) (screenBounds.width * 0.88));
        int dlgH = Math.min(580, (int) (screenBounds.height * 0.85));
        dialog.setSize(dlgW, dlgH);
        dialog.setMinimumSize(new Dimension(Math.min(720, dlgW), Math.min(400, dlgH)));
        dialog.setLocationRelativeTo(this);
        dialog.getContentPane().setBackground(AppColors.mainBg());
        dialog.setLayout(new MigLayout("fill, insets 16", "[grow, fill, 0::]", "[]12[grow, fill]14[]"));

        // Header info
        JPanel dlgHeader = AppUIUtils.createCardPanel(new MigLayout("insets 12 16 12 16", "[grow]", "[]"));
        JLabel lblInfo = new JLabel("Fournisseur : " + a.getNomFournisseur() + "  |  Date Commande : " + ValidationUtils.formatDateTime(a.getDateApprovisionnement()));
        lblInfo.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 14f));
        lblInfo.setForeground(AppColors.mainText());
        dlgHeader.add(lblInfo, "grow");
        dialog.add(dlgHeader, "growx, wrap");

        // Table éditable
        String[] cols = new String[]{"Médicament", "ID Méd.", "Qté Cmd", "Qté Reçue *", "P.U Achat *", "N° Lot *", "Date Exp. * (YYYY-MM-DD)", "Sous-Total"};
        DefaultTableModel recepModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return col == 3 || col == 4 || col == 5 || col == 6;
            }
        };

        LocalDate defExp = LocalDate.now().plusYears(2);
        for (LigneApprovisionnement la : lignesOriginales) {
            int qteCmd = la.getQuantiteCommandee();
            double pu = la.getPrixAchatUnitaire();
            double st = qteCmd * pu;
            recepModel.addRow(new Object[]{
                    la.getNomMedicament() != null ? la.getNomMedicament() : ("Médicament #" + la.getIdMedicament()),
                    la.getIdMedicament(),
                    qteCmd,
                    qteCmd,
                    String.format(Locale.US, "%.2f", pu),
                    "LOT-" + (System.currentTimeMillis() % 100000),
                    defExp.toString(),
                    String.format(Locale.US, "%.2f", st)
            });
        }

        JTable recepTable = new JTable(recepModel);
        recepTable.setRowHeight(36);
        recepTable.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
        recepTable.setBackground(AppColors.lightElement());
        recepTable.setForeground(AppColors.mainText());
        recepTable.setShowGrid(false);
        recepTable.setIntercellSpacing(new Dimension(0, 1));
        recepTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        recepTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);

        JTableHeader recepHeader = recepTable.getTableHeader();
        recepHeader.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        recepHeader.setBackground(AppColors.border());
        recepHeader.setForeground(AppColors.secondaryText());
        recepHeader.setPreferredSize(new Dimension(0, 38));
        recepHeader.setReorderingAllowed(false);

        if (recepTable.getColumnModel().getColumnCount() >= 8) {
            recepTable.getColumnModel().getColumn(0).setPreferredWidth(180);
            recepTable.getColumnModel().getColumn(1).setPreferredWidth(55);
            recepTable.getColumnModel().getColumn(2).setPreferredWidth(75);
            recepTable.getColumnModel().getColumn(3).setPreferredWidth(85);
            recepTable.getColumnModel().getColumn(4).setPreferredWidth(95);
            recepTable.getColumnModel().getColumn(5).setPreferredWidth(110);
            recepTable.getColumnModel().getColumn(6).setPreferredWidth(160);
            recepTable.getColumnModel().getColumn(7).setPreferredWidth(95);
        }

        JLabel lblTotalRecep = new JLabel();
        lblTotalRecep.setFont(AppFonts.get(AppFonts.Weight.BOLD, 15f));
        lblTotalRecep.setForeground(AppColors.success());

        final boolean[] isUpdating = {false};
        Runnable recalcTotal = () -> {
            if (isUpdating[0]) return;
            isUpdating[0] = true;
            try {
                double total = 0;
                for (int r = 0; r < recepModel.getRowCount(); r++) {
                    try {
                        Object qObj = recepModel.getValueAt(r, 3);
                        Object pObj = recepModel.getValueAt(r, 4);
                        if (qObj != null && pObj != null) {
                            int q = Integer.parseInt(qObj.toString().trim());
                            double p = Double.parseDouble(pObj.toString().trim().replace(',', '.'));
                            double st = q * p;
                            recepModel.setValueAt(String.format(Locale.US, "%.2f", st), r, 7);
                            total += st;
                        }
                    } catch (Exception ignored) {
                    }
                }
                lblTotalRecep.setText("Montant Total Réception : " + String.format(Locale.US, "%.2f", total) + " DH");
            } finally {
                isUpdating[0] = false;
            }
        };

        recepModel.addTableModelListener(e -> {
            if (isUpdating[0]) return;
            if (e.getColumn() == 3 || e.getColumn() == 4) {
                SwingUtilities.invokeLater(recalcTotal);
            }
        });
        recalcTotal.run();

        AppScrollPane recepScroll = new AppScrollPane(recepTable);
        recepScroll.getViewport().setBackground(AppColors.lightElement());
        JPanel recepCard = AppUIUtils.createCardPanel(new MigLayout("fill, insets 4", "[grow, fill]", "[grow, fill]"));
        recepCard.add(recepScroll, "grow");
        dialog.add(recepCard, "grow, push, h 0::, wrap");

        // Footer buttons (aucune troncature horizontale)
        JPanel dlgFooter = new JPanel(new MigLayout("insets 0, fillx", "[grow, 0::][]", "[]"));
        dlgFooter.setOpaque(false);
        dlgFooter.add(lblTotalRecep, "wmin 0");

        AppButton btnValider = new AppButton("Valider la Réception & Mettre à jour les stocks", AppButton.Type.PRIMARY);
        btnValider.addActionListener(ev -> {
            if (recepTable.isEditing() && recepTable.getCellEditor() != null) {
                recepTable.getCellEditor().stopCellEditing();
            }

            List<LigneApprovisionnement> lignesRecues = new ArrayList<>();
            List<Lot> lots = new ArrayList<>();
            LocalDate today = LocalDate.now();

            for (int r = 0; r < recepModel.getRowCount(); r++) {
                int idMed = (int) recepModel.getValueAt(r, 1);
                int qteCmd = (int) recepModel.getValueAt(r, 2);

                String qteRecueStr = recepModel.getValueAt(r, 3).toString().trim();
                String puStr = recepModel.getValueAt(r, 4).toString().trim().replace(',', '.');
                String numLot = recepModel.getValueAt(r, 5).toString().trim();
                String dateExpStr = recepModel.getValueAt(r, 6).toString().trim();

                if (!ValidationUtils.isPositiveInteger(qteRecueStr) && !qteRecueStr.equals("0")) {
                    JOptionPane.showMessageDialog(dialog, "Ligne " + (r + 1) + " : Quantité reçue invalide.", "Erreur de validation", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                if (!ValidationUtils.isPositiveNumber(puStr)) {
                    JOptionPane.showMessageDialog(dialog, "Ligne " + (r + 1) + " : Prix unitaire invalide.", "Erreur de validation", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                int qteRecue = Integer.parseInt(qteRecueStr);
                double pu = Double.parseDouble(puStr);

                if (qteRecue > 0) {
                    if (numLot.isBlank()) {
                        JOptionPane.showMessageDialog(dialog, "Ligne " + (r + 1) + " : Le N° de lot est obligatoire pour les articles reçus.", "Validation", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    LocalDate expDate;
                    try {
                        expDate = LocalDate.parse(dateExpStr);
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(dialog, "Ligne " + (r + 1) + " : Format de date d'expiration invalide (YYYY-MM-DD).", "Validation", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    if (!expDate.isAfter(today)) {
                        JOptionPane.showMessageDialog(dialog, "Ligne " + (r + 1) + " : La date d'expiration doit être strictement supérieure à aujourd'hui.", "Validation", JOptionPane.WARNING_MESSAGE);
                        return;
                    }

                    Lot lot = new Lot();
                    lot.setNumeroLot(numLot);
                    lot.setDateExpiration(expDate);
                    lots.add(lot);
                } else {
                    Lot emptyLot = new Lot();
                    emptyLot.setNumeroLot("NON_RECU");
                    emptyLot.setDateExpiration(today.plusDays(1));
                    lots.add(emptyLot);
                }

                LigneApprovisionnement la = new LigneApprovisionnement();
                la.setIdMedicament(idMed);
                la.setQuantiteCommandee(qteCmd);
                la.setQuantiteRecue(qteRecue);
                la.setPrixAchatUnitaire(pu);
                lignesRecues.add(la);
            }

            try {
                boolean ok = service.validerReception(a.getIdApprovisionnement(), lignesRecues, lots);
                if (ok) {
                    JOptionPane.showMessageDialog(dialog, "Réception validée avec succès ! Les stocks et lots ont été mis à jour.", "Succès", JOptionPane.INFORMATION_MESSAGE);
                    dialog.dispose();
                    chargerDonnees();
                } else {
                    JOptionPane.showMessageDialog(dialog, "Erreur lors de la validation de la réception.", "Erreur", JOptionPane.ERROR_MESSAGE);
                }
            } catch (BusinessException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Règle de Gestion", JOptionPane.WARNING_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "Erreur lors de la validation : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        });

        AppButton btnFermer = new AppButton("Fermer", AppButton.Type.SECONDARY);
        btnFermer.addActionListener(ev -> dialog.dispose());

        JPanel dlgBtns = AppUIUtils.createWrappingToolbar(btnFermer, btnValider);
        dlgFooter.add(dlgBtns, "right");
        dialog.add(dlgFooter, "growx, wmin 0");

        dialog.setVisible(true);
    }

    @Override
    public void onGlobalSearch(String query) {
        this.globalSearchQuery = query != null ? query.trim() : "";
        chargerDonnees();
    }

    @Override
    public void clearSearchFilter() {
        this.globalSearchQuery = "";
    }

    public void chargerDonnees() {
        List<Approvisionnement> data = service.getTous();
        if (!globalSearchQuery.isBlank()) {
            String kw = globalSearchQuery.toLowerCase(Locale.ROOT);
            data = data.stream()
                    .filter(a -> String.valueOf(a.getIdApprovisionnement()).contains(kw)
                            || (a.getNomFournisseur() != null && a.getNomFournisseur().toLowerCase(Locale.ROOT).contains(kw))
                            || (a.getNomUtilisateur() != null && a.getNomUtilisateur().toLowerCase(Locale.ROOT).contains(kw))
                            || (a.getStatut() != null && a.getStatut().toLowerCase(Locale.ROOT).contains(kw)))
                    .toList();
        }
        AppUIUtils.setTableData(styledTable, data.stream().map(a -> new Object[]{
                a.getIdApprovisionnement(),
                a.getDateApprovisionnement() != null ? ValidationUtils.formatDateTime(a.getDateApprovisionnement()) : "",
                a.getNomFournisseur(),
                a.getNomUtilisateur(),
                String.format(Locale.US, "%.2f", a.getMontantTotal()),
                a.getStatut()
        }).toArray(Object[][]::new));
        mettreAJourBoutonsActions();
    }

    // Classes utilitaires d'affichage ComboBox
    private static class FournisseurItem {
        final Fournisseur fournisseur;

        FournisseurItem(Fournisseur f) {
            this.fournisseur = f;
        }

        @Override
        public String toString() {
            return fournisseur.getRaisonSociale() + " (ID:" + fournisseur.getIdFournisseur() + ")";
        }
    }

    private static class MedicamentItem {
        final Medicament medicament;

        MedicamentItem(Medicament m) {
            this.medicament = m;
        }

        @Override
        public String toString() {
            return medicament.getNomCommercial() + " (" + (medicament.getDosage() != null ? medicament.getDosage() : "") + ")";
        }
    }
}
