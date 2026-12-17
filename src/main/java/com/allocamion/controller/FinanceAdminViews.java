package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Vues Finances, Réclamations (split master-detail Écran 23), Statistiques (Écran 24),
 * Utilisateurs (Écran 03), Rôles & Permissions (Écran 04) et Paramètres (Écran 25).
 */
final class FinanceAdminViews {

    private FinanceAdminViews() {
    }

    // ==================== PAIEMENTS & DÉPENSES (Écran 21) ====================
    static Node buildFinanceView() {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(
                new Tab("Paiements", buildPaiementsTab()),
                new Tab("Dépenses", buildDepensesTab())
        );
        return tabs;
    }

    private static Node buildPaiementsTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        ComboBox<String> modeFilter = new ComboBox<>();
        modeFilter.getItems().add("Tous");
        for (Paiement.ModePaiement m : Paiement.ModePaiement.values()) {
            modeFilter.getItems().add(m.name());
        }
        modeFilter.setValue("Tous");
        modeFilter.setMinWidth(122);
        modeFilter.setPrefWidth(138);
        modeFilter.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : ("Tous".equals(item) ? "Tous modes" : ModuleViews.formatStatusLabel(item)));
            }
        });
        modeFilter.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : ("Tous".equals(item) ? "Tous les modes" : ModuleViews.formatStatusLabel(item)));
            }
        });

        Button receiptBtn = new Button("Reçu");
        receiptBtn.getStyleClass().add("btn-secondary");
        receiptBtn.setGraphic(UiIcons.coloredIcon("file-text", "#17524E"));
        receiptBtn.setGraphicTextGap(6);
        receiptBtn.setTooltip(new Tooltip("Afficher le reçu officiel ALLÔCAMION (ou double-clic)"));

        Button csvBtn = new Button("CSV");
        csvBtn.getStyleClass().add("btn-secondary");
        csvBtn.setGraphic(UiIcons.coloredIcon("download", "#17524E"));
        csvBtn.setGraphicTextGap(6);
        csvBtn.setTooltip(new Tooltip("Exporter les paiements affichés en CSV (Excel)"));

        Button addBtn = new Button("+ Paiement");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setTooltip(new Tooltip("Enregistrer un nouveau paiement"));
        ModuleViews.keepFullWidth(receiptBtn, csvBtn, addBtn);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, modeFilter, spacer, csvBtn, receiptBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);

        javafx.collections.transformation.FilteredList<Paiement> filtered =
                new javafx.collections.transformation.FilteredList<>(store.getPaiements(), p -> true);

        Label totalLbl = new Label();
        totalLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #17524E;");
        Label partialLbl = new Label();
        partialLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #B45309; -fx-font-weight: bold;");
        Region footSpacer = new Region();
        HBox.setHgrow(footSpacer, Priority.ALWAYS);
        HBox summaryFooter = new HBox(12, totalLbl, footSpacer, partialLbl);
        summaryFooter.setAlignment(Pos.CENTER_LEFT);
        summaryFooter.getStyleClass().add("summary-footer");

        Runnable applyFilter = () -> {
            String mode = modeFilter.getValue();
            filtered.setPredicate(p -> mode == null || "Tous".equals(mode)
                    || (p.getModePaiement() != null && p.getModePaiement().name().equals(mode)));
            double sum = filtered.stream().mapToDouble(Paiement::getMontantPaye).sum();
            long partiels = filtered.stream().filter(p -> p.getStatut() != Paiement.StatutPaiement.PAYE).count();
            totalLbl.setText("Total encaissé : " + ModuleViews.formatMoney(sum));
            partialLbl.setText(partiels > 0 ? (partiels + " règlement(s) partiel(s)") : "Tous soldés ✓");
        };
        modeFilter.valueProperty().addListener((o, ov, nv) -> applyFilter.run());
        applyFilter.run();

        TableView<Paiement> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucun paiement pour ce filtre."));

        // Référence + Réservation sur 2 lignes pour libérer de la place à STATUT
        TableColumn<Paiement, String> colRef = ModuleViews.col("Référence",
                p -> p.getReference() + "\n" + store.getReservationRefById(p.getIdReservation()), 120, 132, 155);
        colRef.setCellFactory(tc -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); setText(null); }
                else {
                    String[] p = item.split("\n", 2);
                    Label l1 = new Label(p[0]);
                    l1.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #17524E;");
                    Label l2 = new Label(p.length > 1 ? p[1] : "");
                    l2.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B;");
                    VBox b = new VBox(1, l1, l2);
                    b.setAlignment(Pos.CENTER_LEFT);
                    setText(null); setGraphic(b);
                }
            }
        });

        TableColumn<Paiement, String> colStat = ModuleViews.statusCol("Statut", p -> p.getStatut() != null ? p.getStatut().name() : "-");
        colStat.setMinWidth(106); colStat.setPrefWidth(116); colStat.setMaxWidth(135);

        table.getColumns().addAll(
                colRef,
                ModuleViews.col("Client", p -> store.getClientNameById(p.getIdClient()), 135, 175, 0),
                ModuleViews.col("Montant", p -> ModuleViews.formatMoney(p.getMontantPaye()), 108, 122, 140),
                ModuleViews.col("Date", p -> ModuleViews.formatDate(p.getDatePaiement()), 104, 110, 122),
                ModuleViews.col("Mode", p -> p.getModePaiement() != null ? ModuleViews.formatStatusLabel(p.getModePaiement().name()) : "-", 108, 122, 142),
                colStat
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        table.setRowFactory(tv -> {
            TableRow<Paiement> row = new TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    UiExports.showPaiementReceipt(row.getItem(), store);
                }
            });
            return row;
        });

        receiptBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        receiptBtn.setOnAction(e -> {
            Paiement sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) UiExports.showPaiementReceipt(sel, store);
        });
        csvBtn.setOnAction(e -> {
            java.util.List<java.util.List<String>> rows = filtered.stream().map(p -> java.util.List.of(
                    p.getReference(),
                    store.getClientNameById(p.getIdClient()),
                    store.getReservationRefById(p.getIdReservation()),
                    ModuleViews.formatMoney(p.getMontantPaye()),
                    ModuleViews.formatDate(p.getDatePaiement()),
                    p.getModePaiement() != null ? ModuleViews.formatStatusLabel(p.getModePaiement().name()) : "-",
                    p.getStatut() != null ? ModuleViews.formatStatusLabel(p.getStatut().name()) : "-"
            )).toList();
            UiExports.exportCsv("paiements_allocamion.csv",
                    java.util.List.of("Référence", "Client", "Réservation", "Montant", "Date", "Mode", "Statut"), rows);
        });

        addBtn.setOnAction(e -> {
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));

            ComboBox<Client> clientCb = new ComboBox<>(store.getClients());
            clientCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Client item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? "" : item.getNom() + " " + item.getPrenom());
                }
            });
            clientCb.setButtonCell(clientCb.getCellFactory().call(null));
            if (!store.getClients().isEmpty()) clientCb.setValue(store.getClients().get(0));

            TextField montantF = new TextField("100000");
            ComboBox<Paiement.ModePaiement> modeCb = new ComboBox<>();
            modeCb.getItems().setAll(Paiement.ModePaiement.values());
            modeCb.setValue(Paiement.ModePaiement.MOBILE_MONEY);
            ComboBox<Paiement.StatutPaiement> statutCb = new ComboBox<>();
            statutCb.getItems().setAll(Paiement.StatutPaiement.values());
            statutCb.setValue(Paiement.StatutPaiement.PAYE);

            g.addRow(0, new Label("Client *"), clientCb);
            g.addRow(1, new Label("Montant (FCFA) *"), montantF);
            g.addRow(2, new Label("Mode de paiement"), modeCb);
            g.addRow(3, new Label("Statut"), statutCb);

            UiDialogs.showForm("Enregistrer un paiement", g, () -> {
                try {
                    ValidationUtil.exigerNonNull(clientCb.getValue(), "client");
                    double m = Double.parseDouble(montantF.getText().trim().replace(",", "."));
                    ValidationUtil.exigerMontantPositif(m, "montant");
                    int id = store.nextId();
                    int idRes = store.getReservations().isEmpty() ? 1 : store.getReservations().get(0).getId();
                    store.getPaiements().add(new Paiement(id, String.format("PAY-2026-%03d", id),
                            clientCb.getValue().getId(), idRes, null, m, LocalDate.now(),
                            modeCb.getValue(), statutCb.getValue()));
                    applyFilter.run();
                    return null;
                } catch (NumberFormatException ex) {
                    return "Le montant doit être un nombre valide.";
                } catch (ValidationException ex) {
                    return ex.getMessage();
                }
            });
        });

        box.getChildren().addAll(bar, table, summaryFooter, ModuleViews.rgCallout("RG14 : Les informations financières sont protégées contre les modifications non autorisées."));
        return box;
    }

    private static Node buildDepensesTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        Button addBtn = new Button("+ Nouvelle dépense");
        addBtn.getStyleClass().add("btn-primary");
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(addBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Dépenses opérationnelles"), new Region(), deleteBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Depense> table = ModuleViews.styledTable();
        table.setItems(store.getDepenses());
        table.getColumns().addAll(
                ModuleViews.col("Libellé", Depense::getLibelle, 180, 240, 0),
                ModuleViews.col("Catégorie", Depense::getCategorie, 120, 145, 180),
                ModuleViews.col("Montant", d -> ModuleViews.formatMoney(d.getMontant()), 105, 120, 145),
                ModuleViews.col("Date", d -> ModuleViews.formatDate(d.getDateDepense()), 104, 110, 122)
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.setOnAction(e -> {
            Depense d = table.getSelectionModel().getSelectedItem();
            if (d != null && UiDialogs.confirmDelete("la dépense « " + d.getLibelle() + " »")) {
                store.getDepenses().remove(d);
            }
        });

        addBtn.setOnAction(e -> {
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
            TextField libF = new TextField();
            libF.setPromptText("Ex : Carburant camion Isuzu");
            ComboBox<String> catCb = new ComboBox<>();
            catCb.getItems().addAll("Carburant", "Péage", "Emballage", "Entretien véhicule", "Main d'œuvre", "Autre");
            catCb.setValue("Carburant");
            catCb.setEditable(true);
            TextField montantF = new TextField("25000");
            DatePicker datePicker = new DatePicker(LocalDate.now());

            g.addRow(0, new Label("Libellé *"), libF);
            g.addRow(1, new Label("Catégorie *"), catCb);
            g.addRow(2, new Label("Montant (FCFA) *"), montantF);
            g.addRow(3, new Label("Date *"), datePicker);

            UiDialogs.showForm("Nouvelle dépense", g, () -> {
                try {
                    ValidationUtil.exigerNonVide(libF.getText(), "libellé");
                    ValidationUtil.exigerNonVide(catCb.getValue(), "catégorie");
                    ValidationUtil.exigerNonNull(datePicker.getValue(), "date");
                    double m = Double.parseDouble(montantF.getText().trim().replace(",", "."));
                    ValidationUtil.exigerMontantPositif(m, "montant");
                    int userId = SessionManager.getCurrentUser() != null ? SessionManager.getCurrentUser().getId() : 1;
                    store.getDepenses().add(new Depense(store.nextId(), libF.getText().trim(), m,
                            datePicker.getValue(), catCb.getValue().trim(), null, userId));
                    return null;
                } catch (NumberFormatException ex) {
                    return "Le montant doit être un nombre valide.";
                } catch (ValidationException ex) {
                    return ex.getMessage();
                }
            });
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    // ==================== RÉCLAMATIONS MASTER-DETAIL (Écran 23) ====================
    static Node buildReclamationsView() {
        MockDataStore store = MockDataStore.getInstance();
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.56);

        VBox leftCard = new VBox(12);
        leftCard.getStyleClass().add("card");

        TableView<Reclamation> table = ModuleViews.styledTable();
        table.setItems(store.getReclamations());
        table.setPlaceholder(new Label("Aucune réclamation enregistrée."));

        TableColumn<Reclamation, String> colRec =
                ModuleViews.col("Réclamation", r -> r.getReference() + "\n" + store.getClientNameById(r.getIdClient()), 175, 220, 0);
        colRec.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    String[] parts = item.split("\n", 2);
                    Label refLbl = new Label(parts[0]);
                    refLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #17524E;");
                    Label cliLbl = new Label(parts.length > 1 ? parts[1] : "");
                    cliLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #475569;");
                    VBox box = new VBox(1, refLbl, cliLbl);
                    box.setAlignment(Pos.CENTER_LEFT);
                    setText(null);
                    setGraphic(box);
                }
            }
        });

        TableColumn<Reclamation, String> colDate =
                ModuleViews.col("Date", r -> ModuleViews.formatDate(r.getDateEnregistrement()), 106, 112, 125);
        TableColumn<Reclamation, String> colStat =
                ModuleViews.statusCol("Statut", r -> r.getStatut() != null ? r.getStatut().name() : "-");
        colStat.setMinWidth(105);
        colStat.setPrefWidth(116);
        colStat.setMaxWidth(135);

        table.getColumns().addAll(colRec, colDate, colStat);
        VBox.setVgrow(table, Priority.ALWAYS);

        Button addRecBtn = new Button("+ Nouvelle");
        addRecBtn.getStyleClass().add("btn-primary");
        addRecBtn.setTooltip(new Tooltip("Enregistrer une nouvelle réclamation"));
        Button delRecBtn = new Button("Supprimer");
        delRecBtn.getStyleClass().add("btn-danger");
        delRecBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        ModuleViews.keepFullWidth(addRecBtn, delRecBtn);

        HBox leftBar = new HBox(8, new Label("Réclamations"), new Region(), delRecBtn, addRecBtn);
        leftBar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(leftBar.getChildren().get(1), Priority.ALWAYS);

        addRecBtn.setOnAction(e -> {
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
            ComboBox<Client> clientCb = new ComboBox<>(store.getClients());
            clientCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Client item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? "" : item.getNom() + " " + item.getPrenom());
                }
            });
            clientCb.setButtonCell(clientCb.getCellFactory().call(null));
            if (!store.getClients().isEmpty()) clientCb.setValue(store.getClients().get(0));

            TextArea descF = new TextArea();
            descF.setPromptText("Décrivez l'incident ou le problème signalé...");
            descF.setPrefRowCount(3);
            descF.setWrapText(true);

            g.addRow(0, new Label("Client *"), clientCb);
            g.addRow(1, new Label("Description *"), descF);

            UiDialogs.showForm("Nouvelle réclamation", g, () -> {
                try {
                    ValidationUtil.exigerNonNull(clientCb.getValue(), "client");
                    ValidationUtil.exigerNonVide(descF.getText(), "description");
                    int id = store.nextId();
                    int idPres = store.getPrestations().isEmpty() ? 1 : store.getPrestations().get(0).getId();
                    Reclamation rec = new Reclamation(id, String.format("REC-2026-%03d", id),
                            clientCb.getValue().getId(), idPres, descF.getText().trim(),
                            LocalDate.now(), Reclamation.StatutReclamation.OUVERTE, "");
                    store.getReclamations().add(rec);
                    table.getSelectionModel().select(rec);
                    return null;
                } catch (ValidationException ex) {
                    return ex.getMessage();
                }
            });
        });
        delRecBtn.setOnAction(e -> {
            Reclamation r = table.getSelectionModel().getSelectedItem();
            if (r != null && UiDialogs.confirmDelete("la réclamation " + r.getReference())) {
                store.getReclamations().remove(r);
            }
        });

        leftCard.getChildren().addAll(leftBar, table);

        // Panneau droit de traitement (Figma Écran 23)
        VBox detailCard = new VBox(12);
        detailCard.getStyleClass().add("card");

        Label refTitle = new Label("Sélectionnez une réclamation");
        refTitle.getStyleClass().add("section-title");
        StackPane statusBadgeSlot = new StackPane();
        Region titleSpacer = new Region();
        HBox.setHgrow(titleSpacer, Priority.ALWAYS);
        HBox detailHeader = new HBox(8, refTitle, titleSpacer, statusBadgeSlot);
        detailHeader.setAlignment(Pos.CENTER_LEFT);

        Label clientInfo = new Label("");
        clientInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748B;");

        Label descTitle = new Label("Problème signalé");
        descTitle.getStyleClass().add("form-label");
        Label descInfo = new Label("");
        descInfo.setWrapText(true);
        descInfo.setStyle("-fx-font-size: 13px; -fx-text-fill: #1E293B;");
        VBox descBox = new VBox(4, descTitle, descInfo);
        descBox.setStyle("-fx-background-color: #F8FBFA; -fx-border-color: #E2ECE9; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 12 14 12 14;");

        Label statutLbl = new Label("Changer le statut");
        statutLbl.getStyleClass().add("form-label");
        ComboBox<Reclamation.StatutReclamation> statutCb = new ComboBox<>();
        statutCb.getItems().setAll(Reclamation.StatutReclamation.values());
        statutCb.setMaxWidth(Double.MAX_VALUE);
        statutCb.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Reclamation.StatutReclamation item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : ModuleViews.formatStatusLabel(item.name()));
            }
        });
        statutCb.setButtonCell(statutCb.getCellFactory().call(null));

        Label commentLbl = new Label("Commentaire de traitement");
        commentLbl.getStyleClass().add("form-label");
        TextArea commentArea = new TextArea();
        commentArea.setPromptText("Commentaire de traitement...");
        commentArea.setPrefRowCount(4);
        commentArea.setWrapText(true);
        VBox.setVgrow(commentArea, Priority.SOMETIMES);

        Button saveBtn = new Button("Enregistrer le traitement");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setGraphic(UiIcons.whiteIcon("check-circle"));
        saveBtn.setGraphicTextGap(8);
        saveBtn.setMaxWidth(Double.MAX_VALUE);
        saveBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        table.getSelectionModel().selectedItemProperty().addListener((obs, o, r) -> {
            if (r == null) {
                refTitle.setText("Sélectionnez une réclamation");
                statusBadgeSlot.getChildren().clear();
                clientInfo.setText("");
                descInfo.setText("");
                commentArea.clear();
                return;
            }
            refTitle.setText(r.getReference());
            statusBadgeSlot.getChildren().setAll(ModuleViews.statusPill(r.getStatut() != null ? r.getStatut().name() : "-"));
            clientInfo.setText("Client : " + store.getClientNameById(r.getIdClient()) + " • " + ModuleViews.formatDate(r.getDateEnregistrement()));
            descInfo.setText(r.getDescription());
            commentArea.setText(r.getCommentaireTraitement() != null ? r.getCommentaireTraitement() : "");
            statutCb.setValue(r.getStatut());
        });

        saveBtn.setOnAction(e -> {
            Reclamation r = table.getSelectionModel().getSelectedItem();
            if (r == null) return;
            r.setStatut(statutCb.getValue());
            r.setCommentaireTraitement(commentArea.getText().trim());
            statusBadgeSlot.getChildren().setAll(ModuleViews.statusPill(r.getStatut() != null ? r.getStatut().name() : "-"));
            table.refresh();
            ModuleViews.showInfo("Traitement enregistré", "La réclamation " + r.getReference() + " a été mise à jour.");
        });

        if (!store.getReclamations().isEmpty()) {
            table.getSelectionModel().select(0);
        }

        detailCard.getChildren().addAll(detailHeader, clientInfo, descBox, new Separator(),
                statutLbl, statutCb, commentLbl, commentArea, saveBtn);

        split.getItems().addAll(leftCard, detailCard);
        return split;
    }

    // ==================== STATISTIQUES & RAPPORTS (Écran 24) ====================
    static Node buildStatsView() {
        MockDataStore store = MockDataStore.getInstance();
        ScrollPane scroll = new ScrollPane();
        scroll.setFitToWidth(true);

        VBox content = new VBox(18);

        double totalRecu = store.getPaiements().stream().mapToDouble(Paiement::getMontantPaye).sum();
        double totalDepenses = store.getDepenses().stream().mapToDouble(Depense::getMontant).sum();
        double marge = totalRecu - totalDepenses;

        VBox cardRecu = metricCard("PAIEMENTS REÇUS", ModuleViews.formatMoney(totalRecu), false);
        VBox cardDep = metricCard("DÉPENSES TOTALES", ModuleViews.formatMoney(totalDepenses), false);
        VBox cardSolde = metricCard("SOLDE NET", ModuleViews.formatMoney(marge), true);
        UiAnimations.staggerFadeSlideIn(java.util.List.of(cardRecu, cardDep, cardSolde), 45);

        TilePane kpis = new TilePane(14, 14, cardRecu, cardDep, cardSolde);
        kpis.setPrefColumns(3);

        // 1. Donut Chart interactif : Demandes par statut (compteur central dynamique au survol)
        long totalDemandes = store.getDemandes().size();
        Map<String, Long> byStatus = store.getDemandes().stream()
                .collect(Collectors.groupingBy(d -> ModuleViews.formatStatusLabel(d.getStatut().name()), Collectors.counting()));
        PieChart pie = new PieChart(FXCollections.observableArrayList(
                byStatus.entrySet().stream()
                        .map(en -> new PieChart.Data(en.getKey(), en.getValue()))
                        .collect(Collectors.toList())));
        pie.setLegendVisible(false);
        pie.setLabelsVisible(false);
        pie.setStartAngle(90);
        pie.setPrefHeight(235);
        pie.setMinHeight(225);

        Label centerVal = new Label(String.valueOf(totalDemandes));
        centerVal.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Label centerSub = new Label(totalDemandes > 1 ? "Demandes" : "Demande");
        centerSub.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #64748B;");
        VBox donutCenter = new VBox(1, centerVal, centerSub);
        donutCenter.setAlignment(Pos.CENTER);
        donutCenter.setMouseTransparent(true);

        javafx.scene.shape.Circle innerHole = new javafx.scene.shape.Circle(54, javafx.scene.paint.Color.WHITE);
        innerHole.setStroke(javafx.scene.paint.Color.web("#EBF3F1"));
        innerHole.setStrokeWidth(1.5);
        innerHole.setMouseTransparent(true);

        StackPane donutStack = new StackPane(pie, innerHole, donutCenter);
        donutStack.setMinHeight(230);

        String[] piePalette = {"#17524E", "#D2955A", "#2B9A8E", "#EAB308", "#64748B", "#DC2626"};
        HBox customLegend = new HBox(12);
        customLegend.setAlignment(Pos.CENTER);

        int pIdx = 0;
        for (PieChart.Data d : pie.getData()) {
            String sliceColor = piePalette[pIdx++ % piePalette.length];
            long count = Math.round(d.getPieValue());
            long pct = totalDemandes > 0 ? Math.round((count * 100.0) / totalDemandes) : 0;

            javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(5, javafx.scene.paint.Color.web(sliceColor));
            Label legLbl = new Label(d.getName() + " (" + pct + "%)");
            legLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #334155;");
            HBox legItem = new HBox(6, dot, legLbl);
            legItem.setAlignment(Pos.CENTER_LEFT);
            customLegend.getChildren().add(legItem);

            Runnable bindSlice = () -> {
                Node nv = d.getNode();
                if (nv == null) return;
                nv.setStyle("-fx-pie-color: " + sliceColor + "; -fx-cursor: hand;");
                Tooltip.install(nv, new Tooltip(d.getName() + " : " + count + " (" + pct + "%)"));
                nv.setOnMouseEntered(ev -> {
                    nv.setScaleX(1.06);
                    nv.setScaleY(1.06);
                    centerVal.setText(pct + "%");
                    centerSub.setText(d.getName() + " (" + count + ")");
                });
                nv.setOnMouseExited(ev -> {
                    nv.setScaleX(1.0);
                    nv.setScaleY(1.0);
                    centerVal.setText(String.valueOf(totalDemandes));
                    centerSub.setText(totalDemandes > 1 ? "Demandes" : "Demande");
                });
            };
            d.nodeProperty().addListener((o, ov, nv) -> bindSlice.run());
            bindSlice.run();
        }

        Label donutTitle = new Label("Demandes par statut");
        donutTitle.getStyleClass().add("section-title");
        Label donutPill = new Label("Interactif");
        donutPill.getStyleClass().add("pill-info");
        Region dSp = new Region();
        HBox.setHgrow(dSp, Priority.ALWAYS);
        HBox donutHeader = new HBox(8, donutTitle, dSp, donutPill);
        donutHeader.setAlignment(Pos.CENTER_LEFT);

        VBox donutCard = new VBox(10, donutHeader, donutStack, customLegend);
        donutCard.getStyleClass().add("card");

        // 2. BarChart épuré : Paiements par mode avec étiquettes de valeur + part dominante
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setMinorTickVisible(false);
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setLegendVisible(false);
        barChart.setCategoryGap(64);
        barChart.setPrefHeight(260);
        barChart.setMinHeight(245);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        String[] barPalette = {"#17524E", "#D2955A", "#2B9A8E", "#EAB308", "#64748B"};
        Map<String, Double> byMode = store.getPaiements().stream()
                .collect(Collectors.groupingBy(
                        p -> ModuleViews.formatStatusLabel(p.getModePaiement().name()),
                        Collectors.summingDouble(Paiement::getMontantPaye)));

        String topMode = byMode.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(en -> en.getKey() + " " + (totalRecu > 0 ? Math.round((en.getValue() * 100.0) / totalRecu) + "%" : ""))
                .orElse("Aucun");

        final int[] colorIdx = {0};
        byMode.forEach((mode, sum) -> {
            String barColor = barPalette[colorIdx[0]++ % barPalette.length];
            long pct = totalRecu > 0 ? Math.round((sum * 100.0) / totalRecu) : 0;
            XYChart.Data<String, Number> item = new XYChart.Data<>(mode, sum);
            item.nodeProperty().addListener((o, ov, nv) -> {
                if (nv != null) {
                    Tooltip.install(nv, new Tooltip(mode + " : " + ModuleViews.formatMoney(sum) + " (" + pct + "%)"));
                    nv.setStyle("-fx-bar-fill: " + barColor + "; -fx-background-radius: 8 8 0 0; -fx-cursor: hand;");
                    if (nv instanceof StackPane barPane) {
                        Label valTag = new Label(pct + "%");
                        valTag.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF; -fx-padding: 6 0 0 0;");
                        StackPane.setAlignment(valTag, Pos.TOP_CENTER);
                        barPane.getChildren().setAll(valTag);
                    }
                    nv.setOnMouseEntered(ev -> nv.setOpacity(0.86));
                    nv.setOnMouseExited(ev -> nv.setOpacity(1.0));
                }
            });
            series.getData().add(item);
        });
        barChart.getData().add(series);

        Label barTitle = new Label("Paiements par mode");
        barTitle.getStyleClass().add("section-title");
        Label barPill = new Label("Dominant : " + topMode);
        barPill.getStyleClass().add("pill-warning");
        Region bSp = new Region();
        HBox.setHgrow(bSp, Priority.ALWAYS);
        HBox barHeader = new HBox(8, barTitle, bSp, barPill);
        barHeader.setAlignment(Pos.CENTER_LEFT);

        VBox barCard = new VBox(8, barHeader, barChart);
        barCard.getStyleClass().add("card");

        TilePane charts = new TilePane(14, 14, donutCard, barCard);
        charts.setPrefColumns(2);

        scroll.viewportBoundsProperty().addListener((obs, oldB, newB) -> {
            double w = newB.getWidth();
            if (w <= 0) return;
            int kpiCols = w >= 660 ? 3 : 1;
            kpis.setPrefColumns(kpiCols);
            kpis.setPrefTileWidth(Math.max(195, (w - (kpiCols - 1) * 14 - 8) / kpiCols));

            int chartCols = w >= 700 ? 2 : 1;
            charts.setPrefColumns(chartCols);
            charts.setPrefTileWidth(Math.max(300, (w - (chartCols - 1) * 14 - 8) / chartCols));
        });

        content.getChildren().addAll(kpis, charts);
        scroll.setContent(content);
        return scroll;
    }

    // ==================== UTILISATEURS (Écran 03) ====================
    static Node buildUsersView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");

        Button addBtn = new Button("+ Nouvel utilisateur");
        addBtn.getStyleClass().add("btn-primary");
        Button toggleBtn = new Button("Actif / Inactif");
        toggleBtn.getStyleClass().add("btn-secondary");
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(addBtn, toggleBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Comptes utilisateurs"), new Region(), deleteBtn, toggleBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Utilisateur> table = ModuleViews.styledTable();
        table.setItems(store.getUtilisateurs());
        table.getColumns().addAll(
                ModuleViews.col("Utilisateur", u -> u.getPrenom() + " " + u.getNom(), 140, 175, 0),
                ModuleViews.col("Identifiant", Utilisateur::getLogin, 100, 120, 145),
                ModuleViews.col("Email", Utilisateur::getEmail, 160, 210, 0),
                ModuleViews.col("Rôle", u -> {
                    Role r = store.findRoleById(u.getIdRole());
                    return r != null ? ModuleViews.formatStatusLabel(r.getNom()) : "-";
                }, 130, 155, 180),
                ModuleViews.statusCol("Statut", u -> u.isActif() ? "ACTIF" : "INACTIF")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        toggleBtn.setOnAction(e -> {
            Utilisateur u = table.getSelectionModel().getSelectedItem();
            if (u == null) return;
            if (SessionManager.getCurrentUser() != null && u.getId() == SessionManager.getCurrentUser().getId()) {
                ModuleViews.showError("Action refusée", "Vous ne pouvez pas désactiver votre propre compte connecté.");
                return;
            }
            u.setActif(!u.isActif());
            table.refresh();
        });

        deleteBtn.setOnAction(e -> {
            Utilisateur u = table.getSelectionModel().getSelectedItem();
            if (u == null) return;
            if (SessionManager.getCurrentUser() != null && u.getId() == SessionManager.getCurrentUser().getId()) {
                ModuleViews.showError("Action refusée", "Vous ne pouvez pas supprimer votre propre compte connecté.");
                return;
            }
            if (UiDialogs.confirmDelete("l'utilisateur " + u.getPrenom() + " " + u.getNom())) {
                store.getUtilisateurs().remove(u);
            }
        });

        addBtn.setOnAction(e -> {
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
            TextField nomF = new TextField();
            TextField prenomF = new TextField();
            TextField loginF = new TextField();
            PasswordField pwdF = new PasswordField();
            pwdF.setPromptText("Minimum 8 caractères");
            TextField emailF = new TextField();
            TextField telF = new TextField();
            telF.setPromptText("Ex : 0708112233");
            ComboBox<Role> roleCb = new ComboBox<>(store.getRoles());
            roleCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Role item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? "" : ModuleViews.formatStatusLabel(item.getNom()));
                }
            });
            roleCb.setButtonCell(roleCb.getCellFactory().call(null));
            if (!store.getRoles().isEmpty()) roleCb.setValue(store.getRoles().get(1));

            g.addRow(0, new Label("Nom *"), nomF);
            g.addRow(1, new Label("Prénom *"), prenomF);
            g.addRow(2, new Label("Identifiant *"), loginF);
            g.addRow(3, new Label("Mot de passe *"), pwdF);
            g.addRow(4, new Label("Email *"), emailF);
            g.addRow(5, new Label("Téléphone *"), telF);
            g.addRow(6, new Label("Rôle *"), roleCb);

            UiDialogs.showForm("Nouvel utilisateur", g, () -> {
                try {
                    ValidationUtil.exigerNonVide(nomF.getText(), "nom");
                    ValidationUtil.exigerNonVide(prenomF.getText(), "prénom");
                    ValidationUtil.exigerNonVide(loginF.getText(), "identifiant");
                    boolean exists = store.getUtilisateurs().stream()
                            .anyMatch(u -> u.getLogin().equalsIgnoreCase(loginF.getText().trim()));
                    if (exists) return "Cet identifiant est déjà utilisé.";
                    ValidationUtil.exigerMotDePasseValide(pwdF.getText());
                    ValidationUtil.exigerEmail(emailF.getText());
                    ValidationUtil.exigerTelephone(telF.getText());
                    ValidationUtil.exigerNonNull(roleCb.getValue(), "rôle");

                    store.getUtilisateurs().add(new Utilisateur(
                            store.nextId(), nomF.getText().trim().toUpperCase(), prenomF.getText().trim(),
                            loginF.getText().trim().toLowerCase(), pwdF.getText(),
                            emailF.getText().trim(), telF.getText().trim(),
                            roleCb.getValue().getId(), true, LocalDateTime.now(), null));
                    return null;
                } catch (ValidationException ex) {
                    return ex.getMessage();
                }
            });
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    // ==================== RÔLES & PERMISSIONS (Écran 04) ====================
    static Node buildRolesView() {
        MockDataStore store = MockDataStore.getInstance();
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.36);

        VBox rolesList = new VBox(10);
        rolesList.getStyleClass().add("card");
        Label title = new Label("Rôles");
        title.getStyleClass().add("section-title");
        rolesList.getChildren().add(title);

        VBox matrixCard = new VBox(12);
        matrixCard.getStyleClass().add("card");
        Label matrixTitle = new Label("Permissions");
        matrixTitle.getStyleClass().add("section-title");
        GridPane matrix = new GridPane();
        matrix.setHgap(18);
        matrix.setVgap(10);

        java.util.List<VBox> allRoleCards = new java.util.ArrayList<>();
        Runnable[] showRole = new Runnable[1];
        for (Role role : store.getRoles()) {
            VBox roleCard = new VBox(4);
            roleCard.getStyleClass().add("role-card");
            Label rn = new Label(ModuleViews.formatStatusLabel(role.getNom()));
            rn.setStyle("-fx-font-weight: bold; -fx-text-fill: #134E46;");
            Label rd = new Label(role.getDescription());
            rd.setWrapText(true);
            rd.setStyle("-fx-font-size: 11px; -fx-text-fill: #6B7280;");
            roleCard.getChildren().addAll(rn, rd);
            allRoleCards.add(roleCard);

            roleCard.setOnMouseClicked(e -> {
                for (VBox rc : allRoleCards) {
                    rc.getStyleClass().remove("role-card-active");
                }
                roleCard.getStyleClass().add("role-card-active");
                matrixTitle.setText("Permissions - " + ModuleViews.formatStatusLabel(role.getNom()));
                matrix.getChildren().clear();
                matrix.addRow(0, boldLbl("MODULE"), boldLbl("CONSULTER"), boldLbl("AJOUTER"), boldLbl("MODIFIER"), boldLbl("SUPPRIMER"));
                String[] modules = {"Clients", "Demandes", "Devis", "Réservations", "Flotte & Équipes", "Paiements", "Réclamations", "Administration"};
                boolean isAdmin = SessionManager.ROLE_ADMIN.equalsIgnoreCase(role.getNom());
                for (int i = 0; i < modules.length; i++) {
                    CheckBox c1 = new CheckBox(); c1.setSelected(isAdmin || i < 7);
                    CheckBox c2 = new CheckBox(); c2.setSelected(isAdmin || i < 5);
                    CheckBox c3 = new CheckBox(); c3.setSelected(isAdmin || i < 5);
                    CheckBox c4 = new CheckBox(); c4.setSelected(isAdmin);
                    matrix.addRow(i + 1, new Label(modules[i]), c1, c2, c3, c4);
                }
                UiAnimations.fadeSlideIn(matrix, 6, 150);
            });
            rolesList.getChildren().add(roleCard);
            if (showRole[0] == null) {
                showRole[0] = () -> roleCard.fireEvent(new javafx.scene.input.MouseEvent(
                        javafx.scene.input.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0,
                        javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false,
                        true, false, false, true, false, false, null));
            }
        }
        if (showRole[0] != null) showRole[0].run();

        Button savePerm = new Button("✓ Enregistrer les permissions");
        savePerm.getStyleClass().add("btn-primary");
        savePerm.setOnAction(e -> ModuleViews.showInfo("Permissions", "Permissions mises à jour (RG12)."));

        matrixCard.getChildren().addAll(matrixTitle, matrix, new Region(), savePerm);
        VBox.setVgrow(matrixCard.getChildren().get(2), Priority.ALWAYS);

        split.getItems().addAll(rolesList, matrixCard);
        return split;
    }

    // ==================== PARAMÈTRES (Écran 25) ====================
    static Node buildParametresView() {
        MockDataStore store = MockDataStore.getInstance();
        ScrollPane scroll = new ScrollPane();
        scroll.setFitToWidth(true);

        HBox layout = new HBox(16);

        // Colonne gauche : Informations entreprise
        VBox companyCard = new VBox(12);
        companyCard.getStyleClass().add("card");
        HBox.setHgrow(companyCard, Priority.ALWAYS);
        Label cTitle = new Label("Informations de l'entreprise");
        cTitle.getStyleClass().add("section-title");

        GridPane form = new GridPane();
        form.setHgap(14); form.setVgap(10);
        ColumnConstraints cLabel = new ColumnConstraints();
        cLabel.setMinWidth(145);
        ColumnConstraints cField = new ColumnConstraints();
        cField.setHgrow(Priority.ALWAYS);
        cField.setFillWidth(true);
        form.getColumnConstraints().addAll(cLabel, cField);

        TextField nomF = new TextField("ALLÔCAMION CI");
        TextField telF = new TextField("+225 27 22 00 11 22");
        TextField emailF = new TextField("contact@allocamion.ci");
        TextField deviseF = new TextField("Franc CFA (FCFA)");
        TextField tvaF = new TextField("18");
        TextField validF = new TextField("15");
        for (TextField tf : new TextField[]{nomF, telF, emailF, deviseF, tvaF, validF}) {
            tf.setMaxWidth(Double.MAX_VALUE);
        }

        form.addRow(0, new Label("Nom commercial"), nomF);
        form.addRow(1, new Label("Téléphone support"), telF);
        form.addRow(2, new Label("Email officiel"), emailF);
        form.addRow(3, new Label("Devise"), deviseF);
        form.addRow(4, new Label("Taux TVA (%)"), tvaF);
        form.addRow(5, new Label("Validité devis (jours)"), validF);

        Button saveBtn = new Button("✓ Enregistrer");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setOnAction(e -> ModuleViews.showInfo("Paramètres", "Paramètres de l'entreprise enregistrés."));
        companyCard.getChildren().addAll(cTitle, form, saveBtn);

        // Colonne droite : Sécurité (RG13/RG14) + Sauvegarde PostgreSQL
        VBox rightStack = new VBox(14);
        rightStack.setPrefWidth(340);

        VBox secCard = new VBox(10);
        secCard.getStyleClass().add("card");
        Label sTitle = new Label("Sécurité");
        sTitle.getStyleClass().add("section-title");
        CheckBox autoLogout = new CheckBox("Déconnexion automatique (30 min)"); autoLogout.setSelected(true);
        CheckBox confirmDel = new CheckBox("Confirmer les suppressions (RG13)"); confirmDel.setSelected(true);
        CheckBox auditFin = new CheckBox("Journal des modifications financières (RG14)"); auditFin.setSelected(true);
        secCard.getChildren().addAll(sTitle, autoLogout, confirmDel, auditFin);

        VBox dbCard = new VBox(10);
        dbCard.getStyleClass().add("card");
        Label dbTitle = new Label("Sauvegarde de la base");
        dbTitle.getStyleClass().add("section-title");
        Label dbInfo = new Label("Moteur : PostgreSQL 16 (pgAdmin)\nMode actuel : Données de démonstration");
        dbInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #6B7280;");
        Button backupBtn = new Button("↓ Sauvegarder maintenant");
        backupBtn.getStyleClass().add("btn-secondary");
        backupBtn.setOnAction(e -> ModuleViews.showInfo("Sauvegarde", "Sauvegarde logique préparée pour PostgreSQL."));
        dbCard.getChildren().addAll(dbTitle, dbInfo, backupBtn);

        rightStack.getChildren().addAll(secCard, dbCard);
        layout.getChildren().addAll(companyCard, rightStack);
        scroll.setContent(layout);
        return scroll;
    }

    private static Label boldLbl(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-weight: bold; -fx-font-size: 11px; -fx-text-fill: #6B7280;");
        return l;
    }

    private static VBox metricCard(String label, String value, boolean accent) {
        VBox box = new VBox(6);
        box.getStyleClass().add("kpi-card");
        if (accent) {
            box.getStyleClass().add("kpi-card-accent");
        }
        UiAnimations.addHoverLift(box);
        Label l = new Label(label); l.getStyleClass().add("kpi-label");
        Label v = new Label(value); v.getStyleClass().add("kpi-value");
        box.getChildren().addAll(l, v);
        return box;
    }

    private static VBox wrapCard(Node chart) {
        VBox box = new VBox(chart);
        box.getStyleClass().add("card");
        return box;
    }
}
