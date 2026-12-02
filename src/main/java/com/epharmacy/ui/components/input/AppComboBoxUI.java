package com.epharmacy.ui.components.input;

import com.formdev.flatlaf.ui.FlatComboBoxUI;

import javax.swing.*;
import java.awt.Color;

public final class AppComboBoxUI extends FlatComboBoxUI {

    @Override
    protected Color getForeground(boolean enabled) {

        // No selection: display the placeholder in secondaryText.
        if (enabled && comboBox.getSelectedItem() == null) {

            Color placeholderColor =
                    UIManager.getColor("EPharmacy.secondaryText");

            if (placeholderColor != null) {
                return placeholderColor;
            }
        }

        // Actual selected value: use the normal ComboBox foreground.
        return super.getForeground(enabled);
    }
}
