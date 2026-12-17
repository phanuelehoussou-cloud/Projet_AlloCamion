package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.util.List;

public class DashboardController {

    @FXML private ScrollPane dashboardScroll;
    @FXML private Label welcomeTitle;
    @FXML private ImageView bannerIllustration;
    @FXML private TilePane kpiRow1;
    @FXML private TilePane kpiRow2;
    @FXML private TilePane bottomGrid;

    @FXML private VBox cardClients;
    @FXML private VBox cardDemandes;
    @FXML private VBox cardReservations;
    @FXML private VBox cardEnCours;
    @FXML private VBox cardTerminees;
    @FXML private VBox cardVehicules;
    @FXML private VBox cardCa;

    @FXML private StackPane iconClients;
    @FXML private StackPane iconDemandes;
    @FXML private StackPane iconReservations;
    @FXML private StackPane iconEnCours;
    @FXML private StackPane iconTerminees;
    @FXML private StackPane iconVehicules;
    @FXML private StackPane iconCa;

    @FXML private Label kpiClients;
    @FXML private Label kpiClientsHint;
    @FXML private Label kpiDemandes;
    @FXML private Label kpiReservations;
    @FXML private Label kpiCa;
    @FXML private Label kpiEnCours;
    @FXML private Label kpiTerminees;
    @FXML private Label kpiVehiculesDispo;

    @FXML private VBox recentOpsList;
    @FXML private BarChart<String, Number> monthlyChart;

    @FXML
    public void initialize() {
        MockDataStore store = MockDataStore.getInstance();

        Utilisateur u = SessionManager.getCurrentUser();
        if (welcomeTitle != null && u != null) {
            welcomeTitle.setText("Bonjour " + u.getPrenom() + ", bienvenue sur ALLÔCAMION");
        }
        if (bannerIllustration != null) {
            Rectangle clip = new Rectangle(168, 88);
            clip.setArcWidth(16);
            clip.setArcHeight(16);
            bannerIllustration.setClip(clip);
        }

        // Icônes vectorielles dans les badges KPI
        setBadgeIcon(iconClients, "clients", "#17524E");
        setBadgeIcon(iconDemandes, "demandes", "#17524E");
        setBadgeIcon(iconReservations, "reservations", "#17524E");
        setBadgeIcon(iconEnCours, "prestations", "#B45309");
        setBadgeIcon(iconTerminees, "check-circle", "#0F766E");
        setBadgeIcon(iconVehicules, "vehicules", "#17524E");
        setBadgeIcon(iconCa, "paiements", "#FFFFFF");

        // Données KPI dynamiques
        int totalClients = store.getClients().size();
        long entreprises = store.getClients().stream()
                .filter(c -> c.getTypeClient() == Client.TypeClient.ENTREPRISE).count();
        long particuliers = totalClients - entreprises;
        kpiClients.setText(String.valueOf(totalClients));
        if (kpiClientsHint != null) {
            kpiClientsHint.setText(particuliers + " part. · " + entreprises + " ent.");
        }

        kpiDemandes.setText(String.valueOf(store.getDemandes().size()));

        long resConfirmees = store.getReservations().stream()
                .filter(r -> r.getStatut() == Reservation.StatutReservation.CONFIRMEE)
                .count();
        kpiReservations.setText(String.valueOf(resConfirmees));

        double ca = store.getPaiements().stream()
                .mapToDouble(Paiement::getMontantPaye)
                .sum();
        kpiCa.setText(ModuleViews.formatMoney(ca));

        long enCours = store.getPrestations().stream()
                .filter(p -> p.getEtat() == Prestation.EtatPrestation.EN_COURS)
                .count();
        kpiEnCours.setText(String.valueOf(enCours));

        long terminees = store.getPrestations().stream()
                .filter(p -> p.getEtat() == Prestation.EtatPrestation.TERMINEE)
                .count();
        kpiTerminees.setText(String.valueOf(terminees));

        long vehiculesDispo = store.getVehicules().stream()
                .filter(Vehicule::isDisponible)
                .count();
        kpiVehiculesDispo.setText(vehiculesDispo + " / " + store.getVehicules().size());

        // Cartes KPI cliquables + micro-interactions
        bindKpiCard(cardClients, "clients", "Ouvrir la liste des clients");
        bindKpiCard(cardDemandes, "demandes", "Ouvrir les demandes de déménagement");
        bindKpiCard(cardReservations, "reservations", "Ouvrir les réservations");
        bindKpiCard(cardEnCours, "prestations", "Ouvrir le suivi des prestations");
        bindKpiCard(cardTerminees, "prestations", "Voir les prestations clôturées");
        bindKpiCard(cardVehicules, "vehicules", "Ouvrir la gestion de la flotte");
        bindKpiCard(cardCa, "paiements", "Ouvrir les paiements et encaissements");

        UiAnimations.staggerFadeSlideIn(
                List.of(cardClients, cardDemandes, cardReservations, cardEnCours,
                        cardTerminees, cardVehicules, cardCa),
                35
        );

        populateRecentOperations(store);
        populateMonthlyChart();

        dashboardScroll.viewportBoundsProperty().addListener((obs, oldB, newB) -> {
            double w = newB.getWidth();
            if (w <= 0) return;

            int cols1 = w >= 720 ? 4 : (w >= 460 ? 2 : 1);
            kpiRow1.setPrefColumns(cols1);
            kpiRow1.setPrefTileWidth(Math.max(155, (w - (cols1 - 1) * 12 - 6) / cols1));

            int cols2 = w >= 640 ? 3 : 1;
            kpiRow2.setPrefColumns(cols2);
            kpiRow2.setPrefTileWidth(Math.max(190, (w - (cols2 - 1) * 12 - 6) / cols2));

            int bottomCols = w >= 760 ? 2 : 1;
            bottomGrid.setPrefColumns(bottomCols);
            bottomGrid.setPrefTileWidth(Math.max(290, (w - (bottomCols - 1) * 14 - 6) / bottomCols));
        });
    }

