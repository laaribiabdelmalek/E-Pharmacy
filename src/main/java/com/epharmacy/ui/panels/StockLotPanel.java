package com.epharmacy.ui.panels;

import com.epharmacy.model.Lot;
import com.epharmacy.service.StockService;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.table.AppTable;
import com.epharmacy.ui.layout.SearchablePage;
import com.epharmacy.util.ValidationUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.util.List;
import java.util.Locale;

/**
 * Panneau de gestion du Stock et traçabilité des Lots.
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class StockLotPanel extends JPanel implements SearchablePage {

    private AppTable stockTable;
    private JCheckBox cbExpirationProche, cbExpires;
    private String globalSearchQuery = "";
    private final StockService stockService = new StockService();

    public StockLotPanel() {
        initUI();
        chargerDonnees();
    }

    private void initUI() {
        JPanel body = AppUIUtils.wrapWithAppPage(
                this,
                "Stock & Lots",
                "Suivez l'état des stocks et la traçabilité des lots de médicaments.",
                new MigLayout("fill, insets 0, hidemode 3", "[grow, fill, 0::]", "[]16[grow, fill]")
        );

        JPanel filterCard = AppUIUtils.createCardPanel(new MigLayout("insets 12 16 12 16", "[]20[]push", "[]"));
        cbExpirationProche = new JCheckBox("Expiration proche (90j)");
        AppUIUtils.styleCheckBox(cbExpirationProche);
        cbExpirationProche.addActionListener(e -> {
            cbExpires.setSelected(false);
            chargerDonnees();
        });

        cbExpires = new JCheckBox("Lots expirés");
        AppUIUtils.styleCheckBox(cbExpires);
        cbExpires.addActionListener(e -> {
            cbExpirationProche.setSelected(false);
            chargerDonnees();
        });

        filterCard.add(cbExpirationProche);
        filterCard.add(cbExpires);
        body.add(filterCard, "growx, wrap");

        stockTable = new AppTable(AppUIUtils.createReadOnlyModel(
                "ID", "Médicament", "N° Lot", "Date Expiration", "Qté Initiale", "Qté Restante", "Statut"
        ));
        AppUIUtils.setColumnWidths(stockTable, 55, 210, 120, 125, 95, 95, 130);
        AppUIUtils.installBadgeColumn(stockTable, 6, AppUIUtils::statusColor);
        AppUIUtils.preserveSelectionOnClicks(stockTable);
        body.add(stockTable, "grow, push, wmin 0, h 0::");
    }

    @Override
    public void onGlobalSearch(String query) {
        this.globalSearchQuery = query != null ? query.trim() : "";
        chargerDonnees();
    }

    @Override
    public void clearSearchFilter() {
        this.globalSearchQuery = "";
    }

    public void chargerDonnees() {
        List<Lot> data;
        if (cbExpires.isSelected()) {
            data = stockService.getLotsExpires();
        } else if (cbExpirationProche.isSelected()) {
            data = stockService.getLotsExpirationProche();
        } else {
            data = stockService.getTousLesLots();
        }

        if (!globalSearchQuery.isBlank()) {
            String kw = globalSearchQuery.toLowerCase(Locale.ROOT);
            data = data.stream()
                    .filter(l -> (l.getNomMedicament() != null && l.getNomMedicament().toLowerCase(Locale.ROOT).contains(kw))
                            || (l.getNumeroLot() != null && l.getNumeroLot().toLowerCase(Locale.ROOT).contains(kw)))
                    .toList();
        }

        AppUIUtils.setTableData(stockTable, data.stream().map(l -> {
            String statut;
            if (l.isExpire()) statut = "Expiré";
            else if (l.isProcheExpiration()) statut = "Bientôt expiré";
            else statut = "Valide";
            return new Object[]{
                    l.getIdLot(), l.getNomMedicament(), l.getNumeroLot(),
                    ValidationUtils.formatDate(l.getDateExpiration()),
                    l.getQuantiteInitiale(), l.getQuantiteRestante(), statut
            };
        }).toArray(Object[][]::new));
    }
}
