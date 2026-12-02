package com.epharmacy.ui.components.search;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.icon.AppIcon;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.function.Consumer;

public class AppSearchBar extends JPanel {

    // ==========================================
    // Layout
    // ==========================================

    private static final int SEARCH_BAR_HEIGHT = 46;
    private static final int HEADER_HORIZONTAL_PADDING = 20;
    private static final int SEARCH_DEBOUNCE_MS = 150;

    // ==========================================
    // Search Icon
    // ==========================================

    private static final String SEARCH_ICON =
            "/com/epharmacy/icons/search.svg";

    private static final int SEARCH_ICON_WIDTH = 16;
    private static final int SEARCH_ICON_HEIGHT = 16;
    private static final int ICON_FIELD_GAP = 12;

    // ==========================================
    // Search Field
    // ==========================================

    private static final int SEARCH_FIELD_HEIGHT = 34;
    private static final float SEARCH_FONT_SIZE = 13f;
    private static final String DEFAULT_PLACEHOLDER = "Rechercher...";

    // ==========================================
    // Components
    // ==========================================

    private final JTextField searchField;
    private final Timer debounceTimer;
    private boolean suppressingEvents = false;

    private Consumer<String> searchListener = text -> {};

    // ==========================================
    // Constructor
    // ==========================================

    public AppSearchBar() {

        super(new MigLayout(
                "fill, insets 0 " +
                        HEADER_HORIZONTAL_PADDING +
                        " 0 " +
                        HEADER_HORIZONTAL_PADDING +
                        ", gap 0",
                "[" + SEARCH_ICON_WIDTH + "px!]" +
                        "[" + ICON_FIELD_GAP + "px!]" +
                        "[grow, fill, 110::]",
                "[grow, fill]"
        ));

        configurePanel();

        JLabel searchIcon = new JLabel(
                new AppIcon(
                        SEARCH_ICON,
                        SEARCH_ICON_WIDTH,
                        SEARCH_ICON_HEIGHT,
                        AppColors::secondaryText
                )
        );

        searchIcon.setHorizontalAlignment(SwingConstants.CENTER);
        searchIcon.setVerticalAlignment(SwingConstants.CENTER);

        searchField = new JTextField();
        configureSearchField();

        debounceTimer = new Timer(SEARCH_DEBOUNCE_MS, e -> {
            if (!suppressingEvents) {
                searchListener.accept(searchField.getText().trim());
            }
        });
        debounceTimer.setRepeats(false);

        add(
                searchIcon,
                "cell 0 0, w " + SEARCH_ICON_WIDTH +
                        "!, h " + SEARCH_ICON_HEIGHT + "!, aligny center"
        );

        add(
                searchField,
                "cell 2 0, growx, pushx, h " +
                        SEARCH_FIELD_HEIGHT + "!, aligny center"
        );

        configureSearchListener();
    }

    // ==========================================
    // Panel Configuration
    // ==========================================

    private void configurePanel() {
        setOpaque(true);
        setBackground(AppColors.lightElement());
        setBorder(BorderFactory.createMatteBorder(
                0, 0, 1, 0,
                AppColors.border()
        ));
        setPreferredSize(new Dimension(0, SEARCH_BAR_HEIGHT));
    }

    // ==========================================
    // Search Field Configuration
    // ==========================================

    private void configureSearchField() {
        searchField.setFont(
                AppFonts.get(
                        AppFonts.Weight.REGULAR,
                        SEARCH_FONT_SIZE
                )
        );
        searchField.setForeground(AppColors.mainText());
        searchField.setCaretColor(AppColors.mainColor());
        searchField.setOpaque(false);
        searchField.setBorder(new EmptyBorder(6, 0, 6, 0));
        searchField.putClientProperty(
                "JTextField.placeholderText",
                DEFAULT_PLACEHOLDER
        );
        searchField.setMinimumSize(new Dimension(110, SEARCH_FIELD_HEIGHT));
        searchField.setPreferredSize(new Dimension(200, SEARCH_FIELD_HEIGHT));
        searchField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getColor("EPharmacy.lightElement") == null) {
            return;
        }
        configurePanel();
        if (searchField != null) {
            searchField.setForeground(AppColors.mainText());
            searchField.setCaretColor(AppColors.mainColor());
        }
        repaint();
    }

    // ==========================================
    // Search Listener (150ms Debounce)
    // ==========================================

    private void configureSearchListener() {
        searchField.getDocument().addDocumentListener(
                new DocumentListener() {

                    private void scheduleSearch() {
                        if (!suppressingEvents) {
                            debounceTimer.restart();
                        }
                    }

                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        scheduleSearch();
                    }

                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        scheduleSearch();
                    }

                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        scheduleSearch();
                    }
                }
        );
    }

    // ==========================================
    // Public Methods
    // ==========================================

    public String getSearchText() {
        return searchField.getText();
    }

    public void setSearchListener(Consumer<String> listener) {
        searchListener = listener != null ? listener : text -> {};
    }

    public void setPlaceholder(String placeholder) {
        searchField.putClientProperty(
                "JTextField.placeholderText",
                (placeholder == null || placeholder.isBlank()) ? DEFAULT_PLACEHOLDER : placeholder
        );
        searchField.repaint();
    }

    public void clearSearchSilently() {
        debounceTimer.stop();
        suppressingEvents = true;
        try {
            if (!searchField.getText().isEmpty()) {
                searchField.setText("");
            }
        } finally {
            suppressingEvents = false;
        }
    }

    public void setSearchEnabled(boolean enabled) {
        searchField.setEnabled(enabled);
    }
}
