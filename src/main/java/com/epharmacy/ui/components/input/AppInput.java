package com.epharmacy.ui.components.input;

import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.Objects;
import java.util.function.Predicate;

public final class AppInput<T extends JComponent> extends JPanel {

    // =========================================================
    // INPUT STATES
    // =========================================================

    public enum State {
        EMPTY,
        FILLED,
        FOCUSED_EMPTY,
        FOCUSED_FILLED,
        DISABLED
    }


    // =========================================================
    // DIMENSIONS
    // =========================================================

    public static final int DEFAULT_RADIUS = 12;

    private static final int MIN_WIDTH = 110;
    private static final int PREF_WIDTH = 200;
    private static final int INPUT_HEIGHT = 34;
    private static final int INPUT_MAX_HEIGHT = 36;
    private static final int TEXTAREA_MIN_HEIGHT = 76;

    private static final int LABEL_INPUT_GAP = 4;

    private static final int LABEL_FONT_SIZE = 12;
    private static final int INPUT_FONT_SIZE = 13;


    // =========================================================
    // COMPONENTS
    // =========================================================

    private final JLabel labelComponent;

    private final T inputComponent;

    private final JComponent inputView;

    private int radius = DEFAULT_RADIUS;

    private State lastState;


    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    private AppInput(
            String label,
            T inputComponent,
            JComponent inputView
    ) {

        super(new MigLayout(
                "insets 0, fillx, wrap 1, gapy " + LABEL_INPUT_GAP + "px",
                "[grow, fill, " + MIN_WIDTH + "::]"
        ));

        this.inputComponent = Objects.requireNonNull(inputComponent);
        this.inputView = Objects.requireNonNull(inputView);

        setOpaque(false);

        boolean hasLabel = label != null && !label.isBlank();
        boolean isTextArea = inputComponent instanceof JTextArea;

        // -----------------------------------------------------
        // Label (optional for compact toolbar dropdowns)
        // -----------------------------------------------------

        labelComponent = new JLabel(label == null ? "" : label);

        labelComponent.putClientProperty(
                "FlatLaf.styleClass",
                "eph-input-label"
        );

        labelComponent.setFont(AppFonts.get(
                AppFonts.Weight.MEDIUM,
                LABEL_FONT_SIZE
        ));

        // -----------------------------------------------------
        // Layout
        // -----------------------------------------------------

        if (hasLabel) {
            add(labelComponent, "growx");
        }
        if (isTextArea) {
            add(inputView, "growx, h " + TEXTAREA_MIN_HEIGHT + "::");
            int wrapperMinH = hasLabel ? 96 : TEXTAREA_MIN_HEIGHT;
            setMinimumSize(new Dimension(MIN_WIDTH, wrapperMinH));
            setPreferredSize(new Dimension(PREF_WIDTH, hasLabel ? 108 : 88));
        } else {
            add(inputView, "growx, h " + INPUT_HEIGHT + "!");
            int wrapperH = hasLabel ? 54 : INPUT_HEIGHT;
            int wrapperMaxH = hasLabel ? 58 : INPUT_MAX_HEIGHT;
            setMinimumSize(new Dimension(MIN_WIDTH, wrapperH));
            setPreferredSize(new Dimension(PREF_WIDTH, wrapperH));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, wrapperMaxH));
        }

        attachStateListeners();

        lastState = resolveState();
    }


    // =========================================================
    // TEXT FIELD
    // =========================================================

    public static AppInput<JTextField> textField(
            String label,
            String placeholder
    ) {

        return textField(label, placeholder, DEFAULT_RADIUS);
    }


    public static AppInput<JTextField> textField(
            String label,
            String placeholder,
            int radius
    ) {

        JTextField field = new JTextField();

        field.setFont(inputFont());
        field.setMargin(new Insets(4, 10, 4, 10));
        field.setMinimumSize(new Dimension(MIN_WIDTH, INPUT_HEIGHT));
        field.setPreferredSize(new Dimension(PREF_WIDTH, INPUT_HEIGHT));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, INPUT_MAX_HEIGHT));

        field.putClientProperty(
                "FlatLaf.styleClass",
                "eph-input"
        );

        field.putClientProperty(
                "JTextField.placeholderText",
                placeholder == null ? "" : placeholder
        );

        AppInput<JTextField> appInput = new AppInput<>(
                label,
                field,
                field
        );

        appInput.setRadius(radius);

        return appInput;
    }


    // =========================================================
    // DROPDOWN
    // =========================================================

    public static AppInput<JComboBox<String>> dropdown(
            String label,
            String placeholder,
            String... options
    ) {

        return dropdown(label, placeholder, DEFAULT_RADIUS, options);
    }


    public static AppInput<JComboBox<String>> dropdown(
            String label,
            String placeholder,
            int radius,
            String... options
    ) {

        String[] safeOptions = options == null
                ? new String[0]
                : options;

        JComboBox<String> comboBox = new JComboBox<>(safeOptions);
        comboBox.setUI(new AppComboBoxUI());

        comboBox.putClientProperty(
                "FlatLaf.styleClass",
                "eph-input"
        );

        comboBox.setFont(inputFont());

        comboBox.setRenderer(
                new PlaceholderRenderer(placeholder)
        );

        comboBox.setSelectedIndex(-1);

//        comboBox.putClientProperty(
//                "JTextField.placeholderText",
//                placeholder == null ? "" : placeholder
//        );

        // Enforce crisp single-line height without forcing wide preferred widths.
        comboBox.setMinimumSize(new Dimension(MIN_WIDTH, INPUT_HEIGHT));
        comboBox.setPreferredSize(new Dimension(PREF_WIDTH, INPUT_HEIGHT));
        comboBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, INPUT_MAX_HEIGHT));

        AppInput<JComboBox<String>> appInput = new AppInput<>(
                label,
                comboBox,
                comboBox
        );

        appInput.setRadius(radius);

        return appInput;
    }


    // =========================================================
    // TEXT AREA
    // =========================================================

    public static AppInput<JTextArea> textArea(
            String label,
            String placeholder
    ) {

        return textArea(label, placeholder, 4, DEFAULT_RADIUS);
    }


    public static AppInput<JTextArea> textArea(
            String label,
            String placeholder,
            int rows
    ) {

        return textArea(label, placeholder, rows, DEFAULT_RADIUS);
    }


    public static AppInput<JTextArea> textArea(
            String label,
            String placeholder,
            int rows,
            int radius
    ) {

        PlaceholderTextArea area = new PlaceholderTextArea(placeholder);

        area.setRows(Math.max(2, rows));

        area.setLineWrap(true);
        area.setWrapStyleWord(true);

        area.setFont(inputFont());
        area.setMargin(new Insets(6, 12, 6, 12));
        area.setOpaque(false);

        area.putClientProperty(
                "FlatLaf.styleClass",
                "eph-input"
        );

        // -----------------------------------------------------
        // Scroll pane
        // -----------------------------------------------------

        JScrollPane scrollPane = new JScrollPane(
                area,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.putClientProperty(
                "FlatLaf.styleClass",
                "eph-input"
        );

        scrollPane.putClientProperty(
                "JComponent.focusOwner",
                (Predicate<JComponent>) component -> area.isFocusOwner()
        );

        scrollPane.setOpaque(true);

        scrollPane.getViewport().setOpaque(true);
        scrollPane.getViewport().setBackground(
                themeColor("EPharmacy.lightElement")
        );

        scrollPane.setBackground(
                themeColor("EPharmacy.lightElement")
        );

        scrollPane.setMinimumSize(new Dimension(MIN_WIDTH, TEXTAREA_MIN_HEIGHT));
        scrollPane.setPreferredSize(new Dimension(
                PREF_WIDTH,
                Math.max(TEXTAREA_MIN_HEIGHT, area.getPreferredSize().height)
        ));

        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        AppInput<JTextArea> appInput = new AppInput<>(
                label,
                area,
                scrollPane
        );

        appInput.setRadius(radius);

        return appInput;
    }


    // =========================================================
    // COMMON FONT
    // =========================================================

    private static Font inputFont() {

        return AppFonts.get(
                AppFonts.Weight.REGULAR,
                INPUT_FONT_SIZE
        );
    }


    // =========================================================
    // THEME COLORS
    // =========================================================

    private static Color themeColor(String key) {

        Color color = UIManager.getColor(key);

        if (color == null) {
            throw new IllegalStateException(
                    "Missing theme color: " + key
            );
        }

        return color;
    }


    // =========================================================
    // STATE MANAGEMENT
    // =========================================================

    public State getState() {

        return resolveState();
    }


    private State resolveState() {

        if (!isEnabled() || !inputComponent.isEnabled()) {
            return State.DISABLED;
        }

        boolean focused = inputComponent.isFocusOwner();
        boolean filled = hasValue();

        if (focused) {
            return filled
                    ? State.FOCUSED_FILLED
                    : State.FOCUSED_EMPTY;
        }

        return filled
                ? State.FILLED
                : State.EMPTY;
    }


    private boolean hasValue() {

        if (inputComponent instanceof JTextComponent textComponent) {
            return !textComponent.getText().isBlank();
        }

        if (inputComponent instanceof JComboBox<?> comboBox) {

            Object selectedItem = comboBox.getSelectedItem();

            return selectedItem != null
                    && !selectedItem.toString().isBlank();
        }

        return false;
    }


    private void attachStateListeners() {

        inputComponent.addFocusListener(new FocusAdapter() {

            @Override
            public void focusGained(FocusEvent event) {
                refreshState();
            }

            @Override
            public void focusLost(FocusEvent event) {
                refreshState();
            }
        });

        if (inputComponent instanceof JTextComponent textComponent) {

            textComponent.getDocument().addDocumentListener(
                    new DocumentListener() {

                        @Override
                        public void insertUpdate(DocumentEvent event) {
                            refreshState();
                        }

                        @Override
                        public void removeUpdate(DocumentEvent event) {
                            refreshState();
                        }

                        @Override
                        public void changedUpdate(DocumentEvent event) {
                            refreshState();
                        }
                    }
            );

        } else if (inputComponent instanceof JComboBox<?> comboBox) {

            comboBox.addActionListener(event -> refreshState());
        }
    }


    private void refreshState() {

        State nextState = resolveState();

        if (lastState != null && lastState != nextState) {
            firePropertyChange("state", lastState, nextState);
        }

        lastState = nextState;

        repaint();
        inputView.repaint();
    }


    // =========================================================
    // PUBLIC API
    // =========================================================

    public T getInput() {

        return inputComponent;
    }


    public JLabel getLabel() {

        return labelComponent;
    }


    public int getRadius() {

        return radius;
    }


    public void setRadius(int radius) {

        if (radius < 0) {
            throw new IllegalArgumentException(
                    "Radius cannot be negative"
            );
        }

        this.radius = radius;

        inputView.putClientProperty(
                "FlatLaf.style",
                radius == DEFAULT_RADIUS
                        ? null
                        : "arc: " + radius
        );

        revalidate();
        repaint();
    }


    @Override
    public void setEnabled(boolean enabled) {

        super.setEnabled(enabled);

        if (inputComponent == null || inputView == null) {
            return;
        }

        inputComponent.setEnabled(enabled);

        // Get the colors from the existing theme.
        // No colors are hardcoded here.
        Color background = themeColor(
                enabled
                        ? "EPharmacy.lightElement"
                        : "EPharmacy.mainBg"
        );

        inputComponent.setBackground(background);

        if (inputView != inputComponent) {

            inputView.setEnabled(enabled);
            inputView.setBackground(background);

            if (inputView instanceof JScrollPane scrollPane) {
                scrollPane.getViewport().setBackground(background);
            }
        }

        refreshState();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (inputComponent == null || inputView == null || UIManager.getColor("EPharmacy.lightElement") == null) {
            return;
        }
        boolean enabled = isEnabled() && inputComponent.isEnabled();
        Color background = themeColor(enabled ? "EPharmacy.lightElement" : "EPharmacy.mainBg");
        if (!enabled || inputView != inputComponent) {
            inputComponent.setBackground(background);
        }
        if (inputView != inputComponent) {
            inputView.setBackground(background);
            if (inputView instanceof JScrollPane scrollPane) {
                scrollPane.getViewport().setBackground(background);
            }
        }
        if (inputComponent instanceof JComboBox<?> comboBox) {
            comboBox.setUI(new AppComboBoxUI());
        }
        repaint();
    }


    // =========================================================
    // DROPDOWN PLACEHOLDER AND OPTION RENDERER
    // =========================================================

    private static final class PlaceholderRenderer
            extends DefaultListCellRenderer {

        private final String placeholder;

        private PlaceholderRenderer(String placeholder) {
            this.placeholder = placeholder == null ? "" : placeholder;
        }

        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus
        ) {

            JLabel label = (JLabel) super.getListCellRendererComponent(
                    list,
                    value,
                    index,
                    isSelected,
                    cellHasFocus
            );

            label.setFont(inputFont());

            if (index == -1) {

                // Closed ComboBox
                label.setBorder(BorderFactory.createEmptyBorder());

                if (value == null) {

                    // Placeholder
                    label.setText(placeholder);

                    label.setForeground(
                            themeColor("EPharmacy.secondaryText")
                    );

                } else {

                    // Actual selected value
                    label.setForeground(
                            themeColor("EPharmacy.mainText")
                    );
                }

            } else {

                // Opened dropdown options
                label.setBorder(
                        BorderFactory.createEmptyBorder(5, 10, 5, 10)
                );

                if (isSelected) {
                    label.setBackground(themeColor("ComboBox.selectionBackground"));
                    label.setForeground(themeColor("ComboBox.selectionForeground"));
                } else {
                    label.setBackground(themeColor("EPharmacy.lightElement"));
                    label.setForeground(themeColor("EPharmacy.mainText"));
                }
            }

            return label;
        }
    }


    // =========================================================
