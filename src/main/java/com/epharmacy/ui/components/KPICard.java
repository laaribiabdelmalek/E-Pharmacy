package com.epharmacy.ui.components;

import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Carte KPI (Key Performance Indicator) pour le tableau de bord.
 * <p>
 * Affiche un indicateur clé avec :
 * <ul>
 *   <li>Une icône (emoji/Unicode) à gauche dans un cercle coloré</li>
 *   <li>Un titre descriptif en texte secondaire</li>
 *   <li>Une valeur en texte gras grand</li>
 *   <li>Un sous-titre optionnel</li>
 *   <li>Effet de bordure arrondie avec ligne d'accent</li>
 * </ul>
 * </p>
 *
 * @author E-PHARMACIE
 * @version 2.0
 */
public class KPICard extends JPanel {

    /** Label de la valeur principale */
    private final JLabel valueLabel;

    /** Label du titre */
    private final JLabel titleLabel;

    /** Label du sous-titre optionnel */
    private final JLabel subtitleLabel;

    /** Couleur d'accent de la carte */
    private final Color accentColor;

    /** Rayon des coins arrondis */
    private static final int ARC_RADIUS = 16;

    /**
     * Construit une carte KPI.
     *
     * @param icon        l'icône emoji ou Unicode
     * @param title       le titre descriptif
     * @param value       la valeur à afficher
     * @param accentColor la couleur d'accent pour l'icône et la bordure
     */
    public KPICard(String icon, String title, String value, Color accentColor) {
        this.accentColor = accentColor;
        setLayout(new MigLayout("insets 14 16 14 16", "[]12[grow, 0::]", "[]2[]2[]"));
        setOpaque(false);
        setMinimumSize(new Dimension(150, 88));
        setPreferredSize(new Dimension(190, 96));

        // Panneau d'icône circulaire
        JPanel iconPanel = createIconPanel(icon);
        add(iconPanel, "spany 3, ay center");

        // Titre
        titleLabel = new JLabel(title);
        titleLabel.setFont(AppFonts.get(AppFonts.Weight.MEDIUM, 12f));
        titleLabel.setForeground(AppColors.secondaryText());
        add(titleLabel, "wrap");

        // Valeur
        valueLabel = new JLabel(value);
        valueLabel.setFont(AppFonts.get(AppFonts.Weight.BOLD, 21f));
        valueLabel.setForeground(AppColors.mainText());
        add(valueLabel, "wrap");

        // Sous-titre
        subtitleLabel = new JLabel();
        subtitleLabel.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 12f));
        subtitleLabel.setForeground(AppColors.secondaryText());
        subtitleLabel.setVisible(false);
        add(subtitleLabel);
    }

    /**
     * Crée le panneau circulaire contenant l'icône.
     *
     * @param icon l'icône à afficher
     * @return le panneau d'icône
     */
    private JPanel createIconPanel(String icon) {
        JPanel iconPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color bgColor = new Color(
                        accentColor.getRed(),
                        accentColor.getGreen(),
                        accentColor.getBlue(),
                        32
                );
                g2.setColor(bgColor);
                int size = Math.min(getWidth(), getHeight());
                g2.fillOval(0, 0, size, size);

                g2.dispose();
            }
        };
        iconPanel.setOpaque(false);
        iconPanel.setPreferredSize(new Dimension(42, 42));
        iconPanel.setLayout(new MigLayout("insets 0, fill", "[center]", "[center]"));

        JLabel iconLabel = new JLabel(icon);
        iconLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 19));
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconPanel.add(iconLabel);

        return iconPanel;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth();
        int height = getHeight();

        // Fond de la carte
        g2.setColor(AppColors.lightElement());
        g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, width - 1f, height - 1f, ARC_RADIUS, ARC_RADIUS));

        // Bordure subtile
        g2.setColor(AppColors.border());
        g2.setStroke(new BasicStroke(1.25f));
        g2.draw(new RoundRectangle2D.Float(0.625f, 0.625f, width - 1.25f, height - 1.25f, ARC_RADIUS, ARC_RADIUS));

        // Ligne d'accent en haut
        g2.setColor(accentColor);
        g2.setStroke(new BasicStroke(3f));
        g2.drawLine(ARC_RADIUS / 2, 2, width - ARC_RADIUS / 2 - 2, 2);

        g2.dispose();
        super.paintComponent(g);
    }

    /**
     * Rafraîchit les couleurs des libellés lors d'un changement de thème
     * (appelé automatiquement par {@link SwingUtilities#updateComponentTreeUI}).
     */
    @Override
    public void updateUI() {
        super.updateUI();
        // titleLabel / valueLabel / subtitleLabel sont null lors du premier appel
        // depuis super() avant que le constructeur ne les ait initialisés.
        if (titleLabel != null) {
            titleLabel.setForeground(AppColors.secondaryText());
        }
        if (valueLabel != null) {
            valueLabel.setForeground(AppColors.mainText());
        }
        if (subtitleLabel != null) {
            // Préserve la couleur si un pourcentage coloré est affiché
            Color cur = subtitleLabel.getForeground();
            Color danger = AppColors.danger();
            Color success = AppColors.success();
            boolean isAccent = cur != null && (cur.equals(danger) || cur.equals(success));
            if (!isAccent) {
                subtitleLabel.setForeground(AppColors.secondaryText());
            }
        }
        repaint();
    }

    /**
     * Met à jour la valeur affichée.
     *
     * @param newValue la nouvelle valeur
     */
    public void updateValue(String newValue) {
        valueLabel.setText(newValue);
    }

    /**
     * Définit un sous-titre sous la valeur.
     *
     * @param subtitle le texte du sous-titre
     */
    public void setSubtitle(String subtitle) {
        if (subtitle != null && !subtitle.isEmpty()) {
            subtitleLabel.setText(subtitle);
            subtitleLabel.setVisible(true);
        } else {
            subtitleLabel.setVisible(false);
        }
    }

    /**
     * Définit une variation en pourcentage (affichée en vert ou rouge).
     *
     * @param percentage la variation (ex: "+5.2%" ou "-3.1%")
     */
    public void setChangePercentage(String percentage) {
        if (percentage != null && !percentage.isEmpty()) {
            boolean positive = percentage.startsWith("+");
            subtitleLabel.setForeground(positive ? AppColors.success() : AppColors.danger());
            subtitleLabel.setText(percentage);
            subtitleLabel.setVisible(true);
        } else {
            subtitleLabel.setVisible(false);
        }
    }
}
