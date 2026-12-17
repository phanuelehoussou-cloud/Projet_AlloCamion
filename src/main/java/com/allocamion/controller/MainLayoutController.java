package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Contrôleur du shell principal aligné sur les maquettes Figma (Écrans 02–25).
 */
public class MainLayoutController {

    private static MainLayoutController activeInstance;
    private static final double SIDEBAR_WIDTH = 228;

    @FXML private BorderPane mainRoot;
    @FXML private VBox sidebar;
    @FXML private VBox navMenuBox;
    @FXML private Button toggleSidebarBtn;
    @FXML private Button logoutBtn;
    @FXML private Label pageTitleLabel;
    @FXML private Label breadcrumbLabel;
    @FXML private StackPane searchContainer;
    @FXML private StackPane searchIconSlot;
    @FXML private TextField globalSearchField;
    @FXML private Button notifBtn;
    @FXML private Label notifBadge;
    @FXML private HBox userProfileBox;
    @FXML private StackPane profileChevronSlot;
    @FXML private Label avatarInitials;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;
    @FXML private StackPane contentContainer;

    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final ContextMenu searchPopup = new ContextMenu();
    private boolean sidebarManuallyToggled = false;
    private boolean sidebarVisibleState = true;

    public static void goTo(String moduleKey) {
        if (activeInstance != null && SessionManager.canAccessModule(moduleKey)) {
            activeInstance.navigateTo(moduleKey);
        }
    }

