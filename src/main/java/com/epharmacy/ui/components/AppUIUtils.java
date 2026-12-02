package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColorUtils;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.input.AppComboBoxUI;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.AppPage;
import com.formdev.flatlaf.FlatClientProperties;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Utilitaires d'intégration pour les composants du Design System (AppPage, AppTable,
 * AppInput, AppComboBoxUI, AppButton, AppBadge).
 *
 * @author E-PHARMACIE
 */
public final class AppUIUtils {

    private static final int CARD_ARC = 16;
    private static final float BORDER_THICKNESS = 1.25f;

    private AppUIUtils() {
    }

    /**
     * Crée un modèle de tableau non éditable avec les colonnes spécifiées.
     */
    public static DefaultTableModel createReadOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /**
     * Remplace toutes les lignes d'un {@link AppTable}.
     */
    public static void setTableData(AppTable appTable, Object[][] data) {
        DefaultTableModel model = (DefaultTableModel) appTable.getTable().getModel();
        model.setRowCount(0);
        if (data != null) {
            for (Object[] row : data) {
                model.addRow(row);
            }
        }
    }

    /**
     * Configure des largeurs minimales et préférées proportionnelles sur les colonnes d'un {@link AppTable}.
     */
    public static void setColumnWidths(AppTable appTable, int... preferredWidths) {
        var columnModel = appTable.getTable().getColumnModel();
        for (int i = 0; i < preferredWidths.length && i < columnModel.getColumnCount(); i++) {
            int pref = Math.max(48, preferredWidths[i]);
            int min = Math.min(pref, Math.max(48, (int) Math.round(pref * 0.70)));
            var col = columnModel.getColumn(i);
            col.setMinWidth(min);
            col.setPreferredWidth(pref);
        }
    }

