
package com.epharmacy.ui.components.sidebar;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.icon.AppIcon;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.Dimension;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Line2D;

import javax.swing.Icon;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.AbstractBorder;

import javax.swing.border.AbstractBorder;

public final class AppSidebar extends JPanel {

    // =========================================================
// SIDEBAR DIMENSIONS
// =========================================================

    private static final int MIN_WIDTH = 186;
    private static final int PREFERRED_WIDTH = 196;
    private static final int MAX_WIDTH = 204;
    private static final float SIDEBAR_BORDER_THICKNESS = 1.0f;

// =========================================================
// BRAND HEADER
// =========================================================

    private static final int HEADER_HEIGHT = 48;

    private static final int HEADER_HORIZONTAL_PADDING = 14;

    private static final int LOGO_WIDTH = 20;
    private static final int LOGO_HEIGHT = 20;

    private static final int BRAND_GAP = 10;
    private static final int BRAND_FONT_SIZE = 16;

    private static final float HEADER_BORDER_THICKNESS = 1.0f;

// =========================================================
// NAVIGATION
// =========================================================

    private static final int NAV_PADDING_TOP = 16;
    private static final int NAV_PADDING_HORIZONTAL = 14;
    private static final int NAV_PADDING_BOTTOM = 14;

    private static final int NAV_SECTION_GAP = 16;
    private static final int TITLE_TO_LINKS_GAP = 2;
    private static final int NAV_ITEMS_GAP = 2;

    private static final int NAV_TITLE_FONT_SIZE = 12;
    private static final int NAV_ITEM_FONT_SIZE = 14;

// =========================================================
// LOGOUT AREA
// =========================================================

    private static final int LOGOUT_PADDING_HORIZONTAL = 14;
    private static final int LOGOUT_PADDING_BOTTOM = 14;

    private static final int LOGOUT_ICON_WIDTH = 16;
    private static final int LOGOUT_ICON_HEIGHT = 16;

    // =========================================================
    // SVG RESOURCES
    // =========================================================

    private static final String LOGO_ICON =
            "/com/epharmacy/icons/logo.svg";

    private static final String LOGOUT_ICON =
            "/com/epharmacy/icons/log-out.svg";

    // =========================================================
    // NAVIGATION STATE
    // =========================================================

    private final Map<String, AppNavItem> navItems =
            new LinkedHashMap<>();

    private final List<JLabel> sectionTitleLabels =
            new java.util.ArrayList<>();

    private JPanel brandRowPanel;
    private JLabel brandNameLabel;

    private final Consumer<NavItem> onPageSelected;

