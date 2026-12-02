package com.epharmacy.ui.panels;

import com.epharmacy.dao.ClientDAO;
import com.epharmacy.dao.MedicamentDAO;
import com.epharmacy.dao.ParametresSocieteDAO;
import com.epharmacy.exception.BusinessException;
import com.epharmacy.model.*;
import com.epharmacy.print.FacturePrintable;
import com.epharmacy.print.PrintPreviewDialog;
import com.epharmacy.print.TicketPrintable;
import com.epharmacy.security.AccessControl;
import com.epharmacy.service.StockService;
import com.epharmacy.service.VenteService;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import com.epharmacy.util.SessionManager;
import com.epharmacy.util.ValidationUtils;
import com.formdev.flatlaf.FlatClientProperties;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Panneau de gestion des Ventes (Point de Vente POS et Historique).
 * <ul>
 *     <li>Layout parent rétractable {@code hidemode 3} avec expansion verticale totale du tableau</li>
 *     <li>Toolbar supérieure avec "+ Nouvelle Vente", "Annuler la Vente" et réimpressions</li>
 *     <li>Formulaire inline collapsible avec barre de saisie compacte, panier AppTable et pied d'action</li>
 *     <li>Validation FEFO atomique, vérification ordonnance et blocage modification P.U. pour EMPLOYE</li>
 * </ul>
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class VentePanel extends JPanel implements SearchablePage {

    private final VenteService venteService = new VenteService();
    private final StockService stockService = new StockService();
    private final MedicamentDAO medicamentDAO = new MedicamentDAO();
    private final ClientDAO clientDAO = new ClientDAO();
    private final ParametresSocieteDAO parametresDAO = new ParametresSocieteDAO();

    // Toolbar supérieure
    private AppButton btnNouvelleVente;
    private AppButton btnAnnulerVente;
    private AppButton btnPrintTicket;
    private AppButton btnPrintFacture;

    // Formulaire Inline Collapsible
    private JPanel formPanel;
    private JLabel formTitle;
    private JComboBox<String> cbClient;
    private List<Client> clients = new ArrayList<>();
    private JComboBox<MedicamentItem> cbMedicament;
    private AppInput<JTextField> inQte;
    private AppInput<JTextField> inPrix;
    private AppInput<JComboBox<String>> inPaiement;
    private DefaultTableModel cartModel;
    private AppTable cartAppTable;
    private JLabel lblTotal;
    private final List<CartItem> cartItems = new ArrayList<>();
    private boolean refreshingCombos = false;
    private String globalSearchQuery = "";

    // Table Historique principale
    private AppTable historyTable;

    public VentePanel() {
        initUI();
        chargerHistorique();
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Ventes",
                "Point de vente et historique des opérations commerciales.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]16[grow, fill]")
        );

        // ==========================================
        // 1. TOOLBAR SUPÉRIEURE (wrapping responsive, zéro troncature)
        // ==========================================
        btnNouvelleVente = new AppButton("+ Nouvelle Vente", AppButton.Type.PRIMARY);
        btnNouvelleVente.addActionListener(e -> ouvrirFormulaireNouvelleVente());

        btnAnnulerVente = AppUIUtils.createDangerButton("Annuler la Vente");
        btnAnnulerVente.setEnabled(false);
        btnAnnulerVente.addActionListener(e -> annulerVenteSelectionnee());

        btnPrintTicket = new AppButton("Imprimer Ticket", AppButton.Type.SECONDARY);
        btnPrintTicket.setEnabled(false);
        btnPrintTicket.addActionListener(e -> imprimerTicketHistorique());

        btnPrintFacture = new AppButton("Imprimer Facture", AppButton.Type.SECONDARY);
        btnPrintFacture.setEnabled(false);
        btnPrintFacture.addActionListener(e -> imprimerFactureHistorique());

        JPanel actionButtons = AppUIUtils.createWrappingToolbar(btnNouvelleVente, btnAnnulerVente, btnPrintTicket, btnPrintFacture);
        body.add(actionButtons, "growx, wmin 0, wrap");

        // ==========================================
        // 2. FORMULAIRE INLINE COLLAPSIBLE (hidemode 3, 2 lignes équilibrées)
        // ==========================================
        formPanel = AppUIUtils.createCardPanel(new MigLayout("fillx, insets 14 16 14 16", "[grow, fill, 0::]", "[]10[]8[]10[]10[]"));
        formPanel.setVisible(false);

        formTitle = new JLabel("Nouvelle Vente");
        formTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        formTitle.setForeground(AppColors.mainColor());
        formPanel.add(formTitle, "growx, wrap");

        // Ligne 1 : Client, Médicament, Paiement
        JPanel row1 = new JPanel(new MigLayout("insets 0, fillx", "[grow, fill, 0::]12[grow, fill, 0::]12[grow 0, fill, 120::160]", "[]"));
        row1.setOpaque(false);

        cbClient = new JComboBox<>();
        AppUIUtils.styleComboBox(cbClient);
        row1.add(wrapLabeledCombo("Client", cbClient), "growx, wmin 110, hmin 54");

        cbMedicament = new JComboBox<>();
        AppUIUtils.styleComboBox(cbMedicament);
        cbMedicament.addActionListener(e -> {
            if (refreshingCombos) return;
            MedicamentItem sel = (MedicamentItem) cbMedicament.getSelectedItem();
            if (sel != null && sel.medicament != null) {
                inPrix.getInput().setText(String.format(Locale.US, "%.2f", sel.medicament.getPrixVentePublic()));
            }
        });
        row1.add(wrapLabeledCombo("Médicament", cbMedicament), "growx, wmin 110, hmin 54");

        inPaiement = AppInput.dropdown("Paiement", "Mode", "ESPECES", "CARTE", "CREDIT");
        inPaiement.getInput().setSelectedIndex(0);
        row1.add(inPaiement, "growx, wmin 110, hmin 54");

        formPanel.add(row1, "growx, wmin 0, wrap");

        // Ligne 2 : Qté, P.U., Bouton Ajouter
        JPanel row2 = new JPanel(new MigLayout("insets 0, fillx", "[grow, fill, 110::]12[grow, fill, 110::]12[]", "[]"));
        row2.setOpaque(false);

        inQte = AppInput.textField("Qté *", "1");
        inQte.getInput().setText("1");
        row2.add(inQte, "growx, wmin 110, hmin 54");

        inPrix = AppInput.textField("P.U. (DH) *", "0.00");
        appliquerRestrictionPrixEmploye();
        row2.add(inPrix, "growx, wmin 110, hmin 54");

        AppButton btnAdd = new AppButton("+ Ajouter", AppButton.Type.PRIMARY);
        btnAdd.addActionListener(e -> ajouterAuPanier());
        row2.add(btnAdd, "bottom, h 34!");

        formPanel.add(row2, "growx, wmin 0, wrap");

        // Ligne 3 : Tableau des articles du panier
        cartModel = AppUIUtils.createReadOnlyModel(
                "Médicament", "ID Méd.", "Qté", "P.U. Vente (DH)", "Sous-Total (DH)"
        );
        cartAppTable = new AppTable(cartModel);
        AppUIUtils.setColumnWidths(cartAppTable, 210, 75, 85, 120, 120);
        AppUIUtils.preserveSelectionOnClicks(cartAppTable);
        formPanel.add(cartAppTable, "growx, wmin 0, h 110:132:155, wrap");

        // Ligne 4 : Pied du formulaire avec Total et Actions
        JPanel formBottom = new JPanel(new MigLayout("insets 2 0 0 0, fillx", "[]12[grow, 0::][]", "[center]"));
        formBottom.setOpaque(false);

        AppButton btnRemove = new AppButton("Retirer la ligne", AppButton.Type.SECONDARY);
        btnRemove.addActionListener(e -> retirerDuPanier());
        formBottom.add(btnRemove, "aligny center");

        lblTotal = new JLabel("Total : 0.00 DH");
        lblTotal.setFont(AppFonts.get(AppFonts.Weight.BOLD, 14f));
        lblTotal.setForeground(AppColors.mainColor());
        formBottom.add(lblTotal, "growx, wmin 0, aligny center");

        AppButton btnAnnuler = new AppButton("Annuler", AppButton.Type.SECONDARY);
        btnAnnuler.addActionListener(e -> fermerFormulaire());

        AppButton btnValider = new AppButton("Valider la Vente", AppButton.Type.PRIMARY);
        btnValider.addActionListener(e -> validerVente());

        JPanel formActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        formActions.setOpaque(false);
        formActions.add(btnAnnuler);
        formActions.add(btnValider);
        formBottom.add(formActions, "right, aligny center");

        formPanel.add(formBottom, "growx, wmin 0");
        body.add(formPanel, "growx, wmin 0, wrap");

        // ==========================================
        // 3. TABLE PRINCIPALE DE L'HISTORIQUE DES VENTES
        // ==========================================
        historyTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Date", "Client", "Montant (DH)", "Paiement", "Statut"
        ));
        AppUIUtils.setColumnWidths(historyTable, 55, 150, 200, 125, 115, 130);
        AppUIUtils.installBadgeColumn(historyTable, 5, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(historyTable, btnAnnulerVente, btnPrintTicket, btnPrintFacture, btnNouvelleVente);

        historyTable.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mettreAJourBoutonsActions();
            }
        });
        body.add(historyTable, "grow, push, wmin 0, h 0::");
    }

    private void appliquerRestrictionPrixEmploye() {
        boolean isEmploye = SessionManager.getInstance().isConnecte()
                && "EMPLOYE".equalsIgnoreCase(SessionManager.getInstance().getUtilisateurConnecte().getRole());
        inPrix.getInput().setEditable(!isEmploye);
        if (isEmploye) {
            inPrix.getInput().setBackground(AppColors.mainBg());
            inPrix.getInput().setToolTipText("Modification du prix réservée aux pharmaciens et administrateurs");
        } else {
            inPrix.getInput().setBackground(AppColors.lightElement());
            inPrix.getInput().setToolTipText(null);
        }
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
        if (lblTotal != null) {
            lblTotal.setForeground(AppColors.mainColor());
        }
        if (inPrix != null) {
            appliquerRestrictionPrixEmploye();
        }
    }

    private void chargerClientsEtMedicaments() {
        refreshingCombos = true;
        try {
            cbClient.removeAllItems();
            cbClient.addItem("-- Vente comptoir --");
            clients = clientDAO.findAll();
            for (Client c : clients) {
                cbClient.addItem(c.getPrenom() + " " + c.getNom() + " (ID:" + c.getIdClient() + ")");
            }

            cbMedicament.removeAllItems();
            List<Medicament> meds = medicamentDAO.findAll();
            for (Medicament m : meds) {
                if (m.getQuantiteDisponible() > 0 && "COMMERCIALISE".equalsIgnoreCase(m.getStatut())) {
                    cbMedicament.addItem(new MedicamentItem(m));
                }
            }
        } finally {
            refreshingCombos = false;
        }

        if (cbMedicament.getItemCount() > 0) {
            cbMedicament.setSelectedIndex(0);
            MedicamentItem sel = (MedicamentItem) cbMedicament.getSelectedItem();
            if (sel != null && sel.medicament != null) {
                inPrix.getInput().setText(String.format(Locale.US, "%.2f", sel.medicament.getPrixVentePublic()));
            }
        } else {
            inPrix.getInput().setText("");
        }
    }

    private void ouvrirFormulaireNouvelleVente() {
        chargerClientsEtMedicaments();
        cartItems.clear();
        cartModel.setRowCount(0);
        inQte.getInput().setText("1");
        inPaiement.getInput().setSelectedIndex(0);
        majTotal();
        appliquerRestrictionPrixEmploye();

        formPanel.setVisible(true);
        revalidate();
        repaint();
        cbMedicament.requestFocusInWindow();
    }

    private void fermerFormulaire() {
        formPanel.setVisible(false);
        cartItems.clear();
        cartModel.setRowCount(0);
        majTotal();
        historyTable.getTable().clearSelection();
        mettreAJourBoutonsActions();
        revalidate();
        repaint();
    }

    private void ajouterAuPanier() {
        MedicamentItem selMed = (MedicamentItem) cbMedicament.getSelectedItem();
        if (selMed == null || selMed.medicament == null) {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un médicament.", "Attention", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Règle pharmacie : Médicament nécessitant ordonnance
        if (selMed.medicament.isOrdonnanceRequise()) {
            int rep = JOptionPane.showConfirmDialog(
                    this,
                    "Ce médicament (" + selMed.medicament.getNomCommercial() + ") est soumis à prescription médicale obligatoire.\n" +
                    "Avez-vous vérifié la validité de l'ordonnance médicale du client ?",
                    "Prescription Médicale Obligatoire",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (rep != JOptionPane.YES_OPTION) {
                return;
            }
        }

        String qteStr = inQte.getInput().getText().trim();
        String prixStr = inPrix.getInput().getText().trim().replace(',', '.');

        if (!ValidationUtils.isPositiveInteger(qteStr)) {
            JOptionPane.showMessageDialog(this, "La quantité doit être un entier strictement positif.", "Erreur de saisie", JOptionPane.ERROR_MESSAGE);
            inQte.getInput().requestFocus();
            return;
        }
        if (!ValidationUtils.isPositiveNumber(prixStr)) {
            JOptionPane.showMessageDialog(this, "Le prix unitaire doit être un nombre positif.", "Erreur de saisie", JOptionPane.ERROR_MESSAGE);
            inPrix.getInput().requestFocus();
            return;
        }

        int qte = Integer.parseInt(qteStr);
        double pu = Double.parseDouble(prixStr);

        int existingQty = cartItems.stream()
                .filter(item -> item.idMedicament == selMed.medicament.getIdMedicament())
                .mapToInt(item -> item.quantite)
                .sum();

        if (existingQty + qte > selMed.medicament.getQuantiteDisponible()) {
            JOptionPane.showMessageDialog(this,
                    "Stock insuffisant pour " + selMed.medicament.getNomCommercial() + " !\n"
                            + "Disponible : " + selMed.medicament.getQuantiteDisponible() + " unité(s)\n"
                            + "Déjà dans le panier : " + existingQty + " unité(s)",
                    "Avertissement Stock", JOptionPane.WARNING_MESSAGE);
            return;
        }

        CartItem existing = null;
        for (CartItem it : cartItems) {
            if (it.idMedicament == selMed.medicament.getIdMedicament()) {
                existing = it;
                break;
            }
        }

        if (existing != null) {
            existing.quantite += qte;
            existing.prixUnitaireVente = pu;
        } else {
            CartItem it = new CartItem();
            it.idMedicament = selMed.medicament.getIdMedicament();
            it.nomMedicament = selMed.medicament.getNomCommercial();
            it.dosage = selMed.medicament.getDosage();
            it.quantite = qte;
            it.prixUnitaireVente = pu;
            cartItems.add(it);
        }

        rafraichirTableauPanier();
        majTotal();
        inQte.getInput().setText("1");
    }

    private void retirerDuPanier() {
        int row = cartAppTable.getTable().getSelectedRow();
        if (row >= 0 && row < cartItems.size()) {
            cartItems.remove(row);
            rafraichirTableauPanier();
            majTotal();
        } else {
            JOptionPane.showMessageDialog(this, "Veuillez sélectionner un article du panier à retirer.", "Sélection requise", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void rafraichirTableauPanier() {
        cartModel.setRowCount(0);
        for (CartItem it : cartItems) {
            String medLabel = it.nomMedicament + (it.dosage != null && !it.dosage.isBlank() ? " (" + it.dosage + ")" : "");
            cartModel.addRow(new Object[]{
                    medLabel,
                    it.idMedicament,
                    it.quantite,
                    String.format(Locale.US, "%.2f", it.prixUnitaireVente),
                    String.format(Locale.US, "%.2f", it.getSousTotal())
            });
        }
    }

    private void majTotal() {
        BigDecimal total = cartItems.stream()
                .map(CartItem::getSousTotalBD)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        lblTotal.setText("Total : " + String.format(Locale.US, "%.2f", total.doubleValue()) + " DH");
    }

    private void validerVente() {
        if (cartItems.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le panier est vide ! Veuillez ajouter au moins un médicament.", "Attention", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String modePaiement = (String) inPaiement.getInput().getSelectedItem();
        int clientIdx = cbClient.getSelectedIndex();
        Client selectedClient = null;

        if (clientIdx > 0 && clientIdx <= clients.size()) {
            selectedClient = clients.get(clientIdx - 1);
        }

        if ("CREDIT".equals(modePaiement) && (selectedClient == null || selectedClient.getIdClient() <= 0)) {
            JOptionPane.showMessageDialog(this,
                    "Le paiement à crédit nécessite la sélection d'un client enregistré !",
                    "Validation Client", JOptionPane.WARNING_MESSAGE);
            cbClient.requestFocus();
            return;
        }

        List<LigneVente> allLignesVente = new ArrayList<>();
        try {
            for (CartItem item : cartItems) {
                List<LigneVente> fefoLignes = stockService.decrementerStock(item.idMedicament, item.quantite, item.prixUnitaireVente);
                for (LigneVente lv : fefoLignes) {
                    lv.setDosage(item.dosage);
                    allLignesVente.add(lv);
                }
            }
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur de Stock", JOptionPane.ERROR_MESSAGE);
            return;
        }

        Utilisateur currentUser = SessionManager.getInstance().getUtilisateurConnecte();
        Vente vente = new Vente();
        vente.setIdUtilisateur(currentUser != null ? currentUser.getIdUtilisateur() : 1);
        vente.setDateVente(LocalDateTime.now());
        vente.setModePaiement(modePaiement);
        vente.setStatut("VALIDEE");

        if (selectedClient != null) {
            vente.setIdClient(selectedClient.getIdClient());
            vente.setNomClient(selectedClient.getPrenom() + " " + selectedClient.getNom());
        } else {
            vente.setNomClient("Comptoir");
        }

        String vendeurNom = currentUser != null ? currentUser.getPrenom() + " " + currentUser.getNom() : "Pharmacien";
        vente.setNomUtilisateur(vendeurNom);

        try {
            boolean success = venteService.enregistrerVente(vente, allLignesVente);
            if (success) {
                fermerFormulaire();
                chargerHistorique();
                proposerImpression(vente, allLignesVente, selectedClient);
            }
        } catch (BusinessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Règle de Gestion", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void annulerVenteSelectionnee() {
        int idVente = AppUIUtils.getSelectedId(historyTable);
        if (idVente <= 0) return;

        Vente v = venteService.getVenteParId(idVente);
        if (v == null || !"VALIDEE".equalsIgnoreCase(v.getStatut())) {
            JOptionPane.showMessageDialog(this, "Seule une vente au statut VALIDEE peut être annulée.", "Action non autorisée", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String motif = JOptionPane.showInputDialog(
                this,
                "Motif de l'annulation de la vente #" + idVente + " :",
                "Annulation de Vente",
                JOptionPane.QUESTION_MESSAGE
        );

        if (motif != null && !motif.isBlank()) {
            try {
                int userId = SessionManager.getInstance().isConnecte()
                        ? SessionManager.getInstance().getUtilisateurConnecte().getIdUtilisateur() : 1;
                boolean ok = venteService.annulerVente(idVente, userId, motif.trim());
                if (ok) {
                    JOptionPane.showMessageDialog(this, "La vente #" + idVente + " a été annulée avec succès.\nLes stocks ont été réintégrés.", "Annulation Confirmée", JOptionPane.INFORMATION_MESSAGE);
                    chargerHistorique();
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Erreur lors de l'annulation : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void proposerImpression(Vente vente, List<LigneVente> lignes, Client client) {
        Window parent = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(parent, "Confirmation de Vente", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new MigLayout("fill, insets 20", "[grow, fill, 0::]", "[]12[]16[]"));
        dialog.getContentPane().setBackground(AppColors.mainBg());
        Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int dlgW = Math.min(680, (int) (screenBounds.width * 0.88));
        int dlgH = Math.min(280, (int) (screenBounds.height * 0.82));
        dialog.setMinimumSize(new Dimension(Math.min(520, dlgW), Math.min(230, dlgH)));
        dialog.setSize(dlgW, dlgH);
        dialog.setResizable(true);
        dialog.setLocationRelativeTo(this);

        JPanel headerPanel = AppUIUtils.createCardPanel(new MigLayout("insets 14 16 14 16, wrap 1, gapy 6", "[grow, fill, 0::]", "[]4[]"));

        JLabel lblTitle = new JLabel("Vente enregistrée avec succès !");
        lblTitle.setFont(AppFonts.get(AppFonts.Weight.BOLD, 16f));
        lblTitle.setForeground(AppColors.success());
        headerPanel.add(lblTitle);

        JLabel lblMontant = new JLabel(String.format(Locale.US, "Montant total réglé : %.2f DH", vente.getMontantTotal()));
        lblMontant.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 14f));
        lblMontant.setForeground(AppColors.mainText());
        headerPanel.add(lblMontant);

        dialog.add(headerPanel, "growx, wrap");

        JLabel lblPrompt = new JLabel("Souhaitez-vous imprimer un document justificatif pour cette vente ?");
        lblPrompt.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 14f));
        lblPrompt.setForeground(AppColors.secondaryText());
        dialog.add(lblPrompt, "wrap");

        AppButton btnTicket = new AppButton("Imprimer Ticket de Caisse", AppButton.Type.SECONDARY);
        btnTicket.addActionListener(e -> {
            dialog.dispose();
            imprimerTicket(vente, lignes);
        });

        AppButton btnFacture = new AppButton("Imprimer Facture (A4)", AppButton.Type.PRIMARY);
        btnFacture.addActionListener(e -> {
            dialog.dispose();
            imprimerFacture(vente, lignes, client);
        });

        AppButton btnFermer = new AppButton("Fermer", AppButton.Type.SECONDARY);
        btnFermer.addActionListener(e -> dialog.dispose());

        JPanel btnPanel = AppUIUtils.createWrappingToolbar(btnTicket, btnFacture, btnFermer);
        dialog.add(btnPanel, "growx, wmin 0");
        dialog.setVisible(true);
    }

    private void imprimerTicket(Vente vente, List<LigneVente> lignes) {
        ParametresSociete params = parametresDAO.find();
        String nomVendeur = vente.getNomUtilisateur();
        if (nomVendeur == null || nomVendeur.isBlank()) {
            Utilisateur u = SessionManager.getInstance().getUtilisateurConnecte();
            nomVendeur = (u != null) ? u.getPrenom() + " " + u.getNom() : "Pharmacien";
        }
        TicketPrintable printable = new TicketPrintable(vente, lignes, params, nomVendeur);
        Window parent = SwingUtilities.getWindowAncestor(this);
        PrintPreviewDialog dialog = new PrintPreviewDialog(parent, "Ticket de Caisse (80mm)", printable, PrintPreviewDialog.createTicketPageFormat());
        dialog.setVisible(true);
    }

    private void imprimerFacture(Vente vente, List<LigneVente> lignes, Client client) {
        ParametresSociete params = parametresDAO.find();
        if (client == null && vente.getIdClient() > 0) {
            client = clientDAO.findById(vente.getIdClient());
        }
        FacturePrintable printable = new FacturePrintable(vente, lignes, params, client);
        Window parent = SwingUtilities.getWindowAncestor(this);
        PrintPreviewDialog dialog = new PrintPreviewDialog(parent, "Facture Officielle (A4)", printable, PrintPreviewDialog.createA4PageFormat());
        dialog.setVisible(true);
    }

    private void imprimerTicketHistorique() {
        int idVente = AppUIUtils.getSelectedId(historyTable);
        if (idVente <= 0) return;
        Vente v = venteService.getVenteParId(idVente);
        if (v == null) return;
        List<LigneVente> lv = venteService.getLignesVente(idVente);
        imprimerTicket(v, lv);
    }

    private void imprimerFactureHistorique() {
        int idVente = AppUIUtils.getSelectedId(historyTable);
        if (idVente <= 0) return;
        Vente v = venteService.getVenteParId(idVente);
        if (v == null) return;
        List<LigneVente> lv = venteService.getLignesVente(idVente);
        Client c = (v.getIdClient() > 0) ? clientDAO.findById(v.getIdClient()) : null;
        imprimerFacture(v, lv, c);
    }

    private void mettreAJourBoutonsActions() {
        int idVente = AppUIUtils.getSelectedId(historyTable);
        boolean hasSelection = idVente > 0;
        btnPrintTicket.setEnabled(hasSelection);
        btnPrintFacture.setEnabled(hasSelection);

        boolean canCancel = false;
        if (hasSelection && AccessControl.hasRole("ADMIN", "PHARMACIEN")) {
            Vente v = venteService.getVenteParId(idVente);
            canCancel = (v != null && "VALIDEE".equalsIgnoreCase(v.getStatut()));
        }
        btnAnnulerVente.setEnabled(canCancel);
    }

    @Override
    public void onGlobalSearch(String query) {
        this.globalSearchQuery = query != null ? query.trim() : "";
        chargerHistorique();
    }

    @Override
    public void clearSearchFilter() {
        this.globalSearchQuery = "";
    }

    public void chargerDonnees() {
        chargerHistorique();
    }

    public void chargerHistorique() {
        List<Vente> ventes = venteService.getToutesLesVentes();
        if (!globalSearchQuery.isBlank()) {
            String kw = globalSearchQuery.toLowerCase(Locale.ROOT);
            ventes = ventes.stream()
                    .filter(v -> String.valueOf(v.getIdVente()).contains(kw)
                            || (v.getNomClient() != null && v.getNomClient().toLowerCase(Locale.ROOT).contains(kw))
                            || (v.getModePaiement() != null && v.getModePaiement().toLowerCase(Locale.ROOT).contains(kw))
                            || (v.getStatut() != null && v.getStatut().toLowerCase(Locale.ROOT).contains(kw)))
                    .toList();
        }
        AppUIUtils.setTableData(historyTable, ventes.stream().map(v -> new Object[]{
                v.getIdVente(),
                v.getDateVente() != null ? ValidationUtils.formatDateTime(v.getDateVente()) : "",
                v.getNomClient() != null ? v.getNomClient() : "Comptoir",
                String.format(Locale.US, "%.2f", v.getMontantTotal()),
                v.getModePaiement(),
                v.getStatut()
        }).toArray(Object[][]::new));
        mettreAJourBoutonsActions();
    }

    private static class CartItem {
        int idMedicament;
        String nomMedicament;
        String dosage;
        int quantite;
        double prixUnitaireVente;

        BigDecimal getSousTotalBD() {
            return BigDecimal.valueOf(prixUnitaireVente)
                    .multiply(BigDecimal.valueOf(quantite))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        double getSousTotal() {
            return getSousTotalBD().doubleValue();
        }
    }

    private static class MedicamentItem {
        final Medicament medicament;

        MedicamentItem(Medicament m) {
            this.medicament = m;
        }

        @Override
        public String toString() {
            String dos = (medicament.getDosage() != null && !medicament.getDosage().isBlank())
                    ? " (" + medicament.getDosage() + ")" : "";
            String rx = medicament.isOrdonnanceRequise() ? " [Ordonnance]" : "";
            return medicament.getNomCommercial() + dos + rx + " [Stock: " + medicament.getQuantiteDisponible() + "]";
        }
    }
}
