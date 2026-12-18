package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

import java.io.IOException;
import java.util.*;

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
    @FXML private Button syncStatusBtn;
    @FXML private StackPane notifContainer;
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
    private final Popup notifPopover = new Popup();
    private final Set<String> readNotifIds = new HashSet<>();
    private final Set<String> dismissedNotifIds = new HashSet<>();
    private Runnable refreshNotifBadge;
    private Label sidebarNotifPill;
    private boolean sidebarManuallyToggled = false;
    private boolean sidebarVisibleState = true;
    private boolean firstNavigation = true;
    private String activeModuleKey = "dashboard";
    private javafx.beans.value.ChangeListener<MockDataStore.SyncState> syncStateListener;
    private javafx.beans.value.ChangeListener<String> syncTimeListener;
    private javafx.beans.value.ChangeListener<Number> syncVersionListener;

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
            userRoleLabel.setText(ModuleViews.formatStatusLabel(SessionManager.getRoleName()));
            ModuleViews.keepFullWidth(userNameLabel, userRoleLabel);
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
        setupLiveSync();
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

    private static final class NotifEntry {
        final String id;
        final String title;
        final String detail;
        final String iconKey;
        final String color;
        final String targetModule;

        NotifEntry(String id, String title, String detail, String iconKey, String color, String targetModule) {
            this.id = id;
            this.title = title;
            this.detail = detail;
            this.iconKey = iconKey;
            this.color = color;
            this.targetModule = targetModule;
        }
    }

    private List<NotifEntry> collectNotifications() {
        List<NotifEntry> list = new ArrayList<>();
        MockDataStore store = MockDataStore.getInstance();

        if (SessionManager.canAccessModule("demandes")) {
            for (DemandeDemenagement d : store.getDemandes()) {
                if (d.getStatut() == DemandeDemenagement.StatutDemande.NOUVELLE) {
                    String id = "DEM-" + d.getId();
                    if (!dismissedNotifIds.contains(id)) {
                        list.add(new NotifEntry(id,
                                "Nouvelle demande " + d.getReference(),
                                store.getClientNameById(d.getIdClient()) + " · " + d.getAdresseDepart(),
                                "demandes", "#17524E", "demandes"));
                    }
                }
            }
        }
        if (SessionManager.canAccessModule("reclamations")) {
            for (Reclamation r : store.getReclamations()) {
                if (r.getStatut() == Reclamation.StatutReclamation.OUVERTE
                        || r.getStatut() == Reclamation.StatutReclamation.EN_COURS) {
                    String id = "REC-" + r.getId();
                    if (!dismissedNotifIds.contains(id)) {
                        list.add(new NotifEntry(id,
                                "Réclamation " + r.getReference(),
                                store.getClientNameById(r.getIdClient()) + " · " + ModuleViews.formatStatusLabel(r.getStatut().name()),
                                "reclamations", "#D97706", "reclamations"));
                    }
                }
            }
        }
        if (SessionManager.canAccessModule("paiements")) {
            for (Paiement p : store.getPaiements()) {
                if (p.getStatut() != Paiement.StatutPaiement.PAYE) {
                    String id = "PAY-" + p.getId();
                    if (!dismissedNotifIds.contains(id)) {
                        list.add(new NotifEntry(id,
                                "Paiement partiel " + p.getReference(),
                                store.getClientNameById(p.getIdClient()) + " · " + ModuleViews.formatMoney(p.getMontantPaye()),
                                "paiements", "#D2955A", "paiements"));
                    }
                }
            }
        }
        if (SessionManager.canAccessModule("vehicules")) {
            for (Vehicule v : store.getVehicules()) {
                if (v.getEtat() != Vehicule.EtatVehicule.BON) {
                    String id = "VEH-" + v.getId();
                    if (!dismissedNotifIds.contains(id)) {
                        list.add(new NotifEntry(id,
                                "Véhicule " + v.getImmatriculation(),
                                v.getMarque() + " " + v.getModele() + " · " + ModuleViews.formatStatusLabel(v.getEtat().name()),
                                "vehicules", "#DC2626", "vehicules"));
                    }
                }
            }
        }
        for (Notification n : store.getNotifications()) {
            if (!n.isLue()) {
                String id = "NOTIF-" + n.getId();
                if (!dismissedNotifIds.contains(id)) {
                    list.add(new NotifEntry(id,
                            n.getTitre(),
                            n.getMessage(),
                            "bell", "#17524E", "notifications"));
                }
            }
        }
        return list;
    }

    private void setupLiveSync() {
        MockDataStore store = MockDataStore.getInstance();
        Runnable updateSyncButton = () -> {
            if (syncStatusBtn == null) return;
            MockDataStore.SyncState state = store.syncStateProperty().get();
            String ts = store.lastSyncTimeProperty().get();
            if (state == MockDataStore.SyncState.SYNCING) {
                syncStatusBtn.setText("⟳ Synchro...");
                syncStatusBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 11 6 11; -fx-background-radius: 999; "
                        + "-fx-border-radius: 999; -fx-background-color: #FEF3C7; -fx-border-color: #F59E0B; "
                        + "-fx-text-fill: #92400E; -fx-font-weight: bold;");
                syncStatusBtn.setTooltip(new Tooltip("Synchronisation PostgreSQL en cours..."));
            } else if (state == MockDataStore.SyncState.CONNECTED) {
                syncStatusBtn.setText("● Synchro " + ts + " ↻");
                syncStatusBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 11 6 11; -fx-background-radius: 999; "
                        + "-fx-border-radius: 999; -fx-background-color: #ECFDF5; -fx-border-color: #6EE7B7; "
                        + "-fx-text-fill: #065F46; -fx-font-weight: bold;");
                syncStatusBtn.setTooltip(new Tooltip("Connecté à PostgreSQL (" + store.getDatabaseUrl()
                        + ")\nDernière synchro : " + ts + "\nCliquez pour synchroniser immédiatement (synchro auto toutes les 15s)"));
            } else {
                syncStatusBtn.setText("● Hors ligne ↻");
                syncStatusBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 11 6 11; -fx-background-radius: 999; "
                        + "-fx-border-radius: 999; -fx-background-color: #FEF2F2; -fx-border-color: #FCA5A5; "
                        + "-fx-text-fill: #991B1B; -fx-font-weight: bold;");
                syncStatusBtn.setTooltip(new Tooltip("PostgreSQL hors ligne : "
                        + (store.getConnectionError() != null ? store.getConnectionError() : "cliquez pour reconnecter")));
            }
            ModuleViews.keepFullWidth(syncStatusBtn);
        };

        syncStateListener = (obs, o, n) -> updateSyncButton.run();
        syncTimeListener = (obs, o, n) -> updateSyncButton.run();
        syncVersionListener = (obs, o, n) -> {
            if (refreshNotifBadge != null) {
                refreshNotifBadge.run();
            }
        };
        store.syncStateProperty().addListener(syncStateListener);
        store.lastSyncTimeProperty().addListener(syncTimeListener);
        store.syncVersionProperty().addListener(syncVersionListener);
        updateSyncButton.run();

        store.startAutoSync(15);
    }

    @FXML
    private void handleManualSync() {
        MockDataStore store = MockDataStore.getInstance();
        store.syncAsync(
                () -> {
                    if ("dashboard".equals(activeModuleKey) || "stats".equals(activeModuleKey)) {
                        navigateTo(activeModuleKey);
                    }
                    if (refreshNotifBadge != null) {
                        refreshNotifBadge.run();
                    }
                    UiAnimations.showToast("Base PostgreSQL synchronisée",
                            "Toutes les données sont à jour (" + store.lastSyncTimeProperty().get() + ").", true);
                },
                err -> UiAnimations.showToast("Erreur de synchronisation",
                        err != null ? err : "PostgreSQL inaccessible", false)
        );
    }

    private void setupNotifications() {
        if (notifBtn == null) return;
        notifBtn.setGraphic(UiIcons.coloredIcon("bell", "#17524E"));
        notifBtn.setTooltip(new Tooltip("Centre de notifications interactif"));
        notifPopover.setAutoHide(true);

        refreshNotifBadge = () -> {
            long unread = collectNotifications().stream()
                    .filter(n -> !readNotifIds.contains(n.id)).count();
            if (notifBadge != null) {
                notifBadge.setText(String.valueOf(unread));
                notifBadge.setVisible(unread > 0);
            }
            if (sidebarNotifPill != null) {
                sidebarNotifPill.setText(String.valueOf(unread));
                sidebarNotifPill.setVisible(unread > 0);
                sidebarNotifPill.setManaged(unread > 0);
            }
        };
        refreshNotifBadge.run();
        UiAnimations.attachPulseHalo(notifContainer, notifBadge);
        UiAnimations.startBellRingLoop(notifBtn, () ->
                collectNotifications().stream().anyMatch(n -> !readNotifIds.contains(n.id)));

        // Rappel discret (toast + petit carillon doux) 1 seconde après la connexion s'il y a des non lues
        javafx.animation.PauseTransition welcomeNotifDelay = new javafx.animation.PauseTransition(javafx.util.Duration.millis(950));
        welcomeNotifDelay.setOnFinished(ev -> {
            long unread = collectNotifications().stream().filter(n -> !readNotifIds.contains(n.id)).count();
            if (unread > 0) {
                UiAnimations.playSoftNotifChime();
                UiAnimations.showToast(
                        unread + " notification(s) en attente",
                        "Cliquez sur la cloche ou sur Notifications pour consulter.",
                        true
                );
            }
        });
        welcomeNotifDelay.play();

        notifBtn.setOnAction(e -> {
            if (notifPopover.isShowing()) {
                notifPopover.hide();
                return;
            }
            showNotificationPopover();
        });
    }

    private void showNotificationPopover() {
        List<NotifEntry> items = collectNotifications();
        long unreadCount = items.stream().filter(n -> !readNotifIds.contains(n.id)).count();

        Label title = new Label("Notifications");
        title.setStyle("-fx-font-size: 14.5px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Label unreadPill = new Label(unreadCount > 0 ? (unreadCount + " non lue(s)") : "Tout est lu");
        unreadPill.getStyleClass().add(unreadCount > 0 ? "pill-warning" : "pill-success");

        Hyperlink markAllLink = new Hyperlink("Tout marquer lu");
        markAllLink.setVisible(unreadCount > 0);
        markAllLink.setManaged(unreadCount > 0);
        markAllLink.setOnAction(ev -> {
            items.forEach(n -> readNotifIds.add(n.id));
            refreshNotifBadge.run();
            showNotificationPopover();
        });

        Region hSp = new Region();
        HBox.setHgrow(hSp, Priority.ALWAYS);
        HBox header = new HBox(8, title, unreadPill, hSp, markAllLink);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox listBox = new VBox(8);
        if (items.isEmpty()) {
            VBox emptyBox = new VBox(6);
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.setPadding(new Insets(22, 12, 22, 12));
            Label emptyLbl = new Label("Aucune notification en attente ✓");
            emptyLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #047857;");
            Hyperlink restoreLink = new Hyperlink("Réafficher les alertes masquées");
            restoreLink.setVisible(!dismissedNotifIds.isEmpty());
            restoreLink.setManaged(!dismissedNotifIds.isEmpty());
            restoreLink.setOnAction(ev -> {
                dismissedNotifIds.clear();
                readNotifIds.clear();
                refreshNotifBadge.run();
                showNotificationPopover();
            });
            emptyBox.getChildren().addAll(emptyLbl, restoreLink);
            listBox.getChildren().add(emptyBox);
        } else {
            for (NotifEntry n : items) {
                boolean isUnread = !readNotifIds.contains(n.id);

                StackPane iconCircle = new StackPane(UiIcons.coloredIcon(n.iconKey, n.color));
                iconCircle.setMinSize(34, 34);
                iconCircle.setPrefSize(34, 34);
                iconCircle.setMaxSize(34, 34);
                iconCircle.setStyle("-fx-background-color: #EBF7F5; -fx-background-radius: 999;");

                Label tLbl = new Label(n.title);
                tLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #0F172A;");
                Label dLbl = new Label(n.detail);
                dLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B;");
                dLbl.setWrapText(true);
                VBox txt = new VBox(2, tLbl, dLbl);
                HBox.setHgrow(txt, Priority.ALWAYS);

                javafx.scene.shape.Circle unreadDot = new javafx.scene.shape.Circle(4, javafx.scene.paint.Color.web(n.color));
                unreadDot.setVisible(isUnread);

                Button dismissBtn = new Button("✕");
                dismissBtn.getStyleClass().add("modal-close-btn");
                dismissBtn.setTooltip(new Tooltip("Masquer cette notification"));
                dismissBtn.setOnAction(ev -> {
                    ev.consume();
                    dismissedNotifIds.add(n.id);
                    readNotifIds.add(n.id);
                    refreshNotifBadge.run();
                    showNotificationPopover();
                });

                HBox row = new HBox(10, iconCircle, txt, unreadDot, dismissBtn);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setStyle(isUnread
                        ? "-fx-background-color: #F2FAF8; -fx-border-color: #C7E2DC; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 9 10 9 10; -fx-cursor: hand;"
                        : "-fx-background-color: #FFFFFF; -fx-border-color: #EEF4F2; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 9 10 9 10; -fx-cursor: hand; -fx-opacity: 0.78;");

                row.setOnMouseClicked(ev -> {
                    readNotifIds.add(n.id);
                    refreshNotifBadge.run();
                    notifPopover.hide();
                    navigateTo(n.targetModule);
                });
                listBox.getChildren().add(row);
            }
        }

        Hyperlink fullCenterLink = new Hyperlink("Ouvrir le centre complet ->");
        fullCenterLink.setOnAction(ev -> {
            notifPopover.hide();
            navigateTo("notifications");
        });
        HBox footerRow = new HBox(fullCenterLink);
        footerRow.setAlignment(Pos.CENTER_RIGHT);

        VBox card = new VBox(12, header, new Separator(), listBox, new Separator(), footerRow);
        card.getStyleClass().add("modal-card");
        card.setPrefWidth(365);
        card.setMaxWidth(385);
        card.setStyle("-fx-padding: 16 18 16 18;");

        notifPopover.getContent().setAll(card);
        javafx.geometry.Bounds b = notifBtn.localToScreen(notifBtn.getBoundsInLocal());
        if (b != null) {
            notifPopover.show(notifBtn, b.getMaxX() - 365, b.getMaxY() + 8);
            UiAnimations.fadeSlideIn(card, -6, 140);
        }
    }

    private void setupUserProfileMenu() {
        if (userProfileBox == null) return;
        ContextMenu profileMenu = new ContextMenu();

        MenuItem infoItem = new MenuItem("Mon profil & sécurité");
        infoItem.setGraphic(UiIcons.coloredIcon("user", "#17524E"));
        infoItem.setOnAction(e -> navigateTo("profil"));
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
        addNavItem("simulateur", "Simulateur m3");
        addNavItem("reservations", "Réservations");
        addNavItem("calendrier", "Calendrier");
        addNavItem("prestations", "Suivi des prestations");
        addNavItem("notifications", "Notifications");

        addSection("GESTION");
        addNavItem("clients", "Clients");
        addNavItem("transporteurs", "Transporteurs");
        addNavItem("vehicules", "Véhicules");
        addNavItem("manutentionnaires", "Manutentionnaires");
        addNavItem("affectations", "Affectations");
        addNavItem("maintenance", "Maintenance flotte");

        addSection("FINANCES");
        addNavItem("devis", "Devis");
        addNavItem("tarifs", "Tarifs & Détails");
        addNavItem("paiements", "Paiements");
        addNavItem("depenses", "Dépenses");
        addNavItem("reclamations", "Réclamations");
        addNavItem("stats", "Statistiques");

        if (SessionManager.canAccessModule("utilisateurs")) {
            addSection("ADMINISTRATION");
            addNavItem("utilisateurs", "Utilisateurs");
            addNavItem("audit", "Journal d'audit");
            addNavItem("parametres", "Paramètres");
        }
        addSection("COMPTE");
        addNavItem("profil", "Mon profil");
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

        if ("notifications".equals(key)) {
            sidebarNotifPill = new Label("0");
            sidebarNotifPill.setMouseTransparent(true);
            sidebarNotifPill.setStyle("-fx-background-color: #DC2626; -fx-text-fill: #FFFFFF; -fx-font-size: 10px;"
                    + "-fx-font-weight: bold; -fx-padding: 1 7 1 7; -fx-background-radius: 999;");
            StackPane wrap = new StackPane(btn, sidebarNotifPill);
            StackPane.setAlignment(sidebarNotifPill, Pos.CENTER_RIGHT);
            StackPane.setMargin(sidebarNotifPill, new Insets(0, 12, 0, 0));
            navMenuBox.getChildren().add(wrap);
            if (refreshNotifBadge != null) refreshNotifBadge.run();
        } else {
            navMenuBox.getChildren().add(btn);
        }
    }

    public void navigateTo(String moduleKey) {
        this.activeModuleKey = moduleKey;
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
            case "affectations":
                setHeader("Affectations d'équipes", "Gestion / Affectations");
                view = ModuleViews.buildAffectationsView();
                break;
            case "maintenance":
                setHeader("Maintenance de la flotte", "Gestion / Maintenance flotte");
                view = ModuleViews.buildMaintenanceView();
                break;
            case "simulateur":
                setHeader("Simulateur m3 & Devis", "Principal / Simulateur m3");
                view = ModuleViews.buildSimulateurView();
                break;
            case "tarifs":
                setHeader("Catalogue Tarifs & Détails devis", "Finances / Tarifs & Détails");
                view = ModuleViews.buildTarifsView();
                break;
            case "depenses":
                setHeader("Gestion des dépenses", "Finances / Dépenses");
                view = ModuleViews.buildDepensesView();
                break;
            case "notifications":
                setHeader("Centre de notifications", "Principal / Notifications");
                view = ModuleViews.buildNotificationsPageView();
                break;
            case "audit":
                setHeader("Journal d'audit (RG14)", "Administration / Journal d'audit");
                view = ModuleViews.buildAuditLogView();
                break;
            case "profil":
                setHeader("Mon Profil & Sécurité", "Compte / Mon profil");
                view = ModuleViews.buildProfilView();
                break;
            default:
                setHeader("Tableau de bord", "Principal / Tableau de bord");
                view = loadFxml("/fxml/dashboard.fxml");
                break;
        }
        applySectionBackground(moduleKey);
        contentContainer.getChildren().setAll(view);
        UiAnimations.fadeSlideIn(view, 8, 170);
        if (refreshNotifBadge != null) {
            refreshNotifBadge.run();
        }
    }

    private void applySectionBackground(String moduleKey) {
        if (contentContainer == null) return;
        contentContainer.getStyleClass().removeAll(
                "content-bg-principal", "content-bg-gestion", "content-bg-finances", "content-bg-admin");
        String bgClass = switch (moduleKey) {
            case "clients", "transporteurs", "vehicules", "manutentionnaires", "affectations", "maintenance" -> "content-bg-gestion";
            case "devis", "tarifs", "paiements", "depenses", "reclamations", "stats" -> "content-bg-finances";
            case "utilisateurs", "roles", "audit", "parametres", "profil" -> "content-bg-admin";
            default -> "content-bg-principal";
        };
        contentContainer.getStyleClass().add(bgClass);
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
            UiAnimations.playTruckSplash(
                    "Déconnexion en cours...",
                    "Fermeture sécurisée de votre session ALLÔCAMION",
                    5000,
                    true,
                    () -> {
                        MockDataStore store = MockDataStore.getInstance();
                        if (syncStateListener != null) store.syncStateProperty().removeListener(syncStateListener);
                        if (syncTimeListener != null) store.lastSyncTimeProperty().removeListener(syncTimeListener);
                        if (syncVersionListener != null) store.syncVersionProperty().removeListener(syncVersionListener);
                        activeInstance = null;
                        SessionManager.logout();
                        AlloCamionApp.showLoginView();
                    },
                    null
            );
        }
    }
}
