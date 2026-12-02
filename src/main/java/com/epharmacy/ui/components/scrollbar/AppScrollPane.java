package com.epharmacy.ui.components.scrollbar;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class AppScrollPane extends JScrollPane {

    // =========================================================
    // SCROLLBAR CONFIGURATION
    // =========================================================

    private static final int VERTICAL_SCROLL_UNIT_INCREMENT  = 16;
    private static final int HORIZONTAL_SCROLL_UNIT_INCREMENT = 16;


    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    public AppScrollPane(Component view) {

        super(
                view,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED
        );

        setOpaque(false);

        setBorder(new EmptyBorder(0, 0, 0, 0));

        setViewportBorder(new EmptyBorder(0, 0, 0, 0));

        getViewport().setOpaque(true);


        // -----------------------------------------------------
        // Vertical scrollbar
        // -----------------------------------------------------

        getVerticalScrollBar().setOpaque(false);

        getVerticalScrollBar().setUnitIncrement(
                VERTICAL_SCROLL_UNIT_INCREMENT
        );

        getVerticalScrollBar().putClientProperty(
                "FlatLaf.styleClass",
                "eph-overlay-scrollbar"
        );


        // -----------------------------------------------------
        // Horizontal scrollbar
        // -----------------------------------------------------

        getHorizontalScrollBar().setOpaque(false);

        getHorizontalScrollBar().setUnitIncrement(
                HORIZONTAL_SCROLL_UNIT_INCREMENT
        );

        getHorizontalScrollBar().putClientProperty(
                "FlatLaf.styleClass",
                "eph-overlay-scrollbar"
        );
    }


    // =========================================================
    // OVERLAY LAYOUT
    // =========================================================

    @Override
    public void doLayout() {

        // Let Swing calculate the original component positions.
        super.doLayout();

        JScrollBar verticalBar = getVerticalScrollBar();
        JScrollBar horizontalBar = getHorizontalScrollBar();

        JViewport viewport = getViewport();
        JViewport columnHeader = getColumnHeader();

        boolean verticalVisible = verticalBar.isVisible();
        boolean horizontalVisible = horizontalBar.isVisible();


        // -----------------------------------------------------
        // Save the original viewport bounds.
        // Its Y position is already below the table header.
        // -----------------------------------------------------

        Rectangle viewportBounds = viewport.getBounds();

        int verticalWidth = verticalVisible
                ? verticalBar.getWidth()
                : 0;

        int horizontalHeight = horizontalVisible
                ? horizontalBar.getHeight()
                : 0;


        // -----------------------------------------------------
        // Extend the vertical scrollbar down to the bottom.
        // Keep its starting position below the header.
        // -----------------------------------------------------

        if (verticalVisible) {

            Rectangle bounds = verticalBar.getBounds();

            bounds.y = viewportBounds.y;
            bounds.height = viewportBounds.height + horizontalHeight;

            verticalBar.setBounds(bounds);
        }


        // -----------------------------------------------------
        // Extend the horizontal scrollbar underneath
        // the vertical scrollbar.
        // -----------------------------------------------------

        if (horizontalVisible) {

            Rectangle bounds = horizontalBar.getBounds();

            bounds.x = viewportBounds.x;
            bounds.y = viewportBounds.y + viewportBounds.height;
            bounds.width = viewportBounds.width + verticalWidth;

            horizontalBar.setBounds(bounds);
        }


        // -----------------------------------------------------
        // Expand the viewport underneath both scrollbars.
        // -----------------------------------------------------

        viewport.setBounds(
                viewportBounds.x,
                viewportBounds.y,
                viewportBounds.width + verticalWidth,
                viewportBounds.height + horizontalHeight
        );

        viewport.doLayout();


        // -----------------------------------------------------
        // Expand the header viewport horizontally as well.
        // -----------------------------------------------------

        if (columnHeader != null && columnHeader.isVisible()) {

            Rectangle headerBounds = columnHeader.getBounds();

            headerBounds.width = viewportBounds.width + verticalWidth;

            columnHeader.setBounds(headerBounds);
            columnHeader.doLayout();
        }


        // -----------------------------------------------------
        // Keep scrollbars above the table content.
        // -----------------------------------------------------

        if (horizontalVisible) {
            setComponentZOrder(horizontalBar, 0);
        }

        if (verticalVisible) {
            setComponentZOrder(verticalBar, 0);
        }
    }


    // Overlapping children must be painted correctly.
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }
}