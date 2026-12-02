package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.function.Consumer;

/**
 * Barre d'en-tête supérieure avec champ de recherche.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class HeaderBar extends JPanel {

    private final JTextField searchField;
    private Consumer<String> searchListener;
    private final Timer debounceTimer;
    private String placeholder = "Rechercher...";
    private final JLabel titleLabel;

    public HeaderBar() {
        setLayout(new MigLayout("insets 10 15 10 15", "[grow][]", "[]"));
        setBackground(AppColors.lightElement());
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, AppColors.border()));

        searchField = new JTextField();
        searchField.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 14f));
        searchField.putClientProperty("JTextField.placeholderText", placeholder);
        searchField.putClientProperty("JTextField.leadingIcon", UIManager.getIcon("Tree.openIcon"));
        searchField.setPreferredSize(new Dimension(0, 36));

        debounceTimer = new Timer(300, e -> {
            if (searchListener != null) {
                searchListener.accept(searchField.getText().trim());
            }
        });
        debounceTimer.setRepeats(false);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                restartDebounce();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                restartDebounce();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                restartDebounce();
            }
        });

        titleLabel = new JLabel();
        titleLabel.setFont(AppFonts.get(AppFonts.Weight.BOLD, 16f));
        titleLabel.setForeground(AppColors.mainText());
        titleLabel.setVisible(false);

        add(searchField, "growx, h 36!");
        add(titleLabel, "gapleft 15");
    }

    private void restartDebounce() {
        if (debounceTimer.isRunning()) {
            debounceTimer.restart();
        } else {
            debounceTimer.start();
        }
    }

    public void setSearchListener(Consumer<String> listener) {
        this.searchListener = listener;
    }

    public void setPlaceholder(String text) {
        this.placeholder = text;
        searchField.putClientProperty("JTextField.placeholderText", text);
    }

    public void clearSearch() {
        searchField.setText("");
    }

    public String getSearchText() {
        return searchField.getText().trim();
    }

    public void setTitle(String title) {
        if (title != null && !title.isEmpty()) {
            titleLabel.setText(title);
            titleLabel.setVisible(true);
        } else {
            titleLabel.setVisible(false);
        }
    }

    public JTextField getSearchField() {
        return searchField;
    }
}
