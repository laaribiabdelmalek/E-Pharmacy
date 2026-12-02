package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;

import javax.swing.*;
import java.awt.*;

/**
 * Menu contextuel stylisé pour les actions sur les lignes d'un tableau.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class ActionPopupMenu extends JPopupMenu {

    private ActionPopupMenu() {
        super();
        setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13f));
    }

    public static ActionPopupMenu create(Runnable onEdit, Runnable onDelete) {
        ActionPopupMenu menu = new ActionPopupMenu();

        JMenuItem editItem = createMenuItem("Modifier", AppColors.mainText());
        editItem.addActionListener(e -> {
            if (onEdit != null) onEdit.run();
        });
        menu.add(editItem);

        menu.addSeparator();

        JMenuItem deleteItem = createMenuItem("Supprimer", AppColors.danger());
        deleteItem.addActionListener(e -> {
            if (onDelete != null) onDelete.run();
        });
        menu.add(deleteItem);

        return menu;
    }

    public static ActionPopupMenu createFull(Runnable onView, Runnable onEdit, Runnable onDelete) {
        ActionPopupMenu menu = new ActionPopupMenu();

        JMenuItem viewItem = createMenuItem("Voir détails", AppColors.mainText());
        viewItem.addActionListener(e -> {
            if (onView != null) onView.run();
        });
        menu.add(viewItem);

        menu.addSeparator();

        JMenuItem editItem = createMenuItem("Modifier", AppColors.mainText());
        editItem.addActionListener(e -> {
            if (onEdit != null) onEdit.run();
        });
        menu.add(editItem);

        menu.addSeparator();

        JMenuItem deleteItem = createMenuItem("Supprimer", AppColors.danger());
        deleteItem.addActionListener(e -> {
            if (onDelete != null) onDelete.run();
        });
        menu.add(deleteItem);

        return menu;
    }

    private static JMenuItem createMenuItem(String text, Color textColor) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 13f));
        item.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        if (textColor != null) {
            item.setForeground(textColor);
        }

        return item;
    }
}
