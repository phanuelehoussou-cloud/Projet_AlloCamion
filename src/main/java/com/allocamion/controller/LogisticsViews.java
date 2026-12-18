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
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Vues logistiques & opérationnelles alignées sur les maquettes Figma :
 * Transporteurs (08), Véhicules (10), Manutentionnaires (12),
 * Réservations (16), Calendrier mensuel (17) et Kanban Prestations (22).
 */
final class LogisticsViews {

    private LogisticsViews() {
    }

    // ==================== VÉHICULES (Écran 10) ====================
    static Node buildVehiculesView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);

        Label totalVal = new Label("0"); totalVal.getStyleClass().add("kpi-value");
        Label dispoVal = new Label("0 / 0"); dispoVal.getStyleClass().add("kpi-value");
        Label missionVal = new Label("0"); missionVal.getStyleClass().add("kpi-value");
        Label panneVal = new Label("0"); panneVal.getStyleClass().add("kpi-value");

        ProgressBar dispoBar = new ProgressBar(0);
        dispoBar.setMaxWidth(Double.MAX_VALUE);

        VBox dispoCard = miniKpi("Disponibles", dispoVal);
        dispoCard.getChildren().add(dispoBar);

        HBox kpis = new HBox(12,
                miniKpi("Total du parc", totalVal),
                dispoCard,
                miniKpi("En mission", missionVal),
                miniKpi("À réviser / Panne", panneVal)
        );
        kpis.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        Runnable refreshKpis = () -> {
            long total = store.getVehicules().size();
            long dispo = store.getVehicules().stream().filter(Vehicule::isDisponible).count();
            long enPanne = store.getVehicules().stream().filter(v -> v.getEtat() != Vehicule.EtatVehicule.BON).count();
            totalVal.setText(String.valueOf(total));
            dispoVal.setText(dispo + " / " + total);
            dispoBar.setProgress(total > 0 ? (double) dispo / total : 0);
            missionVal.setText(String.valueOf(Math.max(0, total - dispo - enPanne)));
            panneVal.setText(String.valueOf(enPanne));
        };
        store.getVehicules().addListener((javafx.collections.ListChangeListener<Vehicule>) c -> refreshKpis.run());
        refreshKpis.run();

        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        VBox.setVgrow(card, Priority.ALWAYS);

        Button addBtn = new Button("+ Nouveau véhicule");
        addBtn.getStyleClass().add("btn-primary");
        Button toggleBtn = new Button("Disponibilité");
        toggleBtn.getStyleClass().add("btn-secondary");
        toggleBtn.setTooltip(new Tooltip("Sélectionnez un véhicule pour changer sa disponibilité"));
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(addBtn, toggleBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Parc de véhicules"), new Region(), deleteBtn, toggleBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Vehicule> table = ModuleViews.styledTable();
        table.setItems(store.getVehicules());
        TableColumn<Vehicule, String> colEtat = ModuleViews.statusCol("État", v -> v.getEtat() != null ? v.getEtat().name() : "-");
        colEtat.setMinWidth(100); colEtat.setPrefWidth(110); colEtat.setMaxWidth(128);
        TableColumn<Vehicule, String> colDispo = ModuleViews.statusCol("Disponibilité", v -> v.isDisponible() ? "DISPONIBLE" : "INDISPONIBLE");
        colDispo.setMinWidth(112); colDispo.setPrefWidth(122); colDispo.setMaxWidth(140);

        table.getColumns().addAll(
                ModuleViews.col("Immat.", Vehicule::getImmatriculation, 94, 102, 118),
                ModuleViews.col("Véhicule", v -> v.getMarque() + " " + v.getModele(), 135, 165, 0),
                ModuleViews.col("Type", v -> v.getTypeVehicule() != null ? ModuleViews.formatStatusLabel(v.getTypeVehicule().name()) : "-", 92, 104, 122),
                ModuleViews.col("Capacité", v -> String.format("%.1f m³", v.getCapaciteChargement()), 78, 86, 98),
                ModuleViews.col("Transporteur", v -> store.getTransporteurNameById(v.getIdTransporteur()), 120, 145, 0),
                colEtat,
                colDispo
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        toggleBtn.setOnAction(e -> {
            Vehicule v = table.getSelectionModel().getSelectedItem();
            if (v == null) return;
            try {
                store.toggleVehiculeDisponible(v);
                table.refresh();
                refreshKpis.run();
            } catch (RuntimeException ex) {
                ModuleViews.showError("Mise à jour impossible", ex.getMessage());
            }
        });
        deleteBtn.setOnAction(e -> {
            Vehicule v = table.getSelectionModel().getSelectedItem();
            if (v != null && UiDialogs.confirmDelete("le véhicule " + v.getImmatriculation())) {
                try {
                    store.supprimerVehicule(v);
                    refreshKpis.run();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
            }
        });

        addBtn.setOnAction(e -> {
            if (store.getTransporteurs().isEmpty()) {
                ModuleViews.showError("Transporteur requis", "Ajoutez d'abord un transporteur avant de créer un véhicule.");
                return;
            }
            GridPane g = new GridPane();
            g.setHgap(10); g.setVgap(10); g.setPadding(new Insets(12));
            TextField immatF = new TextField(); immatF.setPromptText("Ex : EE-741-CI");
            TextField marqueF = new TextField();
            TextField modeleF = new TextField();
            TextField capF = new TextField("18.0");
            ComboBox<Vehicule.TypeVehicule> typeCb = new ComboBox<>();
            typeCb.getItems().setAll(Vehicule.TypeVehicule.values());
            typeCb.setValue(Vehicule.TypeVehicule.CAMION);
            ComboBox<Transporteur> transCb = new ComboBox<>(store.getTransporteurs());
            transCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Transporteur item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? "" : (item.getNom() + " " + (item.getPrenom() != null ? item.getPrenom() : "")).trim());
                }
            });
            transCb.setButtonCell(transCb.getCellFactory().call(null));
            transCb.setValue(store.getTransporteurs().get(0));

            g.addRow(0, new Label("Immatriculation *"), immatF);
            g.addRow(1, new Label("Marque *"), marqueF);
            g.addRow(2, new Label("Modèle *"), modeleF);
            g.addRow(3, new Label("Type"), typeCb);
            g.addRow(4, new Label("Capacité (m³)"), capF);
            g.addRow(5, new Label("Transporteur *"), transCb);

            UiDialogs.showForm("Nouveau véhicule", g, () -> {
                try {
                    ValidationUtil.exigerImmatriculation(immatF.getText());
                    ValidationUtil.exigerNonVide(marqueF.getText(), "marque");
                    ValidationUtil.exigerNonVide(modeleF.getText(), "modèle");
                    ValidationUtil.exigerNonNull(transCb.getValue(), "transporteur");
                    double cap = Double.parseDouble(capF.getText().trim().replace(",", "."));
                    ValidationUtil.exigerMontantPositif(cap, "capacité");
                    store.ajouterVehicule(new Vehicule(0, immatF.getText().trim().toUpperCase(),
                            marqueF.getText().trim(), modeleF.getText().trim(), typeCb.getValue(),
                            cap, transCb.getValue().getId(), Vehicule.EtatVehicule.BON, true));
                    refreshKpis.run();
                    return null;
                } catch (NumberFormatException ex) {
                    return "La capacité doit être un nombre valide.";
                } catch (RuntimeException ex) {
                    return ex.getMessage();
                }
            });
        });

        card.getChildren().addAll(bar, table, ModuleViews.rgCallout("RG05 : Un véhicule indisponible ne peut pas être affecté à une nouvelle prestation."));
        root.getChildren().addAll(kpis, card);
        return root;
    }

    // ==================== TRANSPORTEURS (Écran 08) ====================
    static Node buildTransporteursView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-info");
        Runnable updateCount = () -> countBadge.setText(store.getTransporteurs().size() + " transporteurs");
        store.getTransporteurs().addListener((javafx.collections.ListChangeListener<Transporteur>) c -> updateCount.run());
        updateCount.run();

        Button addBtn = new Button("+ Nouveau");
        addBtn.getStyleClass().add("btn-primary");
        Button editBtn = new Button("Modifier");
        editBtn.getStyleClass().add("btn-secondary");
        Button toggleBtn = new Button("Actif / Inactif");
        toggleBtn.getStyleClass().add("btn-secondary");
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(countBadge, addBtn, editBtn, toggleBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Transporteurs"), countBadge, new Region(), deleteBtn, toggleBtn, editBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(2), Priority.ALWAYS);

        TableView<Transporteur> table = ModuleViews.styledTable();
        table.setItems(store.getTransporteurs());
        TableColumn<Transporteur, String> colDispo = ModuleViews.statusCol("Disponibilité", t -> t.getDisponibilite() != null ? t.getDisponibilite().name() : "-");
        colDispo.setMinWidth(115); colDispo.setPrefWidth(125); colDispo.setMaxWidth(145);
        TableColumn<Transporteur, String> colActif = ModuleViews.statusCol("Compte", t -> t.isActif() ? "ACTIF" : "INACTIF");
        colActif.setMinWidth(90); colActif.setPrefWidth(100); colActif.setMaxWidth(115);

        table.getColumns().addAll(
                ModuleViews.col("ID", t -> String.format("TRA-%03d", t.getId()), 78, 86, 100),
                ModuleViews.col("Transporteur", t -> t.getNom() + " " + (t.getPrenom() != null ? t.getPrenom() : ""), 130, 155, 0),
                ModuleViews.col("Téléphone", Transporteur::getTelephone, 95, 108, 125),
                ModuleViews.col("Adresse", Transporteur::getAdresse, 120, 155, 0),
                ModuleViews.col("Permis", Transporteur::getNumeroPermis, 105, 118, 135),
                colDispo,
                colActif
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        editBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        toggleBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        addBtn.setOnAction(e -> openTransporteurForm(null, store, table, updateCount));
        editBtn.setOnAction(e -> {
            Transporteur t = table.getSelectionModel().getSelectedItem();
            if (t != null) openTransporteurForm(t, store, table, updateCount);
        });
        toggleBtn.setOnAction(e -> {
            Transporteur t = table.getSelectionModel().getSelectedItem();
            if (t != null) {
                try {
                    store.toggleTransporteurActif(t);
                    table.refresh();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Mise à jour impossible", ex.getMessage());
                }
            }
        });
        deleteBtn.setOnAction(e -> {
            Transporteur t = table.getSelectionModel().getSelectedItem();
            if (t != null && UiDialogs.confirmDelete("le transporteur " + t.getNom())) {
                try {
                    store.supprimerTransporteur(t);
                    updateCount.run();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
            }
        });

        card.getChildren().addAll(bar, table);
        return card;
    }

    private static void openTransporteurForm(Transporteur existing, MockDataStore store,
                                             TableView<Transporteur> table, Runnable onSaved) {
        GridPane g = new GridPane();
        g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
        TextField nomF = new TextField(existing != null ? existing.getNom() : "");
        TextField prenomF = new TextField(existing != null && existing.getPrenom() != null ? existing.getPrenom() : "");
        TextField telF = new TextField(existing != null ? existing.getTelephone() : "");
        telF.setPromptText("Ex : 0709112233");
        TextField adrF = new TextField(existing != null ? existing.getAdresse() : "");
        TextField permisF = new TextField(existing != null ? existing.getNumeroPermis() : "");
        permisF.setPromptText("Ex : CI-ABJ-88412");
        ComboBox<Transporteur.StatutDisponibilite> dispoCb = new ComboBox<>();
        dispoCb.getItems().setAll(Transporteur.StatutDisponibilite.values());
        dispoCb.setValue(existing != null ? existing.getDisponibilite() : Transporteur.StatutDisponibilite.DISPONIBLE);

        g.addRow(0, new Label("Nom *"), nomF);
        g.addRow(1, new Label("Prénom *"), prenomF);
        g.addRow(2, new Label("Téléphone *"), telF);
        g.addRow(3, new Label("Adresse *"), adrF);
        g.addRow(4, new Label("N° Permis *"), permisF);
        g.addRow(5, new Label("Disponibilité"), dispoCb);

        UiDialogs.showForm(existing == null ? "Nouveau transporteur" : "Modifier le transporteur", g, () -> {
            try {
                ValidationUtil.exigerNonVide(nomF.getText(), "nom");
                ValidationUtil.exigerNonVide(prenomF.getText(), "prénom");
                ValidationUtil.exigerTelephone(telF.getText());
                ValidationUtil.exigerNonVide(adrF.getText(), "adresse");
                ValidationUtil.exigerNonVide(permisF.getText(), "numéro de permis");

                Transporteur t = new Transporteur();
                if (existing != null) {
                    t.setId(existing.getId());
                    t.setActif(existing.isActif());
                    t.setInformationsProfessionnelles(existing.getInformationsProfessionnelles());
                } else {
                    t.setActif(true);
                }
                t.setNom(nomF.getText().trim().toUpperCase());
                t.setPrenom(prenomF.getText().trim());
                t.setTelephone(telF.getText().trim());
                t.setAdresse(adrF.getText().trim());
                t.setNumeroPermis(permisF.getText().trim().toUpperCase());
                t.setDisponibilite(dispoCb.getValue());
                if (existing == null) {
                    store.ajouterTransporteur(t);
                } else {
                    store.modifierTransporteur(t);
                    table.refresh();
                }
                onSaved.run();
                return null;
            } catch (RuntimeException ex) {
                return ex.getMessage();
            }
        });
    }

    // ==================== MANUTENTIONNAIRES (Écran 12) ====================
    static Node buildManutentionnairesView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-info");
        Runnable updateCount = () -> countBadge.setText(store.getManutentionnaires().size() + " agents");
        store.getManutentionnaires().addListener((javafx.collections.ListChangeListener<Manutentionnaire>) c -> updateCount.run());
        updateCount.run();

        Button addBtn = new Button("+ Nouveau");
        addBtn.getStyleClass().add("btn-primary");
        Button editBtn = new Button("Modifier");
        editBtn.getStyleClass().add("btn-secondary");
        Button toggleDispoBtn = new Button("Disponibilité");
        toggleDispoBtn.getStyleClass().add("btn-secondary");
        Button toggleActifBtn = new Button("Actif / Inactif");
        toggleActifBtn.getStyleClass().add("btn-secondary");
        toggleActifBtn.setTooltip(new Tooltip("Activer ou désactiver le statut du manutentionnaire"));
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(countBadge, addBtn, editBtn, toggleDispoBtn, toggleActifBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Manutentionnaires"), countBadge, new Region(), deleteBtn, toggleActifBtn, toggleDispoBtn, editBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(2), Priority.ALWAYS);

        TableView<Manutentionnaire> table = ModuleViews.styledTable();
        table.setItems(store.getManutentionnaires());
        TableColumn<Manutentionnaire, String> colDispo = ModuleViews.statusCol("Disponibilité", m -> m.isDisponible() ? "DISPONIBLE" : "INDISPONIBLE");
        colDispo.setMinWidth(115); colDispo.setPrefWidth(125); colDispo.setMaxWidth(145);
        TableColumn<Manutentionnaire, String> colStat = ModuleViews.statusCol("Statut", m -> m.getStatut() != null ? m.getStatut().name() : "-");
        colStat.setMinWidth(90); colStat.setPrefWidth(100); colStat.setMaxWidth(115);

        table.getColumns().addAll(
                ModuleViews.col("ID", m -> String.format("MAN-%03d", m.getId()), 78, 86, 100),
                ModuleViews.col("Manutentionnaire", m -> m.getNom() + " " + m.getPrenom(), 130, 155, 0),
                ModuleViews.col("Compétences", Manutentionnaire::getCompetences, 160, 210, 0),
                ModuleViews.col("Téléphone", Manutentionnaire::getTelephone, 95, 108, 125),
                ModuleViews.col("Adresse", Manutentionnaire::getAdresse, 95, 115, 140),
                colDispo,
                colStat
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        editBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        toggleDispoBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        toggleActifBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        addBtn.setOnAction(e -> openManutentionnaireForm(null, store, table, updateCount));
        editBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null) openManutentionnaireForm(m, store, table, updateCount);
        });
        toggleDispoBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m == null) return;
            if (m.getStatut() == Manutentionnaire.StatutManutentionnaire.INACTIF) {
                ModuleViews.showError("Agent inactif", "Réactivez d'abord ce manutentionnaire avant de le déclarer disponible.");
                return;
            }
            try {
                store.toggleManutentionnaireDisponible(m);
                table.refresh();
            } catch (RuntimeException ex) {
                ModuleViews.showError("Mise à jour impossible", ex.getMessage());
            }
        });
        toggleActifBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m == null) return;
            try {
                store.toggleManutentionnaireStatut(m);
                table.refresh();
            } catch (RuntimeException ex) {
                ModuleViews.showError("Mise à jour impossible", ex.getMessage());
            }
        });
        deleteBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null && UiDialogs.confirmDelete("le manutentionnaire " + m.getNom())) {
                try {
                    store.supprimerManutentionnaire(m);
                    updateCount.run();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
            }
        });

        card.getChildren().addAll(bar, table, ModuleViews.rgCallout("RG07 : Un manutentionnaire ne peut pas être affecté à deux prestations simultanées."));
        return card;
    }

    private static void openManutentionnaireForm(Manutentionnaire existing, MockDataStore store,
                                                 TableView<Manutentionnaire> table, Runnable onSaved) {
        GridPane g = new GridPane();
        g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
        TextField nomF = new TextField(existing != null ? existing.getNom() : "");
        TextField prenomF = new TextField(existing != null ? existing.getPrenom() : "");
        TextField telF = new TextField(existing != null ? existing.getTelephone() : "");
        telF.setPromptText("Ex : 0701122334");
        TextField adrF = new TextField(existing != null ? existing.getAdresse() : "");
        TextField compF = new TextField(existing != null ? existing.getCompetences() : "Emballage, port charges lourdes");

        g.addRow(0, new Label("Nom *"), nomF);
        g.addRow(1, new Label("Prénom *"), prenomF);
        g.addRow(2, new Label("Téléphone *"), telF);
        g.addRow(3, new Label("Adresse *"), adrF);
        g.addRow(4, new Label("Compétences *"), compF);

        UiDialogs.showForm(existing == null ? "Nouveau manutentionnaire" : "Modifier le manutentionnaire", g, () -> {
            try {
                ValidationUtil.exigerNonVide(nomF.getText(), "nom");
                ValidationUtil.exigerNonVide(prenomF.getText(), "prénom");
                ValidationUtil.exigerTelephone(telF.getText());
                ValidationUtil.exigerNonVide(adrF.getText(), "adresse");
                ValidationUtil.exigerNonVide(compF.getText(), "compétences");

                if (existing == null) {
                    store.ajouterManutentionnaire(new Manutentionnaire(
                            0, nomF.getText().trim().toUpperCase(), prenomF.getText().trim(),
                            telF.getText().trim(), adrF.getText().trim(), compF.getText().trim(),
                            true, Manutentionnaire.StatutManutentionnaire.ACTIF));
                } else {
                    Manutentionnaire mod = new Manutentionnaire(
                            existing.getId(), nomF.getText().trim().toUpperCase(), prenomF.getText().trim(),
                            telF.getText().trim(), adrF.getText().trim(), compF.getText().trim(),
                            existing.isDisponible(), existing.getStatut());
                    store.modifierManutentionnaire(mod);
                    table.refresh();
                }
                onSaved.run();
                return null;
            } catch (RuntimeException ex) {
                return ex.getMessage();
            }
        });
    }

    // ==================== RÉSERVATIONS (Écran 16) ====================
    static Node buildReservationsView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-info");
        Runnable updateCount = () -> countBadge.setText(store.getReservations().size() + " réservations");
        store.getReservations().addListener((javafx.collections.ListChangeListener<Reservation>) c -> updateCount.run());
        updateCount.run();

        Button addBtn = new Button("+ Nouvelle");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setTooltip(new Tooltip("Créer une nouvelle réservation"));
        Button confirmBtn = new Button("Confirmer");
        confirmBtn.getStyleClass().add("btn-accent");
        confirmBtn.setTooltip(new Tooltip("Sélectionnez une réservation pour la confirmer"));
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(countBadge, addBtn, confirmBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Réservations planifiées"), countBadge, new Region(), deleteBtn, confirmBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(2), Priority.ALWAYS);

        TableView<Reservation> table = ModuleViews.styledTable();
        table.setItems(store.getReservations());
        TableColumn<Reservation, String> colStat = ModuleViews.statusCol("Statut", r -> r.getStatut() != null ? r.getStatut().name() : "-");
        colStat.setMinWidth(115); colStat.setPrefWidth(130); colStat.setMaxWidth(150);

        table.getColumns().addAll(
                ModuleViews.col("Référence", Reservation::getReference, 115, 128, 150),
                ModuleViews.col("Demande", r -> store.getDemandeRefById(r.getIdDemande()), 115, 128, 150),
                ModuleViews.col("Début", r -> ModuleViews.formatDateTime(r.getDateHeureDebut()), 130, 150, 0),
                ModuleViews.col("Fin", r -> ModuleViews.formatDateTime(r.getDateHeureFin()), 130, 150, 0),
                colStat
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        confirmBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        addBtn.setOnAction(e -> {
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
            ComboBox<DemandeDemenagement> demCb = new ComboBox<>(store.getDemandes());
            demCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(DemandeDemenagement item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? "" : item.getReference() + " - " + store.getClientNameById(item.getIdClient()));
                }
            });
            demCb.setButtonCell(demCb.getCellFactory().call(null));
            if (!store.getDemandes().isEmpty()) demCb.setValue(store.getDemandes().get(0));

            DatePicker datePicker = new DatePicker(LocalDate.now().plusDays(2));
            Spinner<Integer> hDebut = new Spinner<>(6, 20, 8);
            Spinner<Integer> hFin = new Spinner<>(7, 22, 13);

            g.addRow(0, new Label("Demande (RG04) *"), demCb);
            g.addRow(1, new Label("Date d'intervention *"), datePicker);
            g.addRow(2, new Label("Heure de début (h)"), hDebut);
            g.addRow(3, new Label("Heure de fin (h)"), hFin);

            UiDialogs.showForm("Nouvelle réservation", g, () -> {
                try {
                    ValidationUtil.exigerNonNull(demCb.getValue(), "demande");
                    ValidationUtil.exigerNonNull(datePicker.getValue(), "date d'intervention");
                    LocalDateTime debut = datePicker.getValue().atTime(hDebut.getValue(), 0);
                    LocalDateTime fin = datePicker.getValue().atTime(hFin.getValue(), 0);
                    ValidationUtil.exigerDateApres(debut, fin);

                    Reservation saved = store.ajouterReservation(new Reservation(
                            0, null, demCb.getValue().getId(),
                            debut, fin, Reservation.StatutReservation.EN_ATTENTE, LocalDateTime.now()));
                    String refRes = saved.getReference();
                    updateCount.run();
                    javafx.application.Platform.runLater(() -> UiAnimations.playJugglingBoxesSplash(
                            "Programmation de la réservation",
                            refRes + " - Planification du créneau en cours...",
                            5000,
                            null
                    ));
                    return null;
                } catch (RuntimeException ex) {
                    return ex.getMessage();
                }
            });
        });

        confirmBtn.setOnAction(e -> {
            Reservation r = table.getSelectionModel().getSelectedItem();
            if (r != null) {
                try {
                    store.confirmerReservation(r);
                    table.refresh();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Confirmation impossible (RG04)", ex.getMessage());
                }
            }
        });
        deleteBtn.setOnAction(e -> {
            Reservation r = table.getSelectionModel().getSelectedItem();
            if (r != null && UiDialogs.confirmDelete("la réservation " + r.getReference())) {
                try {
                    store.supprimerReservation(r);
                    updateCount.run();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible (RG13)", ex.getMessage());
                }
            }
        });

        card.getChildren().addAll(bar, table, ModuleViews.rgCallout("RG04 : Une réservation ne peut être confirmée sans demande de déménagement correspondante."));
        return card;
    }

    // ==================== CALENDRIER MENSUEL (Écran 17) ====================
    static Node buildCalendrierView() {
        MockDataStore store = MockDataStore.getInstance();
        ScrollPane scroll = new ScrollPane();
        scroll.setFitToWidth(true);

        VBox card = new VBox(14);
        card.getStyleClass().add("card");

        final YearMonth[] currentMonth = { YearMonth.now() };
        Label monthTitle = new Label();
        monthTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Label monthCountBadge = new Label();
        monthCountBadge.getStyleClass().add("pill-info");

        Button prevBtn = new Button("‹");
        prevBtn.getStyleClass().add("btn-secondary");
        prevBtn.setStyle("-fx-font-size: 15px; -fx-padding: 4 12 4 12;");
        Button todayBtn = new Button("Aujourd'hui");
        todayBtn.getStyleClass().add("btn-secondary");
        Button nextBtn = new Button("›");
        nextBtn.getStyleClass().add("btn-secondary");
        nextBtn.setStyle("-fx-font-size: 15px; -fx-padding: 4 12 4 12;");
        ModuleViews.keepFullWidth(prevBtn, todayBtn, nextBtn, monthCountBadge);

        HBox navGroup = new HBox(6, prevBtn, todayBtn, nextBtn);
        navGroup.setAlignment(Pos.CENTER_LEFT);
        ModuleViews.keepFullWidth(monthTitle, monthCountBadge);

        // Légende claire par statut (Planifiée, En cours, Terminée, Annulée)
        HBox legend = new HBox(8,
                ModuleViews.statusPill("PLANIFIEE"),
                ModuleViews.statusPill("EN_COURS"),
                ModuleViews.statusPill("TERMINEE"),
                ModuleViews.statusPill("ANNULEE")
        );
        legend.setAlignment(Pos.CENTER_LEFT);

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox headerLine = new HBox(12, navGroup, monthTitle, topSpacer, monthCountBadge);
        headerLine.setAlignment(Pos.CENTER_LEFT);

        VBox topBar = new VBox(8, headerLine, legend);

        GridPane grid = new GridPane();
        grid.setStyle("-fx-background-color: #E6F0ED; -fx-background-radius: 12; -fx-border-color: #DCECE8; -fx-border-radius: 12;");
        for (int i = 0; i < 7; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7.0);
            grid.getColumnConstraints().add(cc);
        }

        Runnable renderMonth = () -> {
            grid.getChildren().clear();
            YearMonth ym = currentMonth[0];
            String mName = ym.getMonth().getDisplayName(TextStyle.FULL, Locale.FRANCE);
            monthTitle.setText(mName.substring(0, 1).toUpperCase() + mName.substring(1) + " " + ym.getYear());

            String[] days = {"LUN", "MAR", "MER", "JEU", "VEN", "SAM", "DIM"};
            for (int c = 0; c < 7; c++) {
                Label h = new Label(days[c]);
                h.getStyleClass().add("calendar-header-cell");
                h.setMaxWidth(Double.MAX_VALUE);
                grid.add(h, c, 0);
            }

            LocalDate firstOfMonth = ym.atDay(1);
            int offset = firstOfMonth.getDayOfWeek().getValue() - 1;
            LocalDate startCell = firstOfMonth.minusDays(offset);
            int totalCells = ((offset + ym.lengthOfMonth() + 6) / 7) * 7;

            int monthEvents = 0;
            for (int i = 0; i < totalCells; i++) {
                LocalDate date = startCell.plusDays(i);
                int row = (i / 7) + 1;
                int col = i % 7;
                boolean inMonth = YearMonth.from(date).equals(ym);
                boolean isToday = date.equals(LocalDate.now());
                boolean isWeekend = col >= 5;

                VBox cell = new VBox(5);
                cell.getStyleClass().add("calendar-cell");
                if (!inMonth) cell.getStyleClass().add("calendar-cell-outside");
                else if (isToday) cell.getStyleClass().add("calendar-cell-today");
                else if (isWeekend) cell.getStyleClass().add("calendar-cell-weekend");

                Label dayNum = new Label(String.valueOf(date.getDayOfMonth()));
                if (isToday) {
                    dayNum.setStyle("-fx-font-weight: bold; -fx-font-size: 11px; -fx-text-fill: #FFFFFF; -fx-background-color: #17524E; -fx-padding: 2 7 2 7; -fx-background-radius: 999;");
                } else {
                    dayNum.setStyle("-fx-font-weight: bold; -fx-font-size: 11.5px; -fx-text-fill: " + (inMonth ? "#1E293B;" : "#94A3B8;"));
                }
                HBox dayHeader = new HBox(dayNum);
                dayHeader.setAlignment(Pos.CENTER_LEFT);
                cell.getChildren().add(dayHeader);

                // 1. Prestations du jour (En cours, Terminée, Planifiée, Annulée)
                for (Prestation p : store.getPrestations()) {
                    if (p.getDateDebut() != null && p.getDateDebut().toLocalDate().equals(date)) {
                        if (inMonth) monthEvents++;
                        String etatName = p.getEtat() != null ? p.getEtat().name() : "PLANIFIEE";
                        String prefix = switch (etatName) {
                            case "EN_COURS" -> "● ";
                            case "TERMINEE" -> "✓ ";
                            case "ANNULEE" -> "✕ ";
                            default -> "○ ";
                        };
                        String styleCls = switch (etatName) {
                            case "EN_COURS", "EN_PREPARATION" -> "cal-ev-progress";
                            case "TERMINEE" -> "cal-ev-done";
                            case "ANNULEE" -> "cal-ev-cancelled";
                            default -> "cal-ev-planned";
                        };
                        String client = store.getClientNameById(p.getIdClient());
                        Label evPill = new Label(prefix + client);
                        evPill.getStyleClass().addAll("cal-ev", styleCls);
                        evPill.setMaxWidth(Double.MAX_VALUE);
                        String statutFr = ModuleViews.formatStatusLabel(etatName);
                        Tooltip.install(evPill, new Tooltip("PRE-" + String.format("%04d", p.getId()) + " · " + statutFr
                                + "\nClient : " + client
                                + "\nVéhicule : " + store.getVehiculeLabelById(p.getIdVehicule())));
                        evPill.setOnMouseClicked(ev -> ModuleViews.showInfo("Prestation PRE-" + String.format("%04d", p.getId()),
                                "Statut : " + statutFr
                                        + "\nClient : " + client
                                        + "\nVéhicule : " + store.getVehiculeLabelById(p.getIdVehicule())
                                        + "\nDébut : " + ModuleViews.formatDateTime(p.getDateDebut())
                                        + "\nFin : " + ModuleViews.formatDateTime(p.getDateFin())
                                        + "\nObservations : " + (p.getObservations() != null ? p.getObservations() : "-")));
                        cell.getChildren().add(evPill);
                    }
                }

                // 2. Réservations du jour
                for (Reservation r : store.getReservations()) {
                    if (r.getDateHeureDebut() != null && r.getDateHeureDebut().toLocalDate().equals(date)) {
                        if (inMonth) monthEvents++;
                        String hhmm = String.format("%02d:%02d", r.getDateHeureDebut().getHour(), r.getDateHeureDebut().getMinute());
                        String stName = r.getStatut() != null ? r.getStatut().name() : "EN_ATTENTE";
                        String styleCls = switch (stName) {
                            case "CONFIRMEE" -> "cal-ev-done";
                            case "ANNULEE" -> "cal-ev-cancelled";
                            default -> "cal-ev-planned";
                        };
                        String prefix = "CONFIRMEE".equals(stName) ? "✓ " : ("ANNULEE".equals(stName) ? "✕ " : "○ ");
                        Label pill = new Label(prefix + hhmm + " · " + r.getReference());
                        pill.getStyleClass().addAll("cal-ev", styleCls);
                        pill.setMaxWidth(Double.MAX_VALUE);
                        String statutFr = ModuleViews.formatStatusLabel(stName);
                        Tooltip.install(pill, new Tooltip(r.getReference() + " (" + statutFr + ")\nHoraire : " + hhmm + "\nCliquez pour le détail"));
                        pill.setOnMouseClicked(ev -> ModuleViews.showInfo("Réservation " + r.getReference(),
                                "Demande : " + store.getDemandeRefById(r.getIdDemande())
                                        + "\nDébut : " + ModuleViews.formatDateTime(r.getDateHeureDebut())
                                        + "\nFin : " + ModuleViews.formatDateTime(r.getDateHeureFin())
                                        + "\nStatut : " + statutFr));
                        cell.getChildren().add(pill);
                    }
                }

                grid.add(cell, col, row);
            }
            monthCountBadge.setText(monthEvents + (monthEvents > 1 ? " événements ce mois" : " événement ce mois"));
            UiAnimations.fadeSlideIn(grid, 6, 160);
        };

        prevBtn.setOnAction(e -> { currentMonth[0] = currentMonth[0].minusMonths(1); renderMonth.run(); });
        nextBtn.setOnAction(e -> { currentMonth[0] = currentMonth[0].plusMonths(1); renderMonth.run(); });
        todayBtn.setOnAction(e -> { currentMonth[0] = YearMonth.now(); renderMonth.run(); });
        store.getPrestations().addListener((javafx.collections.ListChangeListener<Prestation>) c -> renderMonth.run());
        store.getReservations().addListener((javafx.collections.ListChangeListener<Reservation>) c -> renderMonth.run());
        renderMonth.run();

        card.getChildren().addAll(topBar, grid);
        scroll.setContent(card);
        return scroll;
    }

    // ==================== KANBAN PRESTATIONS (Écran 22) ====================
    static Node buildPrestationsKanbanView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(12);

        Label totalBadge = new Label();
        totalBadge.getStyleClass().add("pill-info");
        CheckBox showCancelledCb = new CheckBox("Afficher annulées");
        showCancelledCb.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569;");

        Button addBtn = new Button("+ Nouvelle prestation");
        addBtn.getStyleClass().add("btn-primary");
        ModuleViews.keepFullWidth(totalBadge, showCancelledCb, addBtn);

        Region barSpacer = new Region();
        HBox.setHgrow(barSpacer, Priority.ALWAYS);
        HBox toolbar = new HBox(12, new Label("Suivi opérationnel"), totalBadge, showCancelledCb, barSpacer, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("card");
        toolbar.setStyle("-fx-padding: 12 16 12 16;");

        HBox board = new HBox(12);
        board.setFillHeight(true);

        ScrollPane horizontalScroll = new ScrollPane(board);
        horizontalScroll.setFitToHeight(true);
        horizontalScroll.setFitToWidth(true);
        horizontalScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        horizontalScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        VBox.setVgrow(horizontalScroll, Priority.ALWAYS);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            board.getChildren().clear();
            long totalCount = store.getPrestations().size();
            long cancelledCount = store.getPrestations().stream()
                    .filter(p -> p.getEtat() == Prestation.EtatPrestation.ANNULEE).count();
            totalBadge.setText(totalCount + (totalCount > 1 ? " prestations" : " prestation"));
            showCancelledCb.setText("Afficher annulées (" + cancelledCount + ")");

            java.util.List<Prestation.EtatPrestation> columnsToShow = new java.util.ArrayList<>();
            columnsToShow.add(Prestation.EtatPrestation.PLANIFIEE);
            columnsToShow.add(Prestation.EtatPrestation.EN_PREPARATION);
            columnsToShow.add(Prestation.EtatPrestation.EN_COURS);
            columnsToShow.add(Prestation.EtatPrestation.TERMINEE);
            if (showCancelledCb.isSelected()) {
                columnsToShow.add(Prestation.EtatPrestation.ANNULEE);
            }

            java.util.List<VBox> colNodes = new java.util.ArrayList<>();
            for (Prestation.EtatPrestation etat : columnsToShow) {
                VBox colBox = new VBox(10);
                colBox.getStyleClass().add("kanban-column");
                colBox.setMinWidth(178);
                colBox.setPrefWidth(210);
                HBox.setHgrow(colBox, Priority.ALWAYS);

                long count = store.getPrestations().stream().filter(p -> p.getEtat() == etat).count();
                Label countPill = new Label(String.valueOf(count));
                countPill.getStyleClass().add("pill-neutral");
                HBox header = new HBox(6, ModuleViews.statusPill(etat.name()), new Region(), countPill);
                header.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);
                colBox.getChildren().add(header);

                String accentColor = switch (etat) {
                    case PLANIFIEE -> "#17524E";
                    case EN_PREPARATION -> "#D2955A";
                    case EN_COURS -> "#D97706";
                    case TERMINEE -> "#059669";
                    case ANNULEE -> "#DC2626";
                };

                boolean hasCards = false;
                for (Prestation p : store.getPrestations()) {
                    if (p.getEtat() != etat) continue;
                    hasCards = true;

                    VBox card = new VBox(8);
                    card.getStyleClass().add("kanban-card");
                    card.setStyle("-fx-border-color: #E2ECE9 #E2ECE9 #E2ECE9 " + accentColor + "; -fx-border-width: 1 1 1 4; -fx-padding: 13 14 13 14;");
                    UiAnimations.addHoverLift(card);

                    Label refLbl = new Label("PRE-" + String.format("%04d", p.getId()));
                    refLbl.getStyleClass().add("pill-info");
                    refLbl.setStyle("-fx-font-size: 10px; -fx-padding: 2 8 2 8;");
                    String shortDate = p.getDateDebut() != null
                            ? p.getDateDebut().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM", Locale.FRANCE))
                            : "-";
                    Label dateLbl = new Label(shortDate);
                    dateLbl.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #64748B; -fx-font-weight: bold;");
                    ModuleViews.keepFullWidth(refLbl, dateLbl);
                    Region topSpacer = new Region();
                    HBox.setHgrow(topSpacer, Priority.ALWAYS);
                    HBox topRow = new HBox(4, refLbl, topSpacer, dateLbl);
                    topRow.setAlignment(Pos.CENTER_LEFT);

                    // Avatar initiales + Nom client
                    String clientName = store.getClientNameById(p.getIdClient());
                    String[] words = clientName.trim().split("\\s+");
                    String initials = words.length >= 2
                            ? (words[0].substring(0, 1) + words[1].substring(0, 1)).toUpperCase()
                            : (clientName.length() >= 2 ? clientName.substring(0, 2).toUpperCase() : "CL");
                    Label avatar = new Label(initials);
                    avatar.setMinSize(28, 28);
                    avatar.setPrefSize(28, 28);
                    avatar.setMaxSize(28, 28);
                    avatar.setAlignment(Pos.CENTER);
                    avatar.setStyle("-fx-background-color: " + accentColor + "; -fx-text-fill: #FFFFFF; -fx-font-size: 10.5px; -fx-font-weight: bold; -fx-background-radius: 999;");

                    Label clientLbl = new Label(clientName);
                    clientLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #0F172A;");
                    clientLbl.setWrapText(true);
                    HBox clientRow = new HBox(8, avatar, clientLbl);
                    clientRow.setAlignment(Pos.CENTER_LEFT);

                    Label vehLbl = new Label(store.getVehiculeLabelById(p.getIdVehicule()));
                    vehLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #17524E; -fx-font-weight: bold;");
                    vehLbl.setWrapText(true);
                    HBox vehRow = new HBox(6, UiIcons.coloredIcon("vehicules", "#17524E"), vehLbl);
                    vehRow.setAlignment(Pos.CENTER_LEFT);
                    vehRow.setStyle("-fx-background-color: #F4F8F7; -fx-border-color: #E2ECE9; -fx-border-radius: 8; -fx-background-radius: 8; -fx-padding: 6 9 6 9;");

                    Label obs = new Label(p.getObservations() != null && !p.getObservations().isBlank()
                            ? p.getObservations() : "Aucune observation");
                    obs.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B; -fx-line-spacing: 2;");
                    obs.setWrapText(true);

                    // Mini barre d'avancement visuel
                    double stepProgress = switch (etat) {
                        case PLANIFIEE -> 0.25;
                        case EN_PREPARATION -> 0.50;
                        case EN_COURS -> 0.75;
                        case TERMINEE -> 1.0;
                        case ANNULEE -> 0.0;
                    };
                    ProgressBar stepBar = new ProgressBar(stepProgress);
                    stepBar.setMaxWidth(Double.MAX_VALUE);
                    stepBar.setPrefHeight(5);
                    stepBar.setMinHeight(5);
                    stepBar.setMaxHeight(5);
                    stepBar.setStyle("-fx-accent: " + accentColor + ";");

                    card.getChildren().addAll(topRow, clientRow, vehRow, obs, stepBar);

                    if (etat != Prestation.EtatPrestation.TERMINEE && etat != Prestation.EtatPrestation.ANNULEE) {
                        boolean isClosing = etat == Prestation.EtatPrestation.EN_COURS;
                        Button nextBtn = new Button(isClosing ? "Clôturer ✓" : "Avancer →");
                        nextBtn.getStyleClass().add(isClosing ? "btn-primary" : "btn-secondary");
                        nextBtn.setStyle("-fx-font-size: 11px; -fx-padding: 5 11 5 11;");
                        ModuleViews.keepFullWidth(nextBtn);
                        nextBtn.setOnAction(ev -> {
                            ev.consume();
                            Prestation.EtatPrestation nextEtat = p.getEtat();
                            if (p.getEtat() == Prestation.EtatPrestation.PLANIFIEE) nextEtat = Prestation.EtatPrestation.EN_PREPARATION;
                            else if (p.getEtat() == Prestation.EtatPrestation.EN_PREPARATION) nextEtat = Prestation.EtatPrestation.EN_COURS;
                            else if (p.getEtat() == Prestation.EtatPrestation.EN_COURS) nextEtat = Prestation.EtatPrestation.TERMINEE;
                            try {
                                store.changerEtatPrestation(p, nextEtat);
                                rebuild[0].run();
                            } catch (RuntimeException ex) {
                                ModuleViews.showError("Transition impossible", ex.getMessage());
                            }
                        });

                        Button cancelBtn = new Button("✕");
                        cancelBtn.getStyleClass().add("modal-close-btn");
                        cancelBtn.setTooltip(new Tooltip("Annuler cette prestation"));
                        cancelBtn.setOnAction(ev -> {
                            ev.consume();
                            if (UiDialogs.confirm("Annuler la prestation ?",
                                    "La prestation PRE-" + String.format("%04d", p.getId()) + " passera en statut Annulée.",
                                    "Annuler la prestation", "Retour", "reclamations", true)) {
                                try {
                                    store.changerEtatPrestation(p, Prestation.EtatPrestation.ANNULEE);
                                    rebuild[0].run();
                                } catch (RuntimeException ex) {
                                    ModuleViews.showError("Annulation impossible", ex.getMessage());
                                }
                            }
                        });

                        Region actSpacer = new Region();
                        HBox.setHgrow(actSpacer, Priority.ALWAYS);
                        HBox actions = new HBox(6, nextBtn, actSpacer, cancelBtn);
                        actions.setAlignment(Pos.CENTER_LEFT);
                        actions.setStyle("-fx-padding: 6 0 0 0; -fx-border-color: #EEF4F2 transparent transparent transparent; -fx-border-width: 1 0 0 0;");
                        card.getChildren().add(actions);
                    }

                    card.setOnMouseClicked(ev -> {
                        if (ev.getClickCount() == 2) {
                            ModuleViews.showInfo("Prestation PRE-" + String.format("%04d", p.getId()),
                                    "Client : " + store.getClientNameById(p.getIdClient())
                                            + "\nVéhicule : " + store.getVehiculeLabelById(p.getIdVehicule())
                                            + "\nDébut : " + ModuleViews.formatDateTime(p.getDateDebut())
                                            + "\nFin : " + ModuleViews.formatDateTime(p.getDateFin())
                                            + "\nÉtat : " + ModuleViews.formatStatusLabel(p.getEtat().name())
                                            + "\nObservations : " + (p.getObservations() != null ? p.getObservations() : "-"));
                        }
                    });

                    colBox.getChildren().add(card);
                }

                if (!hasCards) {
                    VBox emptySlot = new VBox(4);
                    emptySlot.getStyleClass().add("kanban-empty-slot");
                    Label emptyLbl = new Label("Aucune prestation");
                    emptyLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #94A3B8; -fx-font-weight: bold;");
                    emptySlot.getChildren().add(emptyLbl);
                    colBox.getChildren().add(emptySlot);
                }

                colNodes.add(colBox);
                board.getChildren().add(colBox);
            }
            UiAnimations.staggerFadeSlideIn(colNodes, 35);
        };

        showCancelledCb.selectedProperty().addListener((o, ov, nv) -> rebuild[0].run());
        store.getPrestations().addListener((javafx.collections.ListChangeListener<Prestation>) c -> rebuild[0].run());

        addBtn.setOnAction(e -> {
            java.util.List<Vehicule> dispoVehs = store.getVehicules().stream()
                    .filter(v -> v.isDisponible() && v.getEtat() != Vehicule.EtatVehicule.EN_PANNE).toList();
            if (dispoVehs.isEmpty()) {
                ModuleViews.showError("Aucun véhicule disponible (RG05)",
                        "Tous les véhicules sont actuellement indisponibles. Libérez un véhicule avant de planifier une prestation.");
                return;
            }
            java.util.Set<Integer> resAvecPrestation = store.getPrestations().stream()
                    .map(Prestation::getIdReservation).collect(java.util.stream.Collectors.toSet());
            java.util.List<Reservation> resDisponibles = store.getReservations().stream()
                    .filter(r -> r.getStatut() == Reservation.StatutReservation.CONFIRMEE
                            && !resAvecPrestation.contains(r.getId()))
                    .toList();
            if (resDisponibles.isEmpty()) {
                ModuleViews.showError("Aucune réservation confirmée disponible (RG04)",
                        "Confirmez d'abord une réservation sans prestation existante avant de planifier une prestation.");
                return;
            }
            GridPane g = new GridPane();
            ComboBox<Reservation> resCb = new ComboBox<>(javafx.collections.FXCollections.observableArrayList(resDisponibles));
            resCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Reservation item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) setText("");
                    else {
                        int idCli = store.getDemandes().stream()
                                .filter(d -> d.getId() == item.getIdDemande())
                                .map(DemandeDemenagement::getIdClient).findFirst().orElse(0);
                        setText(item.getReference() + " - " + store.getClientNameById(idCli));
                    }
                }
            });
            resCb.setButtonCell(resCb.getCellFactory().call(null));
            resCb.setValue(resDisponibles.get(0));

            ComboBox<Vehicule> vehCb = new ComboBox<>(javafx.collections.FXCollections.observableArrayList(dispoVehs));
            vehCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Vehicule item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? "" : item.getImmatriculation() + " - " + item.getMarque() + " " + item.getModele());
                }
            });
            vehCb.setButtonCell(vehCb.getCellFactory().call(null));
            vehCb.setValue(dispoVehs.get(0));

            TextArea obsF = new TextArea();
            obsF.setPromptText("Instructions équipe terrain...");
            obsF.setPrefRowCount(3);
            obsF.setWrapText(true);

            g.addRow(0, new Label("Réservation confirmée (RG04) *"), resCb);
            g.addRow(1, new Label("Véhicule disponible (RG05) *"), vehCb);
            g.addRow(2, new Label("Observations"), obsF);

            UiDialogs.showForm("Nouvelle prestation", g, () -> {
                if (resCb.getValue() == null) return "Veuillez sélectionner une réservation confirmée.";
                if (vehCb.getValue() == null) return "Veuillez sélectionner un véhicule disponible.";
                Reservation res = resCb.getValue();
                int idClient = store.getDemandes().stream()
                        .filter(d -> d.getId() == res.getIdDemande())
                        .map(DemandeDemenagement::getIdClient).findFirst()
                        .orElse(store.getClients().isEmpty() ? 1 : store.getClients().get(0).getId());
                String clName = store.getClientNameById(idClient);
                try {
                    store.ajouterPrestation(new Prestation(
                            0, idClient, res.getId(), vehCb.getValue().getId(),
                            res.getDateHeureDebut() != null ? res.getDateHeureDebut() : LocalDateTime.now(),
                            null, Prestation.EtatPrestation.PLANIFIEE, obsF.getText().trim()));
                    rebuild[0].run();
                    javafx.application.Platform.runLater(() -> UiAnimations.playJugglingBoxesSplash(
                            "Programmation de la prestation",
                            clName + " - Préparation des cartons et de l'équipe...",
                            5000,
                            null
                    ));
                    return null;
                } catch (RuntimeException ex) {
                    return ex.getMessage();
                }
            });
        });

        rebuild[0].run();

        root.getChildren().addAll(toolbar, horizontalScroll,
                ModuleViews.rgCallout("RG11 : Une prestation terminée ne peut pas repasser en cours."));
        return root;
    }

    private static VBox miniKpi(String label, Label valueLabel) {
        VBox box = new VBox(4);
        box.getStyleClass().add("kpi-card");
        Label l = new Label(label); l.getStyleClass().add("kpi-label");
        box.getChildren().addAll(l, valueLabel);
        return box;
    }
}
