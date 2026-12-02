package com.epharmacy.ui.components.sidebar;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;

import javax.swing.JButton;
import javax.swing.SwingConstants;
import java.awt.Cursor;
import java.awt.Insets;

public final class AppNavItem extends JButton {

    private boolean active;

    public AppNavItem(String label, int fontSize) {
        super(label);

        setFont(AppFonts.get(AppFonts.Weight.MEDIUM, fontSize));
        setForeground(AppColors.mainText());

        setHorizontalAlignment(SwingConstants.LEFT);
        setVerticalAlignment(SwingConstants.CENTER);

        setMargin(new Insets(0, 0, 0, 0));

        setBorderPainted(false);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setOpaque(false);

        setRolloverEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public void setActive(boolean active) {
        this.active = active;
        refreshForeground();
        repaint();
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        refreshForeground();
    }

    private void refreshForeground() {
        if (javax.swing.UIManager.getColor("EPharmacy.mainText") == null) {
            return;
        }
        setForeground(active ? AppColors.mainColor() : AppColors.mainText());
    }
}