    /**
     * Crée une barre d'outils responsive dont les boutons passent automatiquement à la ligne
     * lorsque la largeur disponible diminue (zéro troncature horizontale).
     */
    public static JPanel createWrappingToolbar(Component... components) {
        JPanel toolbar = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 2));
        toolbar.setOpaque(false);
        if (components != null) {
            for (Component c : components) {
                if (c != null) {
                    toolbar.add(c);
                }
            }
        }
        return toolbar;
    }

    /**
     * Retourne l'identifiant (colonne 0) de la ligne sélectionnée dans un {@link AppTable},
     * ou -1 si aucune ligne n'est sélectionnée.
     */
    public static int getSelectedId(AppTable appTable) {
        JTable table = appTable.getTable();
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object value = table.getModel().getValueAt(modelRow, 0);
        if (value instanceof Number num) {
            return num.intValue();
        }
        if (value == null) {
            return -1;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Préserve la sélection de ligne d'un {@link AppTable} lorsqu'un utilisateur clique
     * sur des boutons d'action externes, des menus contextuels ou des barres de défilement.
     * Contourne l'effacement global sur MOUSE_PRESSED d'{@link AppTable} pour ces cibles.
     */
    public static void preserveSelectionOnClicks(AppTable appTable, Component... keepSelectionComponents) {
        JTable table = appTable.getTable();
        table.setSelectionModel(new DefaultListSelectionModel() {
            {
                setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            }

            @Override
            public void clearSelection() {
                AWTEvent currentEvent = EventQueue.getCurrentEvent();
                if (currentEvent instanceof MouseEvent mouseEvent
                        && mouseEvent.getID() == MouseEvent.MOUSE_PRESSED
                        && mouseEvent.getSource() instanceof Component source
                        && shouldKeepSelection(source, keepSelectionComponents)) {
                    return;
                }
                super.clearSelection();
            }
        });
    }

    private static boolean shouldKeepSelection(Component source, Component... keepSelectionComponents) {
        if (source instanceof JMenuItem
                || source instanceof JPopupMenu
                || source instanceof JScrollBar
                || source instanceof JTableHeader
                || SwingUtilities.getAncestorOfClass(JPopupMenu.class, source) != null) {
            return true;
        }
        if (keepSelectionComponents != null) {
            for (Component target : keepSelectionComponents) {
                if (target != null && (source == target || SwingUtilities.isDescendingFrom(source, target))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Installe un rendu {@link AppBadge} sur une colonne d'un {@link AppTable},
     * en conservant l'alternance des lignes et les bordures du tableau.
     */
    public static void installBadgeColumn(AppTable appTable, int columnIndex, Function<String, Color> colorMapper) {
        JTable table = appTable.getTable();
        if (columnIndex < 0 || columnIndex >= table.getColumnCount()) {
            return;
        }
        table.getColumnModel().getColumn(columnIndex).setCellRenderer(new BadgeCellRenderer(colorMapper));
    }

    /**
     * Associe un libellé de statut ou de rôle à sa couleur sémantique dans le thème.
     */
    public static Color statusColor(String status) {
        if (status == null || status.isBlank()) {
            return AppColors.secondaryText();
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "COMMERCIALISE", "ACTIF", "ACTIVE", "VALIDE", "VALIDEE", "REÇU", "RECU", "PHARMACIEN" ->
                    AppColors.success();
            case "BIENTÔT EXPIRÉ", "BIENTOT EXPIRE", "EN ATTENTE", "EN_COURS", "EN COURS", "OUI" ->
                    AppColors.warning();
            case "EN_RUPTURE", "EXPIRÉ", "EXPIRE", "ANNULE", "ANNULEE", "ANNULÉ", "ANNULÉE", "INACTIF", "INACTIVE" ->
                    AppColors.danger();
            case "ADMIN", "CREDIT" ->
                    AppColors.mainColor();
            default ->
                    AppColors.secondaryText();
        };
    }

    /**
     * Applique le style {@link AppComboBoxUI} et {@code eph-input} à n'importe quel {@link JComboBox}.
     */
    public static <T> void styleComboBox(JComboBox<T> comboBox) {
        Objects.requireNonNull(comboBox);
        comboBox.setUI(new AppComboBoxUI());
        comboBox.putClientProperty(FlatClientProperties.STYLE_CLASS, "eph-input");
        comboBox.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
        comboBox.setMinimumSize(new Dimension(110, 34));
        comboBox.setPreferredSize(new Dimension(200, 34));
        comboBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        comboBox.addPropertyChangeListener("UI", evt -> {
            if (!(comboBox.getUI() instanceof AppComboBoxUI)) {
                comboBox.setUI(new AppComboBoxUI());
            }
        });
        comboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                label.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
                if (index == -1) {
                    label.setBorder(BorderFactory.createEmptyBorder());
                    label.setForeground(value == null ? AppColors.secondaryText() : AppColors.mainText());
                } else {
                    label.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
                    if (isSelected) {
                        Color selBg = UIManager.getColor("ComboBox.selectionBackground");
                        Color selFg = UIManager.getColor("ComboBox.selectionForeground");
                        if (selBg != null) label.setBackground(selBg);
                        if (selFg != null) label.setForeground(selFg);
                    } else {
                        label.setBackground(AppColors.lightElement());
                        label.setForeground(AppColors.mainText());
                    }
                }
                return label;
            }
        });
    }

    /**
     * Crée un bouton d'action destructrice cohérent en hauteur avec les boutons PRIMARY/SECONDARY.
     */
    public static AppButton createDangerButton(String text) {
        return createCompactTintedButton(text, AppColors::danger);
    }

    /**
     * Crée un bouton de validation sémantique vert cohérent en hauteur avec les boutons PRIMARY/SECONDARY.
     */
    public static AppButton createSuccessButton(String text) {
        return createCompactTintedButton(text, AppColors::success);
    }

    private static AppButton createCompactTintedButton(String text, Supplier<Color> colorSupplier) {
        AppButton btn = AppButton.thirdAction(text, colorSupplier, AppFonts.Weight.MEDIUM, 14f);
        applyCompactTintedStyle(btn, colorSupplier.get());
        btn.addPropertyChangeListener("UI", evt -> {
            if (UIManager.getColor("EPharmacy.lightElement") != null) {
                applyCompactTintedStyle(btn, colorSupplier.get());
            }
        });
        return btn;
    }

    private static void applyCompactTintedStyle(AppButton btn, Color color) {
        Color surface = UIManager.getColor("EPharmacy.lightElement") != null
                ? AppColors.lightElement()
                : Color.WHITE;
        Color bg = AppColorUtils.mix(color, surface, 0.86f);
        Color hoverBg = AppColorUtils.mix(color, surface, 0.78f);
        Color pressedBg = AppColorUtils.mix(color, surface, 0.70f);
        Color disabledBg = AppColorUtils.mix(color, surface, 0.92f);
        Color disabledText = AppColorUtils.mix(color, surface, 0.45f);
        Color borderCol = AppColorUtils.mix(color, surface, 0.65f);

        String style = """
                minimumWidth: 0;
                margin: 6,12,6,12;
                iconTextGap: 8;
                arc: 8;
                borderWidth: 1;
                borderColor: %s;
                background: %s;
                foreground: %s;
                hoverBackground: %s;
                hoverForeground: %s;
                hoverBorderColor: %s;
                pressedBackground: %s;
                pressedForeground: %s;
                focusedBackground: %s;
                focusedForeground: %s;
                disabledBackground: %s;
                disabledText: %s;
                disabledBorderColor: $EPharmacy.border;
                """.formatted(
                AppColorUtils.toHex(borderCol),
                AppColorUtils.toHex(bg),
                AppColorUtils.toHex(color),
                AppColorUtils.toHex(hoverBg),
                AppColorUtils.toHex(color),
                AppColorUtils.toHex(color),
                AppColorUtils.toHex(pressedBg),
                AppColorUtils.toHex(color),
                AppColorUtils.toHex(bg),
                AppColorUtils.toHex(color),
                AppColorUtils.toHex(disabledBg),
                AppColorUtils.toHex(disabledText)
        );
        btn.putClientProperty(FlatClientProperties.STYLE, style);
    }

    /**
     * Style une case à cocher selon la typographie et les couleurs du Design System.
     */
    public static void styleCheckBox(JCheckBox checkBox) {
        checkBox.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        checkBox.setForeground(AppColors.mainText());
        checkBox.setOpaque(false);
        checkBox.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        checkBox.addPropertyChangeListener("UI", evt -> {
            if (UIManager.getColor("EPharmacy.mainText") != null) {
                checkBox.setForeground(AppColors.mainText());
            }
        });
    }

    /**
     * Crée un panneau carte arrondi (16px) avec fond {@code lightElement} et bordure {@code border}.
     */
    public static JPanel createCardPanel(LayoutManager layout) {
        JPanel card = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                g2.setColor(AppColors.lightElement());
                g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, CARD_ARC, CARD_ARC));
                g2.setColor(AppColors.border());
                g2.setStroke(new BasicStroke(BORDER_THICKNESS));
                float off = BORDER_THICKNESS / 2f;
                g2.draw(new RoundRectangle2D.Float(off, off, w - BORDER_THICKNESS, h - BORDER_THICKNESS, CARD_ARC, CARD_ARC));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        card.setOpaque(false);
        return card;
    }

    /**
     * Crée un bloc libellé + {@link JPasswordField} visuellement identique à {@code AppInput.textField}.
     */
    public static JPanel createLabeledPasswordField(String labelText, JPasswordField passwordField) {
        JPanel wrapper = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 4px", "[grow, fill, 110::]"));
        wrapper.setOpaque(false);
        wrapper.setMinimumSize(new Dimension(110, 54));
        wrapper.setPreferredSize(new Dimension(200, 54));
        wrapper.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        JLabel label = new JLabel(labelText);
        label.putClientProperty(FlatClientProperties.STYLE_CLASS, "eph-input-label");
        label.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 12f));
        label.setForeground(AppColors.secondaryText());

        passwordField.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
        passwordField.setMargin(new Insets(4, 10, 4, 10));
        passwordField.setMinimumSize(new Dimension(110, 34));
        passwordField.setPreferredSize(new Dimension(200, 34));
        passwordField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        passwordField.putClientProperty(FlatClientProperties.STYLE_CLASS, "eph-input");
        // Utilise des références $EPharmacy.* résolues dynamiquement par FlatLaf à chaque repaint,
        // ce qui garantit la mise à jour correcte lors d'un basculement de thème à chaud.
        String style = """
                background: $EPharmacy.lightElement;
                foreground: $EPharmacy.mainText;
                caretColor: $EPharmacy.mainText;
                placeholderForeground: $EPharmacy.secondaryText;
                disabledBackground: $EPharmacy.mainBg;
                disabledTextColor: $EPharmacy.secondaryText;
                borderColor: $EPharmacy.border;
                disabledBorderColor: $EPharmacy.border;
                focusedBorderColor: $EPharmacy.mainColor;
                borderWidth: 1.25;
                focusWidth: 0;
                innerFocusWidth: 0;
                arc: 12;
                margin: 4,10,4,10;
                """;
        passwordField.putClientProperty(FlatClientProperties.STYLE, style);

        wrapper.add(label, "growx");
        wrapper.add(passwordField, "growx, h 34!");
        return wrapper;
    }

    private static Color darkenColor(Color color, float amount) {
        int r = Math.max(0, Math.round(color.getRed() * (1f - amount)));
        int g = Math.max(0, Math.round(color.getGreen() * (1f - amount)));
        int b = Math.max(0, Math.round(color.getBlue() * (1f - amount)));
        return new Color(r, g, b);
    }

    /**
     * Enveloppe un panneau fonctionnel dans un {@link AppPage} avec titre et description,
     * en conservant une zone centrale extensible ({@code grow, push, h 0::}) pour les formulaires
     * {@code hidemode 3} et les tableaux plein écran.
     */
    public static JPanel wrapWithAppPage(JPanel ownerPanel, String title, String description, LayoutManager bodyLayout) {
        ownerPanel.setOpaque(false);
        ownerPanel.setLayout(new MigLayout("fill, insets 0", "[grow, fill, 0::]", "[grow, fill]"));

        AppPage page = new AppPage(title, description);
        JPanel body = new JPanel(bodyLayout);
        body.setOpaque(false);

        page.getContentPanel().add(body, "grow, push, wmin 0, h 0::");
        ownerPanel.add(page, "grow, wmin 0");
        return body;
    }

    /**
     * FlowLayout avec retour à la ligne automatique pour les barres d'outils dans MigLayout.
     */
    private static final class WrapLayout extends FlowLayout {

        private WrapLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension minimum = layoutSize(target, false);
            minimum.width -= (getHgap() + 1);
            return minimum;
        }

        private Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int targetWidth = target.getSize().width;
                Container container = target;
                while (container.getSize().width == 0 && container.getParent() != null) {
                    container = container.getParent();
                }
                if (targetWidth == 0) {
                    targetWidth = container.getSize().width;
                }
                if (targetWidth == 0) {
                    targetWidth = Integer.MAX_VALUE;
                }

                int hgap = getHgap();
                int vgap = getVgap();
                Insets insets = target.getInsets();
                int horizontalInsetsAndGap = insets.left + insets.right + (hgap * 2);
                int maxWidth = targetWidth - horizontalInsetsAndGap;

                Dimension dim = new Dimension(0, 0);
                int rowWidth = 0;
                int rowHeight = 0;
                int nmembers = target.getComponentCount();

                for (int i = 0; i < nmembers; i++) {
                    Component m = target.getComponent(i);
                    if (m.isVisible()) {
                        Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                        if (rowWidth + d.width > maxWidth && rowWidth > 0) {
                            addRow(dim, rowWidth, rowHeight);
                            rowWidth = 0;
                            rowHeight = 0;
                        }
                        if (rowWidth != 0) {
                            rowWidth += hgap;
                        }
                        rowWidth += d.width;
                        rowHeight = Math.max(rowHeight, d.height);
                    }
                }
                addRow(dim, rowWidth, rowHeight);

                dim.width += horizontalInsetsAndGap;
                dim.height += insets.top + insets.bottom + vgap * 2;
                return dim;
            }
        }

        private void addRow(Dimension dim, int rowWidth, int rowHeight) {
            dim.width = Math.max(dim.width, rowWidth);
            if (dim.height > 0) {
                dim.height += getVgap();
            }
            dim.height += rowHeight;
        }
    }

    /**
     * Renderer de cellule affichant un {@link AppBadge} en respectant le style d'{@link AppTable}.
     */
    private static final class BadgeCellRenderer implements TableCellRenderer {

        private final Function<String, Color> colorMapper;

        private BadgeCellRenderer(Function<String, Color> colorMapper) {
            this.colorMapper = colorMapper;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            JPanel cell = new JPanel(new MigLayout("insets 3 10 3 10, fill", "[left]", "[center]"));
            cell.setOpaque(true);

            boolean alternateRow = row % 2 != 0;
            Color bg = alternateRow
                    ? UIManager.getColor("Table.alternateRowColor")
                    : UIManager.getColor("Table.background");
            if (bg == null) {
                bg = table.getBackground();
            }
            cell.setBackground(bg);

            boolean selected = table.isRowSelected(row) || isSelected;
            if (selected) {
                boolean topEdge = row == 0 || !table.isRowSelected(row - 1);
                boolean bottomEdge = row == table.getRowCount() - 1 || !table.isRowSelected(row + 1);
                cell.setBorder(new CompoundBorder(
                        new RowSelectionEdgeBorder(
                                topEdge, bottomEdge,
                                column == 0,
                                column == table.getColumnCount() - 1,
                                AppColors.mainColor(),
                                BORDER_THICKNESS
                        ),
                        new EmptyBorder(0, 0, 0, 0)
                ));
            } else {
                boolean nextRowSelected = row < table.getRowCount() - 1 && table.isRowSelected(row + 1);
                if (row < table.getRowCount() - 1 && !nextRowSelected) {
                    cell.setBorder(new BottomDividerBorder(AppColors.border(), BORDER_THICKNESS));
                } else {
                    cell.setBorder(new EmptyBorder(0, 0, 0, 0));
                }
            }

            String text = value != null ? value.toString().trim() : "";
            if (!text.isEmpty()) {
                Color color = colorMapper != null ? colorMapper.apply(text) : AppColors.secondaryText();
                AppBadge badge = new AppBadge(text, color != null ? color : AppColors.secondaryText());
                badge.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 12f));
                cell.add(badge, "alignx left, aligny center");
            }
            return cell;
        }
    }

    private static final class BottomDividerBorder extends AbstractBorder {
        private final Color color;
        private final float thickness;

        private BottomDividerBorder(Color color, float thickness) {
            this.color = color;
            this.thickness = thickness;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(thickness));
            float lineY = y + height - (thickness / 2f);
            g2.draw(new Line2D.Float(x, lineY, x + width, lineY));
            g2.dispose();
        }
    }

    private static final class RowSelectionEdgeBorder extends AbstractBorder {
        private final boolean top, bottom, left, right;
        private final Color color;
        private final float thickness;

        private RowSelectionEdgeBorder(boolean top, boolean bottom, boolean left, boolean right,
                                       Color color, float thickness) {
            this.top = top;
            this.bottom = bottom;
            this.left = left;
            this.right = right;
            this.color = color;
            this.thickness = thickness;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(thickness));
            float off = thickness / 2f;
            if (top) g2.draw(new Line2D.Float(x, y + off, x + width, y + off));
            if (bottom) g2.draw(new Line2D.Float(x, y + height - off, x + width, y + height - off));
            if (left) g2.draw(new Line2D.Float(x + off, y, x + off, y + height));
            if (right) g2.draw(new Line2D.Float(x + width - off, y, x + width - off, y + height));
            g2.dispose();
        }
    }
}