    private String activePageId;

    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    public AppSidebar(
            List<NavSection> sections,
            String initialPageId,
            Consumer<NavItem> onPageSelected,
            Runnable onLogout
    ) {

        // Three vertical areas:
        // 1. Fixed-height brand header.
        // 2. Navigation takes remaining height.
        // 3. Logout area uses its preferred height.
        super(new MigLayout(
                "insets 0, fill",
                "[grow, fill]",
                "[" + HEADER_HEIGHT + "px!][grow, fill][pref]"
        ));

        this.onPageSelected = onPageSelected != null
                ? onPageSelected
                : page -> {};

        setBackground(AppColors.lightElement());
        setOpaque(true);

        setBorder(
                new SidebarRightBorder(
                        SIDEBAR_BORDER_THICKNESS
                )
        );

        // Brand header.
        add(
                buildBrandRow(),
                "cell 0 0, grow"
        );

        // Navigation area wrapped in a borderless vertical JScrollPane for 720p/768p screens.
        JScrollPane navScrollPane = new JScrollPane(
                buildSections(sections),
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        navScrollPane.setBorder(BorderFactory.createEmptyBorder());
        navScrollPane.setViewportBorder(BorderFactory.createEmptyBorder());
        navScrollPane.setOpaque(false);
        navScrollPane.getViewport().setOpaque(false);
        navScrollPane.getVerticalScrollBar().setUnitIncrement(16);
        navScrollPane.getVerticalScrollBar().setOpaque(false);
        navScrollPane.getVerticalScrollBar().putClientProperty(
                "FlatLaf.styleClass",
                "eph-overlay-scrollbar"
        );

        add(
                navScrollPane,
                "cell 0 1, grow, h 0::"
        );

        // Bottom logout area.
        add(
                buildBottomSection(onLogout),
                "cell 0 2, growx"
        );

        if (initialPageId != null) {
            setActivePage(initialPageId);
        }
    }

    private static final class SidebarRightBorder extends AbstractBorder {

        private final float thickness;

        private SidebarRightBorder(float thickness) {

            if (!Float.isFinite(thickness) || thickness < 0f) {
                throw new IllegalArgumentException(
                        "Border thickness cannot be negative or non-finite."
                );
            }

            this.thickness = thickness;
        }

        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(
                    0, 0, 0, (int) Math.ceil(thickness)
            );
        }

        @Override
        public Insets getBorderInsets(Component component, Insets insets) {

            insets.set(
                    0, 0, 0, (int) Math.ceil(thickness)
            );

            return insets;
        }

        @Override
        public void paintBorder(
                Component component,
                Graphics graphics,
                int x,
                int y,
                int width,
                int height
        ) {

            if (thickness <= 0f || width <= 0 || height <= 0) {
                return;
            }

            Graphics2D g2 = (Graphics2D) graphics.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(AppColors.border());
            g2.setStroke(new BasicStroke(thickness));

            float lineX = x + width - (thickness / 2f);

            g2.draw(new Line2D.Float(
                    lineX,
                    y,
                    lineX,
                    y + height
            ));

            g2.dispose();
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }

    // =========================================================
    // BRAND HEADER
    // =========================================================

    private JPanel buildBrandRow() {

        brandRowPanel = new JPanel(new MigLayout(
                "insets 0 "
                        + HEADER_HORIZONTAL_PADDING + "px 0 "
                        + HEADER_HORIZONTAL_PADDING + "px, "
                        + "fill, gapx 0",
                "[" + LOGO_WIDTH + "px!]["
                        + BRAND_GAP + "px!][pref]",
                "[grow]"
        ));

        brandRowPanel.setBackground(AppColors.lightElement());
        brandRowPanel.setOpaque(true);

        // Full-width bottom border with adjustable float thickness.
        brandRowPanel.setBorder(
                new BottomLineBorder(
                        HEADER_BORDER_THICKNESS
                )
        );

        JLabel logo = new JLabel(
                new AppIcon(
                        LOGO_ICON,
                        LOGO_WIDTH,
                        LOGO_HEIGHT
                )
        );

        brandNameLabel = new JLabel("E-PHARMACY");

        brandNameLabel.setFont(
                AppFonts.get(
                        AppFonts.Weight.BOLD,
                        BRAND_FONT_SIZE
                )
        );

        brandNameLabel.setForeground(AppColors.mainText());

        brandRowPanel.add(logo, "cell 0 0, alignx left, aligny center");
        brandRowPanel.add(brandNameLabel, "cell 2 0, alignx left, aligny center");

        return brandRowPanel;
    }

    // =========================================================
    // NAVIGATION AREA
    // =========================================================

    private JPanel buildSections(List<NavSection> sections) {

        JPanel sectionsPanel = new JPanel(new MigLayout(
                "insets "
                        + NAV_PADDING_TOP + "px "
                        + NAV_PADDING_HORIZONTAL + "px "
                        + NAV_PADDING_BOTTOM + "px "
                        + NAV_PADDING_HORIZONTAL + "px, "
                        + "fillx, wrap 1, gapy "
                        + NAV_SECTION_GAP + "px",
                "[grow, fill]"
        ));

        sectionsPanel.setOpaque(false);

        for (NavSection section : sections) {

            sectionsPanel.add(
                    buildSection(section),
                    "growx"
            );
        }

        return sectionsPanel;
    }

    private JPanel buildSection(NavSection section) {

        JPanel sectionPanel = new JPanel(new MigLayout(
                "insets 0, fillx, wrap 1",
                "[grow, fill]"
        ));

        sectionPanel.setOpaque(false);

        // Section title.
        JLabel title = new JLabel(section.title());

        title.setFont(
                AppFonts.get(
                        AppFonts.Weight.MEDIUM,
                        NAV_TITLE_FONT_SIZE
                )
        );

        title.setForeground(AppColors.secondaryText());
        sectionTitleLabels.add(title);

        sectionPanel.add(
                title,
                "growx, gapbottom " + TITLE_TO_LINKS_GAP + "px"
        );

        // Navigation links.
        JPanel linksPanel = new JPanel(new MigLayout(
                "insets 0, fillx, wrap 1, gapy "
                        + NAV_ITEMS_GAP + "px",
                "[grow, fill]"
        ));

        linksPanel.setOpaque(false);

        for (NavItem item : section.items()) {

            AppNavItem button = new AppNavItem(item.label(), NAV_ITEM_FONT_SIZE);

            if (navItems.putIfAbsent(item.id(), button) != null) {
                throw new IllegalArgumentException(
                        "Duplicate navigation ID: " + item.id()
                );
            }

            button.addActionListener(event -> selectPage(item));

            linksPanel.add(
                    button,
                    "growx"
            );
        }

        sectionPanel.add(linksPanel, "growx");

        return sectionPanel;
    }

    // =========================================================
    // LOGOUT AREA
    // =========================================================

    private JPanel buildBottomSection(Runnable onLogout) {

        JPanel bottom = new JPanel(new MigLayout(
                "insets 0 "
                        + LOGOUT_PADDING_HORIZONTAL + "px "
                        + LOGOUT_PADDING_BOTTOM + "px "
                        + LOGOUT_PADDING_HORIZONTAL + "px, "
                        + "fillx, gapx 0",
                "[grow, fill]",
                "[pref]"
        ));

        bottom.setOpaque(false);

        AppButton logoutButton = AppButton.thirdAction(
                "Déconnexion",
                AppColors::danger,
                AppFonts.Weight.SEMIBOLD,
                14f
        );

        logoutButton.setIcon(
                new AppIcon(
                        LOGOUT_ICON,
                        LOGOUT_ICON_WIDTH,
                        LOGOUT_ICON_HEIGHT,
                        AppColors::danger
                )
        );

        // Text on the left, icon on the right.
        configureSpaceBetweenContents(logoutButton);

        // Allow the button to occupy the entire available width.
        Dimension preferred = logoutButton.getPreferredSize();

        logoutButton.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, preferred.height)
        );

