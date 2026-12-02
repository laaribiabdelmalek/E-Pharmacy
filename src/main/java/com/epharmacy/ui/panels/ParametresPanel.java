package com.epharmacy.ui.panels;

import com.epharmacy.dao.ParametresSocieteDAO;
import com.epharmacy.model.ParametresSociete;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.scrollbar.AppScrollPane;
import com.epharmacy.util.ThemeManager;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

/**
 * Panneau des Paramètres généraux de la pharmacie et personnalisation du thème.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class ParametresPanel extends JPanel {

    private final ParametresSocieteDAO dao = new ParametresSocieteDAO();

    // Thème
    private JRadioButton rbClair;
    private JRadioButton rbSombre;
    private JRadioButton rbSysteme;
    private JLabel themeTitle;
    private JLabel infoTitle;
    private AppScrollPane scrollPane;
    private final Runnable themeListener = this::rafraichirCouleursTheme;

    // Champs Société
    private AppInput<JTextField> inNomPharmacie;
    private AppInput<JTextField> inIce;
    private AppInput<JTextField> inIdentifiantFiscal;
    private AppInput<JTextField> inRc;
    private AppInput<JTextField> inPatente;
    private AppInput<JTextField> inTelephone;
    private AppInput<JTextField> inEmail;
    private AppInput<JTextField> inAdresse;
    private AppInput<JTextField> inVille;
    private AppInput<JTextField> inMessageTicket;

    public ParametresPanel() {
        initUI();
        chargerDonnees();
        // Rafraîchit les couleurs des boutons radio lors de tout changement de thème
        ThemeManager.addThemeChangeListener(themeListener);
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Paramètres",
                "Configurez les informations légales de votre pharmacie et les préférences système.",
                new MigLayout("fill, insets 0", "[grow, fill, 0::]", "[grow, fill]")
        );

        JPanel scrollContent = new JPanel(new MigLayout("fillx, insets 0 4 12 12, wrap 1, gapy 14", "[grow, fill, 0::]", ""));
        scrollContent.setOpaque(false);

        // ==========================================
        // 1. SECTION APPARENCE & THÈME
        // ==========================================
        JPanel themeSection = AppUIUtils.createCardPanel(new MigLayout("fillx, insets 16, wrap 1, gapy 10", "[grow, fill, 0::]", ""));
        themeTitle = new JLabel("Apparence & Thème");
        themeTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        themeTitle.setForeground(AppColors.mainColor());
        themeSection.add(themeTitle);

        rbClair = new JRadioButton("Mode Clair");
        rbSombre = new JRadioButton("Mode Sombre");
        rbSysteme = new JRadioButton("Système (Détection Windows)");
        for (JRadioButton rb : new JRadioButton[]{rbClair, rbSombre, rbSysteme}) {
            rb.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 14f));
            rb.setForeground(AppColors.mainText());
            rb.setOpaque(false);
            rb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        ButtonGroup bg = new ButtonGroup();
        bg.add(rbClair);
        bg.add(rbSombre);
        bg.add(rbSysteme);

        rbClair.addActionListener(e -> changerTheme("CLAIR"));
        rbSombre.addActionListener(e -> changerTheme("SOMBRE"));
        rbSysteme.addActionListener(e -> changerTheme("SYSTEME"));

        JPanel radios = AppUIUtils.createWrappingToolbar(rbClair, rbSombre, rbSysteme);
        themeSection.add(radios, "growx, wmin 0");

        scrollContent.add(themeSection, "growx, wmin 0");

        // ==========================================
        // 2. SECTION INFORMATIONS DE LA PHARMACIE
        // ==========================================
        JPanel infoSection = AppUIUtils.createCardPanel(
                new MigLayout("fillx, wrap 2, insets 16, gap 10 10", "[grow, fill, 0::][grow, fill, 0::]", "")
        );
        infoTitle = new JLabel("Informations de la Pharmacie & Mentions Fiscales");
        infoTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 15f));
        infoTitle.setForeground(AppColors.mainColor());
        infoSection.add(infoTitle, "span 2, wrap");

        inNomPharmacie = AppInput.textField("Nom Pharmacie *", "Ex. Pharmacie Centrale");
        inIce = AppInput.textField("ICE", "Ex. 001524896000045");
        inIdentifiantFiscal = AppInput.textField("Identifiant Fiscal (I.F.)", "Ex. 45896321");
        inRc = AppInput.textField("Registre Commerce (R.C.)", "Ex. RC 14520");
        inPatente = AppInput.textField("Patente", "Ex. 45218963");
        inTelephone = AppInput.textField("Téléphone", "Ex. 05 24 43 00 00");
        inEmail = AppInput.textField("Email", "Ex. contact@epharmacie.ma");
        inVille = AppInput.textField("Ville", "Ex. Marrakech");
        inAdresse = AppInput.textField("Adresse", "Ex. Avenue Mohammed V, Guéliz");
        inMessageTicket = AppInput.textField("Pied de Ticket", "Ex. Merci de votre visite et prompt rétablissement !");

        infoSection.add(inNomPharmacie, "growx, wmin 110, hmin 54");
        infoSection.add(inIce, "growx, wmin 110, hmin 54");
        infoSection.add(inIdentifiantFiscal, "growx, wmin 110, hmin 54");
        infoSection.add(inRc, "growx, wmin 110, hmin 54");
        infoSection.add(inPatente, "growx, wmin 110, hmin 54");
        infoSection.add(inTelephone, "growx, wmin 110, hmin 54");
        infoSection.add(inEmail, "growx, wmin 110, hmin 54");
        infoSection.add(inVille, "growx, wmin 110, hmin 54");
        infoSection.add(inAdresse, "span 2, growx, wmin 110, hmin 54");
        infoSection.add(inMessageTicket, "span 2, growx, wmin 110, hmin 54");

        scrollContent.add(infoSection, "growx, wmin 0");

        // ==========================================
        // 3. BOUTON ENREGISTRER
        // ==========================================
        JPanel btnPanel = new JPanel(new MigLayout("insets 4 0 0 0, fillx", "push[]", "[]"));
        btnPanel.setOpaque(false);

        AppButton btnSave = new AppButton("Enregistrer les paramètres", AppButton.Type.PRIMARY);
        btnSave.addActionListener(e -> enregistrerParametres());
        btnPanel.add(btnSave);

        scrollContent.add(btnPanel, "growx");

        scrollPane = new AppScrollPane(scrollContent);
        scrollPane.getViewport().setBackground(AppColors.mainBg());
        body.add(scrollPane, "grow, push, h 0::");
    }

    private void changerTheme(String theme) {
        ThemeManager.setTheme(theme);
        dao.updateTheme(theme);
    }

    /**
     * Rafraîchit les couleurs des boutons radio et du panneau après changement de thème.
     * Appelé par le listener enregistré dans le constructeur.
     */
    private void rafraichirCouleursTheme() {
        if (UIManager.getColor("EPharmacy.mainBg") == null) {
            return;
        }
        if (scrollPane != null) {
            scrollPane.getViewport().setBackground(AppColors.mainBg());
        }
        if (themeTitle != null) {
            themeTitle.setForeground(AppColors.mainColor());
        }
        if (infoTitle != null) {
            infoTitle.setForeground(AppColors.mainColor());
        }
        for (JRadioButton rb : new JRadioButton[]{rbClair, rbSombre, rbSysteme}) {
            if (rb != null) {
                rb.setForeground(AppColors.mainText());
            }
        }
        revalidate();
        repaint();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        rafraichirCouleursTheme();
    }

    @Override
    public void removeNotify() {
        super.removeNotify();
        ThemeManager.removeThemeChangeListener(themeListener);
    }

    public void chargerDonnees() {
        ParametresSociete p = dao.find();
        if (p == null) return;

        inNomPharmacie.getInput().setText(p.getNomPharmacie() != null ? p.getNomPharmacie() : "");
        inIce.getInput().setText(p.getIce() != null ? p.getIce() : "");
        inIdentifiantFiscal.getInput().setText(p.getIdentifiantFiscal() != null ? p.getIdentifiantFiscal() : "");
        inRc.getInput().setText(p.getRc() != null ? p.getRc() : "");
        inPatente.getInput().setText(p.getPatente() != null ? p.getPatente() : "");
        inTelephone.getInput().setText(p.getTelephone() != null ? p.getTelephone() : "");
        inEmail.getInput().setText(p.getEmail() != null ? p.getEmail() : "");
        inAdresse.getInput().setText(p.getAdresse() != null ? p.getAdresse() : "");
        inVille.getInput().setText(p.getVille() != null ? p.getVille() : "");
        inMessageTicket.getInput().setText(p.getMessageTicket() != null ? p.getMessageTicket() : "");

        String currentTheme = p.getThemeApp();
        if ("SOMBRE".equalsIgnoreCase(currentTheme)) {
            rbSombre.setSelected(true);
        } else if ("SYSTEME".equalsIgnoreCase(currentTheme)) {
            rbSysteme.setSelected(true);
        } else {
            rbClair.setSelected(true);
        }
    }

    private void enregistrerParametres() {
        String nom = inNomPharmacie.getInput().getText().trim();
        if (nom.isBlank()) {
            JOptionPane.showMessageDialog(this, "Le nom de la pharmacie est obligatoire.", "Validation", JOptionPane.WARNING_MESSAGE);
            inNomPharmacie.getInput().requestFocus();
            return;
        }

        ParametresSociete p = new ParametresSociete();
        p.setId(1);
        p.setNomPharmacie(nom);
        p.setIce(inIce.getInput().getText().trim());
        p.setIdentifiantFiscal(inIdentifiantFiscal.getInput().getText().trim());
        p.setRc(inRc.getInput().getText().trim());
        p.setPatente(inPatente.getInput().getText().trim());
        p.setTelephone(inTelephone.getInput().getText().trim());
        p.setEmail(inEmail.getInput().getText().trim());
        p.setAdresse(inAdresse.getInput().getText().trim());
        p.setVille(inVille.getInput().getText().trim());
        p.setMessageTicket(inMessageTicket.getInput().getText().trim());

        String theme = rbSombre.isSelected() ? "SOMBRE" : (rbSysteme.isSelected() ? "SYSTEME" : "CLAIR");
        p.setThemeApp(theme);

        boolean ok = dao.save(p);
        if (ok) {
            JOptionPane.showMessageDialog(this, "Paramètres de la pharmacie enregistrés avec succès !", "Succès", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, "Erreur lors de l'enregistrement des paramètres.", "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }
}
