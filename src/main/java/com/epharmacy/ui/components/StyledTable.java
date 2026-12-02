package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Composant de tableau stylisé pour l'affichage des données.
 * <p>
 * Encapsule un {@link JTable} dans un {@link JScrollPane} avec :
 * <ul>
 *   <li>Couleurs de lignes alternées</li>
 *   <li>En-tête de colonnes personnalisé</li>
 *   <li>Pas de lignes de grille, hauteur de ligne 45px</li>
 *   <li>Surlignage de la sélection avec couleur d'accent</li>
 *   <li>Cellules non éditables par défaut</li>
 * </ul>
 * </p>
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class StyledTable extends JPanel {

    /** Le tableau interne */
    private final JTable table;

    /** Le modèle de données du tableau */
    private final DefaultTableModel model;

    /** Le panneau de défilement */
    private final JScrollPane scrollPane;

    /**
     * Construit un tableau stylisé avec les colonnes spécifiées.
     *
     * @param columns les noms des colonnes du tableau
     */
    public StyledTable(String[] columns) {
        setLayout(new MigLayout("insets 0, fill", "[grow, fill, 0::]", "[grow, fill]"));
        setOpaque(false);

        model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        table = new JTable(model);
        configureTable();

        scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(getBorderColor()));
        scrollPane.getViewport().setBackground(getTableBackground());

        add(scrollPane, "grow, push");
    }

    /**
     * Configure l'apparence et le comportement du tableau.
     */
    private void configureTable() {
        table.setRowHeight(45);
        table.setShowGrid(false);
        table.setShowHorizontalLines(false);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
        table.setBackground(getTableBackground());
        table.setSelectionBackground(getSelectionColor());
        table.setSelectionForeground(getTableForeground());

        table.setDefaultRenderer(Object.class, new AlternatingRowRenderer());

        JTableHeader header = table.getTableHeader();
        header.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        header.setPreferredSize(new Dimension(0, 42));
        header.setBackground(getHeaderBackground());
        header.setForeground(getHeaderForeground());
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, getBorderColor()));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new HeaderRenderer());
    }

    /**
     * Retourne le {@link JTable} interne.
     *
     * @return le JTable
     */
    public JTable getTable() {
        return table;
    }

    /**
     * Retourne le {@link DefaultTableModel} du tableau.
     *
     * @return le modèle de données
     */
    public DefaultTableModel getModel() {
        return model;
    }

    /**
     * Remplace toutes les données du tableau.
     *
     * @param data les nouvelles données (tableau 2D)
     */
    public void setData(Object[][] data) {
        model.setRowCount(0);
        if (data != null) {
            for (Object[] row : data) {
                model.addRow(row);
            }
        }
    }

    /**
     * Ajoute une ligne au tableau.
     *
     * @param row les données de la ligne
     */
    public void addRow(Object[] row) {
        model.addRow(row);
    }

    /**
     * Supprime la ligne sélectionnée du tableau.
     */
    public void removeSelectedRow() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow >= 0) {
            model.removeRow(selectedRow);
        }
    }

    /**
     * Retourne la valeur de la colonne 0 (ID) de la ligne sélectionnée.
     *
     * @return l'ID de la ligne sélectionnée, ou -1 si aucune sélection
     */
    public int getSelectedId() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow >= 0) {
            Object value = model.getValueAt(selectedRow, 0);
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            try {
                return Integer.parseInt(value.toString());
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Définit les largeurs préférées des colonnes.
     *
     * @param widths les largeurs en pixels pour chaque colonne
     */
    public void setColumnWidths(int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    /**
     * Retourne le JScrollPane contenant le tableau.
     *
     * @return le scroll pane
     */
    public JScrollPane getScrollPane() {
        return scrollPane;
    }

    private class AlternatingRowRenderer extends DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            if (isSelected) {
                c.setBackground(getSelectionColor());
                c.setForeground(getTableForeground());
            } else {
                c.setBackground(row % 2 == 0 ? getTableBackground() : getAlternateRowColor());
                c.setForeground(getTableForeground());
            }

            setHorizontalAlignment(SwingConstants.CENTER);
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));

            if (value instanceof Component) {
                return (Component) value;
            }

            return c;
        }
    }

    private class HeaderRenderer extends DefaultTableCellRenderer {

        public HeaderRenderer() {
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            label.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
            label.setBackground(getHeaderBackground());
            label.setForeground(getHeaderForeground());
            label.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 0, getBorderColor()),
                    BorderFactory.createEmptyBorder(5, 10, 5, 10)
            ));
            label.setOpaque(true);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            return label;
        }
    }

    private Color getTableBackground() {
        Color c = UIManager.getColor("Table.background");
        return c != null ? c : AppColors.lightElement();
    }

    private Color getTableForeground() {
        Color c = UIManager.getColor("Table.foreground");
        return c != null ? c : AppColors.mainText();
    }

    private Color getAlternateRowColor() {
        Color c = UIManager.getColor("Table.alternateRowColor");
        return c != null ? c : AppColors.mainBg();
    }

    private Color getSelectionColor() {
        return new Color(215, 230, 255);
    }

    private Color getHeaderBackground() {
        return AppColors.border();
    }

    private Color getHeaderForeground() {
        return AppColors.secondaryText();
    }

    private Color getBorderColor() {
        return AppColors.border();
    }
}
