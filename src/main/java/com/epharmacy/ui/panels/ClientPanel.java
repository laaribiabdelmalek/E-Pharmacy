package com.epharmacy.ui.panels;

import com.epharmacy.exception.BusinessException;
import com.epharmacy.model.Client;
import com.epharmacy.service.ClientService;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.ActionPopupMenu;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import com.epharmacy.util.SessionManager;
import com.epharmacy.util.ValidationUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Panneau de gestion des clients avec suivi des crédits, des plafonds
 * et enregistrement des règlements.
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class ClientPanel extends JPanel implements SearchablePage {

    private final ClientService clientService = new ClientService();
    private AppTable styledTable;
    private JPanel formPanel;
    private JLabel lblFormTitle;
    private Integer editingId = null;
    private String globalSearchQuery = "";

    // Champs de formulaire
    private AppInput<JTextField> inNom;
    private AppInput<JTextField> inPrenom;
    private AppInput<JTextField> inTelephone;
    private AppInput<JTextField> inEmail;
    private AppInput<JTextField> inAdresse;
    private AppInput<JTextField> inCredit;
    private AppInput<JTextField> inPlafondCredit;
    private AppInput<JComboBox<String>> inStatut;

    private AppButton btnReglement;
    private AppButton btnAjouter;

    public ClientPanel() {
        initUI();
        chargerDonnees(null);
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Clients",
                "Consultez et gérez vos clients, leurs crédits et règlements.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]16[grow, fill]")
        );

        // === Toolbar ===
        btnReglement = new AppButton("Enregistrer Règlement", AppButton.Type.SECONDARY);
        btnReglement.setEnabled(false);
        btnReglement.addActionListener(e -> ouvrirDialogueReglement(AppUIUtils.getSelectedId(styledTable)));

        btnAjouter = new AppButton("+ Ajouter Client", AppButton.Type.PRIMARY);
        btnAjouter.addActionListener(e -> ouvrirFormulaire(null));

        JPanel toolbar = AppUIUtils.createWrappingToolbar(btnAjouter, btnReglement);
        body.add(toolbar, "growx, wmin 0, wrap");

        // === Inline Collapsible Form ===
        formPanel = createFormPanel();
        formPanel.setVisible(false);
        body.add(formPanel, "growx, wmin 0, wrap");

        // === Table ===
        styledTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Nom", "Prénom", "Téléphone", "Email", "Adresse", "Crédit (DH)", "Plafond (DH)", "Statut"
        ));
        AppUIUtils.setColumnWidths(styledTable, 55, 120, 120, 120, 150, 170, 100, 105, 110);
        AppUIUtils.installBadgeColumn(styledTable, 8, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(styledTable, btnReglement, btnAjouter);

        styledTable.getTable().getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int id = AppUIUtils.getSelectedId(styledTable);
                btnReglement.setEnabled(id > 0);
            }
        });

        styledTable.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int id = AppUIUtils.getSelectedId(styledTable);
                    if (id > 0) ouvrirFormulaire(clientService.getParId(id));
                }
            }

            @Override
            public void mousePressed(MouseEvent e) { showPopup(e); }

            @Override
            public void mouseReleased(MouseEvent e) { showPopup(e); }

            private void showPopup(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    int row = styledTable.getTable().rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        styledTable.getTable().setRowSelectionInterval(row, row);
                        final int selectedId = AppUIUtils.getSelectedId(styledTable);
                        JPopupMenu popup = ActionPopupMenu.create(
                                () -> ouvrirFormulaire(clientService.getParId(selectedId)),
                                () -> supprimer(selectedId)
                        );
                        JMenuItem itemReglement = new JMenuItem("Enregistrer un règlement");
                        itemReglement.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
                        itemReglement.addActionListener(ev -> ouvrirDialogueReglement(selectedId));
                        popup.add(itemReglement, 0);
                        popup.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        });
        body.add(styledTable, "grow, push, h 0::");
    }

    private JPanel createFormPanel() {
        JPanel panel = AppUIUtils.createCardPanel(
                new MigLayout("fillx, wrap 4, insets 14 16 14 16, gap 10 8", "[grow, fill, 0::][grow, fill, 0::][grow, fill, 0::][grow, fill, 0::]", "")
        );

        lblFormTitle = new JLabel("Nouveau Client");
        lblFormTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        lblFormTitle.setForeground(AppColors.mainColor());
        panel.add(lblFormTitle, "span 4, wrap");

        inNom = AppInput.textField("Nom *", "Ex. El Amrani");
        inPrenom = AppInput.textField("Prénom *", "Ex. Karim");
        inTelephone = AppInput.textField("Téléphone", "Ex. 0612345678");
        inEmail = AppInput.textField("Email", "Ex. client@exemple.ma");
        inAdresse = AppInput.textField("Adresse", "Ex. Avenue Mohammed V, Marrakech");

        inCredit = AppInput.textField("Crédit (DH)", "0.00");
        inCredit.getInput().setText("0.00");
        inCredit.setEnabled(false);
        inCredit.getInput().setToolTipText("Le crédit est calculé automatiquement à partir des ventes et des règlements");

        inPlafondCredit = AppInput.textField("Plafond (DH)", "1000.00");
        inPlafondCredit.getInput().setText("1000.00");

        inStatut = AppInput.dropdown("Statut", "Choisir...", "ACTIF", "INACTIF");
        inStatut.getInput().setSelectedItem("ACTIF");

        panel.add(inNom, "growx, wmin 110, hmin 54");
        panel.add(inPrenom, "growx, wmin 110, hmin 54");
        panel.add(inTelephone, "growx, wmin 110, hmin 54");
        panel.add(inEmail, "growx, wmin 110, hmin 54");

        panel.add(inAdresse, "span 2, growx, wmin 110, hmin 54");
        panel.add(inCredit, "growx, wmin 110, hmin 54");
        panel.add(inPlafondCredit, "growx, wmin 110, hmin 54");

        panel.add(inStatut, "growx, wmin 110, hmin 54");

        JPanel btns = new JPanel(new MigLayout("insets 0, fillx", "push[]10[]", "[]"));
        btns.setOpaque(false);
        AppButton btnCancel = new AppButton("Annuler", AppButton.Type.SECONDARY);
        AppButton btnSave = new AppButton("Enregistrer", AppButton.Type.PRIMARY);
        btnSave.addActionListener(e -> sauvegarder());
        btnCancel.addActionListener(e -> fermerFormulaire());
        btns.add(btnCancel);
        btns.add(btnSave);
        panel.add(btns, "span 3, bottom, growx");

        return panel;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (lblFormTitle != null && UIManager.getColor("EPharmacy.mainColor") != null) {
            lblFormTitle.setForeground(AppColors.mainColor());
        }
    }

    private void ouvrirFormulaire(Client c) {
        if (c != null) {
            editingId = c.getIdClient();
            lblFormTitle.setText("Modifier Client — ID " + c.getIdClient());
            inNom.getInput().setText(c.getNom());
            inPrenom.getInput().setText(c.getPrenom());
            inTelephone.getInput().setText(c.getTelephone() != null ? c.getTelephone() : "");
            inEmail.getInput().setText(c.getEmail() != null ? c.getEmail() : "");
            inAdresse.getInput().setText(c.getAdresse() != null ? c.getAdresse() : "");
            inCredit.getInput().setText(String.format(Locale.US, "%.2f", c.getCredit()));
            inPlafondCredit.getInput().setText(String.format(Locale.US, "%.2f", c.getPlafondCreditDouble()));
            inStatut.getInput().setSelectedItem(c.getStatut());
            if (inStatut.getInput().getSelectedIndex() < 0) inStatut.getInput().setSelectedIndex(0);
        } else {
            editingId = null;
            lblFormTitle.setText("Nouveau Client");
            inNom.getInput().setText("");
            inPrenom.getInput().setText("");
            inTelephone.getInput().setText("");
            inEmail.getInput().setText("");
            inAdresse.getInput().setText("");
            inCredit.getInput().setText("0.00");
            inPlafondCredit.getInput().setText("1000.00");
            inStatut.getInput().setSelectedItem("ACTIF");
        }
        formPanel.setVisible(true);
        revalidate();
        repaint();
        inNom.getInput().requestFocusInWindow();
    }

    private void fermerFormulaire() {
        editingId = null;
        formPanel.setVisible(false);
        styledTable.getTable().clearSelection();
        btnReglement.setEnabled(false);
        revalidate();
        repaint();
    }

    private void sauvegarder() {
        String nom = inNom.getInput().getText().trim();
        String prenom = inPrenom.getInput().getText().trim();
        if (nom.isEmpty() || prenom.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le nom et le prénom sont obligatoires.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        BigDecimal plafond = new BigDecimal("1000.00");
        try {
            String pStr = inPlafondCredit.getInput().getText().trim().replace(',', '.');
            if (!pStr.isEmpty()) plafond = new BigDecimal(pStr);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Le plafond de crédit saisi est invalide.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Client c;
        if (editingId != null) {
            c = clientService.getParId(editingId);
            if (c == null) {
                JOptionPane.showMessageDialog(this, "Client introuvable.", "Erreur", JOptionPane.ERROR_MESSAGE);
                return;
            }
        } else {
            c = new Client();
        }
        c.setNom(nom);
        c.setPrenom(prenom);
        c.setTelephone(inTelephone.getInput().getText().trim());
        c.setEmail(inEmail.getInput().getText().trim());
        c.setAdresse(inAdresse.getInput().getText().trim());
        c.setPlafondCredit(plafond);
        c.setStatut((String) inStatut.getInput().getSelectedItem());

        try {
            boolean ok = editingId != null ? clientService.modifier(c) : clientService.ajouter(c);
            if (ok) {
                JOptionPane.showMessageDialog(this, "Client enregistré avec succès !");
                fermerFormulaire();
                appliquerRecherche();
            }
        } catch (BusinessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Règle de Gestion", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void ouvrirDialogueReglement(int idClient) {
        if (idClient <= 0) return;

        Client client = clientService.getParId(idClient);
        if (client == null) return;

        if (client.getCreditBD().compareTo(BigDecimal.ZERO) <= 0) {
            JOptionPane.showMessageDialog(this, "Ce client n'a aucun crédit en cours (solde: 0.00 DH).", "Information", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JPanel dialogPanel = new JPanel(new MigLayout("insets 14, wrap 1, gapy 10", "[260:340:420, grow, fill]", "[][][][]"));
        dialogPanel.setBackground(AppColors.mainBg());

        JPanel infoCard = AppUIUtils.createCardPanel(new MigLayout("insets 12, wrap 2, gap 8", "[][grow]", "[][]"));
        JLabel lblClientKey = new JLabel("Client :");
        lblClientKey.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        lblClientKey.setForeground(AppColors.secondaryText());
        JLabel lblClientVal = new JLabel(client.getNomComplet() + " (ID #" + client.getIdClient() + ")");
        lblClientVal.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 14f));
        lblClientVal.setForeground(AppColors.mainText());

        JLabel lblCreditKey = new JLabel("Crédit en cours :");
        lblCreditKey.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        lblCreditKey.setForeground(AppColors.secondaryText());
        JLabel lblCreditActuel = new JLabel(String.format(Locale.US, "%.2f DH", client.getCredit()));
        lblCreditActuel.setFont(AppFonts.get(AppFonts.Weight.BOLD, 15f));
        lblCreditActuel.setForeground(AppColors.danger());

        infoCard.add(lblClientKey);
        infoCard.add(lblClientVal);
        infoCard.add(lblCreditKey);
        infoCard.add(lblCreditActuel);
        dialogPanel.add(infoCard, "growx");

        AppInput<JTextField> inMontant = AppInput.textField("Montant réglé (DH) *", "0.00");
        inMontant.getInput().setText(String.format(Locale.US, "%.2f", client.getCredit()));

        AppInput<JComboBox<String>> inMode = AppInput.dropdown("Mode de paiement *", "Choisir...", "ESPECES", "CARTE", "VIREMENT");
        inMode.getInput().setSelectedIndex(0);

        dialogPanel.add(inMontant, "growx, hmin 60");
        dialogPanel.add(inMode, "growx, hmin 60");

        int res = JOptionPane.showConfirmDialog(
                this,
                dialogPanel,
                "Enregistrer un Règlement de Crédit",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (res == JOptionPane.OK_OPTION) {
            String mStr = inMontant.getInput().getText().trim().replace(',', '.');
            if (!ValidationUtils.isPositiveNumber(mStr)) {
                JOptionPane.showMessageDialog(this, "Montant de règlement invalide.", "Erreur", JOptionPane.ERROR_MESSAGE);
                return;
            }
            BigDecimal montant = new BigDecimal(mStr);
            String mode = (String) inMode.getInput().getSelectedItem();
            int userId = SessionManager.getInstance().isConnecte()
                    ? SessionManager.getInstance().getUtilisateurConnecte().getIdUtilisateur() : 1;

            try {
                boolean ok = clientService.enregistrerReglement(client.getIdClient(), montant, mode, userId);
                if (ok) {
                    JOptionPane.showMessageDialog(this, "Règlement de " + montant + " DH enregistré avec succès !", "Succès", JOptionPane.INFORMATION_MESSAGE);
                    appliquerRecherche();
                }
            } catch (BusinessException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Attention", JOptionPane.WARNING_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement du règlement : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void supprimer(int id) {
        if (id <= 0) return;
        int choix = JOptionPane.showConfirmDialog(this,
                "Êtes-vous sûr de vouloir désactiver ce client ?",
                "Confirmation de désactivation", JOptionPane.YES_NO_OPTION);
        if (choix == JOptionPane.YES_OPTION) {
            try {
                if (clientService.supprimer(id)) {
                    JOptionPane.showMessageDialog(this, "Client désactivé avec succès.");
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Erreur lors de la désactivation : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
            }
            appliquerRecherche();
        }
    }

    @Override
    public void onGlobalSearch(String query) {
        this.globalSearchQuery = query != null ? query.trim() : "";
        appliquerRecherche();
    }

    @Override
    public void clearSearchFilter() {
        this.globalSearchQuery = "";
    }

    private void appliquerRecherche() {
        String keyword = !globalSearchQuery.isEmpty() ? globalSearchQuery : null;
        chargerDonnees(keyword);
    }

    public void chargerDonnees() {
        appliquerRecherche();
    }

    private void chargerDonnees(String keyword) {
        List<Client> data = keyword != null && !keyword.isEmpty() ? clientService.rechercher(keyword) : clientService.getTous();
        AppUIUtils.setTableData(styledTable, data.stream().map(c -> new Object[]{
                c.getIdClient(), c.getNom(), c.getPrenom(), c.getTelephone(), c.getEmail(),
                c.getAdresse(), String.format(Locale.US, "%.2f", c.getCredit()),
                String.format(Locale.US, "%.2f", c.getPlafondCreditDouble()),
                c.getStatut()
        }).toArray(Object[][]::new));
        btnReglement.setEnabled(AppUIUtils.getSelectedId(styledTable) > 0);
    }
}