    private void setBadgeIcon(StackPane slot, String iconKey, String color) {
        if (slot != null) {
            slot.getChildren().setAll(UiIcons.coloredIcon(iconKey, color));
        }
    }

    private void bindKpiCard(VBox card, String targetModule, String tooltipText) {
        if (card == null) return;
        UiAnimations.addHoverLift(card);
        if (SessionManager.canAccessModule(targetModule)) {
            Tooltip.install(card, new Tooltip(tooltipText));
            card.setOnMouseClicked(e -> MainLayoutController.goTo(targetModule));
        }
    }

    private void populateRecentOperations(MockDataStore store) {
        recentOpsList.getChildren().clear();
        for (DemandeDemenagement d : store.getDemandes()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("recent-op-row");

            Label refPill = new Label(d.getReference());
            refPill.getStyleClass().add("pill-info");

            VBox info = new VBox(2);
            Label clientLbl = new Label(store.getClientNameById(d.getIdClient()));
            clientLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #111827;");
            Label routeLbl = new Label(d.getAdresseDepart() + " → " + d.getAdresseArrivee());
            routeLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #6B7280;");
            info.getChildren().addAll(clientLbl, routeLbl);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label statusPill = ModuleViews.statusPill(d.getStatut() != null ? d.getStatut().name() : "-");
            row.getChildren().addAll(refPill, info, spacer, statusPill);

            if (SessionManager.canAccessModule("demandes")) {
                Tooltip.install(row, new Tooltip("Voir la demande " + d.getReference()));
                row.setOnMouseClicked(e -> MainLayoutController.goTo("demandes"));
            }
            recentOpsList.getChildren().add(row);
        }
    }

    private void populateMonthlyChart() {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        XYChart.Data<String, Number> novBar = new XYChart.Data<>("Nov.", 29);
        series.getData().addAll(
                new XYChart.Data<>("Juil.", 14),
                new XYChart.Data<>("Août", 18),
                new XYChart.Data<>("Sept.", 21),
                new XYChart.Data<>("Oct.", 19),
                novBar,
                new XYChart.Data<>("Déc.", 24)
        );
        monthlyChart.getData().setAll(series);

        for (XYChart.Data<String, Number> data : series.getData()) {
            boolean isPeak = data == novBar;
            data.nodeProperty().addListener((obs, oldNode, newNode) -> {
                if (newNode != null) {
                    decorateBarNode(newNode, data, isPeak);
                }
            });
            if (data.getNode() != null) {
                decorateBarNode(data.getNode(), data, isPeak);
            }
        }
    }

    private void decorateBarNode(Node node, XYChart.Data<String, Number> data, boolean isPeak) {
        if (isPeak) {
            node.setStyle("-fx-bar-fill: #D2955A; -fx-background-radius: 6 6 0 0; -fx-cursor: hand;");
        } else {
            node.setStyle("-fx-cursor: hand;");
        }
        Tooltip.install(node, new Tooltip(data.getXValue() + " : " + data.getYValue() + " déménagements"));
        node.setOnMouseEntered(e -> node.setOpacity(0.85));
        node.setOnMouseExited(e -> node.setOpacity(1.0));
    }
}
