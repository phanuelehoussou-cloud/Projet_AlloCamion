package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.TilePane;

import java.text.NumberFormat;
import java.util.Locale;

public class DashboardController {

    @FXML private ScrollPane dashboardScroll;
    @FXML private TilePane kpiGrid;
    @FXML private Label kpiClients;
    @FXML private Label kpiDemandes;
    @FXML private Label kpiReservations;
    @FXML private Label kpiCa;
    @FXML private Label kpiEnCours;
    @FXML private Label kpiTerminees;
    @FXML private Label kpiVehiculesDispo;
    @FXML private Label kpiReclamations;

    @FXML private TableView<DemandeDemenagement> recentDemandesTable;
    @FXML private TableColumn<DemandeDemenagement, String> colRef;
    @FXML private TableColumn<DemandeDemenagement, String> colClient;
    @FXML private TableColumn<DemandeDemenagement, String> colTrajet;
    @FXML private TableColumn<DemandeDemenagement, String> colDate;
    @FXML private TableColumn<DemandeDemenagement, String> colStatut;

    @FXML
    public void initialize() {
        MockDataStore store = MockDataStore.getInstance();

        kpiClients.setText(String.valueOf(store.getClients().size()));
        kpiDemandes.setText(String.valueOf(store.getDemandes().size()));

        long resConfirmees = store.getReservations().stream()
                .filter(r -> r.getStatut() == Reservation.StatutReservation.CONFIRMEE)
                .count();
        kpiReservations.setText(String.valueOf(resConfirmees));

        double ca = store.getPaiements().stream()
                .mapToDouble(Paiement::getMontantPaye)
                .sum();
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.FRANCE);
        kpiCa.setText(nf.format(Math.round(ca)) + " FCFA");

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

        long reclamationsOuvertes = store.getReclamations().stream()
                .filter(r -> r.getStatut() == Reclamation.StatutReclamation.OUVERTE
                        || r.getStatut() == Reclamation.StatutReclamation.EN_COURS)
                .count();
        kpiReclamations.setText(String.valueOf(reclamationsOuvertes));

        colRef.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getReference()));
        colClient.setCellValueFactory(d -> new SimpleStringProperty(store.getClientNameById(d.getValue().getIdClient())));
        colTrajet.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAdresseDepart() + " → " + d.getValue().getAdresseArrivee()));
        colDate.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDateSouhaitee() != null ? d.getValue().getDateSouhaitee().toString() : "-"));
        colStatut.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getStatut() != null ? d.getValue().getStatut().name() : "-"));

        recentDemandesTable.setItems(store.getDemandes());

        // Adaptation responsive des tuiles KPI selon la largeur disponible
        dashboardScroll.viewportBoundsProperty().addListener((obs, oldB, newB) -> {
            double w = newB.getWidth();
            if (w <= 0) return;
            int cols = w >= 920 ? 4 : (w >= 520 ? 2 : 1);
            kpiGrid.setPrefColumns(cols);
            double tileW = Math.max(180, (w - (cols - 1) * kpiGrid.getHgap() - 8) / cols);
            kpiGrid.setPrefTileWidth(tileW);
        });
    }
}
