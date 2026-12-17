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
            v.setDisponible(!v.isDisponible());
            table.refresh();
            refreshKpis.run();
        });
        deleteBtn.setOnAction(e -> {
            Vehicule v = table.getSelectionModel().getSelectedItem();
            if (v != null && UiDialogs.confirmDelete("le véhicule " + v.getImmatriculation())) {
                store.getVehicules().remove(v);
                refreshKpis.run();
            }
        });

        addBtn.setOnAction(e -> {
            GridPane g = new GridPane();
            g.setHgap(10); g.setVgap(10); g.setPadding(new Insets(12));
            TextField immatF = new TextField(); immatF.setPromptText("Ex : EE-741-CI");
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

            UiDialogs.showForm("Nouveau véhicule", g, () -> {
                try {
                    ValidationUtil.exigerImmatriculation(immatF.getText());
                    ValidationUtil.exigerNonVide(marqueF.getText(), "marque");
                    ValidationUtil.exigerNonVide(modeleF.getText(), "modèle");
                    double cap = Double.parseDouble(capF.getText().trim().replace(",", "."));
                    ValidationUtil.exigerMontantPositif(cap, "capacité");
                    int idTrans = store.getTransporteurs().isEmpty() ? 1 : store.getTransporteurs().get(0).getId();
                    store.getVehicules().add(new Vehicule(store.nextId(), immatF.getText().trim().toUpperCase(),
                            marqueF.getText().trim(), modeleF.getText().trim(), typeCb.getValue(),
                            cap, idTrans, Vehicule.EtatVehicule.BON, true));
                    refreshKpis.run();
                    return null;
                } catch (ValidationException ex) {
                    return ex.getMessage();
                } catch (NumberFormatException ex) {
                    return "La capacité doit être un nombre valide.";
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
            if (t != null) { t.setActif(!t.isActif()); table.refresh(); }
        });
        deleteBtn.setOnAction(e -> {
            Transporteur t = table.getSelectionModel().getSelectedItem();
            if (t != null && UiDialogs.confirmDelete("le transporteur " + t.getNom())) {
                store.getTransporteurs().remove(t);
                updateCount.run();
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

                Transporteur t = existing != null ? existing : new Transporteur();
                if (existing == null) {
                    t.setId(store.nextId());
                    t.setActif(true);
                }
                t.setNom(nomF.getText().trim().toUpperCase());
                t.setPrenom(prenomF.getText().trim());
                t.setTelephone(telF.getText().trim());
                t.setAdresse(adrF.getText().trim());
                t.setNumeroPermis(permisF.getText().trim().toUpperCase());
                t.setDisponibilite(dispoCb.getValue());
                if (existing == null) {
                    store.getTransporteurs().add(t);
                } else {
                    table.refresh();
                }
                onSaved.run();
                return null;
            } catch (ValidationException ex) {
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
        updateCount.run();

        Button addBtn = new Button("+ Nouveau");
        addBtn.getStyleClass().add("btn-primary");
        Button editBtn = new Button("Modifier");
        editBtn.getStyleClass().add("btn-secondary");
        Button toggleBtn = new Button("Disponibilité");
        toggleBtn.getStyleClass().add("btn-secondary");
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(countBadge, addBtn, editBtn, toggleBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Manutentionnaires"), countBadge, new Region(), deleteBtn, toggleBtn, editBtn, addBtn);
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
        toggleBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        addBtn.setOnAction(e -> openManutentionnaireForm(null, store, table, updateCount));
        editBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null) openManutentionnaireForm(m, store, table, updateCount);
        });
        toggleBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null) { m.setDisponible(!m.isDisponible()); table.refresh(); }
        });
        deleteBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null && UiDialogs.confirmDelete("le manutentionnaire " + m.getNom())) {
                store.getManutentionnaires().remove(m);
                updateCount.run();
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
                    store.getManutentionnaires().add(new Manutentionnaire(
                            store.nextId(), nomF.getText().trim().toUpperCase(), prenomF.getText().trim(),
                            telF.getText().trim(), adrF.getText().trim(), compF.getText().trim(),
                            true, Manutentionnaire.StatutManutentionnaire.ACTIF));
                } else {
                    existing.setNom(nomF.getText().trim().toUpperCase());
                    existing.setPrenom(prenomF.getText().trim());
                    existing.setTelephone(telF.getText().trim());
                    existing.setAdresse(adrF.getText().trim());
                    existing.setCompetences(compF.getText().trim());
                    table.refresh();
                }
                onSaved.run();
                return null;
            } catch (ValidationException ex) {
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
                    setText(empty || item == null ? "" : item.getReference() + " — " + store.getClientNameById(item.getIdClient()));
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

                    int id = store.nextId();
                    store.getReservations().add(new Reservation(
                            id, String.format("RES-2026-%03d", id), demCb.getValue().getId(),
                            debut, fin, Reservation.StatutReservation.EN_ATTENTE, LocalDateTime.now()));
                    updateCount.run();
                    return null;
                } catch (ValidationException ex) {
                    return ex.getMessage();
                }
            });
        });

        confirmBtn.setOnAction(e -> {
            Reservation r = table.getSelectionModel().getSelectedItem();
            if (r != null) { r.setStatut(Reservation.StatutReservation.CONFIRMEE); table.refresh(); }
        });
        deleteBtn.setOnAction(e -> {
            Reservation r = table.getSelectionModel().getSelectedItem();
            if (r != null && UiDialogs.confirmDelete("la réservation " + r.getReference())) {
                store.getReservations().remove(r);
                updateCount.run();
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
        monthTitle.getStyleClass().add("section-title");

        Button prevBtn = new Button("◀"); prevBtn.getStyleClass().add("btn-secondary");
        Button todayBtn = new Button("Aujourd'hui"); todayBtn.getStyleClass().add("btn-secondary");
        Button nextBtn = new Button("▶"); nextBtn.getStyleClass().add("btn-secondary");

        HBox topBar = new HBox(8, prevBtn, todayBtn, nextBtn, monthTitle, new Region(),
                ModuleViews.statusPill("PLANIFIEE"), ModuleViews.statusPill("EN_COURS"));
        topBar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(topBar.getChildren().get(4), Priority.ALWAYS);

        GridPane grid = new GridPane();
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

            String[] days = {"LUN.", "MAR.", "MER.", "JEU.", "VEN.", "SAM.", "DIM."};
            for (int c = 0; c < 7; c++) {
                Label h = new Label(days[c]);
                h.getStyleClass().add("calendar-header-cell");
                h.setMaxWidth(Double.MAX_VALUE);
                grid.add(h, c, 0);
            }

            LocalDate first = ym.atDay(1);
            int offset = first.getDayOfWeek().getValue() - 1;
            int totalDays = ym.lengthOfMonth();
            int row = 1;
            int col = offset;

            for (int day = 1; day <= totalDays; day++) {
                LocalDate date = ym.atDay(day);
                VBox cell = new VBox(4);
                cell.getStyleClass().add("calendar-cell");
                Label dayNum = new Label(String.valueOf(day));
                dayNum.setStyle(date.equals(LocalDate.now())
                        ? "-fx-font-weight: bold; -fx-text-fill: #FFFFFF; -fx-background-color: #134E46; -fx-padding: 2 6 2 6; -fx-background-radius: 999;"
                        : "-fx-font-weight: bold; -fx-text-fill: #374151;");
                cell.getChildren().add(dayNum);

                for (Reservation r : store.getReservations()) {
                    if (r.getDateHeureDebut() != null && r.getDateHeureDebut().toLocalDate().equals(date)) {
                        String hhmm = String.format("%02d:%02d", r.getDateHeureDebut().getHour(), r.getDateHeureDebut().getMinute());
                        Label pill = new Label(r.getReference() + " · " + hhmm);
                        pill.getStyleClass().add("calendar-pill");
                        pill.setMaxWidth(Double.MAX_VALUE);
                        String statutFr = r.getStatut() != null ? ModuleViews.formatStatusLabel(r.getStatut().name()) : "-";
                        Tooltip.install(pill, new Tooltip(r.getReference() + " (" + statutFr + ")\nCliquez pour voir le détail"));
                        pill.setOnMouseClicked(ev -> ModuleViews.showInfo("Réservation " + r.getReference(),
                                "Demande : " + store.getDemandeRefById(r.getIdDemande())
                                        + "\nDébut : " + ModuleViews.formatDateTime(r.getDateHeureDebut())
                                        + "\nFin : " + ModuleViews.formatDateTime(r.getDateHeureFin())
                                        + "\nStatut : " + statutFr));
                        cell.getChildren().add(pill);
                    }
                }
                grid.add(cell, col, row);
                col++;
                if (col == 7) { col = 0; row++; }
            }
        };

        prevBtn.setOnAction(e -> { currentMonth[0] = currentMonth[0].minusMonths(1); renderMonth.run(); });
        nextBtn.setOnAction(e -> { currentMonth[0] = currentMonth[0].plusMonths(1); renderMonth.run(); });
        todayBtn.setOnAction(e -> { currentMonth[0] = YearMonth.now(); renderMonth.run(); });
        renderMonth.run();

        card.getChildren().addAll(topBar, grid);
        scroll.setContent(card);
        return scroll;
    }

    // ==================== KANBAN PRESTATIONS (Écran 22) ====================
    static Node buildPrestationsKanbanView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);

        HBox board = new HBox(12);
        board.setFillHeight(true);

        ScrollPane horizontalScroll = new ScrollPane(board);
        horizontalScroll.setFitToHeight(true);
        horizontalScroll.setFitToWidth(true);
        VBox.setVgrow(horizontalScroll, Priority.ALWAYS);

        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            board.getChildren().clear();
            for (Prestation.EtatPrestation etat : Prestation.EtatPrestation.values()) {
                VBox colBox = new VBox(10);
                colBox.getStyleClass().add("kanban-column");
                colBox.setMinWidth(210);
                HBox.setHgrow(colBox, Priority.ALWAYS);

                long count = store.getPrestations().stream().filter(p -> p.getEtat() == etat).count();
                Label countPill = new Label(String.valueOf(count));
                countPill.getStyleClass().add("pill-neutral");
                HBox header = new HBox(6, ModuleViews.statusPill(etat.name()), new Region(), countPill);
                header.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);
                colBox.getChildren().add(header);

                for (Prestation p : store.getPrestations()) {
                    if (p.getEtat() != etat) continue;
                    VBox card = new VBox(7);
                    card.getStyleClass().add("kanban-card");
                    UiAnimations.addHoverLift(card);

                    Label title = new Label("PRE-" + String.format("%04d", p.getId()) + " • " + store.getClientNameById(p.getIdClient()));
                    title.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #111827;");
                    title.setWrapText(true);

                    Label vehLbl = new Label(store.getVehiculeLabelById(p.getIdVehicule()));
                    vehLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #17524E; -fx-font-weight: bold;");
                    vehLbl.setWrapText(true);
                    HBox vehRow = new HBox(6, UiIcons.coloredIcon("vehicules", "#17524E"), vehLbl);
                    vehRow.setAlignment(Pos.CENTER_LEFT);

                    Label obs = new Label(p.getObservations() != null ? p.getObservations() : "");
                    obs.setStyle("-fx-font-size: 11px; -fx-text-fill: #6B7280;");
                    obs.setWrapText(true);

                    card.getChildren().addAll(title, vehRow, obs);

                    if (etat != Prestation.EtatPrestation.TERMINEE && etat != Prestation.EtatPrestation.ANNULEE) {
                        Button nextBtn = new Button("Avancer →");
                        nextBtn.getStyleClass().add("btn-secondary");
                        nextBtn.setStyle("-fx-font-size: 11px; -fx-padding: 4 10 4 10;");
                        nextBtn.setOnAction(ev -> {
                            if (p.getEtat() == Prestation.EtatPrestation.PLANIFIEE) p.setEtat(Prestation.EtatPrestation.EN_PREPARATION);
                            else if (p.getEtat() == Prestation.EtatPrestation.EN_PREPARATION) p.setEtat(Prestation.EtatPrestation.EN_COURS);
                            else if (p.getEtat() == Prestation.EtatPrestation.EN_COURS) {
                                p.setEtat(Prestation.EtatPrestation.TERMINEE);
                                p.setDateFin(LocalDateTime.now());
                            }
                            rebuild[0].run();
                        });
                        card.getChildren().add(nextBtn);
                    }
                    colBox.getChildren().add(card);
                }
                board.getChildren().add(colBox);
            }
        };
        rebuild[0].run();

        root.getChildren().addAll(horizontalScroll,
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