        logoutButton.addActionListener(event -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        bottom.add(logoutButton, "growx");

        return bottom;
    }

    private void configureSpaceBetweenContents(AppButton button) {

        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setHorizontalTextPosition(SwingConstants.LEFT);

        button.setVerticalAlignment(SwingConstants.CENTER);
        button.setVerticalTextPosition(SwingConstants.CENTER);

        button.setIconTextGap(0);

        Runnable updateGap = () -> {

            if (button.getWidth() <= 0) {
                return;
            }

            // Available content area inside the button.
            Insets insets = button.getInsets();

            int availableWidth =
                    button.getWidth()
                            - insets.left
                            - insets.right;

            // Measure the text.
            String text = button.getText();

            int textWidth = 0;

            if (text != null && !text.isEmpty()) {
                FontMetrics metrics = button.getFontMetrics(button.getFont());
                textWidth = metrics.stringWidth(text);
            }

            // Measure the icon.
            Icon icon = button.getIcon();

            int iconWidth = icon != null
                    ? icon.getIconWidth()
                    : 0;

            // Remaining width becomes the gap between text and icon.
            int gap = Math.max(
                    0,
                    availableWidth - textWidth - iconWidth
            );

            if (button.getIconTextGap() != gap) {
                button.setIconTextGap(gap);
            }
        };

        // Recalculate the gap whenever the button changes size.
        button.addComponentListener(new ComponentAdapter() {

            @Override
            public void componentResized(ComponentEvent event) {
                SwingUtilities.invokeLater(updateGap);
            }
        });

        // Recalculate if its content changes.
        button.addPropertyChangeListener("font",
                event -> SwingUtilities.invokeLater(updateGap));

        button.addPropertyChangeListener("text",
                event -> SwingUtilities.invokeLater(updateGap));

        button.addPropertyChangeListener("icon",
                event -> SwingUtilities.invokeLater(updateGap));

        SwingUtilities.invokeLater(updateGap);
    }

