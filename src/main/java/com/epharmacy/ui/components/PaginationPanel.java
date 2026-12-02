package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/**
 * Panneau de pagination avec contrôles de navigation.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class PaginationPanel extends JPanel {

    private int currentPage = 1;
    private int totalItems = 0;
    private int pageSize = 20;
    private int totalPages = 1;
    private Consumer<Integer> pageChangeListener;

    private final JLabel infoLabel;
    private final JLabel pageLabel;
    private final JButton firstButton;
    private final JButton prevButton;
    private final JButton nextButton;
    private final JButton lastButton;

    public PaginationPanel() {
        setLayout(new MigLayout("insets 8 15 8 15", "[]push[]5[]10[]10[]5[]", "[]"));
        setOpaque(true);
        setBackground(AppColors.lightElement());
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppColors.border()));

        infoLabel = new JLabel("Affichage 0 - 0 sur 0");
        infoLabel.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 12f));
        infoLabel.setForeground(AppColors.secondaryText());

        firstButton = createNavButton("«", "Première page");
        prevButton = createNavButton("‹", "Page précédente");
        nextButton = createNavButton("›", "Page suivante");
        lastButton = createNavButton("»", "Dernière page");

        pageLabel = new JLabel("1 de 1");
        pageLabel.setFont(AppFonts.get(AppFonts.Weight.BOLD, 12f));
        pageLabel.setForeground(AppColors.mainText());
        pageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        pageLabel.setPreferredSize(new Dimension(80, 30));

        firstButton.addActionListener(e -> goToPage(1));
        prevButton.addActionListener(e -> goToPage(currentPage - 1));
        nextButton.addActionListener(e -> goToPage(currentPage + 1));
        lastButton.addActionListener(e -> goToPage(totalPages));

        add(infoLabel);
        add(firstButton);
        add(prevButton);
        add(pageLabel);
        add(nextButton);
        add(lastButton);

        updateDisplay();
    }

    private JButton createNavButton(String text, String tooltip) {
        JButton button = new JButton(text);
        button.setFont(AppFonts.get(AppFonts.Weight.BOLD, 16f));
        button.setPreferredSize(new Dimension(36, 30));
        button.setFocusPainted(false);
        button.setToolTipText(tooltip);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    public void setup(int totalItems, int pageSize) {
        this.totalItems = Math.max(0, totalItems);
        this.pageSize = Math.max(1, pageSize);
        this.totalPages = Math.max(1, (int) Math.ceil((double) this.totalItems / this.pageSize));
        this.currentPage = Math.min(this.currentPage, this.totalPages);
        if (this.currentPage < 1) this.currentPage = 1;
        updateDisplay();
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void setPageChangeListener(Consumer<Integer> listener) {
        this.pageChangeListener = listener;
    }

    public int getOffset() {
        return (currentPage - 1) * pageSize;
    }

    private void goToPage(int page) {
        if (page < 1 || page > totalPages || page == currentPage) {
            return;
        }
        currentPage = page;
        updateDisplay();
        if (pageChangeListener != null) {
            pageChangeListener.accept(currentPage);
        }
    }

    private void updateDisplay() {
        int start = totalItems == 0 ? 0 : getOffset() + 1;
        int end = Math.min(getOffset() + pageSize, totalItems);

        infoLabel.setText(String.format("Affichage %d - %d sur %d", start, end, totalItems));
        pageLabel.setText(String.format("%d de %d", currentPage, totalPages));

        firstButton.setEnabled(currentPage > 1);
        prevButton.setEnabled(currentPage > 1);
        nextButton.setEnabled(currentPage < totalPages);
        lastButton.setEnabled(currentPage < totalPages);
    }

    public void reset() {
        currentPage = 1;
        updateDisplay();
    }
}
