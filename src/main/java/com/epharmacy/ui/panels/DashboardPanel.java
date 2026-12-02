package com.epharmacy.ui.panels;

import com.epharmacy.dao.ClientDAO;
import com.epharmacy.model.Lot;
import com.epharmacy.model.Medicament;
import com.epharmacy.service.MedicamentService;
import com.epharmacy.service.StockService;
import com.epharmacy.service.VenteService;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.AppBadge;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.KPICard;
import com.epharmacy.ui.components.scrollbar.AppScrollPane;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import com.epharmacy.util.ThemeManager;
import com.epharmacy.util.ValidationUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Locale;

/**
 * Panneau du Tableau de Bord (Dashboard) avec KPIs et alertes.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class DashboardPanel extends JPanel implements SearchablePage {

    private KPICard cardMedicaments, cardClients, cardVentes, cardCA;
    private JPanel alertesPanel;
    private AppScrollPane scrollAlertes;
    private JLabel alertTitle, expiTitle;
    private AppTable expirationTable;
    private List<Medicament> allAlertes = List.of();
    private List<Lot> allLotsExp = List.of();
    private String globalSearchQuery = "";
    private final Runnable themeListener = this::rafraichirCouleursTheme;

    private final MedicamentService medicamentService = new MedicamentService();
    private final VenteService venteService = new VenteService();
    private final ClientDAO clientDAO = new ClientDAO();
    private final StockService stockService = new StockService();

    public DashboardPanel() {
        initUI();
        chargerDonnees();
        // Rafraîchit les couleurs des composants statiques lors d'un changement de thème
        ThemeManager.addThemeChangeListener(themeListener);
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Tableau de bord",
                "Vue d'ensemble de l'activité de votre pharmacie.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[]10[]16[]10[grow, fill]")
        );

        // KPI Cards
        JPanel cardsPanel = new JPanel(new MigLayout(
                "insets 0, fillx, gap 12",
                "[grow, fill, 0::][grow, fill, 0::][grow, fill, 0::][grow, fill, 0::]",
                "[]"
        ));
        cardsPanel.setOpaque(false);
        cardMedicaments = new KPICard("\uD83D\uDC8A", "Total Médicaments", "0", AppColors.mainColor());
        cardClients = new KPICard("\uD83D\uDC65", "Total Clients", "0", AppColors.success());
        cardVentes = new KPICard("\uD83D\uDED2", "Total Ventes", "0", AppColors.warning());
        cardCA = new KPICard("\uD83D\uDCB0", "Chiffre d'Affaires", "0.00 DH", new Color(139, 92, 246));
        cardsPanel.add(cardMedicaments, "grow, wmin 0");
        cardsPanel.add(cardClients, "grow, wmin 0");
        cardsPanel.add(cardVentes, "grow, wmin 0");
        cardsPanel.add(cardCA, "grow, wmin 0");
        body.add(cardsPanel, "growx, wmin 0, wrap");

        // Alertes Stock
        alertTitle = new JLabel("Alertes Stock Faible");
        alertTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 16f));
        alertTitle.setForeground(AppColors.danger());
        body.add(alertTitle, "wrap");

        alertesPanel = new JPanel(new MigLayout("wrap, insets 8, gapy 8", "[grow, fill, 0::]", ""));
        alertesPanel.setOpaque(true);
        alertesPanel.setBackground(AppColors.lightElement());

        scrollAlertes = new AppScrollPane(alertesPanel);
        scrollAlertes.getViewport().setBackground(AppColors.lightElement());

        JPanel alertCard = AppUIUtils.createCardPanel(new MigLayout("fill, insets 4", "[grow, fill, 0::]", "[grow, fill]"));
        alertCard.add(scrollAlertes, "grow");
        body.add(alertCard, "growx, wmin 0, h 120:145:170, wrap");

        // Lots expiration
        expiTitle = new JLabel("Lots Proches de Péremption (90 jours)");
        expiTitle.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 16f));
        expiTitle.setForeground(AppColors.warning());
        body.add(expiTitle, "wrap");

        expirationTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Médicament", "N° Lot", "Date Expiration", "Qté Restante"
        ));
        AppUIUtils.setColumnWidths(expirationTable, 55, 220, 130, 130, 110);
        AppUIUtils.preserveSelectionOnClicks(expirationTable);
        body.add(expirationTable, "grow, push, wmin 0, h 0::");
    }

    @Override
    public void onGlobalSearch(String query) {
        this.globalSearchQuery = query != null ? query.trim() : "";
        rafraichirAlertes();
        rafraichirTableExpiration();
    }

    @Override
    public void clearSearchFilter() {
        this.globalSearchQuery = "";
    }

    public void chargerDonnees() {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            int nbMed, nbClients, nbVentes;
            double ca;
            List<Medicament> alertes;
            List<Lot> lotsExp;

            @Override
            protected Void doInBackground() {
                try {
                    nbMed = medicamentService.getNombreTotal();
                    nbClients = clientDAO.count();
                    nbVentes = venteService.getNombreVentes();
                    ca = venteService.getChiffreAffaires();
                    alertes = medicamentService.getAlertesStock();
                    lotsExp = stockService.getLotsExpirationProche();
                } catch (Exception e) {
                    e.printStackTrace();
                }
                return null;
            }

            @Override
            protected void done() {
                cardMedicaments.updateValue(String.valueOf(nbMed));
                cardClients.updateValue(String.valueOf(nbClients));
                cardVentes.updateValue(String.valueOf(nbVentes));
                cardCA.updateValue(ValidationUtils.formatPrice(ca));

                allAlertes = alertes != null ? alertes : List.of();
                rafraichirAlertes();

                allLotsExp = lotsExp != null ? lotsExp : List.of();
                rafraichirTableExpiration();
            }
        };
        worker.execute();
    }

    private void rafraichirAlertes() {
        if (alertesPanel == null) {
            return;
        }
        List<Medicament> filtered = allAlertes;
        if (globalSearchQuery != null && !globalSearchQuery.isBlank()) {
            String kw = globalSearchQuery.toLowerCase(Locale.ROOT);
            filtered = allAlertes.stream()
                    .filter(m -> (m.getNomCommercial() != null && m.getNomCommercial().toLowerCase(Locale.ROOT).contains(kw))
                            || (m.getDci() != null && m.getDci().toLowerCase(Locale.ROOT).contains(kw))
                            || (m.getCategorie() != null && m.getCategorie().toLowerCase(Locale.ROOT).contains(kw)))
                    .toList();
        }
        alertesPanel.removeAll();
        if (filtered.isEmpty()) {
            JPanel emptyRow = new JPanel(new MigLayout("insets 8 12 8 12", "[]", "[]"));
            emptyRow.setOpaque(false);
            String msg = allAlertes.isEmpty() ? "Aucune alerte de stock" : "Aucune alerte correspondante";
            emptyRow.add(new AppBadge(msg, allAlertes.isEmpty() ? AppColors.success() : AppColors.warning()));
            alertesPanel.add(emptyRow, "growx");
        } else {
            for (Medicament m : filtered) {
                JPanel row = new JPanel(new MigLayout("insets 8 12 8 12", "[grow][]", "[]"));
                row.setOpaque(true);
                row.setBackground(AppColors.mainBg());
                row.setBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, AppColors.danger()));

                String dci = (m.getDci() != null && !m.getDci().isBlank()) ? " (" + m.getDci() + ")" : "";
                JLabel name = new JLabel(m.getNomCommercial() + dci);
                name.setFont(AppFonts.get(AppFonts.Weight.SEMIBOLD, 13f));
                name.setForeground(AppColors.mainText());

                AppBadge badge = new AppBadge(
                        "Stock : " + m.getQuantiteDisponible() + " / Seuil : " + m.getSeuilMinimal(),
                        AppColors.danger()
                );
                badge.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 12f));

                row.add(name, "growx");
                row.add(badge);
                alertesPanel.add(row, "growx");
            }
        }
        alertesPanel.revalidate();
        alertesPanel.repaint();
    }

    private void rafraichirTableExpiration() {
        List<Lot> filtered = allLotsExp;
        if (!globalSearchQuery.isBlank()) {
            String kw = globalSearchQuery.toLowerCase(Locale.ROOT);
            filtered = allLotsExp.stream()
                    .filter(l -> (l.getNomMedicament() != null && l.getNomMedicament().toLowerCase(Locale.ROOT).contains(kw))
                            || (l.getNumeroLot() != null && l.getNumeroLot().toLowerCase(Locale.ROOT).contains(kw)))
                    .toList();
        }
        Object[][] data = filtered.stream().map(l -> new Object[]{
                l.getIdLot(), l.getNomMedicament(), l.getNumeroLot(),
                ValidationUtils.formatDate(l.getDateExpiration()), l.getQuantiteRestante()
        }).toArray(Object[][]::new);
        AppUIUtils.setTableData(expirationTable, data);
    }

    /**
     * Rafraîchit les couleurs des composants statiques (alertesPanel, lignes d'alerte)
     * lors d'un changement de thème à chaud.
     */
    private void rafraichirCouleursTheme() {
        if (UIManager.getColor("EPharmacy.lightElement") == null) {
            return;
        }
        if (alertTitle != null) {
            alertTitle.setForeground(AppColors.danger());
        }
        if (expiTitle != null) {
            expiTitle.setForeground(AppColors.warning());
        }
        if (alertesPanel != null) {
            alertesPanel.setBackground(AppColors.lightElement());
        }
        if (scrollAlertes != null) {
            scrollAlertes.getViewport().setBackground(AppColors.lightElement());
        }
        // Redessine les lignes d'alerte en réappliquant les couleurs dynamiques
        rafraichirAlertes();
        revalidate();
        repaint();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        rafraichirCouleursTheme();
    }

    @Override
    public void removeNotify() {
        super.removeNotify();
        ThemeManager.removeThemeChangeListener(themeListener);
    }
}
