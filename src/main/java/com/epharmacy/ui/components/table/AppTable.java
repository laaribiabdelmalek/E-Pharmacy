package com.epharmacy.ui.components.table;

import com.epharmacy.ui.components.scrollbar.AppScrollPane;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import javax.swing.plaf.LayerUI;
import java.awt.geom.Line2D;
import java.util.Objects;

public final class AppTable extends JPanel {

    // =========================================================
    // TABLE DIMENSIONS
    // =========================================================

    private static final int OUTER_ARC = 16;
    private static final float OUTER_BORDER_THICKNESS = 1.25f;
    private static final float SELECTED_ROW_BORDER_THICKNESS = 1.25f;


    // =========================================================
    // TABLE TYPOGRAPHY
    // =========================================================

    // Header
    private static final float HEADER_FONT_SIZE = 13f;
    private static final AppFonts.Weight HEADER_FONT_WEIGHT =
            AppFonts.Weight.MEDIUM;

    // Body
    private static final float BODY_FONT_SIZE = 13f;
    private static final AppFonts.Weight BODY_FONT_WEIGHT =
            AppFonts.Weight.REGULAR;

    // =========================================================
    // TABLE HEADER
    // =========================================================

    private static final int HEADER_HEIGHT = 36;

    private static final int HEADER_PADDING_TOP = 5;
    private static final int HEADER_PADDING_RIGHT = 10;
    private static final int HEADER_PADDING_BOTTOM = 5;
    private static final int HEADER_PADDING_LEFT = 10;


    // =========================================================
    // TABLE BODY
    // =========================================================

    private static final int BODY_ROW_HEIGHT = 38;
    private static final int COLUMN_MIN_WIDTH = 75;
    private static final int COLUMN_PREFERRED_WIDTH = 130;

    private static final int BODY_CELL_PADDING_TOP = 4;
    private static final int BODY_CELL_PADDING_RIGHT = 10;
    private static final int BODY_CELL_PADDING_BOTTOM = 4;
    private static final int BODY_CELL_PADDING_LEFT = 10;

    private static final float BODY_ROW_BORDER_THICKNESS = 1.25f;


    // =========================================================
    // APPLICATION COMPONENTS
    // =========================================================

    private final JTable table;

    private final JTableHeader tableHeader;

    private final JScrollPane scrollPane;

