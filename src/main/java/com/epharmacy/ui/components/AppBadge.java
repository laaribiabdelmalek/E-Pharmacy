
package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColorUtils;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import java.awt.*;

public final class AppBadge extends JLabel {

    private static final float BACKGROUND_MIX = 0.86f;

    private static final int BORDER_RADIUS = 18;

    private final Color badgeColor;

    public AppBadge(String text, Color textColor) {
        this(text, textColor, AppFonts.Weight.MEDIUM);
    }

    public AppBadge(String text, Color textColor, AppFonts.Weight weight) {

        super(text, SwingConstants.CENTER);

        if (textColor == null) {
            throw new IllegalArgumentException(
                    "Badge color cannot be null."
            );
        }

        this.badgeColor = textColor;

        // Text color.
        setForeground(textColor);

        // Typography.
        setFont(AppFonts.get(weight, 12f));

        // Background is drawn manually.
        setOpaque(false);

        // Compact internal padding so badges never clip inside 38px table rows.
        setBorder(
                new EmptyBorder(3, 8, 3, 8)
        );

        // Badge is informational, never an action.
        setFocusable(false);
        setCursor(Cursor.getDefaultCursor());
    }

    // Draw the rounded background.
    @Override
    protected void paintComponent(Graphics graphics) {

        Graphics2D g2 = (Graphics2D) graphics.create();

        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        Color surface = UIManager.getColor("EPharmacy.lightElement") != null
                ? AppColors.lightElement()
                : Color.WHITE;
        g2.setColor(AppColorUtils.mix(badgeColor, surface, BACKGROUND_MIX));

        g2.fillRoundRect(
                0,
                0,
                getWidth() - 1,
                getHeight() - 1,
                BORDER_RADIUS,
                BORDER_RADIUS
        );

        g2.dispose();

        // Paint text after background.
        super.paintComponent(graphics);
    }

    // Draw the rounded outline.
    @Override
    protected void paintBorder(Graphics graphics) {

        Graphics2D g2 = (Graphics2D) graphics.create();

        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        g2.setColor(badgeColor);

        g2.setStroke(new BasicStroke(1f));

        g2.drawRoundRect(
                0,
                0,
                getWidth() - 1,
                getHeight() - 1,
                BORDER_RADIUS,
                BORDER_RADIUS
        );

        g2.dispose();
    }
}
