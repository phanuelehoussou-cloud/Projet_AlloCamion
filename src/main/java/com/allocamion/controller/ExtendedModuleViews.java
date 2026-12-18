package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 8 écrans métier avancés ALLÔCAMION exploitant les modèles du domaine :
 * 1. Affectations d'équipes (Affectation - RG05 / RG07)
 * 2. Maintenance flotte (MaintenanceVehicule & Vehicule)
 * 3. Simulateur volume m3 & estimation devis (création directe de Demande)
 * 4. Catalogue Tarifs & Détails devis (TarifCatalogue & DetailDevis)
 * 5. Gestion des dépenses (Depense - vue dédiée Finances)
 * 6. Centre de notifications complet (Notification)
 * 7. Journal d'audit / Historique des actions (HistoriqueAction - RG14)
 * 8. Mon Profil & Sécurité (Utilisateur & changement de mot de passe)
 */
public final class ExtendedModuleViews {

    private ExtendedModuleViews() {
    }

    // =========================================================================
    // 1. AFFECTATIONS D'ÉQUIPES (RG05 / RG07)
    // =========================================================================
    public static Node buildAffectationsView() {
        MockDataStore store = MockDataStore.getInstance();

        Label kpiTotal = new Label();
        Label kpiVeh = new Label();
        Label kpiTransp = new Label();
        Label kpiManut = new Label();

        HBox kpis = new HBox(14,
                miniKpi("Total affectations", kpiTotal, "#17524E"),
                miniKpi("Véhicules mobilisés", kpiVeh, "#0284C7"),
                miniKpi("Transporteurs", kpiTransp, "#D2955A"),
                miniKpi("Manutentionnaires", kpiManut, "#047857"));
        kpis.getChildren().forEach(c -> HBox.setHgrow(c, Priority.ALWAYS));

        Runnable refreshKpis = () -> {
            kpiTotal.setText(String.valueOf(store.getAffectations().size()));
            kpiVeh.setText(String.valueOf(store.getAffectations().stream()
                    .filter(a -> a.getTypeRessource() == Affectation.TypeRessource.VEHICULE).count()));
            kpiTransp.setText(String.valueOf(store.getAffectations().stream()
                    .filter(a -> a.getTypeRessource() == Affectation.TypeRessource.TRANSPORTEUR).count()));
            kpiManut.setText(String.valueOf(store.getAffectations().stream()
                    .filter(a -> a.getTypeRessource() == Affectation.TypeRessource.MANUTENTIONNAIRE).count()));
        };
        refreshKpis.run();

        FilteredList<Affectation> filtered = new FilteredList<>(store.getAffectations(), a -> true);

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher réservation ou ressource...");
        searchField.setPrefWidth(250);

        ComboBox<String> typeFilter = new ComboBox<>(FXCollections.observableArrayList(
                "Tous types", "VEHICULE", "TRANSPORTEUR", "MANUTENTIONNAIRE"));
        typeFilter.setValue("Tous types");
        typeFilter.setPrefWidth(175);

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-neutral");

        Runnable applyFilter = () -> {
            String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            String tf = typeFilter.getValue();
            filtered.setPredicate(a -> {
                boolean matchType = tf == null || "Tous types".equals(tf) || a.getTypeRessource().name().equals(tf);
                if (!matchType) return false;
                if (q.isEmpty()) return true;
                String resLabel = resolveRessourceLabel(store, a).toLowerCase(Locale.ROOT);
                String refRes = store.getReservationRefById(a.getIdReservation()).toLowerCase(Locale.ROOT);
                return resLabel.contains(q) || refRes.contains(q);
            });
            countBadge.setText(filtered.size() + " affectation(s)");
        };
        searchField.textProperty().addListener((o, ov, nv) -> applyFilter.run());
        typeFilter.valueProperty().addListener((o, ov, nv) -> applyFilter.run());
        store.getAffectations().addListener((ListChangeListener<Affectation>) c -> {
            refreshKpis.run();
            applyFilter.run();
        });
        applyFilter.run();

        TableView<Affectation> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucune affectation enregistrée."));

        table.getColumns().addAll(
                ModuleViews.col("Réservation", a -> store.getReservationRefById(a.getIdReservation()), 110, 125, 150),
                ModuleViews.statusCol("Type", a -> a.getTypeRessource().name()),
                ModuleViews.col("Ressource affectée", a -> resolveRessourceLabel(store, a), 180, 240, 400),
                ModuleViews.col("Début créneau", a -> ModuleViews.formatDateTime(a.getDateHeureDebut()), 125, 138, 160),
                ModuleViews.col("Fin créneau", a -> ModuleViews.formatDateTime(a.getDateHeureFin()), 125, 138, 160),
                ModuleViews.col("Affecté le", a -> ModuleViews.formatDateTime(a.getDateAffectation()), 125, 138, 160)
        );

        Button addBtn = new Button("+ Nouvelle affectation");
        addBtn.getStyleClass().add("btn-primary");
        Button deleteBtn = new Button("Retirer");
        deleteBtn.getStyleClass().add("btn-danger");
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Button exportBtn = new Button("Exporter CSV");
        exportBtn.getStyleClass().add("btn-secondary");
        exportBtn.setGraphic(UiIcons.coloredIcon("download", "#17524E"));
        exportBtn.setGraphicTextGap(6);
        exportBtn.setOnAction(e -> {
            List<List<String>> rows = new ArrayList<>();
            for (Affectation a : filtered) {
                rows.add(List.of(
                        store.getReservationRefById(a.getIdReservation()),
                        a.getTypeRessource().name(),
                        resolveRessourceLabel(store, a),
                        ModuleViews.formatDateTime(a.getDateHeureDebut()),
                        ModuleViews.formatDateTime(a.getDateHeureFin())
                ));
            }
            UiExports.exportCsv("allocamion_affectations",
                    List.of("Réservation", "Type", "Ressource", "Début", "Fin"), rows);
        });

        ModuleViews.keepFullWidth(addBtn, deleteBtn, exportBtn, countBadge);

        addBtn.setOnAction(e -> openAffectationDialog(store, table));
        deleteBtn.setOnAction(e -> {
            Affectation sel = table.getSelectionModel().getSelectedItem();
            if (sel != null && UiDialogs.confirmDelete("l'affectation de " + resolveRessourceLabel(store, sel))) {
                store.getAffectations().remove(sel);
                store.logAction("SUPPRESSION", "Affectation", sel.getId(),
                        "Retrait de " + resolveRessourceLabel(store, sel) + " sur " + store.getReservationRefById(sel.getIdReservation()));
            }
        });

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox toolbar = new HBox(10, searchField, typeFilter, countBadge, sp, exportBtn, deleteBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(table, Priority.ALWAYS);
        VBox root = new VBox(14,
                ModuleViews.rgCallout("RG05 & RG07 : Seules les ressources disponibles et actives peuvent être affectées, sans chevauchement de créneau."),
                kpis, toolbar, table);
        root.setPadding(new Insets(4, 0, 0, 0));
        UiAnimations.staggerFadeSlideIn(kpis.getChildren(), 45);
        return root;
    }

    private static String resolveRessourceLabel(MockDataStore store, Affectation a) {
        switch (a.getTypeRessource()) {
            case VEHICULE:
                return store.getVehiculeLabelById(a.getIdRessource());
            case TRANSPORTEUR:
                return store.getTransporteurNameById(a.getIdRessource());
            case MANUTENTIONNAIRE:
                return store.getManutentionnaireNameById(a.getIdRessource());
            default:
                return "Ressource #" + a.getIdRessource();
        }
    }

    private static void openAffectationDialog(MockDataStore store, TableView<Affectation> table) {
        ComboBox<Reservation> resBox = new ComboBox<>(store.getReservations());
        resBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Reservation r) {
                return r == null ? "" : r.getReference() + " (" + ModuleViews.formatDateTime(r.getDateHeureDebut()) + ")";
            }
            @Override public Reservation fromString(String s) { return null; }
        });
        if (!store.getReservations().isEmpty()) resBox.setValue(store.getReservations().get(0));

        ComboBox<Affectation.TypeRessource> typeBox = new ComboBox<>(
                FXCollections.observableArrayList(Affectation.TypeRessource.values()));
        typeBox.setValue(Affectation.TypeRessource.VEHICULE);

        ComboBox<String> ressourceBox = new ComboBox<>();
        Map<String, Integer> ressourceMap = new LinkedHashMap<>();

        Runnable populateRessources = () -> {
            ressourceBox.getItems().clear();
            ressourceMap.clear();
            Affectation.TypeRessource type = typeBox.getValue();
            if (type == Affectation.TypeRessource.VEHICULE) {
                for (Vehicule v : store.getVehicules()) {
                    if (v.isDisponible() && v.getEtat() == Vehicule.EtatVehicule.BON) {
                        String lbl = v.getImmatriculation() + " - " + v.getMarque() + " " + v.getModele();
                        ressourceMap.put(lbl, v.getId());
                        ressourceBox.getItems().add(lbl);
                    }
                }
            } else if (type == Affectation.TypeRessource.TRANSPORTEUR) {
                for (Transporteur t : store.getTransporteurs()) {
                    if (t.isActif() && t.getDisponibilite() == Transporteur.StatutDisponibilite.DISPONIBLE) {
                        String lbl = t.getNom() + " " + t.getPrenom();
                        ressourceMap.put(lbl, t.getId());
                        ressourceBox.getItems().add(lbl);
                    }
                }
            } else if (type == Affectation.TypeRessource.MANUTENTIONNAIRE) {
                for (Manutentionnaire m : store.getManutentionnaires()) {
                    if (m.isDisponible() && m.getStatut() == Manutentionnaire.StatutManutentionnaire.ACTIF) {
                        String lbl = m.getNom() + " " + m.getPrenom();
                        ressourceMap.put(lbl, m.getId());
                        ressourceBox.getItems().add(lbl);
                    }
                }
            }
            if (!ressourceBox.getItems().isEmpty()) {
                ressourceBox.setValue(ressourceBox.getItems().get(0));
            }
        };
        typeBox.valueProperty().addListener((o, ov, nv) -> populateRessources.run());
        populateRessources.run();

        GridPane grid = new GridPane();
        grid.addRow(0, new Label("Réservation *"), resBox);
        grid.addRow(1, new Label("Type de ressource *"), typeBox);
        grid.addRow(2, new Label("Ressource disponible *"), ressourceBox);

        UiDialogs.showForm("Nouvelle affectation d'équipe", grid, () -> {
            Reservation res = resBox.getValue();
            Affectation.TypeRessource type = typeBox.getValue();
            String resLbl = ressourceBox.getValue();
            if (res == null) return "Veuillez sélectionner une réservation.";
            if (type == null || resLbl == null || !ressourceMap.containsKey(resLbl)) {
                return "Aucune ressource disponible sélectionnée (RG05).";
            }
            int resId = ressourceMap.get(resLbl);
            LocalDateTime debut = res.getDateHeureDebut();
            LocalDateTime fin = res.getDateHeureFin();

            // RG07 : vérifier chevauchement de créneau
            boolean conflict = store.getAffectations().stream().anyMatch(a ->
                    a.getTypeRessource() == type && a.getIdRessource() == resId
                            && a.getDateHeureDebut() != null && a.getDateHeureFin() != null
                            && debut.isBefore(a.getDateHeureFin()) && fin.isAfter(a.getDateHeureDebut()));
            if (conflict) {
                return "Conflit de créneau (RG07) : cette ressource est déjà affectée sur cette plage horaire.";
            }

            Affectation created = new Affectation(store.nextId(), res.getId(), type, resId,
                    debut, fin, LocalDateTime.now());
            store.getAffectations().add(0, created);
            store.logAction("AFFECTATION", "Affectation", created.getId(),
                    resLbl + " affecté à " + res.getReference());
            table.refresh();
            javafx.application.Platform.runLater(() -> UiAnimations.playJugglingBoxesSplash(
                    "Programmation d'équipe",
                    resLbl + " affecté sur " + res.getReference(),
                    5000,
                    null
            ));
            return null;
        });
    }

    // =========================================================================
    // 2. MAINTENANCE FLOTTE
    // =========================================================================
    public static Node buildMaintenanceView() {
        MockDataStore store = MockDataStore.getInstance();

        Label kpiBon = new Label();
        Label kpiReviser = new Label();
        Label kpiEnCours = new Label();
        Label kpiCout = new Label();

        HBox kpis = new HBox(14,
                miniKpi("Véhicules opérationnels", kpiBon, "#047857"),
                miniKpi("À réviser / En panne", kpiReviser, "#DC2626"),
                miniKpi("Interventions en cours", kpiEnCours, "#D97706"),
                miniKpi("Coût total maintenance", kpiCout, "#17524E"));
        kpis.getChildren().forEach(c -> HBox.setHgrow(c, Priority.ALWAYS));

        Runnable refreshKpis = () -> {
            long bon = store.getVehicules().stream().filter(v -> v.getEtat() == Vehicule.EtatVehicule.BON).count();
            long alert = store.getVehicules().size() - bon;
            long enCours = store.getMaintenances().stream().filter(m -> !"TERMINEE".equals(m.getStatut())).count();
            double totalCost = store.getMaintenances().stream().mapToDouble(MockDataStore.MaintenanceVehicule::getCout).sum();
            kpiBon.setText(bon + " / " + store.getVehicules().size());
            kpiReviser.setText(String.valueOf(alert));
            kpiEnCours.setText(String.valueOf(enCours));
            kpiCout.setText(ModuleViews.formatMoney(totalCost));
        };
        refreshKpis.run();

        FilteredList<MockDataStore.MaintenanceVehicule> filtered = new FilteredList<>(store.getMaintenances(), m -> true);

        ComboBox<String> statusFilter = new ComboBox<>(FXCollections.observableArrayList(
                "Tous statuts", "PLANIFIEE", "EN_COURS", "TERMINEE"));
        statusFilter.setValue("Tous statuts");
        statusFilter.setPrefWidth(155);

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher véhicule, garage, intervention...");
        searchField.setPrefWidth(260);

        Runnable applyFilter = () -> {
            String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            String st = statusFilter.getValue();
            filtered.setPredicate(m -> {
                boolean matchSt = st == null || "Tous statuts".equals(st) || st.equals(m.getStatut());
                if (!matchSt) return false;
                if (q.isEmpty()) return true;
                String veh = store.getVehiculeLabelById(m.getIdVehicule()).toLowerCase(Locale.ROOT);
                return veh.contains(q)
                        || m.getTypeIntervention().toLowerCase(Locale.ROOT).contains(q)
                        || m.getGarage().toLowerCase(Locale.ROOT).contains(q);
            });
        };
        searchField.textProperty().addListener((o, ov, nv) -> applyFilter.run());
        statusFilter.valueProperty().addListener((o, ov, nv) -> applyFilter.run());
        store.getMaintenances().addListener((ListChangeListener<MockDataStore.MaintenanceVehicule>) c -> {
            refreshKpis.run();
            applyFilter.run();
        });

        TableView<MockDataStore.MaintenanceVehicule> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucune fiche de maintenance enregistrée."));
        table.getColumns().addAll(
                ModuleViews.col("Véhicule", m -> store.getVehiculeLabelById(m.getIdVehicule()), 165, 200, 260),
                ModuleViews.col("Intervention", MockDataStore.MaintenanceVehicule::getTypeIntervention, 150, 180, 260),
                ModuleViews.col("Garage / Prestataire", MockDataStore.MaintenanceVehicule::getGarage, 150, 190, 260),
                ModuleViews.col("Date", m -> ModuleViews.formatDate(m.getDateIntervention()), 100, 108, 125),
                ModuleViews.col("Coût", m -> ModuleViews.formatMoney(m.getCout()), 110, 125, 150),
                ModuleViews.statusCol("Statut", MockDataStore.MaintenanceVehicule::getStatut)
        );

        Button addBtn = new Button("+ Nouvelle intervention");
        addBtn.getStyleClass().add("btn-primary");
        Button closeBtn = new Button("Clôturer & remettre en service");
        closeBtn.getStyleClass().add("btn-secondary");
        closeBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        Button delBtn = new Button("Supprimer");
        delBtn.getStyleClass().add("btn-danger");
        delBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        ModuleViews.keepFullWidth(addBtn, closeBtn, delBtn);

        addBtn.setOnAction(e -> {
            ComboBox<Vehicule> vehBox = new ComboBox<>(store.getVehicules());
            vehBox.setConverter(new javafx.util.StringConverter<>() {
                @Override public String toString(Vehicule v) {
                    return v == null ? "" : v.getImmatriculation() + " - " + v.getMarque() + " " + v.getModele();
                }
                @Override public Vehicule fromString(String s) { return null; }
            });
            if (!store.getVehicules().isEmpty()) vehBox.setValue(store.getVehicules().get(0));

            TextField typeField = new TextField();
            typeField.setPromptText("Ex: Vidange, Révision freins, Visite SICTA");
            TextField garageField = new TextField();
            garageField.setPromptText("Ex: Garage Ivoire Auto - Marcory");
            TextField coutField = new TextField("75000");
            DatePicker datePicker = new DatePicker(LocalDate.now());
            ComboBox<String> statutBox = new ComboBox<>(FXCollections.observableArrayList("PLANIFIEE", "EN_COURS", "TERMINEE"));
            statutBox.setValue("EN_COURS");
            TextArea descArea = new TextArea();
            descArea.setPrefRowCount(2);
            descArea.setPromptText("Travaux prévus ou anomalies constatées...");

            GridPane grid = new GridPane();
            grid.addRow(0, new Label("Véhicule *"), vehBox);
            grid.addRow(1, new Label("Type d'intervention *"), typeField);
            grid.addRow(2, new Label("Garage / Centre *"), garageField);
            grid.addRow(3, new Label("Date prévue *"), datePicker);
            grid.addRow(4, new Label("Coût estimé (FCFA) *"), coutField);
            grid.addRow(5, new Label("Statut"), statutBox);
            grid.addRow(6, new Label("Détails"), descArea);

            UiDialogs.showForm("Enregistrer une intervention maintenance", grid, () -> {
                Vehicule v = vehBox.getValue();
                if (v == null) return "Veuillez sélectionner un véhicule.";
                if (typeField.getText().isBlank()) return "Le type d'intervention est obligatoire.";
                if (garageField.getText().isBlank()) return "Le nom du garage est obligatoire.";
                double cout;
                try {
                    cout = Double.parseDouble(coutField.getText().trim().replace(" ", ""));
                    if (cout < 0) return "Le coût ne peut pas être négatif.";
                } catch (NumberFormatException ex) {
                    return "Coût invalide (saisissez un montant numérique).";
                }
                String st = statutBox.getValue();
                MockDataStore.MaintenanceVehicule rec = new MockDataStore.MaintenanceVehicule(
                        store.nextId(), v.getId(), typeField.getText().trim(), descArea.getText().trim(),
                        datePicker.getValue() != null ? datePicker.getValue() : LocalDate.now(),
                        cout, st, garageField.getText().trim());
                store.getMaintenances().add(0, rec);
                if ("EN_COURS".equals(st)) {
                    v.setEtat(Vehicule.EtatVehicule.A_REVISER);
                    v.setDisponible(false);
                }
                store.logAction("MAINTENANCE", "Vehicule", v.getId(),
                        rec.getTypeIntervention() + " sur " + v.getImmatriculation() + " (" + ModuleViews.formatMoney(cout) + ")");
                refreshKpis.run();
                table.refresh();
                return null;
            });
        });

        closeBtn.setOnAction(e -> {
            MockDataStore.MaintenanceVehicule sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            sel.setStatut("TERMINEE");
            store.getVehicules().stream().filter(v -> v.getId() == sel.getIdVehicule()).findFirst().ifPresent(v -> {
                v.setEtat(Vehicule.EtatVehicule.BON);
                v.setDisponible(true);
            });
            store.logAction("MAINTENANCE", "Vehicule", sel.getIdVehicule(),
                    "Intervention clôturée : " + store.getVehiculeLabelById(sel.getIdVehicule()) + " remis en service");
            refreshKpis.run();
            table.refresh();
            UiAnimations.showToast("Véhicule remis en service",
                    store.getVehiculeLabelById(sel.getIdVehicule()) + " est disponible.", true);
        });

        delBtn.setOnAction(e -> {
            MockDataStore.MaintenanceVehicule sel = table.getSelectionModel().getSelectedItem();
            if (sel != null && UiDialogs.confirmDelete("l'intervention « " + sel.getTypeIntervention() + " »")) {
                store.getMaintenances().remove(sel);
            }
        });

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox toolbar = new HBox(10, searchField, statusFilter, sp, closeBtn, delBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(table, Priority.ALWAYS);
        VBox root = new VBox(14, kpis, toolbar, table);
        root.setPadding(new Insets(4, 0, 0, 0));
        UiAnimations.staggerFadeSlideIn(kpis.getChildren(), 45);
        return root;
    }

    // =========================================================================
    // 3. SIMULATEUR DE VOLUME (m3) & ESTIMATION DEVIS
    // =========================================================================
    public static Node buildSimulateurView() {
        MockDataStore store = MockDataStore.getInstance();

        // Inventaire interactif avec volumes moyens en m3
        record MeubleItem(String nom, double volumeM3, int defaultQty) {}
        List<MeubleItem> items = List.of(
                new MeubleItem("Cartons (lot de 5)", 0.40, 4),
                new MeubleItem("Canapé 3 places", 2.50, 1),
                new MeubleItem("Lit double + matelas", 2.00, 2),
                new MeubleItem("Armoire / Dressing", 1.80, 1),
                new MeubleItem("Table + 6 chaises", 2.20, 1),
                new MeubleItem("Réfrigérateur", 1.10, 1),
                new MeubleItem("Machine à laver", 0.70, 1),
                new MeubleItem("Bureau / Poste IT", 1.20, 1),
                new MeubleItem("Meuble TV", 0.90, 1),
                new MeubleItem("Piano / Objet lourd", 1.60, 0)
        );

        Map<MeubleItem, int[]> itemValues = new LinkedHashMap<>();
        final Runnable[] recalcRef = new Runnable[1];

        GridPane inventoryGrid = new GridPane();
        inventoryGrid.setHgap(14);
        inventoryGrid.setVgap(10);

        int row = 0;
        for (MeubleItem item : items) {
            Label nameLbl = new Label(item.nom());
            nameLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: #0F172A; -fx-font-size: 12px;");
            nameLbl.setWrapText(true);
            Label volLbl = new Label(String.format(Locale.FRANCE, "%.2f m3 / unité", item.volumeM3()));
            volLbl.setStyle("-fx-text-fill: #64748B; -fx-font-size: 11px;");
            VBox lblBox = new VBox(1, nameLbl, volLbl);
            lblBox.setMinWidth(0);

            int[] valHolder = new int[]{item.defaultQty()};
            itemValues.put(item, valHolder);
            HBox stepper = createStepper(valHolder, 0, 50, 1, () -> {
                if (recalcRef[0] != null) recalcRef[0].run();
            });

            int colBase = (row % 2) * 2;
            int rIdx = row / 2;
            inventoryGrid.add(lblBox, colBase, rIdx);
            inventoryGrid.add(stepper, colBase + 1, rIdx);
            row++;
        }

        ColumnConstraints c0 = new ColumnConstraints(); c0.setHgrow(Priority.ALWAYS); c0.setMinWidth(0);
        ColumnConstraints c1 = new ColumnConstraints(84, 84, 84);
        ColumnConstraints c2 = new ColumnConstraints(); c2.setHgrow(Priority.ALWAYS); c2.setMinWidth(0);
        ColumnConstraints c3 = new ColumnConstraints(84, 84, 84);
        inventoryGrid.getColumnConstraints().addAll(c0, c1, c2, c3);

        Label invTitle = new Label("Inventaire du mobilier à déménager");
        invTitle.getStyleClass().add("card-title");
        VBox invCard = new VBox(10, invTitle, new Separator(), inventoryGrid);
        invCard.getStyleClass().add("card");
        invCard.setPadding(new Insets(16));

        // Paramètres trajet & services
        TextField departField = new TextField("Cocody Riviera 3");
        TextField arriveeField = new TextField("Marcory Zone 4");
        int[] distHolder = new int[]{18};
        HBox distStepper = createStepper(distHolder, 1, 800, 5, () -> {
            if (recalcRef[0] != null) recalcRef[0].run();
        });

        int[] etageHolder = new int[]{2};
        HBox etageStepper = createStepper(etageHolder, 0, 15, 1, () -> {
            if (recalcRef[0] != null) recalcRef[0].run();
        });
        CheckBox ascenseurCheck = new CheckBox("Ascenseur disponible");
        CheckBox emballageCheck = new CheckBox("Option Emballage complet (+35 000 FCFA)");
        emballageCheck.setSelected(true);
        CheckBox montageCheck = new CheckBox("Option Démontage / Montage (+25 000 FCFA)");

        Label depLbl = new Label("Départ"); depLbl.getStyleClass().add("form-label");
        Label arrLbl = new Label("Arrivée"); arrLbl.getStyleClass().add("form-label");
        Label distLbl = new Label("Distance (km)"); distLbl.getStyleClass().add("form-label");
        Label etgLbl = new Label("Étage"); etgLbl.getStyleClass().add("form-label");
        ModuleViews.keepFullWidth(depLbl, arrLbl, distLbl, etgLbl);

        GridPane paramGrid = new GridPane();
        paramGrid.setHgap(12);
        paramGrid.setVgap(10);
        paramGrid.addRow(0, depLbl, departField, arrLbl, arriveeField);
        paramGrid.addRow(1, distLbl, distStepper, etgLbl, etageStepper);
        ColumnConstraints pc1 = new ColumnConstraints(); pc1.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints pc2 = new ColumnConstraints(); pc2.setHgrow(Priority.ALWAYS); pc2.setMinWidth(0);
        ColumnConstraints pc3 = new ColumnConstraints(); pc3.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints pc4 = new ColumnConstraints(); pc4.setHgrow(Priority.ALWAYS); pc4.setMinWidth(0);
        paramGrid.getColumnConstraints().addAll(pc1, pc2, pc3, pc4);

        FlowPane optionsBox = new FlowPane(16, 8, ascenseurCheck, emballageCheck, montageCheck);

        Label paramTitle = new Label("Paramètres du trajet et options");
        paramTitle.getStyleClass().add("card-title");
        VBox paramCard = new VBox(10, paramTitle, new Separator(), paramGrid, optionsBox);
        paramCard.getStyleClass().add("card");
        paramCard.setPadding(new Insets(16));

        VBox leftCol = new VBox(14, invCard, paramCard);
        leftCol.setMinWidth(0);
        HBox.setHgrow(leftCol, Priority.ALWAYS);

        // Panneau résultat temps réel à droite + Camion qui se remplit en direct
        Label volResultLbl = new Label("0.0 m3");
        volResultLbl.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #17524E;");

        // Jauge camion dynamique (remplissage animé en temps réel selon m3 / capacité)
        Pane truckGauge = new Pane();
        truckGauge.setMinSize(240, 68);
        truckGauge.setPrefSize(240, 68);
        truckGauge.setMaxSize(240, 68);

        javafx.scene.shape.Rectangle cargoOutline = new javafx.scene.shape.Rectangle(14, 10, 146, 44);
        cargoOutline.setArcWidth(8); cargoOutline.setArcHeight(8);
        cargoOutline.setFill(javafx.scene.paint.Color.web("#EDF7F5"));
        cargoOutline.setStroke(javafx.scene.paint.Color.web("#17524E"));
        cargoOutline.setStrokeWidth(2.0);

        javafx.scene.shape.Rectangle cargoFill = new javafx.scene.shape.Rectangle(16, 12, 0, 40);
        cargoFill.setArcWidth(6); cargoFill.setArcHeight(6);
        cargoFill.setFill(javafx.scene.paint.Color.web("#17524E", 0.82));

        javafx.scene.shape.Polygon cabGauge = new javafx.scene.shape.Polygon(
                162, 20, 192, 20, 204, 34, 206, 54, 162, 54);
        cabGauge.setFill(javafx.scene.paint.Color.web("#D2955A"));
        javafx.scene.shape.Polygon windGauge = new javafx.scene.shape.Polygon(
                167, 24, 189, 24, 199, 34, 167, 34);
        windGauge.setFill(javafx.scene.paint.Color.web("#E6F7F4"));

        javafx.scene.shape.Circle gw1 = new javafx.scene.shape.Circle(44, 56, 8.5, javafx.scene.paint.Color.web("#0F172A"));
        javafx.scene.shape.Circle gw1h = new javafx.scene.shape.Circle(44, 56, 3.8, javafx.scene.paint.Color.web("#E2E8F0"));
        javafx.scene.shape.Circle gw2 = new javafx.scene.shape.Circle(182, 56, 8.5, javafx.scene.paint.Color.web("#0F172A"));
        javafx.scene.shape.Circle gw2h = new javafx.scene.shape.Circle(182, 56, 3.8, javafx.scene.paint.Color.web("#E2E8F0"));

        Label fillPctLbl = new Label("0 %");
        fillPctLbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        fillPctLbl.setLayoutX(72);
        fillPctLbl.setLayoutY(24);

        truckGauge.getChildren().addAll(cargoOutline, cargoFill, cabGauge, windGauge, gw1, gw1h, gw2, gw2h, fillPctLbl);

        Label truckRecoLbl = new Label("-");
        truckRecoLbl.getStyleClass().add("pill-info");
        truckRecoLbl.setWrapText(true);
        Label teamRecoLbl = new Label("-");
        teamRecoLbl.getStyleClass().add("pill-neutral");
        teamRecoLbl.setWrapText(true);

        Label lineTransport = new Label();
        lineTransport.setStyle("-fx-text-fill: #1E293B; -fx-font-size: 12px; -fx-font-weight: bold;");
        lineTransport.setWrapText(true);
        Label lineMainOeuvre = new Label();
        lineMainOeuvre.setStyle("-fx-text-fill: #1E293B; -fx-font-size: 12px;");
        lineMainOeuvre.setWrapText(true);
        Label lineOptions = new Label();
        lineOptions.setStyle("-fx-text-fill: #1E293B; -fx-font-size: 12px;");
        lineOptions.setWrapText(true);
        Label lineTotal = new Label();
        lineTotal.setStyle("-fx-font-size: 23px; -fx-font-weight: bold; -fx-text-fill: #D2955A;");

        final double[] currentVol = {0};
        final double[] currentTotal = {0};

        Runnable recalculate = () -> {
            double vol = 0;
            for (Map.Entry<MeubleItem, int[]> en : itemValues.entrySet()) {
                vol += en.getValue()[0] * en.getKey().volumeM3();
            }
            vol = Math.round(vol * 10.0) / 10.0;
            currentVol[0] = vol;

            String truck;
            double baseTruck;
            int agents;
            double capacity;
            if (vol <= 10) {
                truck = "Camionnette 10 m3"; baseTruck = 75000; agents = 2; capacity = 10.0;
            } else if (vol <= 16) {
                truck = "Fourgon 14-16 m3"; baseTruck = 95000; agents = 2; capacity = 16.0;
            } else if (vol <= 25) {
                truck = "Camion 22 m3"; baseTruck = 150000; agents = 3; capacity = 25.0;
            } else {
                truck = "Poids Lourd 35 m3"; baseTruck = 260000; agents = 4; capacity = 35.0;
            }

            double ratio = Math.min(1.0, vol / capacity);
            double targetFillW = ratio * 142.0;
            cargoFill.setFill(ratio > 0.88
                    ? javafx.scene.paint.Color.web("#D2955A", 0.90)
                    : javafx.scene.paint.Color.web("#17524E", 0.82));
            new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(javafx.util.Duration.millis(220),
                            new javafx.animation.KeyValue(cargoFill.widthProperty(), targetFillW, javafx.animation.Interpolator.EASE_OUT))
            ).play();
            int fillPct = (int) Math.round(ratio * 100.0);
            fillPctLbl.setText("Rempli à " + fillPct + " %");
            fillPctLbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: "
                    + (ratio > 0.45 ? "#FFFFFF;" : "#17524E;"));

            int km = distHolder[0];
            int etage = etageHolder[0];
            double coutTransport = baseTruck + Math.max(0, km - 15) * 1200.0;
            double coutMainOeuvre = agents * 30000.0;
            double coutEtage = (!ascenseurCheck.isSelected() && etage > 0) ? etage * 15000.0 : 0;
            double coutEmb = emballageCheck.isSelected() ? 35000.0 : 0;
            double coutMnt = montageCheck.isSelected() ? 25000.0 : 0;
            double coutOptions = coutEtage + coutEmb + coutMnt;
            double total = coutTransport + coutMainOeuvre + coutOptions;
            currentTotal[0] = total;

            volResultLbl.setText(String.format(Locale.FRANCE, "%.1f m3", vol));
            truckRecoLbl.setText("Véhicule : " + truck);
            teamRecoLbl.setText("Équipe : " + agents + " manutentionnaires");
            lineTransport.setText("Transport & km : " + ModuleViews.formatMoney(coutTransport));
            lineMainOeuvre.setText("Main d'oeuvre (" + agents + " ag.) : " + ModuleViews.formatMoney(coutMainOeuvre));
            lineOptions.setText("Options & étages : " + ModuleViews.formatMoney(coutOptions));
            lineTotal.setText(ModuleViews.formatMoney(total));
        };
        recalcRef[0] = recalculate;

        ascenseurCheck.selectedProperty().addListener((o, ov, nv) -> recalculate.run());
        emballageCheck.selectedProperty().addListener((o, ov, nv) -> recalculate.run());
        montageCheck.selectedProperty().addListener((o, ov, nv) -> recalculate.run());
        recalculate.run();

        ComboBox<Client> clientBox = new ComboBox<>(store.getClients());
        clientBox.setMaxWidth(Double.MAX_VALUE);
        clientBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Client c) {
                return c == null ? "" : (c.getNom() + " " + c.getPrenom()).trim();
            }
            @Override public Client fromString(String s) { return null; }
        });
        if (!store.getClients().isEmpty()) clientBox.setValue(store.getClients().get(0));

        Button createDemandeBtn = new Button("Convertir en demande réelle");
        createDemandeBtn.getStyleClass().add("btn-primary");
        createDemandeBtn.setGraphic(UiIcons.whiteIcon("check-circle"));
        createDemandeBtn.setGraphicTextGap(8);
        createDemandeBtn.setMaxWidth(Double.MAX_VALUE);
        createDemandeBtn.setOnAction(e -> {
            Client c = clientBox.getValue();
            if (c == null) {
                ModuleViews.showError("Client requis", "Sélectionnez un client pour créer la demande.");
                return;
            }
            int newId = store.nextId();
            String ref = String.format("DEM-2026-%03d", store.getDemandes().size() + 1);
            String services = (emballageCheck.isSelected() ? "Emballage" : "")
                    + (montageCheck.isSelected() ? (emballageCheck.isSelected() ? " + Montage" : "Montage") : "");
            if (services.isBlank()) services = "Transport standard";

            DemandeDemenagement d = new DemandeDemenagement(
                    newId, ref, c.getId(),
                    departField.getText().isBlank() ? "Abidjan" : departField.getText().trim(),
                    arriveeField.getText().isBlank() ? "Abidjan" : arriveeField.getText().trim(),
                    LocalDate.now().plusDays(5),
                    "Estimation simulateur (" + distHolder[0] + " km)",
                    "Volume simulé : " + currentVol[0] + " m3 - Estimation : " + ModuleViews.formatMoney(currentTotal[0]),
                    currentVol[0], services,
                    "Créée depuis le Simulateur m3",
                    DemandeDemenagement.StatutDemande.NOUVELLE, LocalDateTime.now());
            store.getDemandes().add(0, d);
            store.logAction("CREATION", "DemandeDemenagement", newId,
                    "Demande " + ref + " créée depuis le simulateur (" + currentVol[0] + " m3)");
            UiAnimations.showToast("Demande " + ref + " créée",
                    currentVol[0] + " m3 - " + ModuleViews.formatMoney(currentTotal[0]), true);
            MainLayoutController.goTo("demandes");
        });

        Label resTitle = new Label("Estimation en direct");
        resTitle.getStyleClass().add("card-title");
        Label totalLbl = new Label("ESTIMATION TTC INDICATIVE");
        totalLbl.setStyle("-fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: #64748B;");
        Label clientBenefLbl = new Label("Client bénéficiaire");
        clientBenefLbl.getStyleClass().add("form-label");

        VBox summaryCard = new VBox(10,
                resTitle, new Separator(),
                volResultLbl, truckGauge, truckRecoLbl, teamRecoLbl,
                new Separator(),
                lineTransport, lineMainOeuvre, lineOptions,
                new Separator(),
                totalLbl, lineTotal,
                clientBenefLbl, clientBox,
                createDemandeBtn);
        summaryCard.getStyleClass().add("card");
        summaryCard.setPadding(new Insets(16));
        summaryCard.setPrefWidth(285);
        summaryCard.setMinWidth(270);
        summaryCard.setMaxWidth(310);

        HBox layout = new HBox(16, leftCol, summaryCard);
        layout.setAlignment(Pos.TOP_LEFT);
        layout.setPadding(new Insets(2, 4, 8, 2));

        ScrollPane scroll = new ScrollPane(layout);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: #F4F8F7; -fx-background-color: transparent;");
        return scroll;
    }

    // =========================================================================
    // 4. CATALOGUE TARIFS & DÉTAILS DEVIS (DetailDevis)
    // =========================================================================
    public static Node buildTarifsView() {
        MockDataStore store = MockDataStore.getInstance();

        // Onglet 1 : Catalogue des tarifs unitaires
        TableView<MockDataStore.TarifCatalogue> tarifTable = ModuleViews.styledTable();
        tarifTable.setItems(store.getTarifsCatalogue());
        tarifTable.getColumns().addAll(
                ModuleViews.col("Code", MockDataStore.TarifCatalogue::getCode, 100, 115, 130),
                ModuleViews.col("Prestation / Article", MockDataStore.TarifCatalogue::getLibelle, 200, 280, 420),
                ModuleViews.col("Catégorie", MockDataStore.TarifCatalogue::getCategorie, 110, 130, 160),
                ModuleViews.col("Unité", MockDataStore.TarifCatalogue::getUnite, 100, 120, 150),
                ModuleViews.col("Prix unitaire", t -> ModuleViews.formatMoney(t.getPrixUnitaire()), 120, 140, 170)
        );

        Button addTarifBtn = new Button("+ Nouveau tarif");
        addTarifBtn.getStyleClass().add("btn-primary");
        Button editTarifBtn = new Button("Modifier prix");
        editTarifBtn.getStyleClass().add("btn-secondary");
        editTarifBtn.disableProperty().bind(tarifTable.getSelectionModel().selectedItemProperty().isNull());
        Button delTarifBtn = new Button("Supprimer");
        delTarifBtn.getStyleClass().add("btn-danger");
        delTarifBtn.disableProperty().bind(tarifTable.getSelectionModel().selectedItemProperty().isNull());
        ModuleViews.keepFullWidth(addTarifBtn, editTarifBtn, delTarifBtn);

        addTarifBtn.setOnAction(e -> openTarifDialog(store, null, tarifTable));
        editTarifBtn.setOnAction(e -> {
            MockDataStore.TarifCatalogue sel = tarifTable.getSelectionModel().getSelectedItem();
            if (sel != null) openTarifDialog(store, sel, tarifTable);
        });
        delTarifBtn.setOnAction(e -> {
            MockDataStore.TarifCatalogue sel = tarifTable.getSelectionModel().getSelectedItem();
            if (sel != null && UiDialogs.confirmDelete("le tarif " + sel.getCode())) {
                store.getTarifsCatalogue().remove(sel);
            }
        });

        Region sp1 = new Region(); HBox.setHgrow(sp1, Priority.ALWAYS);
        HBox tarifBar = new HBox(10, new Label("Grille tarifaire de référence ALLÔCAMION"), sp1, editTarifBtn, delTarifBtn, addTarifBtn);
        tarifBar.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(tarifTable, Priority.ALWAYS);
        VBox tab1Content = new VBox(12, tarifBar, tarifTable);
        tab1Content.setPadding(new Insets(12, 0, 0, 0));

        // Onglet 2 : Lignes détaillées par Devis (DetailDevis)
        ComboBox<Devis> devisFilter = new ComboBox<>(store.getDevisList());
        devisFilter.setPrefWidth(260);
        devisFilter.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Devis d) {
                return d == null ? "" : d.getReference() + " - " + store.getClientNameById(d.getIdClient());
            }
            @Override public Devis fromString(String s) { return null; }
        });
        if (!store.getDevisList().isEmpty()) devisFilter.setValue(store.getDevisList().get(0));

        FilteredList<DetailDevis> filteredLines = new FilteredList<>(store.getDetailsDevis(), l -> true);
        Label totalLinesLbl = new Label();
        totalLinesLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #17524E;");

        Runnable refreshLines = () -> {
            Devis sel = devisFilter.getValue();
            filteredLines.setPredicate(l -> sel == null || l.getIdDevis() == sel.getId());
            double sum = filteredLines.stream().mapToDouble(DetailDevis::getMontant).sum();
            totalLinesLbl.setText("Sous-total des lignes : " + ModuleViews.formatMoney(sum));
        };
        devisFilter.valueProperty().addListener((o, ov, nv) -> refreshLines.run());
        store.getDetailsDevis().addListener((ListChangeListener<DetailDevis>) c -> refreshLines.run());
        refreshLines.run();

        TableView<DetailDevis> linesTable = ModuleViews.styledTable();
        linesTable.setItems(filteredLines);
        linesTable.getColumns().addAll(
                ModuleViews.col("Devis", l -> store.getDevisRefById(l.getIdDevis()), 110, 125, 145),
                ModuleViews.col("Désignation", DetailDevis::getDesignation, 220, 300, 460),
                ModuleViews.col("Qté", l -> String.valueOf(l.getQuantite()), 65, 75, 95),
                ModuleViews.col("Prix unitaire", l -> ModuleViews.formatMoney(l.getPrixUnitaire()), 120, 140, 170),
                ModuleViews.col("Montant ligne", l -> ModuleViews.formatMoney(l.getMontant()), 125, 145, 175)
        );

        Button addLineBtn = new Button("+ Ajouter ligne au devis");
        addLineBtn.getStyleClass().add("btn-primary");
        Button delLineBtn = new Button("Supprimer ligne");
        delLineBtn.getStyleClass().add("btn-danger");
        delLineBtn.disableProperty().bind(linesTable.getSelectionModel().selectedItemProperty().isNull());
        ModuleViews.keepFullWidth(addLineBtn, delLineBtn);

        addLineBtn.setOnAction(e -> {
            Devis selDevis = devisFilter.getValue();
            if (selDevis == null) {
                ModuleViews.showError("Devis requis", "Sélectionnez un devis dans la liste.");
                return;
            }
            TextField desigField = new TextField();
            desigField.setPromptText("Ex: Forfait cartons renforcés");
            Spinner<Integer> qtySp = new Spinner<>(1, 100, 1);
            TextField puField = new TextField("25000");

            GridPane grid = new GridPane();
            grid.addRow(0, new Label("Devis concerné"), new Label(selDevis.getReference()));
            grid.addRow(1, new Label("Désignation *"), desigField);
            grid.addRow(2, new Label("Quantité *"), qtySp);
            grid.addRow(3, new Label("Prix unitaire (FCFA) *"), puField);

            UiDialogs.showForm("Ajouter une ligne de devis", grid, () -> {
                if (desigField.getText().isBlank()) return "La désignation est obligatoire.";
                double pu;
                try {
                    pu = Double.parseDouble(puField.getText().trim().replace(" ", ""));
                    if (pu <= 0) return "Le prix unitaire doit être positif.";
                } catch (NumberFormatException ex) {
                    return "Prix unitaire invalide.";
                }
                int qty = qtySp.getValue();
                DetailDevis line = new DetailDevis(store.nextId(), selDevis.getId(), desigField.getText().trim(), qty, pu, qty * pu);
                store.getDetailsDevis().add(line);
                recalcDevisTotal(store, selDevis);
                linesTable.refresh();
                return null;
            });
        });

        delLineBtn.setOnAction(e -> {
            DetailDevis sel = linesTable.getSelectionModel().getSelectedItem();
            if (sel != null && UiDialogs.confirmDelete("la ligne « " + sel.getDesignation() + " »")) {
                store.getDetailsDevis().remove(sel);
                Devis d = devisFilter.getValue();
                if (d != null) recalcDevisTotal(store, d);
            }
        });

        Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
        HBox linesBar = new HBox(10, new Label("Devis :"), devisFilter, sp2, delLineBtn, addLineBtn);
        linesBar.setAlignment(Pos.CENTER_LEFT);
        HBox footer = new HBox(totalLinesLbl);
        footer.getStyleClass().add("summary-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        VBox.setVgrow(linesTable, Priority.ALWAYS);
        VBox tab2Content = new VBox(12, linesBar, linesTable, footer);
        tab2Content.setPadding(new Insets(12, 0, 0, 0));

        TabPane tabs = new TabPane(
                new Tab("Catalogue Tarifs unitaires", tab1Content),
                new Tab("Lignes détaillées des devis", tab2Content)
        );
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        return new VBox(tabs);
    }

    private static void recalcDevisTotal(MockDataStore store, Devis devis) {
        double sum = store.getDetailsDevis().stream()
                .filter(l -> l.getIdDevis() == devis.getId())
                .mapToDouble(DetailDevis::getMontant).sum();
        if (sum > 0) {
            devis.setMontantTotal(sum);
        }
    }

    private static void openTarifDialog(MockDataStore store, MockDataStore.TarifCatalogue existing,
                                        TableView<MockDataStore.TarifCatalogue> table) {
        TextField codeF = new TextField(existing != null ? existing.getCode() : "TRF-NEW");
        TextField libF = new TextField(existing != null ? existing.getLibelle() : "");
        ComboBox<String> catBox = new ComboBox<>(FXCollections.observableArrayList(
                "Transport", "Main d'oeuvre", "Emballage", "Logistique", "Service"));
        catBox.setValue(existing != null ? existing.getCategorie() : "Service");
        TextField uniteF = new TextField(existing != null ? existing.getUnite() : "Forfait");
        TextField prixF = new TextField(existing != null ? String.valueOf((long) existing.getPrixUnitaire()) : "25000");

        GridPane grid = new GridPane();
        grid.addRow(0, new Label("Code tarif *"), codeF);
        grid.addRow(1, new Label("Libellé *"), libF);
        grid.addRow(2, new Label("Catégorie"), catBox);
        grid.addRow(3, new Label("Unité *"), uniteF);
        grid.addRow(4, new Label("Prix unitaire (FCFA) *"), prixF);

        UiDialogs.showForm(existing == null ? "Nouveau tarif catalogue" : "Modifier le tarif " + existing.getCode(), grid, () -> {
            if (codeF.getText().isBlank() || libF.getText().isBlank()) return "Le code et le libellé sont obligatoires.";
            double prix;
            try {
                prix = Double.parseDouble(prixF.getText().trim().replace(" ", ""));
                if (prix <= 0) return "Le prix doit être supérieur à 0.";
            } catch (NumberFormatException ex) {
                return "Montant invalide.";
            }
            if (existing == null) {
                store.getTarifsCatalogue().add(new MockDataStore.TarifCatalogue(
                        store.nextId(), codeF.getText().trim(), libF.getText().trim(),
                        catBox.getValue(), uniteF.getText().trim(), prix));
            } else {
                existing.setCode(codeF.getText().trim());
                existing.setLibelle(libF.getText().trim());
                existing.setCategorie(catBox.getValue());
                existing.setUnite(uniteF.getText().trim());
                existing.setPrixUnitaire(prix);
            }
            table.refresh();
            return null;
        });
    }

    // =========================================================================
    // 5. GESTION DES DÉPENSES (Écran Finances dédié)
    // =========================================================================
    public static Node buildDepensesView() {
        MockDataStore store = MockDataStore.getInstance();

        Label kpiTotal = new Label();
        Label kpiCarb = new Label();
        Label kpiMat = new Label();
        Label kpiCount = new Label();

        HBox kpis = new HBox(14,
                miniKpi("Total dépenses", kpiTotal, "#DC2626"),
                miniKpi("Carburant", kpiCarb, "#D97706"),
                miniKpi("Matériel & Emballage", kpiMat, "#17524E"),
                miniKpi("Nombre d'écritures", kpiCount, "#0284C7"));
        kpis.getChildren().forEach(c -> HBox.setHgrow(c, Priority.ALWAYS));

        FilteredList<Depense> filtered = new FilteredList<>(store.getDepenses(), d -> true);
        Label footerSum = new Label();
        footerSum.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #DC2626;");

        Runnable refreshMetrics = () -> {
            double total = store.getDepenses().stream().mapToDouble(Depense::getMontant).sum();
            double carb = store.getDepenses().stream()
                    .filter(d -> d.getCategorie() != null && d.getCategorie().toLowerCase(Locale.ROOT).contains("carbur"))
                    .mapToDouble(Depense::getMontant).sum();
            double mat = store.getDepenses().stream()
                    .filter(d -> d.getCategorie() != null && d.getCategorie().toLowerCase(Locale.ROOT).contains("mat"))
                    .mapToDouble(Depense::getMontant).sum();
            kpiTotal.setText(ModuleViews.formatMoney(total));
            kpiCarb.setText(ModuleViews.formatMoney(carb));
            kpiMat.setText(ModuleViews.formatMoney(mat));
            kpiCount.setText(String.valueOf(store.getDepenses().size()));

            double filteredTotal = filtered.stream().mapToDouble(Depense::getMontant).sum();
            footerSum.setText("Total affiché (" + filtered.size() + ") : " + ModuleViews.formatMoney(filteredTotal));
        };

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher une dépense...");
        searchField.setPrefWidth(240);

        ComboBox<String> catFilter = new ComboBox<>(FXCollections.observableArrayList(
                "Toutes catégories", "Carburant", "Matériel emballage", "Maintenance", "Péage & Route", "Autre"));
        catFilter.setValue("Toutes catégories");
        catFilter.setPrefWidth(185);

        Runnable applyFilter = () -> {
            String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            String cat = catFilter.getValue();
            filtered.setPredicate(d -> {
                boolean matchCat = cat == null || "Toutes catégories".equals(cat)
                        || (d.getCategorie() != null && d.getCategorie().equalsIgnoreCase(cat));
                if (!matchCat) return false;
                if (q.isEmpty()) return true;
                return (d.getLibelle() != null && d.getLibelle().toLowerCase(Locale.ROOT).contains(q))
                        || (d.getCategorie() != null && d.getCategorie().toLowerCase(Locale.ROOT).contains(q));
            });
            refreshMetrics.run();
        };
        searchField.textProperty().addListener((o, ov, nv) -> applyFilter.run());
        catFilter.valueProperty().addListener((o, ov, nv) -> applyFilter.run());
        store.getDepenses().addListener((ListChangeListener<Depense>) c -> applyFilter.run());
        applyFilter.run();

        TableView<Depense> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucune dépense enregistrée."));
        table.getColumns().addAll(
                ModuleViews.col("Libellé de la dépense", Depense::getLibelle, 220, 300, 480),
                ModuleViews.col("Catégorie", Depense::getCategorie, 130, 160, 210),
                ModuleViews.col("Date", d -> ModuleViews.formatDate(d.getDateDepense()), 102, 112, 130),
                ModuleViews.col("Montant", d -> ModuleViews.formatMoney(d.getMontant()), 120, 140, 175),
                ModuleViews.col("Enregistré par", d -> store.getUtilisateurNameById(d.getIdUtilisateur()), 130, 155, 200)
        );

        Button addBtn = new Button("+ Nouvelle dépense");
        addBtn.getStyleClass().add("btn-primary");
        Button delBtn = new Button("Supprimer");
        delBtn.getStyleClass().add("btn-danger");
        delBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        Button exportBtn = new Button("Exporter CSV");
        exportBtn.getStyleClass().add("btn-secondary");
        exportBtn.setGraphic(UiIcons.coloredIcon("download", "#17524E"));
        exportBtn.setGraphicTextGap(6);
        ModuleViews.keepFullWidth(addBtn, delBtn, exportBtn);

        addBtn.setOnAction(e -> {
            TextField libF = new TextField();
            libF.setPromptText("Ex: Plein gasoil Camion AA-452-CI");
            ComboBox<String> catBox = new ComboBox<>(FXCollections.observableArrayList(
                    "Carburant", "Matériel emballage", "Maintenance", "Péage & Route", "Autre"));
            catBox.setValue("Carburant");
            TextField montantF = new TextField();
            montantF.setPromptText("Ex: 45000");
            DatePicker dateP = new DatePicker(LocalDate.now());

            GridPane grid = new GridPane();
            grid.addRow(0, new Label("Libellé *"), libF);
            grid.addRow(1, new Label("Catégorie *"), catBox);
            grid.addRow(2, new Label("Montant (FCFA) *"), montantF);
            grid.addRow(3, new Label("Date *"), dateP);

            UiDialogs.showForm("Enregistrer une dépense opérationnelle", grid, () -> {
                if (libF.getText().isBlank()) return "Le libellé est obligatoire.";
                double montant;
                try {
                    montant = Double.parseDouble(montantF.getText().trim().replace(" ", ""));
                    if (montant <= 0) return "Le montant doit être strictement positif.";
                } catch (NumberFormatException ex) {
                    return "Montant invalide.";
                }
                Utilisateur cur = SessionManager.getCurrentUser();
                int uid = cur != null ? cur.getId() : 1;
                Depense d = new Depense(store.nextId(), libF.getText().trim(), montant,
                        dateP.getValue() != null ? dateP.getValue() : LocalDate.now(),
                        catBox.getValue(), 1, uid);
                store.getDepenses().add(0, d);
                store.logAction("DEPENSE", "Depense", d.getId(),
                        d.getLibelle() + " (" + ModuleViews.formatMoney(montant) + ")");
                return null;
            });
        });

        delBtn.setOnAction(e -> {
            Depense sel = table.getSelectionModel().getSelectedItem();
            if (sel != null && UiDialogs.confirmDelete("la dépense « " + sel.getLibelle() + " »")) {
                store.getDepenses().remove(sel);
                store.logAction("SUPPRESSION", "Depense", sel.getId(), "Suppression dépense : " + sel.getLibelle());
            }
        });

        exportBtn.setOnAction(e -> {
            List<List<String>> rows = new ArrayList<>();
            for (Depense d : filtered) {
                rows.add(List.of(d.getLibelle(), d.getCategorie(), ModuleViews.formatDate(d.getDateDepense()),
                        String.valueOf((long) d.getMontant())));
            }
            UiExports.exportCsv("allocamion_depenses", List.of("Libellé", "Catégorie", "Date", "Montant FCFA"), rows);
        });

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        HBox toolbar = new HBox(10, searchField, catFilter, sp, exportBtn, delBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        HBox footer = new HBox(footerSum);
        footer.getStyleClass().add("summary-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        VBox.setVgrow(table, Priority.ALWAYS);
        VBox root = new VBox(14, kpis, toolbar, table, footer);
        root.setPadding(new Insets(4, 0, 0, 0));
        UiAnimations.staggerFadeSlideIn(kpis.getChildren(), 45);
        return root;
    }

    // =========================================================================
    // 6. CENTRE DE NOTIFICATIONS (Page complète)
    // =========================================================================
    public static Node buildNotificationsPageView() {
        MockDataStore store = MockDataStore.getInstance();

        ToggleGroup filterGroup = new ToggleGroup();
        ToggleButton allBtn = new ToggleButton("Toutes");
        ToggleButton unreadBtn = new ToggleButton("Non lues");
        ToggleButton readBtn = new ToggleButton("Lues");
        allBtn.setToggleGroup(filterGroup);
        unreadBtn.setToggleGroup(filterGroup);
        readBtn.setToggleGroup(filterGroup);
        allBtn.setSelected(true);
        allBtn.getStyleClass().add("btn-secondary");
        unreadBtn.getStyleClass().add("btn-secondary");
        readBtn.getStyleClass().add("btn-secondary");

        Label unreadCountBadge = new Label();
        unreadCountBadge.getStyleClass().add("pill-warning");

        Button markAllBtn = new Button("Tout marquer comme lu");
        markAllBtn.getStyleClass().add("btn-secondary");

        Button broadcastBtn = new Button("+ Nouvelle alerte interne");
        broadcastBtn.getStyleClass().add("btn-primary");
        ModuleViews.keepFullWidth(allBtn, unreadBtn, readBtn, unreadCountBadge, markAllBtn, broadcastBtn);

        VBox listContainer = new VBox(10);

        final Runnable[] renderRef = new Runnable[1];
        Runnable renderList = () -> {
            listContainer.getChildren().clear();
            long unread = store.getNotifications().stream().filter(n -> !n.isLue()).count();
            unreadCountBadge.setText(unread + " non lue(s)");

            List<Notification> shown = store.getNotifications().stream().filter(n -> {
                if (unreadBtn.isSelected()) return !n.isLue();
                if (readBtn.isSelected()) return n.isLue();
                return true;
            }).toList();

            if (shown.isEmpty()) {
                Label empty = new Label("Aucune notification dans cette catégorie.");
                empty.setStyle("-fx-text-fill: #64748B; -fx-padding: 32;");
                listContainer.getChildren().add(empty);
                return;
            }

            for (Notification n : shown) {
                StackPane icon = new StackPane(UiIcons.coloredIcon("bell", n.isLue() ? "#64748B" : "#17524E"));
                icon.setMinSize(38, 38); icon.setPrefSize(38, 38); icon.setMaxSize(38, 38);
                icon.setStyle(n.isLue()
                        ? "-fx-background-color: #F1F5F9; -fx-background-radius: 999;"
                        : "-fx-background-color: #EBF7F5; -fx-background-radius: 999;");

                Label tLbl = new Label(n.getTitre());
                tLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #0F172A;");
                Label mLbl = new Label(n.getMessage());
                mLbl.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #475569;");
                mLbl.setWrapText(true);
                Label dLbl = new Label(ModuleViews.formatDateTime(n.getDateCreation()));
                dLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #94A3B8;");

                VBox body = new VBox(3, tLbl, mLbl, dLbl);
                HBox.setHgrow(body, Priority.ALWAYS);

                Label badge = ModuleViews.statusPill(n.isLue() ? "TERMINEE" : "NOUVELLE");
                badge.setText(n.isLue() ? "• Lue" : "• Non lue");

                Button toggleRead = new Button(n.isLue() ? "Marquer non lue" : "Marquer lue");
                toggleRead.getStyleClass().add("btn-secondary");
                Button delBtn = new Button("Supprimer");
                delBtn.getStyleClass().add("btn-danger");
                ModuleViews.keepFullWidth(toggleRead, delBtn, badge);

                toggleRead.setOnAction(ev -> {
                    n.setLue(!n.isLue());
                    renderRef[0].run();
                });
                delBtn.setOnAction(ev -> store.getNotifications().remove(n));

                HBox card = new HBox(14, icon, body, badge, toggleRead, delBtn);
                card.setAlignment(Pos.CENTER_LEFT);
                card.setStyle(n.isLue()
                        ? "-fx-background-color: #FFFFFF; -fx-border-color: #E2ECEA; -fx-border-radius: 12; -fx-background-radius: 12; -fx-padding: 14 16 14 16;"
                        : "-fx-background-color: #F2FAF8; -fx-border-color: #99D5C9; -fx-border-radius: 12; -fx-background-radius: 12; -fx-padding: 14 16 14 16;");
                listContainer.getChildren().add(card);
            }
        };
        renderRef[0] = renderList;

        // Fix toggleRead to preserve current filter
        filterGroup.selectedToggleProperty().addListener((o, ov, nv) -> {
            if (nv == null) allBtn.setSelected(true);
            renderList.run();
        });
        store.getNotifications().addListener((ListChangeListener<Notification>) c -> renderList.run());
        markAllBtn.setOnAction(e -> {
            store.getNotifications().forEach(n -> n.setLue(true));
            renderList.run();
        });
        broadcastBtn.setOnAction(e -> {
            TextField titreF = new TextField();
            titreF.setPromptText("Ex: Briefing logistique demain 7h30");
            TextArea msgA = new TextArea();
            msgA.setPrefRowCount(3);
            msgA.setPromptText("Détails de la notification à diffuser à l'équipe...");
            GridPane grid = new GridPane();
            grid.addRow(0, new Label("Titre *"), titreF);
            grid.addRow(1, new Label("Message *"), msgA);

            UiDialogs.showForm("Diffuser une alerte interne", grid, () -> {
                if (titreF.getText().isBlank() || msgA.getText().isBlank()) {
                    return "Le titre et le message sont obligatoires.";
                }
                Utilisateur cur = SessionManager.getCurrentUser();
                store.getNotifications().add(0, new Notification(
                        store.nextId(), cur != null ? cur.getId() : 1,
                        titreF.getText().trim(), msgA.getText().trim(), false, LocalDateTime.now()));
                store.logAction("NOTIFICATION", "Notification", 0, "Diffusion alerte : " + titreF.getText().trim());
                return null;
            });
        });
        renderList.run();

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        HBox toolbar = new HBox(10, allBtn, unreadBtn, readBtn, unreadCountBadge, sp, markAllBtn, broadcastBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        ScrollPane scroll = new ScrollPane(listContainer);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: #F4F8F7; -fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox root = new VBox(14, toolbar, scroll);
        root.setPadding(new Insets(4, 0, 0, 0));
        return root;
    }

    // =========================================================================
    // 7. JOURNAL D'AUDIT / HISTORIQUE DES ACTIONS (RG14)
    // =========================================================================
    public static Node buildAuditLogView() {
        MockDataStore store = MockDataStore.getInstance();

        FilteredList<HistoriqueAction> filtered = new FilteredList<>(store.getHistoriqueActions(), h -> true);

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher utilisateur, action, détails...");
        searchField.setPrefWidth(270);

        ComboBox<String> entityFilter = new ComboBox<>(FXCollections.observableArrayList(
                "Toutes entités", "Utilisateur", "DemandeDemenagement", "Devis", "Affectation", "Paiement", "Depense", "Vehicule", "Notification"));
        entityFilter.setValue("Toutes entités");
        entityFilter.setPrefWidth(190);

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-neutral");

        Runnable applyFilter = () -> {
            String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            String ent = entityFilter.getValue();
            filtered.setPredicate(h -> {
                boolean matchEnt = ent == null || "Toutes entités".equals(ent)
                        || (h.getEntiteConcernee() != null && h.getEntiteConcernee().equalsIgnoreCase(ent));
                if (!matchEnt) return false;
                if (q.isEmpty()) return true;
                String user = store.getUtilisateurNameById(h.getIdUtilisateur()).toLowerCase(Locale.ROOT);
                return user.contains(q)
                        || (h.getAction() != null && h.getAction().toLowerCase(Locale.ROOT).contains(q))
                        || (h.getDetails() != null && h.getDetails().toLowerCase(Locale.ROOT).contains(q));
            });
            countBadge.setText(filtered.size() + " événement(s)");
        };
        searchField.textProperty().addListener((o, ov, nv) -> applyFilter.run());
        entityFilter.valueProperty().addListener((o, ov, nv) -> applyFilter.run());
        store.getHistoriqueActions().addListener((ListChangeListener<HistoriqueAction>) c -> applyFilter.run());
        applyFilter.run();

        TableView<HistoriqueAction> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucune trace d'audit enregistrée."));
        table.getColumns().addAll(
                ModuleViews.col("Date & Heure", h -> ModuleViews.formatDateTime(h.getDateAction()), 125, 140, 160),
                ModuleViews.col("Utilisateur", h -> store.getUtilisateurNameById(h.getIdUtilisateur()), 135, 160, 200),
                ModuleViews.statusCol("Action", HistoriqueAction::getAction),
                ModuleViews.col("Entité", HistoriqueAction::getEntiteConcernee, 125, 150, 185),
                ModuleViews.col("Détails de l'opération", HistoriqueAction::getDetails, 240, 340, 600)
        );

        Button exportBtn = new Button("Exporter journal CSV");
        exportBtn.getStyleClass().add("btn-primary");
        exportBtn.setGraphic(UiIcons.whiteIcon("download"));
        exportBtn.setGraphicTextGap(8);
        exportBtn.setOnAction(e -> {
            List<List<String>> rows = new ArrayList<>();
            for (HistoriqueAction h : filtered) {
                rows.add(List.of(
                        ModuleViews.formatDateTime(h.getDateAction()),
                        store.getUtilisateurNameById(h.getIdUtilisateur()),
                        h.getAction(),
                        h.getEntiteConcernee(),
                        h.getDetails()
                ));
            }
            UiExports.exportCsv("allocamion_journal_audit",
                    List.of("Date", "Utilisateur", "Action", "Entité", "Détails"), rows);
        });
        ModuleViews.keepFullWidth(countBadge, exportBtn);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        HBox toolbar = new HBox(10, searchField, entityFilter, countBadge, sp, exportBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox.setVgrow(table, Priority.ALWAYS);
        VBox root = new VBox(14,
                ModuleViews.rgCallout("RG14 : Toutes les opérations sensibles (créations, affectations, paiements, maintenance, sécurité) sont horodatées et tracées."),
                toolbar, table);
        root.setPadding(new Insets(4, 0, 0, 0));
        return root;
    }

    // =========================================================================
    // 8. MON PROFIL & SÉCURITÉ
    // =========================================================================
    public static Node buildProfilView() {
        MockDataStore store = MockDataStore.getInstance();
        Utilisateur user = SessionManager.getCurrentUser();
        if (user == null) {
            return new Label("Aucun utilisateur connecté.");
        }

        String initials = ((user.getPrenom().isEmpty() ? "" : user.getPrenom().substring(0, 1))
                + (user.getNom().isEmpty() ? "" : user.getNom().substring(0, 1))).toUpperCase();
        Label avatarLbl = new Label(initials);
        avatarLbl.setStyle("-fx-background-color: #17524E; -fx-text-fill: #FFFFFF; -fx-font-size: 24px; -fx-font-weight: bold;"
                + "-fx-min-width: 68; -fx-min-height: 68; -fx-max-width: 68; -fx-max-height: 68; -fx-alignment: center; -fx-background-radius: 999;");

        Label fullName = new Label(user.getPrenom() + " " + user.getNom());
        fullName.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");
        Label rolePill = ModuleViews.statusPill(SessionManager.getRoleName());
        Label metaLbl = new Label("Identifiant : @" + user.getLogin()
                + "  -  Compte créé le " + ModuleViews.formatDateTime(user.getDateCreation()));
        metaLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748B;");

        VBox idText = new VBox(6, fullName, new HBox(10, rolePill, ModuleViews.statusPill(user.isActif() ? "ACTIF" : "INACTIF")), metaLbl);
        HBox headerCard = new HBox(18, avatarLbl, idText);
        headerCard.setAlignment(Pos.CENTER_LEFT);
        headerCard.getStyleClass().add("card");

        // Carte Coordonnées
        TextField emailF = new TextField(user.getEmail());
        TextField telF = new TextField(user.getTelephone());
        Button saveInfoBtn = new Button("Mettre à jour mes coordonnées");
        saveInfoBtn.getStyleClass().add("btn-primary");
        ModuleViews.keepFullWidth(saveInfoBtn);

        saveInfoBtn.setOnAction(e -> {
            try {
                ValidationUtil.exigerEmail(emailF.getText());
                ValidationUtil.exigerTelephone(telF.getText());
                user.setEmail(emailF.getText().trim());
                user.setTelephone(telF.getText().trim());
                store.logAction("PROFIL", "Utilisateur", user.getId(), "Mise à jour des coordonnées personnelles");
                UiAnimations.showToast("Profil mis à jour", "Vos coordonnées ont été enregistrées.", true);
            } catch (ValidationException ex) {
                ModuleViews.showError("Champ invalide", ex.getMessage());
            }
        });

        GridPane infoGrid = new GridPane();
        infoGrid.setHgap(14); infoGrid.setVgap(12);
        infoGrid.addRow(0, new Label("Adresse email"), emailF);
        infoGrid.addRow(1, new Label("Téléphone"), telF);
        ColumnConstraints ic0 = new ColumnConstraints(145);
        ColumnConstraints ic1 = new ColumnConstraints(); ic1.setHgrow(Priority.ALWAYS);
        infoGrid.getColumnConstraints().addAll(ic0, ic1);

        Label infoTitle = new Label("Informations personnelles");
        infoTitle.getStyleClass().add("card-title");
        VBox infoCard = new VBox(14, infoTitle, new Separator(), infoGrid, saveInfoBtn);
        infoCard.getStyleClass().add("card");
        HBox.setHgrow(infoCard, Priority.ALWAYS);

        // Carte Sécurité & Mot de passe
        PasswordField oldPwd = new PasswordField();
        oldPwd.setPromptText("Mot de passe actuel");
        PasswordField newPwd = new PasswordField();
        newPwd.setPromptText("Nouveau mot de passe (min. 8 caractères)");
        PasswordField confirmPwd = new PasswordField();
        confirmPwd.setPromptText("Confirmer le nouveau mot de passe");

        Button savePwdBtn = new Button("Changer le mot de passe");
        savePwdBtn.getStyleClass().add("btn-primary");
        ModuleViews.keepFullWidth(savePwdBtn);

        savePwdBtn.setOnAction(e -> {
            if (!user.getMotDePasse().equals(oldPwd.getText())) {
                ModuleViews.showError("Mot de passe incorrect", "Le mot de passe actuel saisi est incorrect.");
                return;
            }
            try {
                ValidationUtil.exigerMotDePasseValide(newPwd.getText());
            } catch (ValidationException ex) {
                ModuleViews.showError("Mot de passe trop faible", ex.getMessage());
                return;
            }
            if (!newPwd.getText().equals(confirmPwd.getText())) {
                ModuleViews.showError("Confirmation invalide", "Les deux nouveaux mots de passe ne correspondent pas.");
                return;
            }
            user.setMotDePasse(newPwd.getText());
            oldPwd.clear(); newPwd.clear(); confirmPwd.clear();
            store.logAction("SECURITE", "Utilisateur", user.getId(), "Changement de mot de passe réussi");
            UiAnimations.showToast("Mot de passe modifié", "Votre nouveau mot de passe est actif.", true);
        });

        GridPane pwdGrid = new GridPane();
        pwdGrid.setHgap(14); pwdGrid.setVgap(12);
        pwdGrid.addRow(0, new Label("Mot de passe actuel"), oldPwd);
        pwdGrid.addRow(1, new Label("Nouveau mot de passe"), newPwd);
        pwdGrid.addRow(2, new Label("Confirmation"), confirmPwd);
        ColumnConstraints pc0 = new ColumnConstraints(160);
        ColumnConstraints pc1 = new ColumnConstraints(); pc1.setHgrow(Priority.ALWAYS);
        pwdGrid.getColumnConstraints().addAll(pc0, pc1);

        Label pwdTitle = new Label("Sécurité du compte");
        pwdTitle.getStyleClass().add("card-title");
        VBox pwdCard = new VBox(14, pwdTitle, new Separator(), pwdGrid, savePwdBtn);
        pwdCard.getStyleClass().add("card");
        HBox.setHgrow(pwdCard, Priority.ALWAYS);

        HBox twoCols = new HBox(16, infoCard, pwdCard);
        VBox root = new VBox(16, headerCard, twoCols);
        root.setPadding(new Insets(4, 0, 0, 0));
        UiAnimations.staggerFadeSlideIn(List.of(headerCard, infoCard, pwdCard), 55);
        return root;
    }

    // =========================================================================
    // Helper Stepper Pill (- [val] +) & KPI card
    // =========================================================================
    private static HBox createStepper(int[] holder, int min, int max, int step, Runnable onChange) {
        Button minusBtn = new Button("-");
        minusBtn.getStyleClass().add("stepper-btn-minus");
        Label valLbl = new Label(String.valueOf(holder[0]));
        valLbl.getStyleClass().add("stepper-val");
        Button plusBtn = new Button("+");
        plusBtn.getStyleClass().add("stepper-btn-plus");

        minusBtn.setOnAction(e -> {
            int next = Math.max(min, holder[0] - step);
            if (next != holder[0]) {
                holder[0] = next;
                valLbl.setText(String.valueOf(next));
                onChange.run();
            }
        });
        plusBtn.setOnAction(e -> {
            int next = Math.min(max, holder[0] + step);
            if (next != holder[0]) {
                holder[0] = next;
                valLbl.setText(String.valueOf(next));
                onChange.run();
            }
        });

        HBox box = new HBox(4, minusBtn, valLbl, plusBtn);
        box.getStyleClass().add("stepper-box");
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static VBox miniKpi(String title, Label valueLabel, String accentHex) {
        Label t = new Label(title);
        t.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #64748B;");
        valueLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: " + accentHex + ";");
        VBox card = new VBox(4, t, valueLabel);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(14, 16, 14, 16));
        return card;
    }
}
