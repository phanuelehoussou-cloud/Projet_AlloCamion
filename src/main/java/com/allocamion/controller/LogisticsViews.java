package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Vues logistiques et opérationnelles :
 * Transporteurs, Véhicules, Manutentionnaires, Réservations, Affectations et Suivi des Prestations.
 */
final class LogisticsViews {

    private LogisticsViews() {
    }

    // ==================== FLOTTE & ÉQUIPES ====================
    static Node buildRessourcesView() {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        tabs.getTabs().addAll(
                new Tab("Véhicules", buildVehiculesTab()),
                new Tab("Transporteurs", buildTransporteursTab()),
                new Tab("Manutentionnaires", buildManutentionnairesTab())
        );
        return tabs;
    }

    private static Node buildVehiculesTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        Button addBtn = new Button("+ Ajouter véhicule");
        addBtn.getStyleClass().add("btn-primary");
        Button toggleBtn = new Button("Basculer disponibilité");
        toggleBtn.getStyleClass().add("btn-secondary");

        HBox bar = new HBox(10, new Label("Parc de véhicules (RG05)"), new Region(), toggleBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Vehicule> table = ModuleViews.styledTable();
        table.setItems(store.getVehicules());
        table.getColumns().addAll(
                ModuleViews.col("Immatriculation", Vehicule::getImmatriculation),
                ModuleViews.col("Marque & Modèle", v -> v.getMarque() + " " + v.getModele()),
                ModuleViews.col("Type", v -> v.getTypeVehicule() != null ? v.getTypeVehicule().name() : "-"),
                ModuleViews.col("Capacité (m³)", v -> String.format("%.1f m³", v.getCapaciteChargement())),
                ModuleViews.col("Transporteur", v -> store.getTransporteurNameById(v.getIdTransporteur())),
                ModuleViews.col("État", v -> v.getEtat() != null ? v.getEtat().name() : "-"),
                ModuleViews.col("Disponibilité", v -> v.isDisponible() ? "Disponible" : "Indisponible")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.setOnAction(e -> {
            Vehicule v = table.getSelectionModel().getSelectedItem();
            if (v == null) { ModuleViews.showInfo("Sélection requise", "Sélectionnez un véhicule."); return; }
            v.setDisponible(!v.isDisponible());
            table.refresh();
        });

        addBtn.setOnAction(e -> {
            Dialog<ButtonType> dlg = new Dialog<>();
            dlg.setTitle("Ajouter un véhicule");
            dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            GridPane g = new GridPane();
            g.setHgap(10); g.setVgap(10); g.setPadding(new Insets(16));
            TextField immatF = new TextField();
            immatF.setPromptText("Ex : EE-741-CI");
            TextField marqueF = new TextField();
            TextField modeleF = new TextField();
            TextField capF = new TextField("18.0");
            ComboBox<Vehicule.TypeVehicule> typeCb = new ComboBox<>();
            typeCb.getItems().setAll(Vehicule.TypeVehicule.values());
            typeCb.setValue(Vehicule.TypeVehicule.CAMION);

            g.addRow(0, new Label("Immatriculation *"), immatF);
            g.addRow(1, new Label("Marque *"), marqueF);
            g.addRow(2, new Label("Modèle *"), modeleF);
            g.addRow(3, new Label("Type"), typeCb);
            g.addRow(4, new Label("Capacité (m³)"), capF);
            dlg.getDialogPane().setContent(g);

            dlg.showAndWait().ifPresent(btn -> {
                if (btn == ButtonType.OK) {
                    try {
                        ValidationUtil.exigerImmatriculation(immatF.getText());
                        ValidationUtil.exigerNonVide(marqueF.getText(), "marque");
                        ValidationUtil.exigerNonVide(modeleF.getText(), "modèle");
                        double cap = Double.parseDouble(capF.getText().trim().replace(",", "."));
                        int idTrans = store.getTransporteurs().isEmpty() ? 1 : store.getTransporteurs().get(0).getId();
                        store.getVehicules().add(new Vehicule(store.nextId(), immatF.getText().trim().toUpperCase(),
                                marqueF.getText().trim(), modeleF.getText().trim(), typeCb.getValue(),
                                cap, idTrans, Vehicule.EtatVehicule.BON, true));
                    } catch (ValidationException ex) {
                        ModuleViews.showError("Erreur de validation", ex.getMessage());
                    } catch (NumberFormatException ex) {
                        ModuleViews.showError("Erreur", "Capacité invalide.");
                    }
                }
            });
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    private static Node buildTransporteursTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        Button toggleBtn = new Button("Activer / Désactiver");
        toggleBtn.getStyleClass().add("btn-secondary");
        HBox bar = new HBox(10, new Label("Professionnels chargés du transport"), new Region(), toggleBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Transporteur> table = ModuleViews.styledTable();
        table.setItems(store.getTransporteurs());
        table.getColumns().addAll(
                ModuleViews.col("Nom", t -> t.getNom() + " " + (t.getPrenom() != null ? t.getPrenom() : "")),
                ModuleViews.col("Téléphone", Transporteur::getTelephone),
                ModuleViews.col("Permis", Transporteur::getNumeroPermis),
                ModuleViews.col("Adresse", Transporteur::getAdresse),
                ModuleViews.col("Disponibilité", t -> t.getDisponibilite() != null ? t.getDisponibilite().name() : "-"),
                ModuleViews.col("Compte", t -> t.isActif() ? "Actif" : "Désactivé")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.setOnAction(e -> {
            Transporteur t = table.getSelectionModel().getSelectedItem();
            if (t != null) { t.setActif(!t.isActif()); table.refresh(); }
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    private static Node buildManutentionnairesTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        Button toggleBtn = new Button("Basculer disponibilité");
        toggleBtn.getStyleClass().add("btn-secondary");
        HBox bar = new HBox(10, new Label("Équipes de chargement, déchargement et installation (RG07)"), new Region(), toggleBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Manutentionnaire> table = ModuleViews.styledTable();
        table.setItems(store.getManutentionnaires());
        table.getColumns().addAll(
                ModuleViews.col("Nom complet", m -> m.getNom() + " " + m.getPrenom()),
                ModuleViews.col("Téléphone", Manutentionnaire::getTelephone),
                ModuleViews.col("Adresse", Manutentionnaire::getAdresse),
                ModuleViews.col("Compétences", Manutentionnaire::getCompetences),
                ModuleViews.col("Disponibilité", m -> m.isDisponible() ? "Disponible" : "Affecté"),
                ModuleViews.col("Statut", m -> m.getStatut() != null ? m.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null) { m.setDisponible(!m.isDisponible()); table.refresh(); }
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    // ==================== RÉSERVATIONS, AFFECTATIONS & PRESTATIONS ====================
    static Node buildOperationsView() {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(
                new Tab("Réservations & Planification", buildReservationsTab()),
                new Tab("Affectation des ressources", buildAffectationsTab()),
                new Tab("Suivi des prestations", buildPrestationsTab())
        );
        return tabs;
    }

    private static Node buildReservationsTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        Button confirmBtn = new Button("Confirmer la réservation");
        confirmBtn.getStyleClass().add("btn-primary");
        HBox bar = new HBox(10, new Label("Calendrier et réservations (RG04)"), new Region(), confirmBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Reservation> table = ModuleViews.styledTable();
        table.setItems(store.getReservations());
        table.getColumns().addAll(
                ModuleViews.col("Référence", Reservation::getReference),
                ModuleViews.col("Demande liée", r -> store.getDemandeRefById(r.getIdDemande())),
                ModuleViews.col("Début", r -> r.getDateHeureDebut() != null ? r.getDateHeureDebut().toString().replace("T", " ") : "-"),
                ModuleViews.col("Fin", r -> r.getDateHeureFin() != null ? r.getDateHeureFin().toString().replace("T", " ") : "-"),
                ModuleViews.col("Statut", r -> r.getStatut() != null ? r.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        confirmBtn.setOnAction(e -> {
            Reservation r = table.getSelectionModel().getSelectedItem();
            if (r != null) { r.setStatut(Reservation.StatutReservation.CONFIRMEE); table.refresh(); }
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    private static Node buildAffectationsTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        TableView<Affectation> table = ModuleViews.styledTable();
        table.setItems(store.getAffectations());
        table.getColumns().addAll(
                ModuleViews.col("Réservation", a -> store.getReservationRefById(a.getIdReservation())),
                ModuleViews.col("Type ressource", a -> a.getTypeRessource() != null ? a.getTypeRessource().name() : "-"),
                ModuleViews.col("ID Ressource", a -> "#" + a.getIdRessource()),
                ModuleViews.col("Début", a -> a.getDateHeureDebut() != null ? a.getDateHeureDebut().toString().replace("T", " ") : "-"),
                ModuleViews.col("Fin", a -> a.getDateHeureFin() != null ? a.getDateHeureFin().toString().replace("T", " ") : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        box.getChildren().addAll(new Label("Affectations véhicules, transporteurs et manutentionnaires (RG05-RG07)"), table);
        return box;
    }

    private static Node buildPrestationsTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        Button advanceBtn = new Button("Passer à l'état suivant");
        advanceBtn.getStyleClass().add("btn-accent");
        HBox bar = new HBox(10, new Label("Suivi en direct des prestations (RG11)"), new Region(), advanceBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Prestation> table = ModuleViews.styledTable();
        table.setItems(store.getPrestations());
        table.getColumns().addAll(
                ModuleViews.col("ID", p -> "PREST-" + p.getId()),
                ModuleViews.col("Client", p -> store.getClientNameById(p.getIdClient())),
                ModuleViews.col("Réservation", p -> store.getReservationRefById(p.getIdReservation())),
                ModuleViews.col("Véhicule", p -> store.getVehiculeLabelById(p.getIdVehicule())),
                ModuleViews.col("État", p -> p.getEtat() != null ? p.getEtat().name() : "-"),
                ModuleViews.col("Observations", Prestation::getObservations)
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        advanceBtn.setOnAction(e -> {
            Prestation p = table.getSelectionModel().getSelectedItem();
            if (p == null) { ModuleViews.showInfo("Sélection requise", "Sélectionnez une prestation."); return; }
            if (p.getEtat() == Prestation.EtatPrestation.TERMINEE) {
                ModuleViews.showError("Règle de gestion RG11", "Une prestation terminée ne peut plus repasser en cours.");
                return;
            }
            if (p.getEtat() == Prestation.EtatPrestation.PLANIFIEE) p.setEtat(Prestation.EtatPrestation.EN_PREPARATION);
            else if (p.getEtat() == Prestation.EtatPrestation.EN_PREPARATION) p.setEtat(Prestation.EtatPrestation.EN_COURS);
            else if (p.getEtat() == Prestation.EtatPrestation.EN_COURS) {
                p.setEtat(Prestation.EtatPrestation.TERMINEE);
                p.setDateFin(LocalDateTime.now());
            }
            table.refresh();
        });

        box.getChildren().addAll(bar, table);
        return box;
    }
}
