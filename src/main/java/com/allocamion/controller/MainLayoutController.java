package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import com.allocamion.model.Utilisateur;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Contrôleur du shell principal aligné sur les maquettes Figma (Écrans 02–25).
 */
public class MainLayoutController {

    @FXML private BorderPane mainRoot;
    @FXML private VBox sidebar;
    @FXML private VBox navMenuBox;
    @FXML private Button logoutBtn;
    @FXML private Label pageTitleLabel;
    @FXML private Label breadcrumbLabel;
    @FXML private TextField globalSearchField;
    @FXML private Label avatarInitials;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;
    @FXML private StackPane contentContainer;

    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private boolean sidebarManuallyToggled = false;

    @FXML
    public void initialize() {
        Utilisateur user = SessionManager.getCurrentUser();
        if (user != null) {
            userNameLabel.setText(user.getPrenom() + " " + user.getNom());
            userRoleLabel.setText(SessionManager.getRoleName().replace("_", " "));
            String init = (user.getPrenom().isEmpty() ? "" : user.getPrenom().substring(0, 1))
                    + (user.getNom().isEmpty() ? "" : user.getNom().substring(0, 1));
            avatarInitials.setText(init.toUpperCase());
        }
        buildNavigationMenu();
        if (logoutBtn != null) {
            logoutBtn.setGraphic(UiIcons.whiteIcon("logout"));
            logoutBtn.setGraphicTextGap(10);
        }
        navigateTo("dashboard");

        mainRoot.widthProperty().addListener((obs, oldW, newW) -> {
            double w = newW.doubleValue();
            if (!sidebarManuallyToggled) {
                setSidebarVisible(w >= 960);
            }
            boolean showSearch = w >= 860;
            globalSearchField.setVisible(showSearch);
            globalSearchField.setManaged(showSearch);
        });
    }

    @FXML
    private void handleToggleSidebar() {
        sidebarManuallyToggled = true;
        setSidebarVisible(!sidebar.isVisible());
    }

    private void setSidebarVisible(boolean visible) {
        sidebar.setVisible(visible);
        sidebar.setManaged(visible);
    }

    private void buildNavigationMenu() {
        navMenuBox.getChildren().clear();
        navButtons.clear();

        addSection("PRINCIPAL");
        addNavItem("dashboard", "Tableau de bord");
        addNavItem("demandes", "Demandes");
        addNavItem("reservations", "Réservations");
        addNavItem("calendrier", "Calendrier");
        addNavItem("prestations", "Suivi des prestations");

        addSection("GESTION");
        addNavItem("clients", "Clients");
        addNavItem("transporteurs", "Transporteurs");
        addNavItem("vehicules", "Véhicules");
        addNavItem("manutentionnaires", "Manutentionnaires");

        addSection("FINANCES");
        addNavItem("devis", "Devis");
        addNavItem("paiements", "Paiements");
        addNavItem("reclamations", "Réclamations");
        addNavItem("stats", "Statistiques");

        if (SessionManager.canAccessModule("utilisateurs")) {
            addSection("ADMINISTRATION");
            addNavItem("utilisateurs", "Utilisateurs");
            addNavItem("roles", "Rôles");
            addNavItem("parametres", "Paramètres");
        }
    }

    private void addSection(String title) {
        Label label = new Label(title);
        label.getStyleClass().add("sidebar-section-label");
        navMenuBox.getChildren().add(label);
    }

    private void addNavItem(String key, String label) {
        if (!SessionManager.canAccessModule(key)) {
            return;
        }
        Button btn = new Button(label);
        btn.getStyleClass().add("nav-btn");
        btn.setGraphic(UiIcons.navIcon(key, false));
        btn.setGraphicTextGap(12);
        btn.setOnAction(e -> navigateTo(key));
        navButtons.put(key, btn);
        navMenuBox.getChildren().add(btn);
    }

    public void navigateTo(String moduleKey) {
        navButtons.forEach((k, btn) -> {
            boolean isActive = k.equals(moduleKey);
            btn.getStyleClass().remove("nav-btn-active");
            if (isActive) {
                btn.getStyleClass().add("nav-btn-active");
            }
            btn.setGraphic(UiIcons.navIcon(k, isActive));
        });

        Node view;
        switch (moduleKey) {
            case "dashboard":
                setHeader("Tableau de bord", "Principal / Tableau de bord");
                view = loadFxml("/fxml/dashboard.fxml");
                break;
            case "demandes":
                setHeader("Liste des demandes", "Principal / Demandes");
                view = ModuleViews.buildDemandesView();
                break;
            case "reservations":
                setHeader("Gestion des réservations", "Principal / Réservations");
                view = ModuleViews.buildReservationsView();
                break;
            case "calendrier":
                setHeader("Calendrier des déménagements", "Principal / Calendrier");
                view = ModuleViews.buildCalendrierView();
                break;
            case "prestations":
                setHeader("Suivi des prestations", "Principal / Suivi des prestations");
                view = ModuleViews.buildPrestationsKanbanView();
                break;
            case "clients":
                setHeader("Liste des clients", "Gestion / Clients");
                view = ModuleViews.buildClientsView();
                break;
            case "transporteurs":
                setHeader("Liste des transporteurs", "Gestion / Transporteurs");
                view = ModuleViews.buildTransporteursView();
                break;
            case "vehicules":
                setHeader("Gestion des véhicules", "Gestion / Véhicules");
                view = ModuleViews.buildVehiculesView();
                break;
            case "manutentionnaires":
                setHeader("Gestion des manutentionnaires", "Gestion / Manutentionnaires");
                view = ModuleViews.buildManutentionnairesView();
                break;
            case "devis":
                setHeader("Gestion des devis", "Finances / Devis");
                view = ModuleViews.buildDevisView();
                break;
            case "paiements":
                setHeader("Gestion des paiements", "Finances / Paiements");
                view = ModuleViews.buildFinanceView();
                break;
            case "reclamations":
                setHeader("Gestion des réclamations", "Finances / Réclamations");
                view = ModuleViews.buildReclamationsView();
                break;
            case "stats":
                setHeader("Statistiques et rapports", "Finances / Statistiques");
                view = ModuleViews.buildStatsView();
                break;
            case "utilisateurs":
                setHeader("Gestion des utilisateurs", "Administration / Utilisateurs");
                view = ModuleViews.buildUsersView();
                break;
            case "roles":
                setHeader("Gestion des rôles", "Administration / Rôles");
                view = ModuleViews.buildRolesView();
                break;
            case "parametres":
                setHeader("Paramètres de l'application", "Administration / Paramètres");
                view = ModuleViews.buildParametresView();
                break;
            default:
                setHeader("Tableau de bord", "Principal / Tableau de bord");
                view = loadFxml("/fxml/dashboard.fxml");
                break;
        }
        contentContainer.getChildren().setAll(view);
    }

    private void setHeader(String title, String breadcrumb) {
        pageTitleLabel.setText(title);
        breadcrumbLabel.setText(breadcrumb);
    }

    private Node loadFxml(String path) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource(path)));
            return loader.load();
        } catch (IOException e) {
            throw new RuntimeException("Impossible de charger " + path, e);
        }
    }

    @FXML
    private void handleLogout() {
        SessionManager.logout();
        AlloCamionApp.showLoginView();
    }
}
