
package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColorUtils;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.*;
import java.awt.*;
import java.util.Objects;
import java.util.function.Supplier;

public final class AppButton extends JButton {

    public enum Type {

        PRIMARY("eph-primary"),

        SECONDARY("eph-secondary"),

        PRIMARY_ACTION("eph-primary-action"),

        SECONDARY_ACTION("eph-secondary-action"),

        THIRD_ACTION(null);

        private final String styleClass;

        Type(String styleClass) {
            this.styleClass = styleClass;
        }
    }

    private final Type type;
    private final AppFonts.Weight weight;
    private final float customFontSize;
    private final Supplier<Color> thirdActionColorSupplier;

    // Constructor with default font weight.
    public AppButton(String text, Type type) {

        this(text, type, defaultWeight(type));
    }

    // Constructor with custom font weight.
    public AppButton(
            String text,
            Type type,
            AppFonts.Weight weight
    ) {

        this(text, type, (Supplier<Color>) null, weight, -1f);
    }

    // Internal constructor.
    private AppButton(
            String text,
            Type type,
            Supplier<Color> thirdActionColorSupplier,
            AppFonts.Weight weight,
            float customFontSize
    ) {

        super(text);

        this.type = Objects.requireNonNull(type);
        this.weight = Objects.requireNonNull(weight, "Font weight cannot be null");
        this.customFontSize = customFontSize;
        this.thirdActionColorSupplier = thirdActionColorSupplier;

        // General configuration.
        setFocusable(true);
        setRolloverEnabled(true);
        setMargin(new Insets(6, 12, 6, 12));

        updateCursor();

        addPropertyChangeListener(
                "enabled",
                event -> updateCursor()
        );

        // Apply visual type.
        if (type == Type.THIRD_ACTION) {

            if (thirdActionColorSupplier == null) {
                throw new IllegalArgumentException(
                        "THIRD_ACTION requires a color."
                );
            }

            applyThirdActionStyle(thirdActionColorSupplier.get());

        } else {

            putClientProperty(
                    FlatClientProperties.STYLE_CLASS,
                    type.styleClass
            );
        }

        // Apply actual Inter font face.
        // This is intentionally done after the FlatLaf style.
        setFont(
                AppFonts.get(weight, resolveFontSize())
        );
    }

    private float resolveFontSize() {
        return customFontSize > 0f ? customFontSize : fontSize(type);
    }

    // Default font weight for each button type.
    private static AppFonts.Weight defaultWeight(Type type) {

        return switch (type) {

            case PRIMARY, SECONDARY ->
                    AppFonts.Weight.MEDIUM;

            case PRIMARY_ACTION, SECONDARY_ACTION,
                 THIRD_ACTION ->
                    AppFonts.Weight.SEMIBOLD;
        };
    }

    // Font size for each button type.
    private static float fontSize(Type type) {
        return switch (type) {

            case PRIMARY, SECONDARY -> 14f;

            case PRIMARY_ACTION, SECONDARY_ACTION,
                 THIRD_ACTION -> 16f;
        };
    }

    // ThirdAction factory with default weight.
    public static AppButton thirdAction(
            String text,
            Color textColor
    ) {

        return thirdAction(
                text,
                textColor,
                AppFonts.Weight.SEMIBOLD
        );
    }

    // ThirdAction factory with custom weight.
    public static AppButton thirdAction(
            String text,
            Color textColor,
            AppFonts.Weight weight
    ) {
        Objects.requireNonNull(textColor);
        return thirdAction(text, () -> textColor, weight, -1f);
    }

    // ThirdAction factory with dynamic color supplier and custom font size.
    public static AppButton thirdAction(
            String text,
            Supplier<Color> textColorSupplier,
            AppFonts.Weight weight,
            float fontSize
    ) {

        return new AppButton(
                text,
                Type.THIRD_ACTION,
                Objects.requireNonNull(textColorSupplier),
                weight,
                fontSize
        );
    }

    public Type getType() {
        return type;
    }

    private void updateCursor() {

        setCursor(
                Cursor.getPredefinedCursor(
                        isEnabled()
                                ? Cursor.HAND_CURSOR
                                : Cursor.DEFAULT_CURSOR
                )
        );
    }

    /**
     * Re-applique les marges, la police Inter et le style THIRD_ACTION
     * après chaque changement de thème pour éviter tout saut de dimension.
     */
    @Override
    public void updateUI() {
        super.updateUI();

        // Préserver les marges exactes du constructeur
        setMargin(new Insets(6, 12, 6, 12));

        // Préserver la police Inter (poids + taille exacts)
        if (weight != null) {
            setFont(AppFonts.get(weight, resolveFontSize()));
        }

        // Réappliquer le style THIRD_ACTION avec la couleur du thème actuel
        if (type == Type.THIRD_ACTION && thirdActionColorSupplier != null) {
            Color resolved = thirdActionColorSupplier.get();
            if (resolved != null) {
                applyThirdActionStyle(resolved);
            }
        }
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension pref = getPreferredSize();
        return pref != null ? pref : super.getMinimumSize();
    }

    // Dynamic ThirdAction styling.
    private void applyThirdActionStyle(Color textColor) {

        Color surface = UIManager.getColor("EPharmacy.lightElement") != null
                ? AppColors.lightElement()
                : Color.WHITE;

        Color background =
                AppColorUtils.mix(textColor, surface, 0.86f);

        Color hoverBackground =
                AppColorUtils.mix(textColor, surface, 0.78f);

        Color pressedBackground =
                AppColorUtils.mix(textColor, surface, 0.70f);

        Color disabledBackground =
                AppColorUtils.mix(textColor, surface, 0.92f);

        Color disabledText =
                AppColorUtils.mix(textColor, surface, 0.45f);

        // No font is defined here.
        // AppFonts controls the font separately.

        String style = """
            minimumWidth: 0;
            margin: 6,12,6,12;
            iconTextGap: 8;
            arc: 10;
            borderWidth: 0;

            background: %s;
            foreground: %s;

            hoverBackground: %s;
            hoverForeground: %s;

            pressedBackground: %s;
            pressedForeground: %s;

            focusedBackground: %s;
            focusedForeground: %s;

            disabledBackground: %s;
            disabledText: %s;
            """.formatted(
                AppColorUtils.toHex(background),
                AppColorUtils.toHex(textColor),

                AppColorUtils.toHex(hoverBackground),
                AppColorUtils.toHex(textColor),

                AppColorUtils.toHex(pressedBackground),
                AppColorUtils.toHex(textColor),

                AppColorUtils.toHex(background),
                AppColorUtils.toHex(textColor),

                AppColorUtils.toHex(disabledBackground),
                AppColorUtils.toHex(disabledText)
        );

        putClientProperty(
                FlatClientProperties.STYLE,
                style
        );
    }
}