    private AWTEventListener outsideClickListener;


    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    public AppTable(TableModel model) {

        super(new MigLayout(
                "insets 0, fill, gap 0",
                "[grow, fill, 0::]",
                "[grow, fill]"
        ));

        Objects.requireNonNull(model, "Table model cannot be null");

        setOpaque(false);


        // -----------------------------------------------------
        // Table body
        // -----------------------------------------------------

        table = new EqualWidthTable(model);

        table.putClientProperty(
                "FlatLaf.styleClass",
                "eph-table"
        );

        table.setAutoResizeMode(
                JTable.AUTO_RESIZE_ALL_COLUMNS
        );

        table.setRowHeight(BODY_ROW_HEIGHT);

        table.setFillsViewportHeight(true);
        table.setOpaque(true);

        table.setBackground(
                UIManager.getColor("Table.background")
        );

        table.setForeground(
                UIManager.getColor("Table.foreground")
        );

        table.setBorder(new EmptyBorder(0, 0, 0, 0));

        table.setIntercellSpacing(
                new Dimension(0, 0)
        );

        table.setShowGrid(false);

        table.setRowSelectionAllowed(true);
        table.setColumnSelectionAllowed(false);


        // -----------------------------------------------------
        // Body cell renderers
        // -----------------------------------------------------

        for (int i = 0; i < table.getColumnCount(); i++) {

            Class<?> columnClass = table.getColumnClass(i);

            TableCellRenderer defaultRenderer =
                    table.getDefaultRenderer(columnClass);

            table.getColumnModel()
                    .getColumn(i)
                    .setCellRenderer(
                            new BodyCellRenderer(defaultRenderer)
                    );
        }


        // -----------------------------------------------------
        // Table header
        // -----------------------------------------------------

        tableHeader = table.getTableHeader();

        tableHeader.putClientProperty(
                "FlatLaf.styleClass",
                "eph-table-header"
        );

        tableHeader.setReorderingAllowed(false);
        tableHeader.setResizingAllowed(true);
        tableHeader.setOpaque(true);

        TableCellRenderer defaultHeaderRenderer =
                tableHeader.getDefaultRenderer();

        tableHeader.setDefaultRenderer(
                new HeaderCellRenderer(defaultHeaderRenderer)
        );


        // -----------------------------------------------------
        // Body scroll pane
        // -----------------------------------------------------

        scrollPane = new AppScrollPane(table);

        scrollPane.setBorder(
                new EmptyBorder(0, 0, 0, 0)
        );

        scrollPane.setViewportBorder(
                new EmptyBorder(0, 0, 0, 0)
        );

        scrollPane.setOpaque(false);

        scrollPane.getViewport().setOpaque(true);

        scrollPane.getViewport().setBackground(
                UIManager.getColor("Table.background")
        );


        // -----------------------------------------------------
// Scrollable header
// -----------------------------------------------------

        scrollPane.setColumnHeaderView(tableHeader);


        // -----------------------------------------------------
// Table content
// -----------------------------------------------------

        JPanel tableContent = new JPanel(
                new BorderLayout(0, 0)
        );

        tableContent.setOpaque(false);

// Reserve space for the outer border.
        int borderInset = Math.round(OUTER_BORDER_THICKNESS);

        tableContent.setBorder(
                new EmptyBorder(
                        borderInset,
                        borderInset,
                        borderInset,
                        borderInset
                )
        );

        tableContent.add(
                scrollPane,
                BorderLayout.CENTER
        );


// -----------------------------------------------------
// Rounded clipping layer
// -----------------------------------------------------

        JLayer<JPanel> roundedContainer =
                new JLayer<>(tableContent, new RoundedTableLayerUI());

        roundedContainer.setOpaque(false);

// -----------------------------------------------------
// Main layout
// -----------------------------------------------------

        add(roundedContainer, "grow");
    }


    // =========================================================
// CLEAR SELECTION WHEN CLICKING OUTSIDE THE TABLE
// =========================================================

    @Override
    public void addNotify() {

        super.addNotify();

        if (outsideClickListener != null) {
            return;
        }

        outsideClickListener = event -> {

            if (!(event instanceof MouseEvent mouseEvent)
                    || mouseEvent.getID() != MouseEvent.MOUSE_PRESSED) {
                return;
            }

            Object source = mouseEvent.getSource();

            if (!(source instanceof Component clickedComponent)) {
                return;
            }

            // Keep selection when clicking the table or its children.
            boolean clickedInsideTable =
                    clickedComponent == table
                            || SwingUtilities.isDescendingFrom(
                            clickedComponent,
                            table
                    );

            if (!clickedInsideTable) {
                table.clearSelection();
            }
        };

        Toolkit.getDefaultToolkit().addAWTEventListener(
                outsideClickListener,
                AWTEvent.MOUSE_EVENT_MASK
        );
    }


    @Override
    public void removeNotify() {

        if (outsideClickListener != null) {

            Toolkit.getDefaultToolkit().removeAWTEventListener(
                    outsideClickListener
            );

            outsideClickListener = null;
        }

        super.removeNotify();
    }

    // =========================================================
    // PUBLIC API
    // =========================================================

    public JTable getTable() {
        return table;
    }

    public JTableHeader getTableHeader() {
        return tableHeader;
    }

    public JScrollPane getScrollPane() {
        return scrollPane;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (table == null || scrollPane == null || UIManager.getColor("Table.background") == null) {
            return;
        }
        Color bg = UIManager.getColor("Table.background");
        Color fg = UIManager.getColor("Table.foreground");
        table.setBackground(bg);
        if (fg != null) {
            table.setForeground(fg);
        }
        scrollPane.getViewport().setBackground(bg);
        if (tableHeader != null) {
            tableHeader.repaint();
        }
        repaint();
    }


    // =========================================================
// EQUAL WIDTH COLUMNS + RESPONSIVE HORIZONTAL SCROLLING
// =========================================================

    private static final class EqualWidthTable extends JTable {

