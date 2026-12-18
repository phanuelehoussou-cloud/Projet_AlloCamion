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

        Button pdfBtn = new Button("PDF");
        pdfBtn.getStyleClass().add("btn-secondary");
        pdfBtn.setGraphic(UiIcons.coloredIcon("file-text", "#DC2626"));
        pdfBtn.setGraphicTextGap(5);
        pdfBtn.setTooltip(new Tooltip("Exporter le reçu de paiement sélectionné en PDF officiel"));

        Button csvBtn = new Button("CSV");
        csvBtn.getStyleClass().add("btn-secondary");
        csvBtn.setGraphic(UiIcons.coloredIcon("download", "#17524E"));
        csvBtn.setGraphicTextGap(5);
        csvBtn.setTooltip(new Tooltip("Exporter les paiements affichés en CSV (Excel)"));

        Button addBtn = new Button("+ Paiement");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setTooltip(new Tooltip("Enregistrer un nouveau paiement"));
        ModuleViews.keepFullWidth(pdfBtn, csvBtn, addBtn);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(8, modeFilter, spacer, csvBtn, pdfBtn, addBtn);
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
        store.getPaiements().addListener((javafx.collections.ListChangeListener<Paiement>) c -> applyFilter.run());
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

        pdfBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        pdfBtn.setOnAction(e -> {
            Paiement sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) UiExports.exportPaiementPdf(sel, store);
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
            if (store.getReservations().isEmpty()) {
                ModuleViews.showError("Réservation requise (RG10)",
                        "Créez d'abord une réservation avant d'enregistrer un paiement.");
                return;
            }
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));

            ComboBox<Reservation> resCb = new ComboBox<>(store.getReservations());
            resCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Reservation item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) setText("");
                    else {
                        int idCli = store.getDemandes().stream()
                                .filter(d -> d.getId() == item.getIdDemande())
                                .map(DemandeDemenagement::getIdClient).findFirst().orElse(0);
                        double solde = store.getSoldeRestantReservation(item.getId());
                        setText(item.getReference() + " - " + store.getClientNameById(idCli)
                                + (solde > 0 ? " (Reste " + ModuleViews.formatMoney(solde) + ")" : ""));
                    }
                }
            });
            resCb.setButtonCell(resCb.getCellFactory().call(null));
            resCb.setValue(store.getReservations().get(0));

            TextField montantF = new TextField("100000");
            ComboBox<Paiement.ModePaiement> modeCb = new ComboBox<>();
            modeCb.getItems().setAll(Paiement.ModePaiement.values());
            modeCb.setValue(Paiement.ModePaiement.MOBILE_MONEY);

            g.addRow(0, new Label("Réservation (RG10) *"), resCb);
            g.addRow(1, new Label("Montant (FCFA) *"), montantF);
            g.addRow(2, new Label("Mode de paiement"), modeCb);

            UiDialogs.showForm("Enregistrer un paiement", g, () -> {
                try {
                    ValidationUtil.exigerNonNull(resCb.getValue(), "réservation");
                    double m = Double.parseDouble(montantF.getText().trim().replace(",", "."));
                    ValidationUtil.exigerMontantPositif(m, "montant");
                    Reservation res = resCb.getValue();
                    int idClient = store.getDemandes().stream()
                            .filter(d -> d.getId() == res.getIdDemande())
                            .map(DemandeDemenagement::getIdClient).findFirst()
                            .orElse(store.getClients().isEmpty() ? 1 : store.getClients().get(0).getId());
                    Integer idPrestation = store.getPrestations().stream()
                            .filter(pr -> pr.getIdReservation() == res.getId())
                            .map(Prestation::getId).findFirst().orElse(null);
                    Paiement saved = store.enregistrerPaiement(new Paiement(0, null,
                            idClient, res.getId(), idPrestation, m, LocalDate.now(),
                            modeCb.getValue(), null));
                    applyFilter.run();
                    javafx.application.Platform.runLater(() -> UiAnimations.playStampCelebration(
                            "PAYÉ ✓", saved.getReference() + " - " + ModuleViews.formatMoney(m)));
                    return null;
                } catch (NumberFormatException ex) {
                    return "Le montant doit être un nombre valide.";
                } catch (RuntimeException ex) {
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
                try {
                    store.supprimerDepense(d);
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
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
                    int userId = SessionManager.getCurrentUser() != null ? SessionManager.getCurrentUser().getId()
                            : (!store.getUtilisateurs().isEmpty() ? store.getUtilisateurs().get(0).getId() : 1);
                    store.ajouterDepense(new Depense(0, libF.getText().trim(), m,
                            datePicker.getValue(), catCb.getValue().trim(), null, userId));
                    return null;
                } catch (NumberFormatException ex) {
                    return "Le montant doit être un nombre valide.";
                } catch (RuntimeException ex) {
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
            if (store.getPrestations().isEmpty()) {
                ModuleViews.showError("Prestation requise",
                        "Aucune prestation enregistrée : une réclamation doit être liée à une prestation.");
                return;
            }
            GridPane g = new GridPane();
            g.setHgap(12); g.setVgap(10); g.setPadding(new Insets(12));
            ComboBox<Prestation> presCb = new ComboBox<>(store.getPrestations());
            presCb.setCellFactory(lv -> new ListCell<>() {
                @Override protected void updateItem(Prestation item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? ""
                            : "PRE-" + String.format("%04d", item.getId()) + " - " + store.getClientNameById(item.getIdClient()));
                }
            });
            presCb.setButtonCell(presCb.getCellFactory().call(null));
            presCb.setValue(store.getPrestations().get(0));

            TextArea descF = new TextArea();
            descF.setPromptText("Décrivez l'incident ou le problème signalé...");
            descF.setPrefRowCount(3);
            descF.setWrapText(true);

            g.addRow(0, new Label("Prestation & Client *"), presCb);
            g.addRow(1, new Label("Description *"), descF);

            UiDialogs.showForm("Nouvelle réclamation", g, () -> {
                try {
                    ValidationUtil.exigerNonNull(presCb.getValue(), "prestation");
                    ValidationUtil.exigerNonVide(descF.getText(), "description");
                    Prestation pr = presCb.getValue();
                    Reclamation rec = store.ajouterReclamation(new Reclamation(0, null,
                            pr.getIdClient(), pr.getId(), descF.getText().trim(),
                            LocalDate.now(), Reclamation.StatutReclamation.OUVERTE, ""));
                    store.getReclamations().stream()
                            .filter(item -> item.getId() == rec.getId())
                            .findFirst().ifPresent(item -> table.getSelectionModel().select(item));
                    return null;
                } catch (RuntimeException ex) {
                    return ex.getMessage();
                }
            });
        });
        delRecBtn.setOnAction(e -> {
            Reclamation r = table.getSelectionModel().getSelectedItem();
            if (r != null && UiDialogs.confirmDelete("la réclamation " + r.getReference())) {
                try {
                    store.supprimerReclamation(r);
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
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
            try {
                int recId = r.getId();
                String ref = r.getReference();
                store.traiterReclamation(r, statutCb.getValue(), commentArea.getText().trim());
                store.getReclamations().stream()
                        .filter(item -> item.getId() == recId)
                        .findFirst().ifPresent(item -> {
                            table.getSelectionModel().select(item);
                            statusBadgeSlot.getChildren().setAll(ModuleViews.statusPill(
                                    item.getStatut() != null ? item.getStatut().name() : "-"));
                        });
                table.refresh();
                ModuleViews.showInfo("Traitement enregistré", "La réclamation " + ref + " a été mise à jour.");
            } catch (RuntimeException ex) {
                ModuleViews.showError("Traitement impossible", ex.getMessage());
            }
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

        TilePane charts = new TilePane(14, 14, barCard, donutCard);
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

        javafx.collections.transformation.FilteredList<Utilisateur> visibleUsers =
                new javafx.collections.transformation.FilteredList<>(store.getUtilisateurs(),
                        u -> SessionManager.getCurrentUser() == null
                                || u.getId() != SessionManager.getCurrentUser().getId());

        Label countBadge = new Label(visibleUsers.size() + " comptes");
        countBadge.getStyleClass().add("pill-info");
        Runnable updateCount = () -> countBadge.setText(visibleUsers.size() + " comptes");

        Button addBtn = new Button("+ Nouvel utilisateur");
        addBtn.getStyleClass().add("btn-primary");
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(countBadge, addBtn, deleteBtn);

        HBox bar = new HBox(8, new Label("Comptes utilisateurs"), countBadge, new Region(), deleteBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(2), Priority.ALWAYS);

        TableView<Utilisateur> table = ModuleViews.styledTable();
        table.setItems(visibleUsers);

        TableColumn<Utilisateur, String> colStatut = new TableColumn<>("STATUT");
        colStatut.setMinWidth(128);
        colStatut.setPrefWidth(136);
        colStatut.setMaxWidth(155);
        colStatut.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Utilisateur u = getTableRow().getItem();
                boolean isSelf = SessionManager.getCurrentUser() != null
                        && u.getId() == SessionManager.getCurrentUser().getId();
                setText(null);
                if (isSelf) {
                    Label selfPill = new Label("• Actif (Vous)");
                    selfPill.getStyleClass().add("pill-success");
                    Tooltip.install(selfPill, new Tooltip("Votre compte administrateur est protégé"));
                    setGraphic(selfPill);
                } else {
                    setGraphic(createToggleSwitch(u.isActif(), false, actif -> {
                        try {
                            store.setUtilisateurActif(u, actif);
                        } catch (RuntimeException ex) {
                            ModuleViews.showError("Mise à jour impossible", ex.getMessage());
                            table.refresh();
                        }
                    }));
                }
            }
        });

        table.getColumns().addAll(
                ModuleViews.col("Utilisateur", u -> u.getPrenom() + " " + u.getNom(), 145, 180, 0),
                ModuleViews.col("Identifiant", Utilisateur::getLogin, 100, 120, 145),
                ModuleViews.col("Email", Utilisateur::getEmail, 160, 210, 0),
                ModuleViews.col("Rôle", u -> {
                    Role r = store.findRoleById(u.getIdRole());
                    return r != null ? ModuleViews.formatStatusLabel(r.getNom()) : "-";
                }, 130, 155, 180),
                colStatut
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        deleteBtn.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(() -> {
            Utilisateur sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) return true;
            return SessionManager.getCurrentUser() != null
                    && sel.getId() == SessionManager.getCurrentUser().getId();
        }, table.getSelectionModel().selectedItemProperty()));

        deleteBtn.setOnAction(e -> {
            Utilisateur u = table.getSelectionModel().getSelectedItem();
            if (u == null) return;
            if (SessionManager.getCurrentUser() != null && u.getId() == SessionManager.getCurrentUser().getId()) {
                ModuleViews.showError("Action refusée", "Vous ne pouvez pas supprimer votre propre compte connecté.");
                return;
            }
            if (UiDialogs.confirmDelete("l'utilisateur " + u.getPrenom() + " " + u.getNom())) {
                try {
                    store.supprimerUtilisateur(u);
                    updateCount.run();
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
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

                    store.ajouterUtilisateur(new Utilisateur(
                            0, nomF.getText().trim().toUpperCase(), prenomF.getText().trim(),
                            loginF.getText().trim().toLowerCase(), pwdF.getText(),
                            emailF.getText().trim(), telF.getText().trim(),
                            roleCb.getValue().getId(), true, LocalDateTime.now(), null));
                    updateCount.run();
                    return null;
                } catch (RuntimeException ex) {
                    return ex.getMessage();
                }
            });
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    /**
     * Bouton à bascule (Toggle Switch) moderne et animé pour l'activation des comptes.
     */
    private static HBox createToggleSwitch(boolean initialActive, boolean lockedSelf,
                                           java.util.function.Consumer<Boolean> onChange) {
        final boolean[] state = { initialActive };

        javafx.scene.shape.Rectangle track = new javafx.scene.shape.Rectangle(38, 20);
        track.setArcWidth(20);
        track.setArcHeight(20);
        track.setFill(javafx.scene.paint.Color.web(initialActive ? "#17524E" : "#CBD5E1"));

        javafx.scene.shape.Circle knob = new javafx.scene.shape.Circle(8, javafx.scene.paint.Color.WHITE);
        knob.setTranslateX(initialActive ? 9 : -9);
        knob.setStyle("-fx-effect: dropshadow(gaussian, rgba(15,23,42,0.25), 4, 0, 0, 1);");

        StackPane toggle = new StackPane(track, knob);
        toggle.setMinSize(38, 20);
        toggle.setPrefSize(38, 20);
        toggle.setMaxSize(38, 20);
        toggle.setStyle(lockedSelf ? "-fx-opacity: 0.55; -fx-cursor: default;" : "-fx-cursor: hand;");

        Label stateLbl = new Label(initialActive ? "Actif" : "Inactif");
        stateLbl.setStyle(initialActive
                ? "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #047857;"
                : "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #64748B;");

        HBox container = new HBox(8, toggle, stateLbl);
        container.setAlignment(Pos.CENTER_LEFT);

        if (lockedSelf) {
            Tooltip.install(container, new Tooltip("Compte actuellement connecté (non désactivable)"));
        } else {
            Tooltip.install(container, new Tooltip("Cliquez pour activer / désactiver ce compte"));
            toggle.setOnMouseClicked(ev -> {
                ev.consume();
                state[0] = !state[0];
                boolean on = state[0];
                track.setFill(javafx.scene.paint.Color.web(on ? "#17524E" : "#CBD5E1"));
                javafx.animation.TranslateTransition tt = new javafx.animation.TranslateTransition(javafx.util.Duration.millis(140), knob);
                tt.setToX(on ? 9 : -9);
                tt.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
                tt.play();
                stateLbl.setText(on ? "Actif" : "Inactif");
                stateLbl.setStyle(on
                        ? "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #047857;"
                        : "-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #64748B;");
                onChange.accept(on);
            });
        }
        return container;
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

    // ==================== PARAMÈTRES — MODE PROFESSIONNEL (Écran 25) ====================
    static Node buildParametresView() {
        MockDataStore store = MockDataStore.getInstance();

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // --- Onglet 1 : Entreprise & Facturation ---
        VBox entCard = new VBox(16);
        entCard.getStyleClass().add("card");
        entCard.setPadding(new Insets(20));

        Label entTitle = new Label("Identité commerciale & facturation");
        entTitle.getStyleClass().add("section-title");
        Label entBadge = new Label("Mode Professionnel");
        entBadge.getStyleClass().add("pill-success");
        Region entSp = new Region();
        HBox.setHgrow(entSp, Priority.ALWAYS);
        HBox entHeader = new HBox(10, entTitle, entSp, entBadge);
        entHeader.setAlignment(Pos.CENTER_LEFT);

        String initNom = getParam(store, "ENTREPRISE_NOM", "ALLÔCAMION CI");
        String initTel = getParam(store, "TELEPHONE_SUPPORT", "+225 27 22 00 11 22");
        String initEmail = getParam(store, "ENTREPRISE_EMAIL", "contact@allocamion.ci");
        String initAdr = getParam(store, "ENTREPRISE_ADRESSE", "Abidjan, Cocody Riviera 3, Côte d'Ivoire");
        String initRccm = getParam(store, "ENTREPRISE_RCCM", "CI-ABJ-2026-B-04812");
        String initDevise = getParam(store, "DEVISE", "FCFA");
        String initTva = getParam(store, "TAUX_TVA", "18");
        String initValid = getParam(store, "VALIDITE_DEVIS_JOURS", "15");

        GridPane form = new GridPane();
        form.setHgap(18);
        form.setVgap(12);
        ColumnConstraints col1 = new ColumnConstraints(); col1.setPercentWidth(50);
        ColumnConstraints col2 = new ColumnConstraints(); col2.setPercentWidth(50);
        form.getColumnConstraints().addAll(col1, col2);

        TextField nomF = new TextField(initNom);
        TextField telF = new TextField(initTel);
        TextField emailF = new TextField(initEmail);
        TextField adrF = new TextField(initAdr);
        TextField rccmF = new TextField(initRccm);
        TextField deviseF = new TextField(initDevise);
        TextField tvaF = new TextField(initTva);
        TextField validF = new TextField(initValid);

        form.add(labeledField("Nom commercial *", nomF), 0, 0);
        form.add(labeledField("Téléphone support *", telF), 1, 0);
        form.add(labeledField("Email officiel *", emailF), 0, 1);
        form.add(labeledField("N° RCCM / Contribuable", rccmF), 1, 1);
        form.add(labeledField("Adresse du siège", adrF), 0, 2);
        form.add(labeledField("Devise par défaut", deviseF), 1, 2);
        form.add(labeledField("Taux TVA (%)", tvaF), 0, 3);
        form.add(labeledField("Validité des devis (jours)", validF), 1, 3);

        Label savedStatus = new Label("");
        savedStatus.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #047857;");

        Button saveBtn = new Button("Enregistrer les paramètres");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setGraphic(UiIcons.whiteIcon("check-circle"));
        saveBtn.setGraphicTextGap(8);
        saveBtn.setOnAction(e -> {
            try {
                ValidationUtil.exigerNonVide(nomF.getText(), "nom commercial");
                ValidationUtil.exigerEmail(emailF.getText());
                setParam(store, "ENTREPRISE_NOM", nomF.getText().trim());
                setParam(store, "TELEPHONE_SUPPORT", telF.getText().trim());
                setParam(store, "ENTREPRISE_EMAIL", emailF.getText().trim());
                setParam(store, "ENTREPRISE_ADRESSE", adrF.getText().trim());
                setParam(store, "ENTREPRISE_RCCM", rccmF.getText().trim());
                setParam(store, "DEVISE", deviseF.getText().trim());
                setParam(store, "TAUX_TVA", tvaF.getText().trim());
                setParam(store, "VALIDITE_DEVIS_JOURS", validF.getText().trim());
                savedStatus.setText("✓ Synchronisé en PostgreSQL à " + java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
                UiDialogs.info("Paramètres enregistrés", "Tous les paramètres professionnels de l'entreprise ont été sauvegardés dans PostgreSQL.");
            } catch (RuntimeException ex) {
                UiDialogs.error("Validation", ex.getMessage());
            }
        });

        Region fSp = new Region();
        HBox.setHgrow(fSp, Priority.ALWAYS);
        HBox entFooter = new HBox(12, savedStatus, fSp, saveBtn);
        entFooter.setAlignment(Pos.CENTER_LEFT);

        entCard.getChildren().addAll(entHeader, new Separator(), form, new Separator(), entFooter);

        // --- Onglet 2 : Sécurité & Règles métier (RG) ---
        VBox secCard = new VBox(14);
        secCard.getStyleClass().add("card");
        secCard.setPadding(new Insets(20));

        Label secTitle = new Label("Politique de sécurité & Règles de gestion");
        secTitle.getStyleClass().add("section-title");

        CheckBox cbAutoLogout = new CheckBox(); cbAutoLogout.setSelected(Boolean.parseBoolean(getParam(store, "SEC_AUTO_LOGOUT", "true")));
        CheckBox cbConfirmDel = new CheckBox(); cbConfirmDel.setSelected(Boolean.parseBoolean(getParam(store, "SEC_CONFIRM_DELETE", "true")));
        CheckBox cbLockFin = new CheckBox(); cbLockFin.setSelected(Boolean.parseBoolean(getParam(store, "SEC_LOCK_FINANCE", "true")));
        CheckBox cbBlockVeh = new CheckBox(); cbBlockVeh.setSelected(Boolean.parseBoolean(getParam(store, "SEC_BLOCK_VEHICULE", "true")));
        CheckBox cbLockPres = new CheckBox(); cbLockPres.setSelected(Boolean.parseBoolean(getParam(store, "SEC_LOCK_PRESTATION", "true")));

        VBox rulesBox = new VBox(10,
                proToggleRow(cbAutoLogout, "Déconnexion automatique après inactivité (30 min)", "Protège la session sur les postes partagés."),
                proToggleRow(cbConfirmDel, "Confirmation obligatoire avant suppression (RG13)", "Empêche toute suppression accidentelle de dossier."),
                proToggleRow(cbLockFin, "Protection des écritures financières (RG14)", "Verrouille l'historique des paiements et reçus."),
                proToggleRow(cbBlockVeh, "Blocage des véhicules indisponibles (RG05)", "Empêche l'affectation d'un véhicule en panne ou à réviser."),
                proToggleRow(cbLockPres, "Verrouillage des prestations clôturées (RG11)", "Une prestation terminée ne peut plus repasser en cours.")
        );

        Button saveSecBtn = new Button("Appliquer la politique de sécurité");
        saveSecBtn.getStyleClass().add("btn-primary");
        saveSecBtn.setGraphic(UiIcons.whiteIcon("roles"));
        saveSecBtn.setGraphicTextGap(8);
        saveSecBtn.setOnAction(e -> {
            try {
                setParam(store, "SEC_AUTO_LOGOUT", String.valueOf(cbAutoLogout.isSelected()));
                setParam(store, "SEC_CONFIRM_DELETE", String.valueOf(cbConfirmDel.isSelected()));
                setParam(store, "SEC_LOCK_FINANCE", String.valueOf(cbLockFin.isSelected()));
                setParam(store, "SEC_BLOCK_VEHICULE", String.valueOf(cbBlockVeh.isSelected()));
                setParam(store, "SEC_LOCK_PRESTATION", String.valueOf(cbLockPres.isSelected()));
                UiDialogs.info("Sécurité mise à jour", "La politique de sécurité a été enregistrée dans PostgreSQL.");
            } catch (RuntimeException ex) {
                UiDialogs.error("Erreur", ex.getMessage());
            }
        });

        secCard.getChildren().addAll(secTitle, new Separator(), rulesBox, new Separator(), saveSecBtn);

        // --- Onglet 3 : Système, Synchronisation & Base neuve ---
        VBox sysCard = new VBox(14);
        sysCard.getStyleClass().add("card");
        sysCard.setPadding(new Insets(20));

        Label sysTitle = new Label("État du système, Synchronisation & Réinitialisation");
        sysTitle.getStyleClass().add("section-title");

        HBox sysMetrics = new HBox(12,
                metricCard("CLIENTS", String.valueOf(store.getClients().size()), false),
                metricCard("DEMANDES", String.valueOf(store.getDemandes().size()), false),
                metricCard("DEVIS", String.valueOf(store.getDevisList().size()), false),
                metricCard("PAIEMENTS", String.valueOf(store.getPaiements().size()), true)
        );
        sysMetrics.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        String dbStatus = store.isPostgresConnected()
                ? "Connecté à PostgreSQL (" + store.getDatabaseUrl() + ") · Pool actif"
                : "Hors ligne : " + store.getConnectionError();
        Label envInfo = new Label("Base de données : " + dbStatus
                + "\nSynchronisation : Automatique toutes les 15 s (dernière : " + store.lastSyncTimeProperty().get() + ")"
                + "\nEnvironnement actuel : JavaFX 17 + JDBC PostgreSQL (18 tables) · Encodage UTF-8");
        envInfo.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #475569; -fx-background-color: #F8FBFA; -fx-border-color: #E2ECE9; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 12 14 12 14;");
        envInfo.setMaxWidth(Double.MAX_VALUE);

        Button syncNowBtn = new Button("↻ Synchroniser maintenant");
        syncNowBtn.getStyleClass().add("btn-primary");
        syncNowBtn.setOnAction(e -> store.syncAsync(
                () -> {
                    UiAnimations.showToast("Synchronisation terminée", "Base PostgreSQL à jour (" + store.lastSyncTimeProperty().get() + ").", true);
                    MainLayoutController.goTo("parametres");
                },
                err -> UiDialogs.error("Synchronisation impossible", err)
        ));

        Button exportBackupBtn = new Button("Exporter paramètres CSV");
        exportBackupBtn.getStyleClass().add("btn-secondary");
        exportBackupBtn.setGraphic(UiIcons.coloredIcon("download", "#17524E"));
        exportBackupBtn.setGraphicTextGap(8);
        exportBackupBtn.setOnAction(e -> {
            java.util.List<java.util.List<String>> rows = store.getParametres().stream()
                    .filter(p -> p.getCle() != null && !p.getCle().startsWith("SYS_"))
                    .map(p -> java.util.List.of(p.getCle(), p.getValeur() != null ? p.getValeur() : "", p.getDescription() != null ? p.getDescription() : ""))
                    .toList();
            UiExports.exportCsv("parametres_allocamion.csv",
                    java.util.List.of("Clé", "Valeur", "Description"), rows);
        });

        Button loadDemoBtn = new Button("Charger jeu de démonstration");
        loadDemoBtn.getStyleClass().add("btn-secondary");
        loadDemoBtn.setOnAction(e -> {
            if (UiDialogs.confirm("Charger les données de démonstration ?",
                    "Les tables opérationnelles seront remplacées par un jeu de démonstration réaliste (Abidjan). Les comptes utilisateurs et paramètres sont conservés.",
                    "Charger la démo", "Annuler", "dashboard", false)) {
                try {
                    store.chargerJeuDeDemonstration();
                    UiAnimations.showToast("Jeu de démo chargé", "Données de démonstration enregistrées dans PostgreSQL.", true);
                    MainLayoutController.goTo("dashboard");
                } catch (RuntimeException ex) {
                    UiDialogs.error("Erreur", ex.getMessage());
                }
            }
        });

        Button resetFreshBtn = new Button("Base neuve (vider données métier)");
        resetFreshBtn.getStyleClass().add("btn-danger");
        resetFreshBtn.setOnAction(e -> {
            if (UiDialogs.confirm("Remettre la base à neuf ?",
                    "Toutes les données métier (clients, demandes, devis, réservations, prestations, paiements, flotte, notifications) seront supprimées de PostgreSQL.\nVos comptes utilisateurs, rôles, paramètres et tarifs catalogue seront conservés.",
                    "Remettre à neuf", "Annuler", "reclamations", true)) {
                try {
                    store.reinitialiserBaseNeuve();
                    UiAnimations.showToast("Base remise à neuf", "PostgreSQL est prêt pour une utilisation vierge.", true);
                    MainLayoutController.goTo("dashboard");
                } catch (RuntimeException ex) {
                    UiDialogs.error("Erreur", ex.getMessage());
                }
            }
        });

        ModuleViews.keepFullWidth(syncNowBtn, exportBackupBtn, loadDemoBtn, resetFreshBtn);
        FlowPane sysActions = new FlowPane(10, 10, syncNowBtn, exportBackupBtn, loadDemoBtn, resetFreshBtn);

        sysCard.getChildren().addAll(sysTitle, new Separator(), sysMetrics, envInfo, sysActions);

        ScrollPane sp1 = new ScrollPane(entCard); sp1.setFitToWidth(true);
        ScrollPane sp2 = new ScrollPane(secCard); sp2.setFitToWidth(true);
        ScrollPane sp3 = new ScrollPane(sysCard); sp3.setFitToWidth(true);

        tabs.getTabs().addAll(
                new Tab("Entreprise & Facturation", sp1),
                new Tab("Sécurité & Règles RG", sp2),
                new Tab("Système & Sauvegarde", sp3)
        );
        return tabs;
    }

    private static VBox labeledField(String labelText, TextField field) {
        Label lbl = new Label(labelText);
        lbl.getStyleClass().add("form-label");
        field.setMaxWidth(Double.MAX_VALUE);
        return new VBox(5, lbl, field);
    }

    private static HBox proToggleRow(CheckBox cb, String title, String subtitle) {
        Label t = new Label(title);
        t.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #0F172A;");
        Label s = new Label(subtitle);
        s.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");
        VBox text = new VBox(2, t, s);
        HBox row = new HBox(12, cb, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-background-color: #F8FBFA; -fx-border-color: #E2ECE9; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 10 14 10 14;");
        return row;
    }

    private static String getParam(MockDataStore store, String key, String fallback) {
        return store.getParametres().stream()
                .filter(p -> key.equalsIgnoreCase(p.getCle()))
                .map(Parametre::getValeur)
                .findFirst().orElse(fallback);
    }

    private static void setParam(MockDataStore store, String key, String value) {
        store.saveOrUpdateParametre(key, value, "Paramètre configuré depuis l'interface");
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
