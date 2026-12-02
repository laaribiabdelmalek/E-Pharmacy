package com.epharmacy.theme;

import javax.swing.UIManager;
import java.awt.Color;

public final class AppColors {

    private AppColors() {
        // Prevent instantiation
    }

    // Retrieves a color from FlatLaf's UI defaults.
    private static Color getColor(String name) {

        Color color = UIManager.getColor("EPharmacy." + name);

        if (color == null) {
            throw new IllegalStateException(
                    "Missing color in theme: " + name
            );
        }

        return color;
    }

    // Main color
    public static Color mainColor() {
        return getColor("mainColor");
    }

    // Main text
    public static Color mainText() {
        return getColor("mainText");
    }

    // Main background
    public static Color mainBg() {
        return getColor("mainBg");
    }

    // Light element
    public static Color lightElement() {
        return getColor("lightElement");
    }

    // Secondary text
    public static Color secondaryText() {
        return getColor("secondaryText");
    }

    // Border
    public static Color border() {
        return getColor("border");
    }

    // Danger
    public static Color danger() {
        return getColor("danger");
    }

    // Success
    public static Color success() {
        return getColor("success");
    }

    // Warning
    public static Color warning() {
        return getColor("warning");
    }
}