        private EqualWidthTable(TableModel model) {

            super(model);

            // Set sensible minimum and preferred widths so columns scale proportionally.
            for (int i = 0; i < getColumnModel().getColumnCount(); i++) {

                getColumnModel()
                        .getColumn(i)
                        .setMinWidth(COLUMN_MIN_WIDTH);

                getColumnModel()
                        .getColumn(i)
                        .setPreferredWidth(COLUMN_PREFERRED_WIDTH);
            }
        }


        // Calculate the total minimum width of all columns.
        private int getMinimumColumnsWidth() {

            int totalWidth = 0;

            for (int i = 0; i < getColumnModel().getColumnCount(); i++) {

                totalWidth += getColumnModel()
                        .getColumn(i)
                        .getMinWidth();
            }

            return totalWidth;
        }


        // Fill the viewport width whenever columns can fit within their minimum widths.
        // Otherwise allow smooth horizontal scrolling without clipping cell text.
        @Override
        public boolean getScrollableTracksViewportWidth() {

            if (getParent() instanceof JViewport viewport) {

                return getMinimumColumnsWidth()
                        <= viewport.getExtentSize().width;
            }

            return true;
        }


        // Keep the header width synchronized with the actual columns.
        @Override
        protected JTableHeader createDefaultTableHeader() {

            return new JTableHeader(getColumnModel()) {

                @Override
                public Dimension getPreferredSize() {

                    return new Dimension(
                            getColumnModel().getTotalColumnWidth(),
                            HEADER_HEIGHT
                    );
                }
            };
        }


        // Select the appropriate resizing mode.
        @Override
        public void doLayout() {

            int availableWidth = getWidth();

            if (getParent() instanceof JViewport viewport) {
                availableWidth = viewport.getExtentSize().width;
            }

            int minWidth = getMinimumColumnsWidth();

            boolean needsHorizontalScrolling =
                    availableWidth > 0 && minWidth > availableWidth;

            int resizeMode = needsHorizontalScrolling
                    ? JTable.AUTO_RESIZE_OFF
                    : JTable.AUTO_RESIZE_ALL_COLUMNS;

            if (getAutoResizeMode() != resizeMode) {
                setAutoResizeMode(resizeMode);
            }


            // When scrolling is necessary, keep columns at least at preferred width.
            if (needsHorizontalScrolling) {

                for (int i = 0; i < getColumnModel().getColumnCount(); i++) {
                    var col = getColumnModel().getColumn(i);
                    col.setWidth(Math.max(col.getMinWidth(), col.getPreferredWidth()));
                }
            }

            super.doLayout();
        }
    }

// =========================================================
// ROUNDED TABLE LAYER UI
// =========================================================

    private static final class RoundedTableLayerUI
            extends LayerUI<JPanel> {

        @Override
        public void paint(
                Graphics graphics,
                JComponent component
        ) {

            int width = component.getWidth();
            int height = component.getHeight();

            if (width <= 0 || height <= 0) {
                return;
            }


            // -----------------------------------------------------
            // Paint content inside the rounded clipping area
            // -----------------------------------------------------

            Graphics2D contentGraphics =
                    (Graphics2D) graphics.create();

            try {

                float inset = Math.round(OUTER_BORDER_THICKNESS);

                float innerArc = Math.max(
                        0f,
                        OUTER_ARC - (2f * inset)
                );

                Shape innerShape = new RoundRectangle2D.Float(
                        inset,
                        inset,
                        width - (2f * inset),
                        height - (2f * inset),
                        innerArc,
                        innerArc
                );

                contentGraphics.clip(innerShape);

                // Paint the complete component hierarchy.
                // Child repaints pass through this JLayer.
                super.paint(contentGraphics, component);

            } finally {
                contentGraphics.dispose();
            }


            // -----------------------------------------------------
            // Paint outer border LAST
            // -----------------------------------------------------

            if (OUTER_BORDER_THICKNESS <= 0f) {
                return;
            }

            Graphics2D borderGraphics =
                    (Graphics2D) graphics.create();

            try {

                borderGraphics.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                borderGraphics.setColor(AppColors.border());

                borderGraphics.setStroke(
                        new BasicStroke(OUTER_BORDER_THICKNESS)
                );

                float offset = OUTER_BORDER_THICKNESS / 2f;

                borderGraphics.draw(
                        new RoundRectangle2D.Float(
                                offset,
                                offset,
                                width - OUTER_BORDER_THICKNESS,
                                height - OUTER_BORDER_THICKNESS,
                                OUTER_ARC,
                                OUTER_ARC
                        )
                );

            } finally {
                borderGraphics.dispose();
            }
        }
    }


// =========================================================
// BODY ROW BOTTOM BORDER
// =========================================================

