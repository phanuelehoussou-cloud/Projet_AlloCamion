package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import com.allocamion.model.Utilisateur;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Contrôleur de la fenêtre principale : barre latérale responsive filtrée par rôle (RG12),
 * en-tête utilisateur et chargement dynamique des modules.
 */
public class MainLayoutController {

    @FXML private BorderPane mainRoot;
    @FXML private VBox sidebar;
    @FXML private VBox navMenuBox;
    @FXML private Label pageTitleLabel;
    @FXML private Label pageSubtitleLabel;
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
        }
        buildNavigationMenu();
        navigateTo("dashboard");

        mainRoot.widthProperty().addListener((obs, oldW, newW) -> {
            if (!sidebarManuallyToggled) {
                setSidebarVisible(newW.doubleValue() >= 960);
            }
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

        addSection("GÉNÉRAL");
        addNavItem("dashboard", "Tableau de bord");

        addSection("COMMERCIAL & CLIENTS");
        addNavItem("clients", "Clients");
        addNavItem("demandes", "Demandes");
        addNavItem("devis", "Devis");

        addSection("LOGISTIQUE & OPÉRATIONS");
        addNavItem("ressources", "Flotte & Équipes");
        addNavItem("operations", "Réservations & Suivi");

        addSection("FINANCES & QUALITÉ");
        addNavItem("finance", "Paiements & Dépenses");
        addNavItem("reclamations", "Réclamations");
        addNavItem("stats", "Statistiques & Rapports");

        if (SessionManager.canAccessModule("admin")) {
            addSection("ADMINISTRATION");
            addNavItem("admin", "Utilisateurs & Paramètres");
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
        btn.setOnAction(e -> navigateTo(key));
        navButtons.put(key, btn);
        navMenuBox.getChildren().add(btn);
    }

    public void navigateTo(String moduleKey) {
        navButtons.forEach((k, btn) -> {
            btn.getStyleClass().remove("nav-btn-active");
            if (k.equals(moduleKey)) {
                btn.getStyleClass().add("nav-btn-active");
            }
        });

        Node view;
        switch (moduleKey) {
            case "dashboard":
                setHeader("Tableau de bord", "Vue synthétique des opérations ALLÔCAMION");
                view = loadFxml("/fxml/dashboard.fxml");
                break;
            case "clients":
                setHeader("Gestion des clients", "Répertoire des particuliers et entreprises");
                view = ModuleViews.buildClientsView();
                break;
            case "demandes":
                setHeader("Demandes de déménagement", "Suivi des demandes, volumes et statuts");
                view = ModuleViews.buildDemandesView();
                break;
            case "devis":
                setHeader("Gestion des devis", "Estimation financière et calcul automatique (RG09)");
                view = ModuleViews.buildDevisView();
                break;
            case "ressources":
                setHeader("Flotte & Équipes", "Transporteurs, véhicules et manutentionnaires");
                view = ModuleViews.buildRessourcesView();
                break;
            case "operations":
                setHeader("Réservations, Affectations & Prestations", "Planification des déménagements et suivi terrain");
                view = ModuleViews.buildOperationsView();
                break;
            case "finance":
                setHeader("Paiements & Dépenses", "Suivi financier, encaissements et dépenses opérationnelles");
                view = ModuleViews.buildFinanceView();
                break;
            case "reclamations":
                setHeader("Gestion des réclamations", "Enregistrement et traitement des incidents clients");
                view = ModuleViews.buildReclamationsView();
                break;
            case "stats":
                setHeader("Statistiques & Rapports", "Indicateurs clés de performance et graphiques");
                view = ModuleViews.buildStatsView();
                break;
            case "admin":
                setHeader("Administration & Paramètres", "Comptes utilisateurs, rôles et configuration système");
                view = ModuleViews.buildAdminView();
                break;
            default:
                setHeader("Tableau de bord", "Vue synthétique");
                view = loadFxml("/fxml/dashboard.fxml");
                break;
        }
        contentContainer.getChildren().setAll(view);
    }

    private void setHeader(String title, String subtitle) {
        pageTitleLabel.setText(title);
        pageSubtitleLabel.setText(subtitle);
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
