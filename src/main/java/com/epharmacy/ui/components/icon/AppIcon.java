package com.epharmacy.ui.components.icon;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.Icon;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.net.URL;
import java.util.Objects;
import java.util.function.Supplier;

public final class AppIcon implements Icon {

    private final FlatSVGIcon svgIcon;
    private final int boxWidth;
    private final int boxHeight;
    private final Supplier<Color> tintSupplier;

    public AppIcon(String resourcePath, int boxWidth, int boxHeight) {
        this(resourcePath, boxWidth, boxHeight, (Supplier<Color>) null);
    }

    public AppIcon(
            String resourcePath,
            int boxWidth,
            int boxHeight,
            Color tint
    ) {
        this(resourcePath, boxWidth, boxHeight, tint != null ? () -> tint : null);
    }

    public AppIcon(
            String resourcePath,
            int boxWidth,
            int boxHeight,
            Supplier<Color> tintSupplier
    ) {
        Objects.requireNonNull(resourcePath, "Resource path cannot be null");

        if (boxWidth <= 0 || boxHeight <= 0) {
            throw new IllegalArgumentException(
                    "Icon dimensions must be greater than zero."
            );
        }

        URL iconURL = AppIcon.class.getResource(resourcePath);

        if (iconURL == null) {
            throw new IllegalArgumentException(
                    "SVG resource not found: " + resourcePath
            );
        }

        this.svgIcon = new FlatSVGIcon(iconURL);
        this.boxWidth = boxWidth;
        this.boxHeight = boxHeight;
        this.tintSupplier = tintSupplier;

        // Replace every SVG color dynamically when a tint supplier is provided.
        if (tintSupplier != null) {
            svgIcon.setColorFilter(
                    new FlatSVGIcon.ColorFilter(color -> {
                        Color resolved = tintSupplier.get();
                        return resolved != null ? resolved : color;
                    })
            );
        }
    }

    @Override
    public int getIconWidth() {
        return boxWidth;
    }

    @Override
    public int getIconHeight() {
        return boxHeight;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {

        int svgWidth = svgIcon.getIconWidth();
        int svgHeight = svgIcon.getIconHeight();

        if (svgWidth <= 0 || svgHeight <= 0) {
            return;
        }

        // Fit the SVG inside its available area without distorting it.
        double scale = Math.min(
                (double) boxWidth / svgWidth,
                (double) boxHeight / svgHeight
        );

        double renderedWidth = svgWidth * scale;
        double renderedHeight = svgHeight * scale;

        double offsetX = (boxWidth - renderedWidth) / 2.0;
        double offsetY = (boxHeight - renderedHeight) / 2.0;

        Graphics2D g2 = (Graphics2D) graphics.create();

        g2.translate(x + offsetX, y + offsetY);
        g2.scale(scale, scale);

        svgIcon.paintIcon(component, g2, 0, 0);

        g2.dispose();
    }
}