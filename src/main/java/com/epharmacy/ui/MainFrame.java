package com.epharmacy.ui;

import com.epharmacy.security.AccessControl;
import com.epharmacy.service.AuthService;
import com.epharmacy.ui.components.sidebar.AppSidebar;
import com.epharmacy.ui.components.sidebar.AppSidebar.NavItem;
import com.epharmacy.ui.components.sidebar.AppSidebar.NavSection;
import com.epharmacy.ui.layout.AppMainPanel;
import com.epharmacy.ui.panels.*;
import net.miginfocom.swing.MigLayout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fenêtre principale de l'application E-PHARMACIE.
 * Utilise le design system (AppSidebar, AppMainPanel, AppPage).
 * Implémente le chargement paresseux (lazy loading) des panneaux,
 * le contrôle d'accès par rôle (RBAC) et le rafraîchissement automatique des données.
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class MainFrame extends JFrame {

    private static final Logger logger = LoggerFactory.getLogger(MainFrame.class);

    // ─── Page IDs ───
    private static final String PAGE_DASHBOARD = "dashboard";
    private static final String PAGE_MEDICAMENTS = "medicaments";
    private static final String PAGE_STOCK = "stocklot";
    private static final String PAGE_CLIENTS = "clients";
    private static final String PAGE_FOURNISSEURS = "fournisseurs";
    private static final String PAGE_APPROVISIONNEMENTS = "approvisionnements";
    private static final String PAGE_VENTES = "ventes";
    private static final String PAGE_UTILISATEURS = "utilisateurs";
    private static final String PAGE_PARAMETRES = "parametres";

    // ─── Window dimensions ───
    private static final int SIDEBAR_WIDTH = 196;
    private static final int FALLBACK_MIN_WIDTH = 1024;
    private static final int FALLBACK_MIN_HEIGHT = 680;

    private AppSidebar sidebar;
    private AppMainPanel mainPanel;
    private final AuthService authService = new AuthService();

    // Map des panneaux instanciés à la demande (Lazy Loading)
    private final Map<String, JComponent> panelsMap = new HashMap<>();

    private Runnable onLogout;

    public MainFrame() {
        initUI();
    }

    public void setOnLogout(Runnable callback) {
        this.onLogout = callback;
    }

    private void initUI() {
        setTitle("E-PHARMACIE — Gestion de Pharmacie");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // ─── Build navigation sections ───
        List<NavSection> sections = buildNavSections();

        // ─── Main panel (global search bar + card layout for pages) ───
        mainPanel = new AppMainPanel();
        registerSearchPlaceholders();

        // Register the dashboard page eagerly
        JComponent dashboardPanel = createPanel(PAGE_DASHBOARD);
        if (dashboardPanel != null) {
            panelsMap.put(PAGE_DASHBOARD, dashboardPanel);
            mainPanel.addPage(PAGE_DASHBOARD, dashboardPanel);
        }
        mainPanel.showPage(PAGE_DASHBOARD);

        // ─── Sidebar ───
        sidebar = new AppSidebar(
                sections,
                PAGE_DASHBOARD,
                this::handleNavigation,
                this::handleLogout
        );

        // ─── Window layout ───
        setLayout(new MigLayout(
                "insets 0, fill, gap 0",
                "[" + SIDEBAR_WIDTH + "!, shrink 0][grow, fill, 0::]",
                "[grow, fill]"
        ));

        add(sidebar, "cell 0 0, w " + SIDEBAR_WIDTH + "!, growy, shrink 0");
        add(mainPanel, "cell 1 0, grow, wmin 0");

        // ─── Screen-adaptive window configuration ───
        Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(
                Math.min(FALLBACK_MIN_WIDTH, screenBounds.width),
                Math.min(FALLBACK_MIN_HEIGHT, screenBounds.height)
        ));
        setSize(new Dimension(
                (int) (screenBounds.width * 0.92),
                (int) (screenBounds.height * 0.92)
        ));
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);

        // Trigger initial data load
        rafraichirDonneesPanel(PAGE_DASHBOARD, dashboardPanel);
    }

    /**
     * Builds navigation sections with RBAC: hides admin sections for non-ADMIN users.
     */
    private List<NavSection> buildNavSections() {
        List<NavSection> sections = new ArrayList<>();

        sections.add(new NavSection(
                "Analyse",
                List.of(new NavItem(PAGE_DASHBOARD, "Tableau de bord"))
        ));

        sections.add(new NavSection(
                "Catalogue",
                List.of(new NavItem(PAGE_MEDICAMENTS, "Médicaments"))
        ));

        sections.add(new NavSection(
                "Gestion des stocks",
                List.of(new NavItem(PAGE_STOCK, "Stock & Lots"))
        ));

        sections.add(new NavSection(
                "Gestion des tiers",
                List.of(
                        new NavItem(PAGE_CLIENTS, "Clients"),
                        new NavItem(PAGE_FOURNISSEURS, "Fournisseurs")
                )
        ));

        sections.add(new NavSection(
                "Documents commerciaux",
                List.of(
                        new NavItem(PAGE_APPROVISIONNEMENTS, "Approvisionnements"),
                        new NavItem(PAGE_VENTES, "Ventes")
                )
        ));

        // Administration section: only visible for ADMIN users
        if (AccessControl.hasRole("ADMIN")) {
            sections.add(new NavSection(
                    "Administration",
                    List.of(
                            new NavItem(PAGE_UTILISATEURS, "Utilisateurs"),
                            new NavItem(PAGE_PARAMETRES, "Paramètres")
                    )
            ));
        }

        return sections;
    }

    /**
     * Handles sidebar navigation with lazy loading and RBAC.
     */
    private void handleNavigation(NavItem item) {
        String pageId = item.id();

        // RBAC check for admin pages
        if (PAGE_UTILISATEURS.equals(pageId) || PAGE_PARAMETRES.equals(pageId)) {
            if (!AccessControl.hasRole("ADMIN")) {
                JOptionPane.showMessageDialog(
                        this,
                        "Accès refusé : cette section est réservée aux administrateurs.",
                        "Contrôle d'accès",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }
        }

        // Lazy loading
        JComponent panel = panelsMap.get(pageId);
        if (panel == null) {
            panel = createPanel(pageId);
            if (panel != null) {
                panelsMap.put(pageId, panel);
                mainPanel.addPage(pageId, panel);
            }
        }

        if (panel != null) {
            mainPanel.showPage(pageId);
            rafraichirDonneesPanel(pageId, panel);
        }
    }

    private void registerSearchPlaceholders() {
        mainPanel.setSearchPlaceholder(PAGE_DASHBOARD,
                "Recherche globale (médicaments, clients, ventes)...", true);
        mainPanel.setSearchPlaceholder(PAGE_MEDICAMENTS,
                "Rechercher un médicament (nom commercial, DCI, code-barres, catégorie)...", true);
        mainPanel.setSearchPlaceholder(PAGE_STOCK,
                "Rechercher un lot (n° lot, médicament)...", true);
        mainPanel.setSearchPlaceholder(PAGE_CLIENTS,
                "Rechercher un client (nom, prénom, téléphone)...", true);
        mainPanel.setSearchPlaceholder(PAGE_FOURNISSEURS,
                "Rechercher un fournisseur (nom, téléphone, email)...", true);
        mainPanel.setSearchPlaceholder(PAGE_APPROVISIONNEMENTS,
                "Rechercher un approvisionnement (fournisseur, statut, N°)...", true);
        mainPanel.setSearchPlaceholder(PAGE_VENTES,
                "Rechercher une vente (client, paiement, statut, N°)...", true);
        mainPanel.setSearchPlaceholder(PAGE_UTILISATEURS,
                "Rechercher un utilisateur (nom, login, rôle)...", true);
        mainPanel.setSearchPlaceholder(PAGE_PARAMETRES,
                "Paramètres du système", false);
    }

    /**
     * Factory method: creates the panel for the given page ID.
     */
    private JComponent createPanel(String pageId) {
        logger.debug("Instanciation paresseuse du panneau : {}", pageId);
        return switch (pageId) {
            case PAGE_DASHBOARD -> new DashboardPanel();
            case PAGE_MEDICAMENTS -> new MedicamentPanel();
            case PAGE_STOCK -> new StockLotPanel();
            case PAGE_CLIENTS -> new ClientPanel();
            case PAGE_FOURNISSEURS -> new FournisseurPanel();
            case PAGE_VENTES -> new VentePanel();
            case PAGE_APPROVISIONNEMENTS -> new ApprovisionnementPanel();
            case PAGE_UTILISATEURS -> new UtilisateurPanel();
            case PAGE_PARAMETRES -> new ParametresPanel();
            default -> null;
        };
    }

    /**
     * Triggers async data refresh on the active panel.
     */
    private void rafraichirDonneesPanel(String pageId, JComponent panel) {
        if (panel == null) return;
        try {
            switch (pageId) {
                case PAGE_DASHBOARD -> ((DashboardPanel) panel).chargerDonnees();
                case PAGE_MEDICAMENTS -> ((MedicamentPanel) panel).chargerDonnees();
                case PAGE_STOCK -> ((StockLotPanel) panel).chargerDonnees();
                case PAGE_CLIENTS -> ((ClientPanel) panel).chargerDonnees();
                case PAGE_FOURNISSEURS -> ((FournisseurPanel) panel).chargerDonnees();
                case PAGE_VENTES -> ((VentePanel) panel).chargerDonnees();
                case PAGE_APPROVISIONNEMENTS -> ((ApprovisionnementPanel) panel).chargerDonnees();
                case PAGE_UTILISATEURS -> ((UtilisateurPanel) panel).chargerDonnees();
                case PAGE_PARAMETRES -> ((ParametresPanel) panel).chargerDonnees();
            }
        } catch (Exception e) {
            logger.error("Erreur lors du rafraîchissement du panneau '{}' : {}", pageId, e.getMessage(), e);
        }
    }

    /**
     * Handles logout with confirmation.
     */
    private void handleLogout() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Voulez-vous vraiment vous déconnecter ?",
                "Déconnexion",
                JOptionPane.YES_NO_OPTION
        );
        if (choice == JOptionPane.YES_OPTION) {
            authService.deconnecter();
            if (onLogout != null) {
                onLogout.run();
            }
        }
    }
}