    private static final class BottomRowBorder extends AbstractBorder {

        private final Color color;

        private final float thickness;

        private BottomRowBorder(Color color, float thickness) {

            this.color = Objects.requireNonNull(color);

            if (!Float.isFinite(thickness) || thickness < 0f) {
                throw new IllegalArgumentException(
                        "Border thickness cannot be negative or non-finite."
                );
            }

            this.thickness = thickness;
        }


        private int getInset() {
            return (int) Math.ceil(thickness);
        }


        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(0, 0, 0, 0);
        }


        @Override
        public Insets getBorderInsets(
                Component component,
                Insets insets
        ) {
            insets.set(0, 0, 0, 0);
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

            try {

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setColor(color);

                g2.setStroke(
                        new BasicStroke(thickness)
                );

                float lineY = y + height - (thickness / 2f);

                g2.draw(
                        new Line2D.Float(
                                x,
                                lineY,
                                x + width,
                                lineY
                        )
                );

            } finally {
                g2.dispose();
            }
        }


        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }

    // =========================================================
// SELECTED ROW BORDER
// =========================================================

    private static final class SelectedRowBorder extends AbstractBorder {

        private final boolean top;
        private final boolean bottom;
        private final boolean left;
        private final boolean right;

        private final Color color;
        private final float thickness;


        private SelectedRowBorder(
                boolean top,
                boolean bottom,
                boolean left,
                boolean right,
                Color color,
                float thickness
        ) {

            this.top = top;
            this.bottom = bottom;
            this.left = left;
            this.right = right;

            this.color = Objects.requireNonNull(color);

            if (!Float.isFinite(thickness) || thickness < 0f) {
                throw new IllegalArgumentException(
                        "Border thickness cannot be negative or non-finite."
                );
            }

            this.thickness = thickness;
        }


        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(0, 0, 0, 0);
        }


        @Override
        public Insets getBorderInsets(
                Component component,
                Insets insets
        ) {
            insets.set(0, 0, 0, 0);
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

            try {

                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                g2.setColor(color);

                g2.setStroke(
                        new BasicStroke(thickness)
                );

                float offset = thickness / 2f;


                // Top edge
                if (top) {

                    g2.draw(
                            new Line2D.Float(
                                    x,
                                    y + offset,
                                    x + width,
                                    y + offset
                            )
                    );
                }


                // Bottom edge
                if (bottom) {

                    g2.draw(
                            new Line2D.Float(
                                    x,
                                    y + height - offset,
                                    x + width,
                                    y + height - offset
                            )
                    );
                }


                // Left edge
                if (left) {

                    g2.draw(
                            new Line2D.Float(
                                    x + offset,
                                    y,
                                    x + offset,
                                    y + height
                            )
                    );
                }


                // Right edge
                if (right) {

                    g2.draw(
                            new Line2D.Float(
                                    x + width - offset,
                                    y,
                                    x + width - offset,
                                    y + height
                            )
                    );
                }

            } finally {
                g2.dispose();
            }
        }


        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }

    // =========================================================
