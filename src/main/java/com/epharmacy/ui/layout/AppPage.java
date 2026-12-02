package com.epharmacy.ui.layout;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.util.Objects;

public class AppPage extends JPanel {

    // =========================================================
    // PAGE HEADER
    // =========================================================

    private static final float TITLE_FONT_SIZE = 22f;
    private static final float DESCRIPTION_FONT_SIZE = 13f;

    private static final int TITLE_DESCRIPTION_GAP = 4;
    private static final int HEADER_CONTENT_GAP = 16;

    // =========================================================
    // PAGE CONTENT
    // =========================================================

    private static final int CONTENT_ITEMS_GAP = 14;

    private final JPanel contentPanel;
    private JLabel titleLabel;
    private JLabel descriptionLabel;


    // =========================================================
    // CONSTRUCTOR
    // =========================================================

    // Use this constructor when the page has no description.
    public AppPage(String title) {
        this(title, null);
    }


    // Use this constructor when the page has a description.
    public AppPage(String title, String description) {

        super(new MigLayout(
                "insets 0, fill, gap 0",
                "[grow, fill, 0::]",
                "[pref!][grow, fill]"
        ));

        Objects.requireNonNull(title, "Page title cannot be null");

        setOpaque(false);


        // -----------------------------------------------------
        // Page header
        // -----------------------------------------------------

        JPanel header = buildHeader(title, description);

        add(
                header,
                "cell 0 0, growx, gapbottom "
                        + HEADER_CONTENT_GAP + "px"
        );


        // -----------------------------------------------------
        // Page-specific content
        // -----------------------------------------------------

        contentPanel = new JPanel(new MigLayout(
                "insets 0, fill, hidemode 3, wrap 1, gapy "
                        + CONTENT_ITEMS_GAP + "px",
                "[grow, fill, 0::]",
                "[grow, fill]"
        ));

        contentPanel.setOpaque(false);

        add(
                contentPanel,
                "cell 0 1, grow"
        );
    }


    // =========================================================
    // HEADER
    // =========================================================

    private JPanel buildHeader(String title, String description) {

        JPanel header = new JPanel(new MigLayout(
                "insets 0, fillx, wrap 1, gapy "
                        + TITLE_DESCRIPTION_GAP + "px",
                "[grow, fill, 0::]"
        ));

        header.setOpaque(false);


        // Page title.
        titleLabel = new JLabel(title);

        titleLabel.setFont(
                AppFonts.get(
                        AppFonts.Weight.SEMIBOLD,
                        TITLE_FONT_SIZE
                )
        );

        titleLabel.setForeground(AppColors.mainText());

        header.add(titleLabel, "growx");


        // Optional page description.
        if (description != null && !description.isBlank()) {

            descriptionLabel = new JLabel(description);

            descriptionLabel.setFont(
                    AppFonts.get(
                            AppFonts.Weight.REGULAR,
                            DESCRIPTION_FONT_SIZE
                    )
            );

            descriptionLabel.setForeground(
                    AppColors.secondaryText()
            );

            header.add(descriptionLabel, "growx");
        }

        return header;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (UIManager.getColor("EPharmacy.mainText") == null) {
            return;
        }
        if (titleLabel != null) {
            titleLabel.setForeground(AppColors.mainText());
        }
        if (descriptionLabel != null) {
            descriptionLabel.setForeground(AppColors.secondaryText());
        }
    }


    // =========================================================
    // CONTENT ACCESS
    // =========================================================

    public JPanel getContentPanel() {
        return contentPanel;
    }
}