package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import com.allocamion.model.Role;
import com.allocamion.model.Utilisateur;
import com.allocamion.service.MockDataStore;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.util.Optional;

public class LoginController {

    @FXML private HBox loginRoot;
    @FXML private StackPane brandPane;
    @FXML private VBox loginCard;
    @FXML private StackPane compactLogoBox;
    @FXML private TextField loginField;
    @FXML private PasswordField passwordField;
    @FXML private TextField visiblePasswordField;
    @FXML private StackPane userIconSlot;
    @FXML private StackPane lockIconSlot;
    @FXML private Button togglePasswordBtn;
    @FXML private Button loginSubmitBtn;
    @FXML private Button btnRoleAdmin;
    @FXML private Button btnRoleGestion;
    @FXML private Button btnRoleLogistique;
    @FXML private Button btnRoleFinance;
    @FXML private Label errorLabel;

    private boolean passwordVisible = false;

    @FXML
    public void initialize() {
        loginField.setText("admin");
        passwordField.setText("allocamion2026");

        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        userIconSlot.getChildren().setAll(UiIcons.coloredIcon("user", "#64748B"));
        lockIconSlot.getChildren().setAll(UiIcons.coloredIcon("lock", "#64748B"));
        togglePasswordBtn.setGraphic(UiIcons.coloredIcon("eye", "#226C65"));
        togglePasswordBtn.setTooltip(new Tooltip("Afficher / masquer le mot de passe"));
        loginSubmitBtn.setGraphic(UiIcons.whiteIcon("lock"));
        loginSubmitBtn.setGraphicTextGap(10);

        setupRoleButton(btnRoleAdmin, "roles", "Connexion rapide : Administrateur");
        setupRoleButton(btnRoleGestion, "clients", "Connexion rapide : Agent de gestion");
        setupRoleButton(btnRoleLogistique, "vehicules", "Connexion rapide : Resp. logistique");
        setupRoleButton(btnRoleFinance, "paiements", "Connexion rapide : Agent financier");
        highlightActiveRole(btnRoleAdmin);

        loginRoot.widthProperty().addListener((obs, oldW, newW) -> applyResponsiveLayout(newW.doubleValue()));
        applyResponsiveLayout(loginRoot.getWidth() > 0 ? loginRoot.getWidth() : 1080);

        UiAnimations.fadeSlideIn(loginCard, 14, 240);
    }

    @FXML
    private void handleForgotPassword() {
        ModuleViews.showInfo("Réinitialisation du mot de passe",
                "Contactez l'administrateur ALLÔCAMION pour réinitialiser votre accès.\nCompte démo : admin / allocamion2026");
    }

    @FXML
    private void handleTogglePassword() {
        passwordVisible = !passwordVisible;
        visiblePasswordField.setVisible(passwordVisible);
        visiblePasswordField.setManaged(passwordVisible);
        passwordField.setVisible(!passwordVisible);
        passwordField.setManaged(!passwordVisible);

        togglePasswordBtn.setGraphic(UiIcons.coloredIcon(passwordVisible ? "eye-off" : "eye", "#17524E"));
        TextField activeField = passwordVisible ? visiblePasswordField : passwordField;
        activeField.requestFocus();
        activeField.positionCaret(activeField.getText().length());
    }

    private void applyResponsiveLayout(double width) {
        boolean showBrand = width >= 820;
        brandPane.setVisible(showBrand);
        brandPane.setManaged(showBrand);
        compactLogoBox.setVisible(!showBrand);
        compactLogoBox.setManaged(!showBrand);
    }

    @FXML
    private void handleLogin() {
        String login = loginField.getText() != null ? loginField.getText().trim() : "";
        String password = passwordField.getText() != null ? passwordField.getText() : "";

        if (login.isEmpty() || password.isEmpty()) {
            showError("Veuillez renseigner votre identifiant et votre mot de passe.");
            return;
        }

        MockDataStore store = MockDataStore.getInstance();
        if (!store.isPostgresConnected()) {
            showError("Connexion PostgreSQL impossible : "
                    + (store.getConnectionError() != null ? store.getConnectionError() : "vérifiez database.properties"));
            return;
        }
        Optional<Utilisateur> match = store.authenticate(login, password);
        if (match.isEmpty()) {
            showError("Identifiant ou mot de passe incorrect (ou compte inactif).");
            return;
        }

        Utilisateur user = match.get();
        Role role = store.findRoleById(user.getIdRole());
        SessionManager.login(user, role);
        UiAnimations.playTruckSplash(
                "Bienvenue " + user.getPrenom() + " !",
                "Chargement de votre espace ALLÔCAMION...",
                5000,
                AlloCamionApp::showMainView,
                null
        );
    }

    @FXML private void fillAdmin() { fillDemo("admin", btnRoleAdmin); }
    @FXML private void fillGestion() { fillDemo("gestion", btnRoleGestion); }
    @FXML private void fillLogistique() { fillDemo("logistique", btnRoleLogistique); }
    @FXML private void fillFinance() { fillDemo("finance", btnRoleFinance); }

    private void setupRoleButton(Button btn, String iconKey, String tooltipText) {
        if (btn == null) return;
        btn.setGraphic(UiIcons.coloredIcon(iconKey, "#17524E"));
        btn.setGraphicTextGap(9);
        btn.setTooltip(new Tooltip(tooltipText));
        UiAnimations.addHoverLift(btn);
    }

    private void highlightActiveRole(Button activeBtn) {
        for (Button b : new Button[]{btnRoleAdmin, btnRoleGestion, btnRoleLogistique, btnRoleFinance}) {
            if (b != null) {
                b.getStyleClass().remove("demo-chip-active");
            }
        }
        if (activeBtn != null) {
            activeBtn.getStyleClass().add("demo-chip-active");
        }
    }

    private void fillDemo(String login, Button activeBtn) {
        loginField.setText(login);
        passwordField.setText("allocamion2026");
        highlightActiveRole(activeBtn);
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        handleLogin();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
        UiAnimations.playLoginDeniedBrake(message, () -> UiAnimations.shake(loginCard));
    }
}
