package com.epharmacy.ui.panels;

import com.epharmacy.exception.BusinessException;
import com.epharmacy.model.Medicament;
import com.epharmacy.service.MedicamentService;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.ActionPopupMenu;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import com.epharmacy.util.ValidationUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;

/**
 * Panneau de gestion du catalogue des médicaments.
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class MedicamentPanel extends JPanel implements SearchablePage {

    private AppTable medicamentsTable;
    private AppInput<JComboBox<String>> filtreStatutInput;
    private AppButton btnAjouter;
    private JPanel formPanel;
    private JLabel lblFormTitle;
    private Medicament editingMed = null;
    private String globalSearchQuery = "";

    // Form fields
    private AppInput<JTextField> inNom, inDci, inDosage, inConditionnement, inLaboratoire,
            inConditions, inCategorie, inPrix, inSeuil;
    private AppInput<JComboBox<String>> inForme, inType;
    private JCheckBox chkOrdonnance;

    private final MedicamentService service = new MedicamentService();

    public MedicamentPanel() {
        initUI();
        chargerDonnees(null, null);
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Médicaments",
                "Consultez et gérez le catalogue des médicaments de votre pharmacie.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]16[grow, fill]")
        );

        // Filter / Action Bar
        JPanel filterBar = new JPanel(new MigLayout("insets 0, fillx", "[grow 0, 175:200:230]push[]", "[]"));
        filterBar.setOpaque(false);

        filtreStatutInput = AppInput.dropdown(
                "", "Tous les statuts",
                "Tous les statuts", "COMMERCIALISE", "EN_RUPTURE", "INACTIF"
        );
        filtreStatutInput.getInput().setSelectedIndex(0);
        filtreStatutInput.getInput().addActionListener(e -> appliquerFiltres());

        btnAjouter = new AppButton("+ Nouveau Médicament", AppButton.Type.PRIMARY);
        btnAjouter.addActionListener(e -> toggleForm(null));

        filterBar.add(filtreStatutInput, "growx, wmin 150, h 34!");
        filterBar.add(btnAjouter, "h 34!");
        body.add(filterBar, "growx, wmin 0, wrap");

        // Inline Form
        formPanel = createFormPanel();
        formPanel.setVisible(false);
        body.add(formPanel, "growx, wmin 0, wrap");

        // Table
        medicamentsTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Nom Commercial", "DCI", "Forme", "Laboratoire", "Catégorie",
                "Prix Public (DH)", "Stock", "Seuil Min", "Ordonnance", "Statut"
        ));
        AppUIUtils.setColumnWidths(medicamentsTable, 50, 165, 125, 100, 115, 110, 105, 70, 75, 95, 145);
        AppUIUtils.installBadgeColumn(medicamentsTable, 9, AppUIUtils::statusColor);
        AppUIUtils.installBadgeColumn(medicamentsTable, 10, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(medicamentsTable, btnAjouter);

        medicamentsTable.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int id = AppUIUtils.getSelectedId(medicamentsTable);
                    if (id > 0) toggleForm(service.getParId(id));
                }
            }

            @Override
            public void mousePressed(MouseEvent e) { showPopup(e); }

            @Override
            public void mouseReleased(MouseEvent e) { showPopup(e); }

            private void showPopup(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    int row = medicamentsTable.getTable().rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        medicamentsTable.getTable().setRowSelectionInterval(row, row);
                        final int selectedId = AppUIUtils.getSelectedId(medicamentsTable);
                        ActionPopupMenu.create(
                                () -> toggleForm(service.getParId(selectedId)),
                                () -> supprimerMedicament(selectedId)
                        ).show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        });
        body.add(medicamentsTable, "grow, push, h 0::");
    }

    private JPanel createFormPanel() {
        JPanel panel = AppUIUtils.createCardPanel(
                new MigLayout("fillx, wrap 4, insets 14 16 14 16, gap 10 8", "[grow, fill, 0::][grow, fill, 0::][grow, fill, 0::][grow, fill, 0::]", "")
        );

        lblFormTitle = new JLabel("Formulaire Médicament");
        lblFormTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        lblFormTitle.setForeground(AppColors.mainColor());
        panel.add(lblFormTitle, "span 4, wrap");

        inNom = AppInput.textField("Nom Commercial *", "Ex. Doliprane 1000");
        inDci = AppInput.textField("DCI", "Ex. Paracétamol");
        inDosage = AppInput.textField("Dosage", "Ex. 1000 mg");
        inForme = AppInput.dropdown("Forme", "Choisir...",
                "COMPRIME", "GELULE", "SIROP", "INJECTABLE", "POMMADE",
                "SUPPOSITOIRE", "COLLYRE", "SACHET", "SOLUTION", "AUTRE");
        inConditionnement = AppInput.textField("Conditionnement", "Ex. Boîte de 8");
        inLaboratoire = AppInput.textField("Laboratoire", "Ex. Sanofi");
        inType = AppInput.dropdown("Type", "Choisir...", "PRINCEPS", "GENERIQUE", "OTC");
        inConditions = AppInput.textField("Conditions Conserv.", "Ex. < 25°C");
        inCategorie = AppInput.textField("Catégorie", "Ex. Antalgique");
        inPrix = AppInput.textField("Prix Vente (DH) *", "0.00");
        inSeuil = AppInput.textField("Seuil Minimal", "10");
        inSeuil.getInput().setText("10");

        chkOrdonnance = new JCheckBox("Prescription obligatoire");
        chkOrdonnance.setToolTipText("Prescription médicale obligatoire (ordonnance)");
        AppUIUtils.styleCheckBox(chkOrdonnance);

        panel.add(inNom, "growx, wmin 110, hmin 54");
        panel.add(inDci, "growx, wmin 110, hmin 54");
        panel.add(inDosage, "growx, wmin 110, hmin 54");
        panel.add(inForme, "growx, wmin 110, hmin 54");

        panel.add(inConditionnement, "growx, wmin 110, hmin 54");
        panel.add(inLaboratoire, "growx, wmin 110, hmin 54");
        panel.add(inType, "growx, wmin 110, hmin 54");
        panel.add(inConditions, "growx, wmin 110, hmin 54");

        panel.add(inCategorie, "growx, wmin 110, hmin 54");
        panel.add(inPrix, "growx, wmin 110, hmin 54");
        panel.add(inSeuil, "growx, wmin 110, hmin 54");
        panel.add(chkOrdonnance, "bottom, gapbottom 6");

        JPanel btns = new JPanel(new MigLayout("insets 4 0 0 0, fillx", "push[]10[]", "[]"));
        btns.setOpaque(false);
        AppButton btnCancel = new AppButton("Annuler", AppButton.Type.SECONDARY);
        AppButton btnSave = new AppButton("Enregistrer", AppButton.Type.PRIMARY);
        btnSave.addActionListener(e -> sauvegarder());
        btnCancel.addActionListener(e -> {
            formPanel.setVisible(false);
            editingMed = null;
            revalidate();
            repaint();
        });
        btns.add(btnCancel);
        btns.add(btnSave);
        panel.add(btns, "span 4, growx");

        return panel;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (lblFormTitle != null && UIManager.getColor("EPharmacy.mainColor") != null) {
            lblFormTitle.setForeground(AppColors.mainColor());
        }
    }

    private void toggleForm(Medicament m) {
        editingMed = m;
        if (m != null) {
            lblFormTitle.setText("Modifier Médicament — ID " + m.getIdMedicament());
            inNom.getInput().setText(m.getNomCommercial());
            inDci.getInput().setText(m.getDci() != null ? m.getDci() : "");
            inDosage.getInput().setText(m.getDosage() != null ? m.getDosage() : "");
            selectOrFirst(inForme.getInput(), m.getFormePharmaceutique());
            inConditionnement.getInput().setText(m.getConditionnement() != null ? m.getConditionnement() : "");
            inLaboratoire.getInput().setText(m.getLaboratoire() != null ? m.getLaboratoire() : "");
            selectOrFirst(inType.getInput(), m.getTypeMedicament());
            inConditions.getInput().setText(m.getConditionsConservation() != null ? m.getConditionsConservation() : "");
            inCategorie.getInput().setText(m.getCategorie() != null ? m.getCategorie() : "");
            inPrix.getInput().setText(String.format(Locale.US, "%.2f", m.getPrixVentePublic()));
            inSeuil.getInput().setText(String.valueOf(m.getSeuilMinimal()));
            chkOrdonnance.setSelected(m.isOrdonnanceRequise());
        } else {
            lblFormTitle.setText("Nouveau Médicament");
            inNom.getInput().setText("");
            inDci.getInput().setText("");
            inDosage.getInput().setText("");
            inForme.getInput().setSelectedIndex(0);
            inConditionnement.getInput().setText("");
            inLaboratoire.getInput().setText("");
            inType.getInput().setSelectedIndex(0);
            inConditions.getInput().setText("");
            inCategorie.getInput().setText("");
            inPrix.getInput().setText("");
            inSeuil.getInput().setText("10");
            chkOrdonnance.setSelected(false);
        }
        formPanel.setVisible(true);
        revalidate();
        repaint();
        inNom.getInput().requestFocusInWindow();
    }

    private static void selectOrFirst(JComboBox<String> combo, String value) {
        if (value != null) {
            combo.setSelectedItem(value);
        }
        if (combo.getSelectedIndex() < 0 && combo.getItemCount() > 0) {
            combo.setSelectedIndex(0);
        }
    }

    private void sauvegarder() {
        String nom = inNom.getInput().getText().trim();
        if (nom.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le nom commercial est obligatoire.", "Validation", JOptionPane.WARNING_MESSAGE);
            inNom.getInput().requestFocus();
            return;
        }
        String prixStr = inPrix.getInput().getText().trim().replace(',', '.');
        if (!ValidationUtils.isPositiveNumber(prixStr)) {
            JOptionPane.showMessageDialog(this, "Le prix de vente doit être un nombre positif.", "Validation", JOptionPane.WARNING_MESSAGE);
            inPrix.getInput().requestFocus();
            return;
        }
        String seuilStr = inSeuil.getInput().getText().trim();
        int seuil = 10;
        if (!seuilStr.isBlank()) {
            try {
                seuil = Integer.parseInt(seuilStr);
                if (seuil < 0) {
                    JOptionPane.showMessageDialog(this, "Le seuil minimal doit être positif ou nul.", "Validation", JOptionPane.WARNING_MESSAGE);
                    inSeuil.getInput().requestFocus();
                    return;
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Le seuil minimal doit être un entier valide.", "Validation", JOptionPane.WARNING_MESSAGE);
                inSeuil.getInput().requestFocus();
                return;
            }
        }

        Medicament m = editingMed != null ? editingMed : new Medicament();
        m.setNomCommercial(nom);
        m.setDci(inDci.getInput().getText().trim());
        m.setDosage(inDosage.getInput().getText().trim());
        m.setFormePharmaceutique((String) inForme.getInput().getSelectedItem());
        m.setConditionnement(inConditionnement.getInput().getText().trim());
        m.setLaboratoire(inLaboratoire.getInput().getText().trim());
        m.setTypeMedicament((String) inType.getInput().getSelectedItem());
        m.setConditionsConservation(inConditions.getInput().getText().trim());
        m.setCategorie(inCategorie.getInput().getText().trim());
        m.setPrixVentePublic(Double.parseDouble(prixStr));
        m.setSeuilMinimal(seuil);
        m.setOrdonnanceRequise(chkOrdonnance.isSelected());

        try {
            boolean ok = editingMed != null ? service.modifier(m) : service.ajouter(m);
            if (ok) {
                JOptionPane.showMessageDialog(this, "Médicament enregistré avec succès !");
                formPanel.setVisible(false);
                editingMed = null;
                appliquerFiltres();
                revalidate();
                repaint();
            } else {
                JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement.", "Erreur", JOptionPane.ERROR_MESSAGE);
            }
        } catch (BusinessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Règle de Gestion", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void supprimerMedicament(int id) {
        if (id <= 0) return;
        if (JOptionPane.showConfirmDialog(this, "Désactiver ce médicament ?", "Confirmation", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            if (service.supprimer(id)) {
                JOptionPane.showMessageDialog(this, "Médicament désactivé avec succès.");
                appliquerFiltres();
            } else {
                JOptionPane.showMessageDialog(this, "Erreur lors de la désactivation.", "Erreur", JOptionPane.ERROR_MESSAGE);
            }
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
        String statut = filtreStatutInput.getInput().getSelectedIndex() <= 0
                ? null : (String) filtreStatutInput.getInput().getSelectedItem();
        String keyword = !globalSearchQuery.isEmpty() ? globalSearchQuery : null;
        chargerDonnees(statut, keyword);
    }

    public void chargerDonnees() {
        appliquerFiltres();
    }

    private void chargerDonnees(String statut, String keyword) {
        List<Medicament> data = (statut != null) ? service.getParStatut(statut) : service.getTous();

        if (keyword != null && !keyword.isEmpty()) {
            String kw = keyword.toLowerCase(Locale.ROOT);
            data = data.stream().filter(m ->
                    String.valueOf(m.getIdMedicament()).contains(kw)
                            || (m.getNomCommercial() != null && m.getNomCommercial().toLowerCase(Locale.ROOT).contains(kw))
                            || (m.getDci() != null && m.getDci().toLowerCase(Locale.ROOT).contains(kw))
                            || (m.getCategorie() != null && m.getCategorie().toLowerCase(Locale.ROOT).contains(kw))
                            || (m.getLaboratoire() != null && m.getLaboratoire().toLowerCase(Locale.ROOT).contains(kw))
            ).toList();
        }

        Object[][] tableData = data.stream().map(m -> new Object[]{
                m.getIdMedicament(), m.getNomCommercial(), m.getDci(),
                m.getFormePharmaceutique(), m.getLaboratoire(), m.getCategorie(),
                String.format(Locale.US, "%.2f", m.getPrixVentePublic()),
                m.getQuantiteDisponible(),
                m.getSeuilMinimal(),
                m.isOrdonnanceRequise() ? "Oui" : "Non",
                m.getStatut()
        }).toArray(Object[][]::new);
        AppUIUtils.setTableData(medicamentsTable, tableData);
    }
}
