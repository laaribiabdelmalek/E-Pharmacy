package com.epharmacy.theme;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.FontFormatException;

import java.io.IOException;
import java.io.InputStream;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class AppFonts {

    // Available Inter font weights.
    public enum Weight {
        REGULAR,
        MEDIUM,
        SEMIBOLD,
        BOLD
    }

    private static final Map<Weight, Font> FONTS =
            new EnumMap<>(Weight.class);

    private static boolean loaded = false;

    private AppFonts() {
        // Prevent instantiation.
    }

    // Load and register Inter's font faces.
    public static synchronized void load() {

        if (loaded) {
            return;
        }

        String resourcePath = "/com/epharmacy/fonts/Inter.ttc";

        try (InputStream input =
                     AppFonts.class.getResourceAsStream(resourcePath)) {

            if (input == null) {
                throw new IllegalStateException(
                        "Inter font file not found: " + resourcePath
                );
            }

            // Read all font faces from the collection.
            Font[] faces = Font.createFonts(input);

            // Register the faces with the graphics environment.
            GraphicsEnvironment environment =
                    GraphicsEnvironment.getLocalGraphicsEnvironment();

            for (Font face : faces) {
                environment.registerFont(face);
            }

            // Retrieve the actual font faces.
            FONTS.put(Weight.REGULAR,
                    findFace(faces, Weight.REGULAR));

            FONTS.put(Weight.MEDIUM,
                    findFace(faces, Weight.MEDIUM));

            FONTS.put(Weight.SEMIBOLD,
                    findFace(faces, Weight.SEMIBOLD));

            FONTS.put(Weight.BOLD,
                    findFace(faces, Weight.BOLD));

            loaded = true;

            System.out.println("Inter loaded successfully.");

        } catch (IOException | FontFormatException e) {

            throw new IllegalStateException(
                    "Unable to load Inter fonts.",
                    e
            );
        }
    }

    // Find a particular weight in the font collection.
    private static Font findFace(Font[] faces, Weight weight) {

        for (Font face : faces) {

            String name = (
                    face.getFontName(Locale.ROOT) + " " +
                            face.getPSName()
            ).toLowerCase(Locale.ROOT);

            // Use the standard Inter family, not Inter Display.
            if (name.contains("display")) {
                continue;
            }

            boolean matches = switch (weight) {

                case REGULAR ->
                        name.contains("regular");

                case MEDIUM ->
                        name.contains("medium");

                case SEMIBOLD ->
                        name.contains("semibold") ||
                                name.contains("semi-bold") ||
                                name.contains("semi bold");

                case BOLD ->
                        name.contains("bold") &&
                                !name.contains("semibold") &&
                                !name.contains("semi-bold") &&
                                !name.contains("semi bold") &&
                                !name.contains("extrabold") &&
                                !name.contains("extra-bold") &&
                                !name.contains("extra bold");
            };

            if (matches) {
                return face;
            }
        }

        String availableFaces = Arrays.stream(faces)
                .map(face -> face.getFontName(Locale.ROOT))
                .collect(Collectors.joining(", "));

        throw new IllegalStateException(
                "Inter weight not found: " + weight +
                        ". Available faces: " + availableFaces
        );
    }

    // Get a font with a specific weight and size.
    public static Font get(Weight weight, float size) {

        if (!loaded) {
            throw new IllegalStateException(
                    "Call AppFonts.load() before using fonts."
            );
        }

        if (size <= 0) {
            throw new IllegalArgumentException(
                    "Font size must be greater than zero."
            );
        }

        Font font = FONTS.get(weight);

        if (font == null) {
            throw new IllegalArgumentException(
                    "Unsupported font weight: " + weight
            );
        }

        // Preserve the original font face and change its size.
        return font.deriveFont(size);
    }
}