    // =========================================================
    // PAGE SELECTION
    // =========================================================

    private void selectPage(NavItem item) {

        setActivePage(item.id());

        onPageSelected.accept(item);
    }

    public void setActivePage(String pageId) {

        Objects.requireNonNull(
                pageId,
                "Page ID cannot be null"
        );

        if (!navItems.containsKey(pageId)) {
            throw new IllegalArgumentException(
                    "Unknown navigation page: " + pageId
            );
        }

        activePageId = pageId;

        navItems.forEach((id, button) ->
                button.setActive(id.equals(pageId))
        );
    }

    public String getActivePageId() {
        return activePageId;
    }

    // =========================================================
    // PREFERRED SIZE
    // =========================================================

    @Override
    public Dimension getMinimumSize() {
        Dimension min = super.getMinimumSize();
        min.width = MIN_WIDTH;
        return min;
    }

    @Override
    public Dimension getPreferredSize() {

        Dimension preferred = super.getPreferredSize();

        preferred.width = Math.min(
                MAX_WIDTH,
                Math.max(PREFERRED_WIDTH, preferred.width)
        );

        return preferred;
    }

    @Override
    public Dimension getMaximumSize() {
        Dimension max = super.getMaximumSize();
        max.width = MAX_WIDTH;
        return max;
    }

    private static final class BottomLineBorder extends AbstractBorder {

        private final float thickness;

        private BottomLineBorder(float thickness) {

            if (!Float.isFinite(thickness) || thickness < 0f) {
                throw new IllegalArgumentException(
                        "Border thickness cannot be negative or non-finite."
                );
            }

            this.thickness = thickness;
        }

        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(0, 0, (int) Math.ceil(thickness), 0);
        }

        @Override
        public Insets getBorderInsets(Component component, Insets insets) {

            insets.set(
                    0,
                    0,
                    (int) Math.ceil(thickness),
                    0
            );

            return insets;
        }

        @Override
        public void paintBorder(
                Component component,
                Graphics graphics,
                int x,
                int y,
                int width,
                int height
        ) {

            if (thickness <= 0f || width <= 0 || height <= 0) {
                return;
            }

            Graphics2D g2 = (Graphics2D) graphics.create();

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(AppColors.border());
            g2.setStroke(new BasicStroke(thickness));

            float lineY = y + height - (thickness / 2f);

            g2.draw(new Line2D.Float(
                    x,
                    lineY,
                    x + width,
                    lineY
            ));

            g2.dispose();
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getColor("EPharmacy.lightElement") == null) {
            return;
        }
        setBackground(AppColors.lightElement());
        if (brandRowPanel != null) {
            brandRowPanel.setBackground(AppColors.lightElement());
        }
        if (brandNameLabel != null) {
            brandNameLabel.setForeground(AppColors.mainText());
        }
        if (sectionTitleLabels != null) {
            for (JLabel label : sectionTitleLabels) {
                label.setForeground(AppColors.secondaryText());
            }
        }
        repaint();
    }

    // =========================================================
    // NAVIGATION DATA STRUCTURES
    // =========================================================

    public record NavSection(
            String title,
            List<NavItem> items
    ) {
        public NavSection {
            Objects.requireNonNull(title);
            items = List.copyOf(items);
        }
    }

    public record NavItem(
            String id,
            String label
    ) {
        public NavItem {

            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException(
                        "Navigation ID cannot be empty."
                );
            }

            if (label == null || label.isBlank()) {
                throw new IllegalArgumentException(
                        "Navigation label cannot be empty."
                );
            }
        }
    }
}
