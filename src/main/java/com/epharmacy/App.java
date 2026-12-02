package com.epharmacy;

import com.epharmacy.config.DBConnection;
import com.epharmacy.dao.ParametresSocieteDAO;
import com.epharmacy.theme.AppTheme;
import com.epharmacy.ui.LoginFrame;
import com.epharmacy.ui.MainFrame;
import com.epharmacy.util.ThemeManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;

/**
 * Point d'entrée principal de l'application E-PHARMACIE.
 * <p>
 * Initialise le thème (Inter + FlatLightLaf + design system),
 * enregistre le hook d'arrêt propre du pool HikariCP, ouvre la fenêtre
 * de connexion, puis bascule vers la fenêtre principale.
 * </p>
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class App {

    private static final Logger logger = LoggerFactory.getLogger(App.class);

    /**
     * Méthode principale de lancement de l'application.
     *
     * @param args arguments de la ligne de commande (non utilisés)
     */
    public static void main(String[] args) {
        logger.info("Démarrage de l'application E-PHARMACIE...");

        // Hook d'arrêt pour fermer proprement le pool HikariCP
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Arrêt de l'application détecté, fermeture des ressources...");
            DBConnection.shutdown();
        }));

        // Initialiser le design system (Inter + FlatLightLaf + couleurs)
        try {
            AppTheme.setup();
            logger.info("Design system initialisé avec succès (Inter + FlatLightLaf).");
            try {
                String savedTheme = new ParametresSocieteDAO().getTheme();
                if (savedTheme != null && !"CLAIR".equalsIgnoreCase(savedTheme)) {
                    ThemeManager.setTheme(savedTheme);
                }
            } catch (Exception dbEx) {
                logger.debug("Thème persisté non chargé au démarrage ({}), repli sur CLAIR.", dbEx.getMessage());
            }
        } catch (Exception e) {
            logger.error("Erreur lors de l'initialisation du design system : {}", e.getMessage(), e);
            // Repli gracieux sur FlatLaf par défaut
            try {
                com.formdev.flatlaf.FlatLightLaf.setup();
            } catch (Exception ex) {
                logger.error("Impossible d'initialiser FlatLaf de repli : {}", ex.getMessage());
            }
        }

        SwingUtilities.invokeLater(App::showLogin);
    }

    /**
     * Affiche la fenêtre de connexion.
     */
    private static void showLogin() {
        LoginFrame loginFrame = new LoginFrame();
        loginFrame.setOnLoginSuccess(() -> {
            loginFrame.dispose();
            showMainFrame();
        });
        loginFrame.setVisible(true);
    }

    /**
     * Affiche la fenêtre principale après connexion réussie.
     */
    private static void showMainFrame() {
        MainFrame mainFrame = new MainFrame();
        mainFrame.setOnLogout(() -> {
            mainFrame.dispose();
            showLogin();
        });
        mainFrame.setVisible(true);
    }
}
