package com.epharmacy.ui.panels;

import com.epharmacy.dao.FournisseurDAO;
import com.epharmacy.model.Fournisseur;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.ActionPopupMenu;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;

/**
 * Panneau de gestion des Fournisseurs — formulaire inline collapsible.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class FournisseurPanel extends JPanel implements SearchablePage {

    private AppTable styledTable;
    private AppInput<JComboBox<String>> filtreStatutInput;
    private AppButton btnAjouter;
    private JPanel formPanel;
    private JLabel lblFormTitle;
    private Integer editingId = null;
    private String globalSearchQuery = "";

    private AppInput<JTextField> inRaisonSociale, inNomCommercial, inIce, inTelephone,
            inEmail, inVille, inAdresse, inNomContact;
    private AppInput<JComboBox<String>> inStatut;

    private final FournisseurDAO dao = new FournisseurDAO();

    public FournisseurPanel() {
        initUI();
        chargerDonnees(null, null);
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Fournisseurs",
                "Consultez et gérez les informations de vos fournisseurs.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]16[grow, fill]")
        );

        // === Toolbar ===
        JPanel toolbar = new JPanel(new MigLayout("insets 0, fillx", "[grow 0, 155:175:200]push[]", "[]"));
        toolbar.setOpaque(false);

        filtreStatutInput = AppInput.dropdown("", "Tous les statuts", "Tous les statuts", "ACTIF", "INACTIF");
        filtreStatutInput.getInput().setSelectedIndex(0);
        filtreStatutInput.getInput().addActionListener(e -> appliquerFiltres());

        btnAjouter = new AppButton("+ Ajouter Fournisseur", AppButton.Type.PRIMARY);
        btnAjouter.addActionListener(e -> ouvrirFormulaire(null));

        toolbar.add(filtreStatutInput, "growx, wmin 140, h 34!");
        toolbar.add(btnAjouter, "h 34!");
        body.add(toolbar, "growx, wmin 0, wrap");

        // === Inline Form ===
        formPanel = createFormPanel();
        formPanel.setVisible(false);
        body.add(formPanel, "growx, wmin 0, wrap");

        // === Table ===
        styledTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "ICE", "Raison Sociale", "Nom Commercial", "Téléphone", "Ville", "Contact", "Statut"
        ));
        AppUIUtils.setColumnWidths(styledTable, 55, 130, 170, 140, 115, 110, 120, 110);
        AppUIUtils.installBadgeColumn(styledTable, 7, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(styledTable, btnAjouter);

        styledTable.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int id = AppUIUtils.getSelectedId(styledTable);
                    if (id > 0) ouvrirFormulaire(dao.findById(id));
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
                        ActionPopupMenu.create(
                                () -> ouvrirFormulaire(dao.findById(selectedId)),
                                () -> supprimer(selectedId)
                        ).show(e.getComponent(), e.getX(), e.getY());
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

        lblFormTitle = new JLabel("Nouveau Fournisseur");
        lblFormTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        lblFormTitle.setForeground(AppColors.mainColor());
        panel.add(lblFormTitle, "span 4, wrap");

        inRaisonSociale = AppInput.textField("Raison Sociale *", "Ex. Cooper Pharma");
        inNomCommercial = AppInput.textField("Nom Commercial", "Ex. Cooper");
        inIce = AppInput.textField("ICE", "Ex. 001524896000045");
        inTelephone = AppInput.textField("Téléphone", "Ex. 0522000000");
        inEmail = AppInput.textField("Email", "Ex. contact@fournisseur.ma");
        inVille = AppInput.textField("Ville", "Ex. Casablanca");
        inAdresse = AppInput.textField("Adresse", "Ex. Zone Industrielle");
        inNomContact = AppInput.textField("Nom Contact", "Ex. M. Alami");
        inStatut = AppInput.dropdown("Statut", "Choisir...", "ACTIF", "INACTIF");
        inStatut.getInput().setSelectedIndex(0);

        panel.add(inRaisonSociale, "growx, wmin 110, hmin 54");
        panel.add(inNomCommercial, "growx, wmin 110, hmin 54");
        panel.add(inIce, "growx, wmin 110, hmin 54");
        panel.add(inTelephone, "growx, wmin 110, hmin 54");

        panel.add(inEmail, "growx, wmin 110, hmin 54");
        panel.add(inVille, "growx, wmin 110, hmin 54");
        panel.add(inAdresse, "span 2, growx, wmin 110, hmin 54");

        panel.add(inNomContact, "growx, wmin 110, hmin 54");
        panel.add(inStatut, "growx, wmin 110, hmin 54");

        JPanel btns = new JPanel(new MigLayout("insets 0, fillx", "push[]10[]", "[]"));
        btns.setOpaque(false);
        AppButton btnCancel = new AppButton("Annuler", AppButton.Type.SECONDARY);
        AppButton btnSave = new AppButton("Enregistrer", AppButton.Type.PRIMARY);
        btnSave.addActionListener(e -> sauvegarder());
        btnCancel.addActionListener(e -> fermerFormulaire());
        btns.add(btnCancel);
        btns.add(btnSave);
        panel.add(btns, "span 2, bottom, growx");

        return panel;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (lblFormTitle != null && UIManager.getColor("EPharmacy.mainColor") != null) {
            lblFormTitle.setForeground(AppColors.mainColor());
        }
    }

    private void ouvrirFormulaire(Fournisseur f) {
        if (f != null) {
            editingId = f.getIdFournisseur();
            lblFormTitle.setText("Modifier Fournisseur — ID " + f.getIdFournisseur());
            inRaisonSociale.getInput().setText(f.getRaisonSociale());
            inNomCommercial.getInput().setText(f.getNomCommercial() != null ? f.getNomCommercial() : "");
            inIce.getInput().setText(f.getIce() != null ? f.getIce() : "");
            inTelephone.getInput().setText(f.getTelephone() != null ? f.getTelephone() : "");
            inEmail.getInput().setText(f.getEmail() != null ? f.getEmail() : "");
            inVille.getInput().setText(f.getVille() != null ? f.getVille() : "");
            inAdresse.getInput().setText(f.getAdresse() != null ? f.getAdresse() : "");
            inNomContact.getInput().setText(f.getNomContact() != null ? f.getNomContact() : "");
            inStatut.getInput().setSelectedItem(f.getStatut());
            if (inStatut.getInput().getSelectedIndex() < 0) inStatut.getInput().setSelectedIndex(0);
        } else {
            editingId = null;
            lblFormTitle.setText("Nouveau Fournisseur");
            inRaisonSociale.getInput().setText("");
            inNomCommercial.getInput().setText("");
            inIce.getInput().setText("");
            inTelephone.getInput().setText("");
            inEmail.getInput().setText("");
            inVille.getInput().setText("");
            inAdresse.getInput().setText("");
            inNomContact.getInput().setText("");
            inStatut.getInput().setSelectedIndex(0);
        }
        formPanel.setVisible(true);
        revalidate();
        repaint();
        inRaisonSociale.getInput().requestFocusInWindow();
    }

    private void fermerFormulaire() {
        editingId = null;
        formPanel.setVisible(false);
        styledTable.getTable().clearSelection();
        revalidate();
        repaint();
    }

    private void sauvegarder() {
        String raison = inRaisonSociale.getInput().getText().trim();
        if (raison.isEmpty()) {
            JOptionPane.showMessageDialog(this, "La raison sociale est obligatoire.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Fournisseur f;
        if (editingId != null) {
            f = dao.findById(editingId);
            if (f == null) {
                JOptionPane.showMessageDialog(this, "Fournisseur introuvable.", "Erreur", JOptionPane.ERROR_MESSAGE);
                return;
            }
        } else {
            f = new Fournisseur();
        }
        f.setRaisonSociale(raison);
        f.setNomCommercial(inNomCommercial.getInput().getText().trim());
        f.setIce(inIce.getInput().getText().trim());
        f.setTelephone(inTelephone.getInput().getText().trim());
        f.setEmail(inEmail.getInput().getText().trim());
        f.setVille(inVille.getInput().getText().trim());
        f.setAdresse(inAdresse.getInput().getText().trim());
        f.setNomContact(inNomContact.getInput().getText().trim());
        f.setStatut((String) inStatut.getInput().getSelectedItem());

        boolean ok = editingId != null ? dao.update(f) : dao.insert(f);
        if (ok) {
            JOptionPane.showMessageDialog(this, "Fournisseur enregistré avec succès !");
            fermerFormulaire();
            appliquerFiltres();
        } else {
            JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement.", "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void supprimer(int id) {
        if (id <= 0) return;
        int choix = JOptionPane.showConfirmDialog(this,
                "Êtes-vous sûr de vouloir supprimer ce fournisseur ?",
                "Confirmation de suppression", JOptionPane.YES_NO_OPTION);
        if (choix == JOptionPane.YES_OPTION) {
            if (!dao.delete(id)) {
                JOptionPane.showMessageDialog(this,
                        "Impossible de supprimer ce fournisseur car il est lié à des commandes existantes.",
                        "Suppression impossible", JOptionPane.ERROR_MESSAGE);
            }
            appliquerFiltres();
        }
    }

    @Override
    public void onGlobalSearch(String query) {
        this.globalSearchQuery = query != null ? query.trim() : "";
        appliquerFiltres();
    }

    @Override
    public void clearSearchFilter() {
        this.globalSearchQuery = "";
    }

    private void appliquerFiltres() {
        String keyword = !globalSearchQuery.isEmpty() ? globalSearchQuery : null;
        String statut = filtreStatutInput.getInput().getSelectedIndex() <= 0
                ? null : (String) filtreStatutInput.getInput().getSelectedItem();
        chargerDonnees(keyword, statut);
    }

    public void chargerDonnees() {
        appliquerFiltres();
    }

    private void chargerDonnees(String keyword, String statut) {
        List<Fournisseur> data = dao.findAll();
        if (keyword != null && !keyword.isEmpty()) {
            String kw = keyword.toLowerCase(Locale.ROOT);
            data = data.stream().filter(f ->
                    (f.getRaisonSociale() != null && f.getRaisonSociale().toLowerCase(Locale.ROOT).contains(kw))
                            || (f.getNomCommercial() != null && f.getNomCommercial().toLowerCase(Locale.ROOT).contains(kw))
                            || (f.getIce() != null && f.getIce().toLowerCase(Locale.ROOT).contains(kw))
                            || (f.getVille() != null && f.getVille().toLowerCase(Locale.ROOT).contains(kw))
                            || (f.getTelephone() != null && f.getTelephone().toLowerCase(Locale.ROOT).contains(kw))
                            || (f.getEmail() != null && f.getEmail().toLowerCase(Locale.ROOT).contains(kw))
                            || (f.getNomContact() != null && f.getNomContact().toLowerCase(Locale.ROOT).contains(kw))
            ).toList();
        }
        if (statut != null) {
            data = data.stream().filter(f -> statut.equals(f.getStatut())).toList();
        }
        AppUIUtils.setTableData(styledTable, data.stream().map(f -> new Object[]{
                f.getIdFournisseur(), f.getIce(), f.getRaisonSociale(), f.getNomCommercial(),
                f.getTelephone(), f.getVille(), f.getNomContact(), f.getStatut()
        }).toArray(Object[][]::new));
    }
}
