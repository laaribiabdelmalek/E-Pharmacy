package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * Boîte de dialogue modale de base pour les formulaires.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class FormDialog extends JDialog {

    /** Panneau de contenu pour les champs de formulaire */
    private final JPanel formPanel;

    /** Bouton de validation */
    private final JButton okButton;

    /** Bouton d'annulation */
    private final JButton cancelButton;

    /** Action exécutée lors du clic sur OK */
    private Runnable okAction;

    /**
     * Construit une boîte de dialogue modale.
     *
     * @param parent la fenêtre parente
     * @param title  le titre de la boîte de dialogue
     * @param width  la largeur en pixels
     * @param height la hauteur en pixels
     */
    public FormDialog(JFrame parent, String title, int width, int height) {
        super(parent, title, true);
        setSize(width, height);
        setLocationRelativeTo(parent);
        setResizable(false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel mainPanel = new JPanel(new MigLayout("insets 20, fill", "[grow]", "[grow][]"));
        mainPanel.setBackground(AppColors.mainBg());

        formPanel = new JPanel(new MigLayout("insets 0, wrap 2", "[120!]15[grow]", "[]10[]"));
        formPanel.setOpaque(false);

        JScrollPane scrollPane = new JScrollPane(formPanel);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        JPanel buttonPanel = new JPanel(new MigLayout("insets 10 0 0 0", "push[]10[]", "[]"));
        buttonPanel.setOpaque(false);
        buttonPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppColors.border()));

        cancelButton = new JButton("Annuler");
        cancelButton.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
        cancelButton.setPreferredSize(new Dimension(110, 35));
        cancelButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cancelButton.addActionListener(e -> dispose());

        okButton = new JButton("Valider");
        okButton.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 13f));
        okButton.setPreferredSize(new Dimension(110, 35));
        okButton.setBackground(AppColors.mainColor());
        okButton.setForeground(Color.WHITE);
        okButton.setFocusPainted(false);
        okButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        okButton.addActionListener(e -> {
            if (okAction != null) {
                okAction.run();
            }
        });

        buttonPanel.add(cancelButton);
        buttonPanel.add(okButton);

        mainPanel.add(scrollPane, "grow, wrap");
        mainPanel.add(buttonPanel, "growx, dock south");

        setContentPane(mainPanel);

        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );

        getRootPane().setDefaultButton(okButton);
    }

    public JPanel getFormPanel() {
        return formPanel;
    }

    public void setOkAction(Runnable action) {
        this.okAction = action;
    }

    public void addFormField(String label, JComponent field) {
        JLabel lbl = new JLabel(label);
        lbl.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        lbl.setForeground(AppColors.secondaryText());

        formPanel.add(lbl, "right");
        formPanel.add(field, "growx");
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    public void showSuccess(String message) {
        JOptionPane.showMessageDialog(this, message, "Succès", JOptionPane.INFORMATION_MESSAGE);
    }

    public boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(
                this, message, "Confirmation",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        ) == JOptionPane.YES_OPTION;
    }

    public JButton getOkButton() {
        return okButton;
    }

    public JButton getCancelButton() {
        return cancelButton;
    }
}
