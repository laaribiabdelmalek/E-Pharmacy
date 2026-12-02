package com.epharmacy.theme;

import java.awt.Color;

public final class AppColorUtils {

    private AppColorUtils() {
        // Prevent instantiation
    }

    /**
     * Creates a lighter tint of a given color.
     *
     * @param color       Original color
     * @param whiteAmount Amount of white to mix (0.0 to 1.0)
     *                    0.0 = original color
     *                    1.0 = white
     */
    public static Color tint(Color color, float whiteAmount) {

        if (color == null) {
            throw new IllegalArgumentException(
                    "Color cannot be null"
            );
        }

        if (whiteAmount < 0f || whiteAmount > 1f) {
            throw new IllegalArgumentException(
                    "whiteAmount must be between 0 and 1"
            );
        }

        int red = Math.round(
                color.getRed() * (1 - whiteAmount) + 255 * whiteAmount
        );

        int green = Math.round(
                color.getGreen() * (1 - whiteAmount) + 255 * whiteAmount
        );

        int blue = Math.round(
                color.getBlue() * (1 - whiteAmount) + 255 * whiteAmount
        );

        return new Color(red, green, blue);
    }

    /**
     * Mixes {@code base} towards {@code target} by {@code ratio} (0.0 = base, 1.0 = target).
     */
    public static Color mix(Color base, Color target, float ratio) {
        if (base == null || target == null) {
            throw new IllegalArgumentException("Colors cannot be null");
        }
        float clamped = Math.max(0f, Math.min(1f, ratio));
        int red = Math.round(base.getRed() * (1f - clamped) + target.getRed() * clamped);
        int green = Math.round(base.getGreen() * (1f - clamped) + target.getGreen() * clamped);
        int blue = Math.round(base.getBlue() * (1f - clamped) + target.getBlue() * clamped);
        return new Color(red, green, blue);
    }

    public static String toHex(Color color) {

        return String.format(
                "#%02X%02X%02X",
                color.getRed(),
                color.getGreen(),
                color.getBlue()
        );
    }
}