    @FXML
    public void initialize() {
        activeInstance = this;

        Utilisateur user = SessionManager.getCurrentUser();
        if (user != null) {
            userNameLabel.setText(user.getPrenom() + " " + user.getNom());
            userRoleLabel.setText(SessionManager.getRoleName().replace("_", " "));
            String init = (user.getPrenom().isEmpty() ? "" : user.getPrenom().substring(0, 1))
                    + (user.getNom().isEmpty() ? "" : user.getNom().substring(0, 1));
            avatarInitials.setText(init.toUpperCase());
        }

        if (toggleSidebarBtn != null) {
            toggleSidebarBtn.setGraphic(UiIcons.coloredIcon("menu", "#17524E"));
            toggleSidebarBtn.setTooltip(new Tooltip("Afficher / masquer le menu latéral"));
        }
        if (searchIconSlot != null) {
            searchIconSlot.getChildren().setAll(UiIcons.coloredIcon("search", "#64748B"));
        }
        if (profileChevronSlot != null) {
            profileChevronSlot.getChildren().setAll(UiIcons.coloredIcon("chevron-down", "#64748B"));
        }

        setupGlobalSearch();
        setupNotifications();
        setupUserProfileMenu();
        buildNavigationMenu();

        if (logoutBtn != null) {
            logoutBtn.setGraphic(UiIcons.whiteIcon("logout"));
            logoutBtn.setGraphicTextGap(10);
            logoutBtn.setTooltip(new Tooltip("Se déconnecter de la session"));
        }
        navigateTo("dashboard");

        mainRoot.widthProperty().addListener((obs, oldW, newW) -> {
            double w = newW.doubleValue();
            if (!sidebarManuallyToggled) {
                boolean shouldShow = w >= 920;
                if (shouldShow != sidebarVisibleState) {
                    sidebarVisibleState = shouldShow;
                    setSidebarVisible(shouldShow, false);
                }
            }
            boolean showSearch = w >= 840;
            if (searchContainer != null) {
                searchContainer.setVisible(showSearch);
                searchContainer.setManaged(showSearch);
            }
        });

        // Raccourci clavier Ctrl+K pour la recherche globale
        mainRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.getAccelerators().put(
                        new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN),
                        () -> {
                            if (globalSearchField != null && searchContainer.isVisible()) {
                                globalSearchField.requestFocus();
                                globalSearchField.selectAll();
                            }
                        }
                );
            }
        });
    }

    @FXML
    private void handleToggleSidebar() {
        sidebarManuallyToggled = true;
        sidebarVisibleState = !sidebarVisibleState;
        setSidebarVisible(sidebarVisibleState, true);
    }

    private void setSidebarVisible(boolean visible, boolean animated) {
        if (animated) {
            UiAnimations.animateSidebar(sidebar, visible, SIDEBAR_WIDTH);
        } else {
            sidebar.setVisible(visible);
            sidebar.setManaged(visible);
            if (visible) {
                sidebar.setPrefWidth(SIDEBAR_WIDTH);
                sidebar.setMinWidth(200);
                sidebar.setOpacity(1);
            }
        }
    }

    private void setupGlobalSearch() {
        if (globalSearchField == null) return;
        globalSearchField.textProperty().addListener((obs, oldText, newText) -> {
            String q = newText == null ? "" : newText.trim().toLowerCase(Locale.ROOT);
            if (q.length() < 2) {
                searchPopup.hide();
                return;
            }
            updateSearchSuggestions(q);
        });
        globalSearchField.setOnAction(e -> {
            if (!searchPopup.getItems().isEmpty()) {
                MenuItem first = searchPopup.getItems().get(0);
                if (!first.isDisable()) {
                    first.fire();
                }
            }
        });
        globalSearchField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                searchPopup.hide();
            }
        });
    }

    private void updateSearchSuggestions(String query) {
        searchPopup.getItems().clear();
        MockDataStore store = MockDataStore.getInstance();

        if (SessionManager.canAccessModule("clients")) {
            store.getClients().stream()
                    .filter(c -> (c.getNom() + " " + c.getPrenom() + " " + c.getTelephone())
                            .toLowerCase(Locale.ROOT).contains(query))
                    .limit(3)
                    .forEach(c -> addSearchItem("Client : " + c.getNom() + (c.getPrenom().isEmpty() ? "" : " " + c.getPrenom()), "clients"));
        }
        if (SessionManager.canAccessModule("demandes")) {
            store.getDemandes().stream()
                    .filter(d -> (d.getReference() + " " + d.getAdresseDepart() + " " + d.getAdresseArrivee())
                            .toLowerCase(Locale.ROOT).contains(query))
                    .limit(3)
                    .forEach(d -> addSearchItem("Demande " + d.getReference() + " (" + d.getAdresseDepart() + ")", "demandes"));
        }
        if (SessionManager.canAccessModule("vehicules")) {
            store.getVehicules().stream()
                    .filter(v -> (v.getImmatriculation() + " " + v.getMarque() + " " + v.getModele())
                            .toLowerCase(Locale.ROOT).contains(query))
                    .limit(2)
                    .forEach(v -> addSearchItem("Véhicule : " + v.getImmatriculation() + " - " + v.getMarque(), "vehicules"));
        }
        if (SessionManager.canAccessModule("transporteurs")) {
            store.getTransporteurs().stream()
                    .filter(t -> (t.getNom() + " " + t.getPrenom())
                            .toLowerCase(Locale.ROOT).contains(query))
                    .limit(2)
                    .forEach(t -> addSearchItem("Transporteur : " + t.getPrenom() + " " + t.getNom(), "transporteurs"));
        }

        if (searchPopup.getItems().isEmpty()) {
            MenuItem empty = new MenuItem("Aucun résultat pour « " + query + " »");
            empty.setDisable(true);
            searchPopup.getItems().add(empty);
        }
        if (!searchPopup.isShowing()) {
            searchPopup.show(globalSearchField, Side.BOTTOM, 0, 4);
        }
    }

    private void addSearchItem(String label, String targetModule) {
        MenuItem item = new MenuItem(label);
        item.setGraphic(UiIcons.coloredIcon(targetModule, "#17524E"));
        item.setOnAction(e -> {
            searchPopup.hide();
            globalSearchField.clear();
            navigateTo(targetModule);
        });
        searchPopup.getItems().add(item);
    }

    private void setupNotifications() {
        if (notifBtn == null) return;
        notifBtn.setGraphic(UiIcons.coloredIcon("bell", "#17524E"));
        notifBtn.setTooltip(new Tooltip("Notifications et alertes en direct"));

        ContextMenu notifMenu = new ContextMenu();
        Runnable refreshBadge = () -> {
            MockDataStore store = MockDataStore.getInstance();
            long recs = store.getReclamations().stream()
                    .filter(r -> r.getStatut() == Reclamation.StatutReclamation.OUVERTE
                            || r.getStatut() == Reclamation.StatutReclamation.EN_COURS).count();
            long pays = store.getPaiements().stream()
                    .filter(p -> p.getStatut() != Paiement.StatutPaiement.PAYE).count();
            long vehs = store.getVehicules().stream()
                    .filter(v -> v.getEtat() != Vehicule.EtatVehicule.BON).count();
            long dems = store.getDemandes().stream()
                    .filter(d -> d.getStatut() == DemandeDemenagement.StatutDemande.NOUVELLE).count();
            long total = recs + pays + vehs + dems;
            if (notifBadge != null) {
                notifBadge.setText(String.valueOf(total));
                notifBadge.setVisible(total > 0);
            }
        };
        refreshBadge.run();

        notifBtn.setOnAction(e -> {
            if (notifMenu.isShowing()) {
                notifMenu.hide();
                return;
            }
            notifMenu.getItems().clear();
            MockDataStore store = MockDataStore.getInstance();

            long dems = store.getDemandes().stream()
                    .filter(d -> d.getStatut() == DemandeDemenagement.StatutDemande.NOUVELLE).count();
            if (dems > 0 && SessionManager.canAccessModule("demandes")) {
                MenuItem it = new MenuItem(dems + " nouvelle(s) demande(s) à traiter");
                it.setGraphic(UiIcons.coloredIcon("demandes", "#17524E"));
                it.setOnAction(ev -> navigateTo("demandes"));
                notifMenu.getItems().add(it);
            }

            long recs = store.getReclamations().stream()
                    .filter(r -> r.getStatut() == Reclamation.StatutReclamation.OUVERTE
                            || r.getStatut() == Reclamation.StatutReclamation.EN_COURS).count();
            if (recs > 0 && SessionManager.canAccessModule("reclamations")) {
                MenuItem it = new MenuItem(recs + " réclamation(s) en cours de traitement");
                it.setGraphic(UiIcons.coloredIcon("reclamations", "#D97706"));
                it.setOnAction(ev -> navigateTo("reclamations"));
                notifMenu.getItems().add(it);
            }

            long pays = store.getPaiements().stream()
                    .filter(p -> p.getStatut() != Paiement.StatutPaiement.PAYE).count();
            if (pays > 0 && SessionManager.canAccessModule("paiements")) {
                MenuItem it = new MenuItem(pays + " paiement(s) partiel(s) ou en attente");
                it.setGraphic(UiIcons.coloredIcon("paiements", "#D2955A"));
                it.setOnAction(ev -> navigateTo("paiements"));
                notifMenu.getItems().add(it);
            }

            long vehs = store.getVehicules().stream()
                    .filter(v -> v.getEtat() != Vehicule.EtatVehicule.BON).count();
            if (vehs > 0 && SessionManager.canAccessModule("vehicules")) {
                MenuItem it = new MenuItem(vehs + " véhicule(s) à réviser ou en panne");
                it.setGraphic(UiIcons.coloredIcon("vehicules", "#DC2626"));
                it.setOnAction(ev -> navigateTo("vehicules"));
                notifMenu.getItems().add(it);
            }

            if (notifMenu.getItems().isEmpty()) {
                MenuItem empty = new MenuItem("Aucune alerte en attente");
                empty.setDisable(true);
                notifMenu.getItems().add(empty);
            }
            refreshBadge.run();
            notifMenu.show(notifBtn, Side.BOTTOM, -160, 6);
        });
    }

    private void setupUserProfileMenu() {
        if (userProfileBox == null) return;
        ContextMenu profileMenu = new ContextMenu();

        MenuItem infoItem = new MenuItem("Mon profil");
        infoItem.setGraphic(UiIcons.coloredIcon("user", "#17524E"));
        infoItem.setOnAction(e -> {
            Utilisateur u = SessionManager.getCurrentUser();
            if (u != null) {
                ModuleViews.showInfo("Profil utilisateur",
                        "Nom complet : " + u.getPrenom() + " " + u.getNom()
                                + "\nIdentifiant : " + u.getLogin()
                                + "\nRôle : " + SessionManager.getRoleName().replace("_", " ")
                                + "\nEmail : " + u.getEmail()
                                + "\nTéléphone : " + u.getTelephone());
            }
        });
        profileMenu.getItems().add(infoItem);

        if (SessionManager.canAccessModule("parametres")) {
            MenuItem settingsItem = new MenuItem("Paramètres");
            settingsItem.setGraphic(UiIcons.coloredIcon("parametres", "#17524E"));
            settingsItem.setOnAction(e -> navigateTo("parametres"));
            profileMenu.getItems().add(settingsItem);
        }

        profileMenu.getItems().add(new SeparatorMenuItem());
        MenuItem logoutItem = new MenuItem("Déconnexion");
        logoutItem.setGraphic(UiIcons.coloredIcon("logout", "#DC2626"));
        logoutItem.setOnAction(e -> handleLogout());
        profileMenu.getItems().add(logoutItem);

        userProfileBox.setOnMouseClicked(e -> {
            if (profileMenu.isShowing()) {
                profileMenu.hide();
            } else {
                profileMenu.show(userProfileBox, Side.BOTTOM, 0, 6);
            }
        });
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
        UiAnimations.fadeSlideIn(view, 8, 170);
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
        boolean confirmed = UiDialogs.confirm(
                "Quitter la session ALLÔCAMION ?",
                "Vous allez être déconnecté et redirigé vers l'écran de connexion.",
                "Se déconnecter",
                "Annuler",
                "logout",
                true
        );
        if (confirmed) {
            activeInstance = null;
            SessionManager.logout();
            AlloCamionApp.showLoginView();
        }
    }
}
