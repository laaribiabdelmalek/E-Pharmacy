package com.epharmacy.ui.layout;

import com.epharmacy.theme.AppColors;
import com.epharmacy.ui.components.search.AppSearchBar;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.CardLayout;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class AppMainPanel extends JPanel {

    // ==========================================
    // Page Content Padding
    // ==========================================

    private static final int CONTENT_PADDING_TOP = 16;
    private static final int CONTENT_PADDING_HORIZONTAL = 20;
    private static final int CONTENT_PADDING_BOTTOM = 16;

    // ==========================================
    // Components
    // ==========================================

    private final AppSearchBar searchBar;

    private final JPanel pageContainer;
    private final JPanel pagesPanel;

    private final CardLayout pageLayout;

    // Store registered pages and page-specific search bar configs using their IDs
    private final Map<String, JComponent> pages = new LinkedHashMap<>();
    private final Map<String, String> searchPlaceholders = new HashMap<>();
    private final Map<String, Boolean> searchEnabledStates = new HashMap<>();

    private String activePageId;

    private static final String SINGLE_PAGE_ID = "__single_page__";

    // ==========================================
    // Constructor
    // ==========================================

    public AppMainPanel() {

        super(new MigLayout(
                "fill, insets 0, gap 0",
                "[grow, fill, 0::]",
                "[pref!][grow, fill]"
        ));

        setOpaque(true);
        setBackground(AppColors.mainBg());

        // ==========================================
        // Search Header -> SearchablePage wiring
        // ==========================================

        searchBar = new AppSearchBar();
        searchBar.setSearchListener(query -> {
            if (activePageId == null) return;
            JComponent active = pages.get(activePageId);
            if (active instanceof SearchablePage searchablePage) {
                searchablePage.onGlobalSearch(query);
            }
        });

        // ==========================================
        // Page Container
        // ==========================================

        pageContainer = new JPanel(new MigLayout(
                "fill, insets " +
                        CONTENT_PADDING_TOP + " " +
                        CONTENT_PADDING_HORIZONTAL + " " +
                        CONTENT_PADDING_BOTTOM + " " +
                        CONTENT_PADDING_HORIZONTAL +
                        ", gap 0",
                "[grow, fill, 0::]",
                "[grow, fill]"
        ));

        pageContainer.setOpaque(true);
        pageContainer.setBackground(AppColors.mainBg());

        // ==========================================
        // Pages Panel
        // ==========================================

        pageLayout = new CardLayout();
        pagesPanel = new JPanel(pageLayout);
        pagesPanel.setOpaque(false);

        pageContainer.add(pagesPanel, "cell 0 0, grow");

        // ==========================================
        // Main Layout
        // ==========================================

        add(searchBar, "cell 0 0, growx");
        add(pageContainer, "cell 0 1, grow");
    }

    // ==========================================
    // Page Management
    // ==========================================

    public void addPage(String pageId, JComponent page) {
        addPage(pageId, page, null);
    }

    public void addPage(String pageId, JComponent page, String searchPlaceholder) {

        Objects.requireNonNull(pageId, "Page ID cannot be null");
        Objects.requireNonNull(page, "Page cannot be null");

        if (pageId.isBlank()) {
            throw new IllegalArgumentException("Page ID cannot be empty");
        }

        if (pages.containsKey(pageId)) {
            throw new IllegalArgumentException(
                    "Page already registered: " + pageId
            );
        }

        pages.put(pageId, page);
        if (searchPlaceholder != null) {
            searchPlaceholders.put(pageId, searchPlaceholder);
        }
        pagesPanel.add(page, pageId);

        pagesPanel.revalidate();
        pagesPanel.repaint();
    }

    public void setSearchPlaceholder(String pageId, String placeholder, boolean enabled) {
        Objects.requireNonNull(pageId, "Page ID cannot be null");
        if (placeholder != null) {
            searchPlaceholders.put(pageId, placeholder);
        }
        searchEnabledStates.put(pageId, enabled);
        if (pageId.equals(activePageId)) {
            applySearchConfigForPage(pageId);
        }
    }

    public void showPage(String pageId) {

        if (!pages.containsKey(pageId)) {
            throw new IllegalArgumentException(
                    "Page not found: " + pageId
            );
        }

        activePageId = pageId;
        searchBar.clearSearchSilently();
        JComponent target = pages.get(pageId);
        if (target instanceof SearchablePage searchablePage) {
            searchablePage.clearSearchFilter();
        }
        applySearchConfigForPage(pageId);

        pageLayout.show(pagesPanel, pageId);
    }

    private void applySearchConfigForPage(String pageId) {
        String placeholder = searchPlaceholders.getOrDefault(pageId, "Rechercher...");
        boolean enabled = searchEnabledStates.getOrDefault(pageId, Boolean.TRUE);
        searchBar.setPlaceholder(placeholder);
        searchBar.setSearchEnabled(enabled);
    }

    public void setPage(JComponent page) {

        Objects.requireNonNull(page, "Page cannot be null");

        pagesPanel.removeAll();
        pages.clear();

        addPage(SINGLE_PAGE_ID, page);
        showPage(SINGLE_PAGE_ID);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getColor("EPharmacy.mainBg") == null) {
            return;
        }
        setBackground(AppColors.mainBg());
        if (pageContainer != null) {
            pageContainer.setBackground(AppColors.mainBg());
        }
        repaint();
    }

    // ==========================================
    // Getters
    // ==========================================

    public AppSearchBar getSearchBar() {
        return searchBar;
    }

    public String getActivePageId() {
        return activePageId;
    }
}
