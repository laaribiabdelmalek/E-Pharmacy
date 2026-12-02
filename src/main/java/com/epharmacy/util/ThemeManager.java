package com.epharmacy.util;

import com.epharmacy.theme.AppFonts;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Gère le basculement entre Mode Sombre, Mode Clair et Thème Système via FlatLaf.
 * Détecte les paramètres système sous Windows via le registre.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class ThemeManager {

    /** État actuel du mode sombre effectif */
    private static boolean darkMode = false;

    /** Mode sélectionné : "CLAIR", "SOMBRE", ou "SYSTEME" */
    private static String currentThemeMode = "CLAIR";

    /** Liste des listeners notifiés lors d'un changement de thème */
    private static final List<Runnable> listeners = new ArrayList<>();

    private ThemeManager() {}

    /**
     * Indique si le mode sombre est actuellement actif à l'écran.
     */
    public static boolean isDarkMode() {
        return darkMode;
    }

    /**
     * Retourne le mode de thème configuré ("CLAIR", "SOMBRE", "SYSTEME").
     */
    public static String getCurrentThemeMode() {
        return currentThemeMode;
    }

    /**
     * Bascule entre le mode sombre et le mode clair.
     */
    public static void toggleTheme() {
        darkMode = !darkMode;
        currentThemeMode = darkMode ? "SOMBRE" : "CLAIR";
        applyTheme();
    }

    /**
     * Définit explicitement le mode sombre ou clair.
     */
    public static void setDarkMode(boolean dark) {
        darkMode = dark;
        currentThemeMode = dark ? "SOMBRE" : "CLAIR";
        applyTheme();
    }

    /**
     * Définit le mode de thème parmi "CLAIR", "SOMBRE", "SYSTEME".
     *
     * @param theme nom du thème
     */
    public static void setTheme(String theme) {
        if (theme == null || theme.isBlank()) {
            theme = "CLAIR";
        }
        currentThemeMode = theme.toUpperCase();

        switch (currentThemeMode) {
            case "SOMBRE" -> darkMode = true;
            case "SYSTEME" -> darkMode = isSystemDarkMode();
            default -> {
                currentThemeMode = "CLAIR";
                darkMode = false;
            }
        }
        applyTheme();
    }

    /**
     * Détecte si le mode sombre système de Windows est activé en lisant le registre :
     * HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize /v AppsUseLightTheme
     * Valeur 0x0 => Dark mode
     * Valeur 0x1 => Light mode
     *
     * @return true si le système Windows est en mode sombre, false par défaut.
     */
    public static boolean isSystemDarkMode() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (!os.contains("win")) {
            return false;
        }

        try {
            Process process = new ProcessBuilder("reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme").start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("AppsUseLightTheme")) {
                        if (line.contains("0x0")) {
                            return true;
                        } else if (line.contains("0x1")) {
                            return false;
                        }
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            // Repli gracieux en mode clair
        }
        return false;
    }

    /**
     * Applique le thème actuel à toutes les fenêtres ouvertes
     * et notifie les listeners enregistrés.
     * <p>
     * Séquence critique :
     * 1. Charger les polices Inter (idempotent)
     * 2. Enregistrer la source de propriétés custom
     * 3. Installer le LAF (FlatLightLaf ou FlatDarkLaf) — les propriétés
     *    FlatLaf.properties (partagées) + FlatLightLaf/FlatDarkLaf.properties
     *    (couleurs) sont chargées automatiquement par FlatLaf
     * 4. Force-écraser les clés EPharmacy.* dans UIManager (sécurité)
     * 5. Mettre à jour l'arbre UI de toutes les fenêtres
     * 6. Notifier les listeners
     */
    public static void applyTheme() {
        try {
            // 1. Charger Inter si pas encore fait
            AppFonts.load();

            // 2. Source custom : charge FlatLaf.properties (partagé) +
            //    FlatLightLaf.properties ou FlatDarkLaf.properties (couleurs)
            FlatLaf.registerCustomDefaultsSource("com.epharmacy.theme");

            // 3. Installer le LAF
            if (darkMode) {
                FlatDarkLaf.setup();
            } else {
                FlatLightLaf.setup();
            }

            // 4. Force-écraser les clés couleur en sécurité
            forceDesignSystemColorDefaults(darkMode);

            // 5. Mettre à jour toutes les fenêtres ouvertes
            for (java.awt.Window window : java.awt.Window.getWindows()) {
                SwingUtilities.updateComponentTreeUI(window);
                window.revalidate();
                window.repaint();
            }

            // 6. Notifier les listeners
            for (Runnable listener : new ArrayList<>(listeners)) {
                listener.run();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Force-écrase toutes les clés {@code EPharmacy.*} dans UIManager
     * selon le thème actif, garantissant une mise à jour correcte à chaud.
     */
    private static void forceDesignSystemColorDefaults(boolean dark) {
        Color mainColor     = new Color(0x3B82F6);
        Color onPrimary     = Color.WHITE;
        Color mainText      = dark ? new Color(0xF1F5F9) : new Color(0x242425);
        Color mainBg        = dark ? new Color(0x0F172A) : new Color(0xF2F6FA);
        Color lightElement  = dark ? new Color(0x1E293B) : new Color(0xF9FBFC);
        Color secondaryText = dark ? new Color(0x94A3B8) : new Color(0x7A818D);
        Color border        = dark ? new Color(0x334155) : new Color(0xE2E8F0);
        Color danger        = dark ? new Color(0xEF4444) : new Color(0xC62828);
        Color success       = dark ? new Color(0x22C55E) : new Color(0x248D25);
        Color warning       = dark ? new Color(0xF59E0B) : new Color(0xEF6C00);

        UIManager.put("EPharmacy.mainColor",     mainColor);
        UIManager.put("EPharmacy.onPrimary",     onPrimary);
        UIManager.put("EPharmacy.mainText",      mainText);
        UIManager.put("EPharmacy.mainBg",        mainBg);
        UIManager.put("EPharmacy.lightElement",  lightElement);
        UIManager.put("EPharmacy.secondaryText", secondaryText);
        UIManager.put("EPharmacy.border",        border);
        UIManager.put("EPharmacy.danger",        danger);
        UIManager.put("EPharmacy.success",       success);
        UIManager.put("EPharmacy.warning",       warning);

        // Synchroniser également les clés Swing standard utilisées par les composants natifs
        UIManager.put("Panel.background",             mainBg);
        UIManager.put("Viewport.background",          lightElement);
        UIManager.put("Table.background",             lightElement);
        UIManager.put("Table.foreground",             mainText);
        UIManager.put("Table.alternateRowColor",      mainBg);
        UIManager.put("ComboBox.popupBackground",     lightElement);
        UIManager.put("ComboBox.selectionBackground", mainBg);
        UIManager.put("ComboBox.selectionForeground", mainText);
        UIManager.put("PopupMenu.background",         lightElement);
        UIManager.put("MenuItem.background",          lightElement);
        UIManager.put("MenuItem.foreground",          mainText);
        UIManager.put("OptionPane.background",        mainBg);
        UIManager.put("OptionPane.messageForeground", mainText);
    }

    /**
     * Enregistre un listener qui sera notifié à chaque changement de thème.
     */
    public static void addThemeChangeListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    /**
     * Supprime un listener précédemment enregistré.
     */
    public static void removeThemeChangeListener(Runnable listener) {
        listeners.remove(listener);
    }
}
