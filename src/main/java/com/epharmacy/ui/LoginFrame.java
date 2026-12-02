package com.epharmacy.ui;

import com.epharmacy.exception.UnauthorizedException;
import com.epharmacy.model.Utilisateur;
import com.epharmacy.service.AuthService;
import com.epharmacy.theme.AppColors;
import com.epharmacy.theme.AppFonts;
import com.epharmacy.ui.components.AppButton;
import com.epharmacy.ui.components.AppUIUtils;
import com.epharmacy.ui.components.icon.AppIcon;
import com.epharmacy.ui.components.input.AppInput;
import com.epharmacy.ui.components.scrollbar.AppScrollPane;
import net.miginfocom.swing.MigLayout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.concurrent.ExecutionException;

/**
 * Fenêtre de connexion sécurisée de l'application E-PHARMACIE.
 * Utilise le design system (AppInput, AppButton, AppFonts, AppColors, logo.svg).
 * Gère l'affichage des messages de verrouillage temporaire et l'inactivité du compte.
 *
 * @author E-PHARMACIE
 * @version 4.0
 */
public class LoginFrame extends JFrame {

    private static final Logger logger = LoggerFactory.getLogger(LoginFrame.class);

    private AppInput<JTextField> loginInput;
    private JPasswordField tfPassword;
    private JLabel lblError;
    private final AuthService authService = new AuthService();
    private Runnable onLoginSuccess;

    public LoginFrame() {
        initUI();
    }

    public void setOnLoginSuccess(Runnable callback) {
        this.onLoginSuccess = callback;
    }

    private void initUI() {
        setTitle("E-PHARMACIE — Connexion");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int initialWidth = Math.min(920, (int) (screenBounds.width * 0.85));
        int initialHeight = Math.min(600, (int) (screenBounds.height * 0.88));
        int preferredWidth = Math.min(520, initialWidth);
        setSize(preferredWidth, initialHeight);
        setMinimumSize(new Dimension(Math.min(400, preferredWidth), Math.min(460, initialHeight)));
        setResizable(true);
        setLocationRelativeTo(null);

        JPanel outerPanel = new JPanel(new MigLayout("fill, insets 24", "[grow, center]", "[grow, center]"));
        outerPanel.setBackground(AppColors.lightElement());

        JPanel mainPanel = new JPanel(new MigLayout(
                "fillx, insets 8, wrap 1",
                "[grow, fill, 0::]",
                "[]10[]18[]12[]12[]12[]"
        ));
        mainPanel.setOpaque(false);

        // ─── Logo + Brand ───
        JPanel brandPanel = new JPanel(new MigLayout(
                "insets 0, gap 0",
                "[28!]12[pref]",
                "[center]"
        ));
        brandPanel.setOpaque(false);

        JLabel logo = new JLabel(
                new AppIcon("/com/epharmacy/icons/logo.svg", 28, 28)
        );
        brandPanel.add(logo, "cell 0 0");

        JLabel brandName = new JLabel("E-PHARMACIE");
        brandName.setFont(AppFonts.get(AppFonts.Weight.BOLD, 24));
        brandName.setForeground(AppColors.mainText());
        brandPanel.add(brandName, "cell 1 0");

        mainPanel.add(brandPanel, "center, wrap");

        // ─── Subtitle ───
        JLabel subtitle = new JLabel("Système de Gestion de Pharmacie");
        subtitle.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13));
        subtitle.setForeground(AppColors.secondaryText());
        subtitle.setHorizontalAlignment(SwingConstants.CENTER);
        mainPanel.add(subtitle, "center, wrap 12");

        // ─── Login field (AppInput) ───
        loginInput = AppInput.textField("Identifiant", "Entrez votre identifiant...");
        mainPanel.add(loginInput, "growx, wmin 110, hmin 54, wrap");

        // ─── Password field (styled to match AppInput) ───
        tfPassword = new JPasswordField();
        tfPassword.putClientProperty("JTextField.placeholderText", "Entrez votre mot de passe...");
        JPanel passwordPanel = AppUIUtils.createLabeledPasswordField("Mot de passe", tfPassword);
        mainPanel.add(passwordPanel, "growx, wmin 110, hmin 54, wrap");

        // ─── Error label ───
        lblError = new JLabel(" ");
        lblError.setForeground(AppColors.danger());
        lblError.setFont(AppFonts.get(AppFonts.Weight.REGULAR, 13));
        lblError.setHorizontalAlignment(SwingConstants.CENTER);
        mainPanel.add(lblError, "center, growx, wrap");

        // ─── Login button (AppButton) ───
        AppButton btnLogin = new AppButton("Se connecter", AppButton.Type.PRIMARY_ACTION);
        btnLogin.addActionListener(e -> attemptLogin());
        mainPanel.add(btnLogin, "growx, h 40!, wrap");

        outerPanel.add(mainPanel, "growx, wmax 420");

        AppScrollPane scrollPane = new AppScrollPane(outerPanel);
        scrollPane.getViewport().setBackground(AppColors.lightElement());
        outerPanel.addPropertyChangeListener("UI", evt -> {
            if (UIManager.getColor("EPharmacy.lightElement") != null) {
                outerPanel.setBackground(AppColors.lightElement());
                scrollPane.getViewport().setBackground(AppColors.lightElement());
                brandName.setForeground(AppColors.mainText());
                subtitle.setForeground(AppColors.secondaryText());
            }
        });
        setContentPane(scrollPane);

        getRootPane().registerKeyboardAction(
            e -> attemptLogin(),
            KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0),
            JComponent.WHEN_IN_FOCUSED_WINDOW
        );
    }

    private void attemptLogin() {
        String login = loginInput.getInput().getText().trim();
        String password = new String(tfPassword.getPassword());

        if (login.isEmpty() || password.isEmpty()) {
            lblError.setForeground(AppColors.danger());
            lblError.setText("Veuillez renseigner tous les champs.");
            return;
        }

        lblError.setText("Connexion en cours...");
        lblError.setForeground(AppColors.secondaryText());

        SwingWorker<Utilisateur, Void> worker = new SwingWorker<>() {
            @Override
            protected Utilisateur doInBackground() {
                return authService.authentifier(login, password);
            }

            @Override
            protected void done() {
                try {
                    Utilisateur user = get();
                    if (user != null) {
                        lblError.setText(" ");
                        if (onLoginSuccess != null) {
                            onLoginSuccess.run();
                        }
                    } else {
                        lblError.setForeground(AppColors.danger());
                        lblError.setText("Identifiant ou mot de passe incorrect.");
                        tfPassword.setText("");
                        tfPassword.requestFocus();
                    }
                } catch (ExecutionException ex) {
                    lblError.setForeground(AppColors.danger());
                    Throwable cause = ex.getCause();
                    if (cause instanceof UnauthorizedException) {
                        lblError.setText("<html><center>" + cause.getMessage() + "</center></html>");
                    } else {
                        logger.error("Erreur technique lors de la connexion : {}", ex.getMessage(), ex);
                        lblError.setText("Erreur de connexion à la base de données.");
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    lblError.setText("Opération interrompue.");
                }
            }
        };
        worker.execute();
    }
}