// BODY CELL RENDERER
// =========================================================

    private static final class BodyCellRenderer
            implements TableCellRenderer {

        private final TableCellRenderer delegate;

        private BodyCellRenderer(TableCellRenderer delegate) {
            this.delegate = delegate;
        }


        @Override
        public Component getTableCellRendererComponent(
                JTable table,
                Object value,
                boolean isSelected,
                boolean hasFocus,
                int row,
                int column
        ) {

            Component component =
                    delegate.getTableCellRendererComponent(
                            table,
                            value,
                            isSelected,
                            hasFocus,
                            row,
                            column
                    );


            // -----------------------------------------------------
            // Alternating backgrounds
            // -----------------------------------------------------

            boolean alternateRow = row % 2 != 0;

            Color background = alternateRow
                    ? UIManager.getColor("Table.alternateRowColor")
                    : UIManager.getColor("Table.background");

            if (background == null) {
                background = table.getBackground();
            }


            // -----------------------------------------------------
            // Selection state
            // -----------------------------------------------------

            boolean selected =
                    table.isRowSelected(row) || isSelected;


            // -----------------------------------------------------
            // Apply appearance
            // -----------------------------------------------------

            if (component instanceof JComponent jc) {

                jc.setOpaque(true);
                jc.setBackground(background);

                Color foreground = UIManager.getColor("Table.foreground");

                jc.setForeground(
                        foreground != null
                                ? foreground
                                : table.getForeground()
                );

                jc.setFont(
                        AppFonts.get(BODY_FONT_WEIGHT, BODY_FONT_SIZE)
                );

                // -------------------------------------------------
                // Cell padding
                // -------------------------------------------------

                EmptyBorder padding = new EmptyBorder(
                        BODY_CELL_PADDING_TOP,
                        BODY_CELL_PADDING_LEFT,
                        BODY_CELL_PADDING_BOTTOM,
                        BODY_CELL_PADDING_RIGHT
                );


                // -------------------------------------------------
                // Selected row outline
                // -------------------------------------------------

                if (selected) {

                    boolean topEdge =
                            row == 0 || !table.isRowSelected(row - 1);

                    boolean bottomEdge =
                            row == table.getRowCount() - 1
                                    || !table.isRowSelected(row + 1);

                    jc.setBorder(
                            new CompoundBorder(
                                    new SelectedRowBorder(
                                            topEdge,
                                            bottomEdge,
                                            column == 0,
                                            column == table.getColumnCount() - 1,
                                            AppColors.mainColor(),
                                            SELECTED_ROW_BORDER_THICKNESS
                                    ),
                                    padding
                            )
                    );

                } else {

                    // -------------------------------------------------
                    // Normal row separator
                    // -------------------------------------------------

                    boolean nextRowSelected =
                            row < table.getRowCount() - 1
                                    && table.isRowSelected(row + 1);

                    if (row < table.getRowCount() - 1 && !nextRowSelected) {

                        jc.setBorder(
                                new CompoundBorder(
                                        new BottomRowBorder(
                                                AppColors.border(),
                                                BODY_ROW_BORDER_THICKNESS
                                        ),
                                        padding
                                )
                        );

                    } else {

                        jc.setBorder(padding);
                    }
                }
            }


            if (component instanceof JLabel label) {
                label.setHorizontalAlignment(SwingConstants.LEFT);
            }

            return component;
        }
    }

    // =========================================================
    // HEADER CELL RENDERER
    // =========================================================

    private static final class HeaderCellRenderer
            implements TableCellRenderer {

        private final TableCellRenderer delegate;

        private HeaderCellRenderer(TableCellRenderer delegate) {
            this.delegate = delegate;
        }


        @Override
        public Component getTableCellRendererComponent(
                JTable table,
                Object value,
                boolean isSelected,
                boolean hasFocus,
                int row,
                int column
        ) {

            Component component =
                    delegate.getTableCellRendererComponent(
                            table,
                            value,
                            isSelected,
                            hasFocus,
                            row,
                            column
                    );

            if (component instanceof JComponent jc) {

                jc.setOpaque(true);

                jc.setBackground(AppColors.border());
                jc.setForeground(AppColors.secondaryText());
                jc.setFont(
                        AppFonts.get(HEADER_FONT_WEIGHT, HEADER_FONT_SIZE)
                );

                jc.setBorder(
                        new EmptyBorder(
                                HEADER_PADDING_TOP,
                                HEADER_PADDING_LEFT,
                                HEADER_PADDING_BOTTOM,
                                HEADER_PADDING_RIGHT
                        )
                );
            }

            if (component instanceof JLabel label) {
                label.setHorizontalAlignment(SwingConstants.LEFT);
            }

            return component;
        }
    }
}
