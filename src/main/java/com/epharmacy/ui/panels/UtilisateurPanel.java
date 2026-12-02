package com.epharmacy.ui.panels;

import com.epharmacy.exception.BusinessException;
import com.epharmacy.model.Utilisateur;
import com.epharmacy.service.UtilisateurService;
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
 * Panneau de gestion des utilisateurs avec application des règles de sécurité :
 * validation de la complexité des mots de passe, protection contre l'auto-rétrogradation
 * et maintien obligatoire d'au moins un administrateur actif.
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class UtilisateurPanel extends JPanel implements SearchablePage {

    private final UtilisateurService service = new UtilisateurService();
    private AppTable styledTable;
    private AppButton btnAjouter;
    private JPanel formPanel;
    private JLabel lblFormTitle;
    private JLabel lblHint;
    private Integer editingId = null;
    private String globalSearchQuery = "";

    // Form fields
    private AppInput<JTextField> inNom;
    private AppInput<JTextField> inPrenom;
    private AppInput<JTextField> inLogin;
    private JPasswordField tfPassword;
    private JLabel lblPassword;
    private AppInput<JComboBox<String>> inRole;
    private AppInput<JComboBox<String>> inStatut;

    public UtilisateurPanel() {
        initUI();
        chargerDonnees(null);
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Utilisateurs",
                "Gérez les comptes d'accès et les rôles de l'application.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]16[grow, fill]")
        );

        // === Toolbar ===
        btnAjouter = new AppButton("+ Ajouter Utilisateur", AppButton.Type.PRIMARY);
        btnAjouter.addActionListener(e -> ouvrirFormulaire(null));

        JPanel toolbar = AppUIUtils.createWrappingToolbar(btnAjouter);
        body.add(toolbar, "growx, wmin 0, wrap");

        // === Inline Form ===
        formPanel = createFormPanel();
        formPanel.setVisible(false);
        body.add(formPanel, "growx, wmin 0, wrap");

        // === Table ===
        styledTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Nom", "Prénom", "Login", "Rôle", "Statut"
        ));
        AppUIUtils.setColumnWidths(styledTable, 55, 130, 130, 130, 130, 115);
        AppUIUtils.installBadgeColumn(styledTable, 4, AppUIUtils::statusColor);
        AppUIUtils.installBadgeColumn(styledTable, 5, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(styledTable, btnAjouter);

        styledTable.getTable().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int id = AppUIUtils.getSelectedId(styledTable);
                    if (id > 0) ouvrirFormulaire(service.getParId(id));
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
                                () -> ouvrirFormulaire(service.getParId(selectedId)),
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
                new MigLayout("fillx, wrap 3, insets 14 16 14 16, gap 10 8", "[grow, fill, 0::][grow, fill, 0::][grow, fill, 0::]", "")
        );

        lblFormTitle = new JLabel("Nouvel Utilisateur");
        lblFormTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        lblFormTitle.setForeground(AppColors.mainColor());
        panel.add(lblFormTitle, "span 3, wrap");

        inNom = AppInput.textField("Nom *", "Ex. Bennani");
        inPrenom = AppInput.textField("Prénom *", "Ex. Salma");
        inLogin = AppInput.textField("Login *", "Ex. s.bennani");

        tfPassword = new JPasswordField();
        tfPassword.putClientProperty("JTextField.placeholderText", "Entrez le mot de passe...");
        JPanel passwordWrapper = AppUIUtils.createLabeledPasswordField("Mot de passe *", tfPassword);
        lblPassword = (JLabel) passwordWrapper.getComponent(0);

        inRole = AppInput.dropdown("Rôle", "Choisir...", "ADMIN", "PHARMACIEN", "EMPLOYE");
        inRole.getInput().setSelectedIndex(0);
        inStatut = AppInput.dropdown("Statut", "Choisir...", "ACTIF", "INACTIF");
        inStatut.getInput().setSelectedIndex(0);

        panel.add(inNom, "growx, wmin 110, hmin 54");
        panel.add(inPrenom, "growx, wmin 110, hmin 54");
        panel.add(inLogin, "growx, wmin 110, hmin 54");

        panel.add(passwordWrapper, "growx, wmin 110, hmin 54");
        panel.add(inRole, "growx, wmin 110, hmin 54");
        panel.add(inStatut, "growx, wmin 110, hmin 54");

        lblHint = new JLabel("Exigences mot de passe : 8 car. min, 1 majuscule, 1 minuscule, 1 chiffre, 1 caractère spécial.");
        lblHint.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 12f));
        lblHint.setForeground(AppColors.secondaryText());
        panel.add(lblHint, "span 2, aligny center");

        JPanel btns = new JPanel(new MigLayout("insets 0, fillx", "push[]10[]", "[]"));
        btns.setOpaque(false);
        AppButton btnCancel = new AppButton("Annuler", AppButton.Type.SECONDARY);
        AppButton btnSave = new AppButton("Enregistrer", AppButton.Type.PRIMARY);
        btnSave.addActionListener(e -> sauvegarder());
        btnCancel.addActionListener(e -> fermerFormulaire());
        btns.add(btnCancel);
        btns.add(btnSave);
        panel.add(btns, "growx");

        return panel;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getColor("EPharmacy.mainColor") == null) {
            return;
        }
        if (lblFormTitle != null) {
            lblFormTitle.setForeground(AppColors.mainColor());
        }
        if (lblHint != null) {
            lblHint.setForeground(AppColors.secondaryText());
        }
        if (lblPassword != null) {
            lblPassword.setForeground(AppColors.secondaryText());
        }
    }

    private void ouvrirFormulaire(Utilisateur u) {
        if (u != null) {
            editingId = u.getIdUtilisateur();
            lblFormTitle.setText("Modifier Utilisateur — ID " + u.getIdUtilisateur());
            inNom.getInput().setText(u.getNom());
            inPrenom.getInput().setText(u.getPrenom());
            inLogin.getInput().setText(u.getLogin());
            tfPassword.setText("");
            lblPassword.setText("Nouveau mot de passe");
            inRole.getInput().setSelectedItem(u.getRole());
            if (inRole.getInput().getSelectedIndex() < 0) inRole.getInput().setSelectedIndex(0);
            inStatut.getInput().setSelectedItem(u.getStatut());
            if (inStatut.getInput().getSelectedIndex() < 0) inStatut.getInput().setSelectedIndex(0);
        } else {
            editingId = null;
            lblFormTitle.setText("Nouvel Utilisateur");
            inNom.getInput().setText("");
            inPrenom.getInput().setText("");
            inLogin.getInput().setText("");
            tfPassword.setText("");
            lblPassword.setText("Mot de passe *");
            inRole.getInput().setSelectedIndex(0);
            inStatut.getInput().setSelectedIndex(0);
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
        revalidate();
        repaint();
    }

    private void sauvegarder() {
        String nom = inNom.getInput().getText().trim();
        String prenom = inPrenom.getInput().getText().trim();
        String login = inLogin.getInput().getText().trim();
        String pwd = new String(tfPassword.getPassword());

        if (nom.isEmpty() || prenom.isEmpty() || login.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Le nom, le prénom et le login sont obligatoires.", "Validation", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            if (editingId == null) {
                if (pwd.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Le mot de passe est obligatoire pour un nouvel utilisateur.", "Validation", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                Utilisateur user = new Utilisateur();
                user.setNom(nom);
                user.setPrenom(prenom);
                user.setLogin(login);
                user.setRole((String) inRole.getInput().getSelectedItem());
                user.setStatut((String) inStatut.getInput().getSelectedItem());

                boolean ok = service.ajouter(user, pwd);
                if (ok) {
                    JOptionPane.showMessageDialog(this, "Utilisateur créé avec succès !");
                    fermerFormulaire();
                    appliquerRecherche();
                }
            } else {
                Utilisateur user = service.getParId(editingId);
                if (user == null) {
                    JOptionPane.showMessageDialog(this, "Utilisateur introuvable.", "Erreur", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                user.setNom(nom);
                user.setPrenom(prenom);
                user.setLogin(login);
                user.setRole((String) inRole.getInput().getSelectedItem());
                user.setStatut((String) inStatut.getInput().getSelectedItem());

                boolean ok = service.modifier(user);
                if (ok && !pwd.isEmpty()) {
                    service.changerMotDePasse(user.getIdUtilisateur(), pwd);
                }
                if (ok) {
                    JOptionPane.showMessageDialog(this, "Utilisateur mis à jour avec succès !");
                    fermerFormulaire();
                    appliquerRecherche();
                }
            }
        } catch (BusinessException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Sécurité Utilisateur", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement : " + ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void supprimer(int id) {
        if (id <= 0) return;
        int choix = JOptionPane.showConfirmDialog(this,
                "Êtes-vous sûr de vouloir désactiver cet utilisateur ?",
                "Confirmation de désactivation", JOptionPane.YES_NO_OPTION);
        if (choix == JOptionPane.YES_OPTION) {
            try {
                if (service.desactiver(id)) {
                    JOptionPane.showMessageDialog(this, "Utilisateur désactivé avec succès.");
                }
            } catch (BusinessException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Action interdite", JOptionPane.WARNING_MESSAGE);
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
        List<Utilisateur> data = service.getTous();
        if (keyword != null && !keyword.isEmpty()) {
            String kw = keyword.toLowerCase(Locale.ROOT);
            data = data.stream().filter(u ->
                    (u.getNom() != null && u.getNom().toLowerCase(Locale.ROOT).contains(kw)) ||
                    (u.getPrenom() != null && u.getPrenom().toLowerCase(Locale.ROOT).contains(kw)) ||
                    (u.getLogin() != null && u.getLogin().toLowerCase(Locale.ROOT).contains(kw)) ||
                    (u.getRole() != null && u.getRole().toLowerCase(Locale.ROOT).contains(kw))
            ).toList();
        }
        AppUIUtils.setTableData(styledTable, data.stream().map(u -> new Object[]{
                u.getIdUtilisateur(), u.getNom(), u.getPrenom(), u.getLogin(), u.getRole(), u.getStatut()
        }).toArray(Object[][]::new));
    }
}