// TEXT AREA PLACEHOLDER
// =========================================================

    private static final class PlaceholderTextArea extends JTextArea {

        private final String placeholder;

        private PlaceholderTextArea(String placeholder) {
            this.placeholder = placeholder == null ? "" : placeholder;
        }

        @Override
        protected void paintComponent(Graphics graphics) {

            super.paintComponent(graphics);

            // Only display the placeholder when the textarea is empty.
            if (!getText().isEmpty() || placeholder.isBlank()) {
                return;
            }

            Graphics2D g2 = (Graphics2D) graphics.create();

            try {

                // Match the actual textarea typography.
                g2.setFont(getFont());

                // Use the application's secondary text color.
                g2.setColor(themeColor("EPharmacy.secondaryText"));

                // Get the actual position of the first text character.
                java.awt.geom.Rectangle2D textPosition = modelToView2D(0);

                if (textPosition == null) {
                    return;
                }

                FontMetrics metrics = g2.getFontMetrics();

                float x = (float) textPosition.getX();

                float y = (float) textPosition.getY()
                        + metrics.getAscent();

                g2.drawString(placeholder, x, y);

            } catch (javax.swing.text.BadLocationException exception) {

                // Do not interrupt painting if the document position
                // cannot be calculated.

            } finally {
                g2.dispose();
            }
        }
    }
}
