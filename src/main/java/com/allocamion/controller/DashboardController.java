package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

public class DashboardController {

    @FXML private ScrollPane dashboardScroll;
    @FXML private Label welcomeTitle;
    @FXML private ImageView bannerIllustration;
    @FXML private TilePane kpiRow1;
    @FXML private TilePane kpiRow2;
    @FXML private TilePane bottomGrid;

    @FXML private Label kpiClients;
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
            Rectangle clip = new Rectangle(190, 105);
            clip.setArcWidth(18);
            clip.setArcHeight(18);
            bannerIllustration.setClip(clip);
        }

        kpiClients.setText(String.valueOf(store.getClients().size()));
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

        populateRecentOperations(store);
        populateMonthlyChart();

        dashboardScroll.viewportBoundsProperty().addListener((obs, oldB, newB) -> {
            double w = newB.getWidth();
            if (w <= 0) return;

            int cols1 = w >= 920 ? 4 : (w >= 520 ? 2 : 1);
            kpiRow1.setPrefColumns(cols1);
            kpiRow1.setPrefTileWidth(Math.max(180, (w - (cols1 - 1) * 14 - 8) / cols1));

            int cols2 = w >= 740 ? 3 : 1;
            kpiRow2.setPrefColumns(cols2);
            kpiRow2.setPrefTileWidth(Math.max(210, (w - (cols2 - 1) * 14 - 8) / cols2));

            int bottomCols = w >= 860 ? 2 : 1;
            bottomGrid.setPrefColumns(bottomCols);
            bottomGrid.setPrefTileWidth(Math.max(300, (w - (bottomCols - 1) * 16 - 8) / bottomCols));
        });
    }

    private void populateRecentOperations(MockDataStore store) {
        recentOpsList.getChildren().clear();
        for (DemandeDemenagement d : store.getDemandes()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle("-fx-padding: 10 12 10 12; -fx-background-color: #F8FAFC; -fx-background-radius: 8; -fx-border-color: #EDF2F1; -fx-border-radius: 8;");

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
        // Met en valeur le mois record (Nov.) en cuivre #D2955A comme sur Figma
        novBar.nodeProperty().addListener((obs, oldNode, newNode) -> {
            if (newNode != null) {
                newNode.setStyle("-fx-bar-fill: #D2955A; -fx-background-radius: 6 6 0 0;");
            }
        });
        if (novBar.getNode() != null) {
            novBar.getNode().setStyle("-fx-bar-fill: #D2955A; -fx-background-radius: 6 6 0 0;");
        }
    }
}
