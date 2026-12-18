package com.allocamion.controller;

import com.allocamion.model.Client;
import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.Devis;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Vues commerciales : Clients, Demandes de déménagement et Devis (calcul automatique RG09).
 */
final class CommercialViews {

    private CommercialViews() {
    }

    // ==================== CLIENTS ====================
    static Node buildClientsView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);
        root.getStyleClass().add("card");

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher un client par nom, téléphone ou email...");
        searchField.setPrefWidth(260);
        searchField.setMinWidth(160);
        HBox.setHgrow(searchField, Priority.SOMETIMES);

        Button addBtn = new Button("+ Nouveau client");
        addBtn.getStyleClass().add("btn-primary");

        Button editBtn = new Button("Modifier");
        editBtn.getStyleClass().add("btn-secondary");

        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(addBtn, editBtn, deleteBtn);

        HBox toolbar = new HBox(8, searchField, new Region(), deleteBtn, editBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(toolbar.getChildren().get(1), Priority.ALWAYS);

        FilteredList<Client> filtered = new FilteredList<>(store.getClients(), c -> true);
        searchField.textProperty().addListener((obs, oldV, newV) -> {
            String q = newV == null ? "" : newV.trim().toLowerCase();
            filtered.setPredicate(c -> q.isEmpty()
                    || (c.getNom() != null && c.getNom().toLowerCase().contains(q))
                    || (c.getPrenom() != null && c.getPrenom().toLowerCase().contains(q))
                    || (c.getTelephone() != null && c.getTelephone().toLowerCase().contains(q))
                    || (c.getEmail() != null && c.getEmail().toLowerCase().contains(q)));
        });

        TableView<Client> table = ModuleViews.styledTable();
        table.setItems(filtered);
        TableColumn<Client, String> colType = ModuleViews.statusCol("Type", c -> c.getTypeClient() != null ? c.getTypeClient().name() : "-");
        colType.setMinWidth(100); colType.setPrefWidth(110); colType.setMaxWidth(125);

        TableColumn<Client, String> colContact = new TableColumn<>("CONTACT");
        colContact.setMinWidth(150); colContact.setPrefWidth(185);
        colContact.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                data.getValue().getTelephone() != null ? data.getValue().getTelephone() : ""));
        colContact.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Client c = getTableRow().getItem();
                    Label telLbl = new Label(c.getTelephone() != null ? c.getTelephone() : "-");
                    telLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #0F172A;");
                    Label mailLbl = new Label(c.getEmail() != null ? c.getEmail() : "-");
                    mailLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B;");
                    VBox box = new VBox(1, telLbl, mailLbl);
                    box.setAlignment(Pos.CENTER_LEFT);
                    setText(null);
                    setGraphic(box);
                }
            }
        });

        table.getColumns().addAll(
                ModuleViews.col("ID", c -> String.format("CLI-%04d", c.getId()), 76, 84, 94),
                ModuleViews.col("Client", c -> (c.getNom() + (c.getPrenom() != null && !c.getPrenom().isBlank() ? " " + c.getPrenom() : "")).trim(), 125, 165, 0),
                colType,
                colContact,
                ModuleViews.col("Adresse", Client::getAdresse, 130, 185, 0),
                ModuleViews.col("Inscription", c -> ModuleViews.formatDate(c.getDateInscription()), 96, 102, 114)
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        editBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        editBtn.setTooltip(new Tooltip("Sélectionnez un client pour le modifier"));
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.setTooltip(new Tooltip("Supprimer le client sélectionné (RG13)"));

        addBtn.setOnAction(e -> openClientDialog(null, store, table));
        editBtn.setOnAction(e -> {
            Client sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) openClientDialog(sel, store, table);
        });
        deleteBtn.setOnAction(e -> {
            Client sel = table.getSelectionModel().getSelectedItem();
            if (sel != null && UiDialogs.confirmDelete("le client " + sel.getNom())) {
                try {
                    store.supprimerClient(sel);
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
            }
        });

        root.getChildren().addAll(toolbar, table);
        return root;
    }

    private static void openClientDialog(Client existing, MockDataStore store, TableView<Client> table) {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));

        TextField nomF = new TextField(existing != null ? existing.getNom() : "");
        TextField prenomF = new TextField(existing != null ? existing.getPrenom() : "");
        TextField telF = new TextField(existing != null ? existing.getTelephone() : "");
        telF.setPromptText("Ex : 0707123456");
        TextField emailF = new TextField(existing != null ? existing.getEmail() : "");
        TextField adrF = new TextField(existing != null ? existing.getAdresse() : "");
        ComboBox<Client.TypeClient> typeCb = new ComboBox<>();
        typeCb.getItems().setAll(Client.TypeClient.values());
        typeCb.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Client.TypeClient item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : ModuleViews.formatStatusLabel(item.name()));
            }
        });
        typeCb.setButtonCell(typeCb.getCellFactory().call(null));
        typeCb.setValue(existing != null ? existing.getTypeClient() : Client.TypeClient.PARTICULIER);

        grid.addRow(0, new Label("Nom / Raison sociale *"), nomF);
        grid.addRow(1, new Label("Prénom"), prenomF);
        grid.addRow(2, new Label("Téléphone *"), telF);
        grid.addRow(3, new Label("Email *"), emailF);
        grid.addRow(4, new Label("Adresse *"), adrF);
        grid.addRow(5, new Label("Type de client *"), typeCb);

        UiDialogs.showForm(existing == null ? "Nouveau client" : "Modifier le client", grid, () -> {
            try {
                ValidationUtil.exigerNonVide(nomF.getText(), "nom");
                ValidationUtil.exigerTelephone(telF.getText());
                ValidationUtil.exigerEmail(emailF.getText());
                ValidationUtil.exigerNonVide(adrF.getText(), "adresse");

                if (existing == null) {
                    Client c = new Client(0, nomF.getText().trim(), prenomF.getText().trim(),
                            telF.getText().trim(), emailF.getText().trim(), adrF.getText().trim(),
                            typeCb.getValue(), LocalDate.now());
                    store.ajouterClient(c);
                } else {
                    Client mod = new Client(existing.getId(), nomF.getText().trim(), prenomF.getText().trim(),
                            telF.getText().trim(), emailF.getText().trim(), adrF.getText().trim(),
                            typeCb.getValue(), existing.getDateInscription());
                    store.modifierClient(mod);
                    table.refresh();
                }
                return null;
            } catch (RuntimeException ex) {
                return ex.getMessage();
            }
        });
    }

    // ==================== DEMANDES DE DÉMÉNAGEMENT ====================
    static Node buildDemandesView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);
        root.getStyleClass().add("card");

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher réf., client, adresse...");
        searchField.setPrefWidth(185);
        searchField.setMinWidth(130);
        HBox.setHgrow(searchField, Priority.SOMETIMES);

        ComboBox<String> statutFilter = new ComboBox<>();
        statutFilter.getItems().add("Tous");
        for (DemandeDemenagement.StatutDemande s : DemandeDemenagement.StatutDemande.values()) {
            statutFilter.getItems().add(s.name());
        }
        statutFilter.setValue("Tous");
        statutFilter.setMinWidth(122);
        statutFilter.setPrefWidth(134);
        statutFilter.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) setText(null);
                else setText("Tous".equals(item) ? "Tous" : ModuleViews.formatStatusLabel(item));
            }
        });
        statutFilter.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) setText(null);
                else setText("Tous".equals(item) ? "Tous les statuts" : ModuleViews.formatStatusLabel(item));
            }
        });

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-info");

        Button addBtn = new Button("+ Nouvelle");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setTooltip(new Tooltip("Créer une nouvelle demande de déménagement"));
        Button nextStatusBtn = new Button("Avancer statut");
        nextStatusBtn.getStyleClass().add("btn-accent");
        nextStatusBtn.setTooltip(new Tooltip("Sélectionnez une demande pour faire évoluer son statut"));
        Button deleteBtn = new Button("Supprimer");
        deleteBtn.getStyleClass().add("btn-danger");
        ModuleViews.keepFullWidth(countBadge, addBtn, nextStatusBtn, deleteBtn);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(8, searchField, statutFilter, countBadge, spacer, deleteBtn, nextStatusBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        FilteredList<DemandeDemenagement> filtered = new FilteredList<>(store.getDemandes(), d -> true);
        Runnable applyFilter = () -> {
            String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
            String st = statutFilter.getValue();
            filtered.setPredicate(d -> {
                boolean matchStatus = st == null || "Tous".equals(st)
                        || (d.getStatut() != null && d.getStatut().name().equals(st));
                if (!matchStatus) return false;
                if (q.isEmpty()) return true;
                String clientName = store.getClientNameById(d.getIdClient()).toLowerCase();
                return (d.getReference() != null && d.getReference().toLowerCase().contains(q))
                        || clientName.contains(q)
                        || (d.getAdresseDepart() != null && d.getAdresseDepart().toLowerCase().contains(q))
                        || (d.getAdresseArrivee() != null && d.getAdresseArrivee().toLowerCase().contains(q));
            });
            int n = filtered.size();
            countBadge.setText(n + (n > 1 ? " demandes" : " demande"));
        };
        searchField.textProperty().addListener((obs, o, n) -> applyFilter.run());
        statutFilter.valueProperty().addListener((obs, o, n) -> applyFilter.run());
        store.getDemandes().addListener((javafx.collections.ListChangeListener<DemandeDemenagement>) c -> applyFilter.run());
        applyFilter.run();

        TableView<DemandeDemenagement> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucune demande ne correspond aux filtres."));

        TableColumn<DemandeDemenagement, String> colRef =
                ModuleViews.col("Référence", DemandeDemenagement::getReference, 118, 124, 140);
        TableColumn<DemandeDemenagement, String> colClient =
                ModuleViews.col("Client", d -> store.getClientNameById(d.getIdClient()), 130, 155, 0);

        // Colonne Trajet sur 2 lignes (Départ en haut, → Arrivée en dessous) pour éviter toute troncature
        TableColumn<DemandeDemenagement, String> colTrajet =
                ModuleViews.col("Trajet", d -> d.getAdresseDepart() + "\n" + d.getAdresseArrivee(), 180, 235, 0);
        colTrajet.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    String[] parts = item.split("\n", 2);
                    Label dep = new Label(parts[0]);
                    dep.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #0F172A;");
                    Label arr = new Label("→ " + (parts.length > 1 ? parts[1] : ""));
                    arr.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748B;");
                    VBox box = new VBox(1, dep, arr);
                    box.setAlignment(Pos.CENTER_LEFT);
                    setText(null);
                    setGraphic(box);
                }
            }
        });

        TableColumn<DemandeDemenagement, String> colDate =
                ModuleViews.col("Date", d -> ModuleViews.formatDate(d.getDateSouhaitee()), 104, 110, 122);
        TableColumn<DemandeDemenagement, String> colVol =
                ModuleViews.col("Volume", d -> String.format("%.1f m³", d.getVolumeEstimatif()), 78, 84, 96);
        TableColumn<DemandeDemenagement, String> colStatut =
                ModuleViews.statusCol("Statut", d -> d.getStatut() != null ? d.getStatut().name() : "-");
        colStatut.setMinWidth(118);
        colStatut.setPrefWidth(128);
        colStatut.setMaxWidth(145);

        table.getColumns().addAll(colRef, colClient, colTrajet, colDate, colVol, colStatut);
        VBox.setVgrow(table, Priority.ALWAYS);

        // Double-clic sur une ligne -> fiche détaillée de la demande
        table.setRowFactory(tv -> {
            TableRow<DemandeDemenagement> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    DemandeDemenagement d = row.getItem();
                    ModuleViews.showInfo("Détail de la demande " + d.getReference(),
                            "Client : " + store.getClientNameById(d.getIdClient())
                                    + "\nDépart : " + d.getAdresseDepart()
                                    + "\nArrivée : " + d.getAdresseArrivee()
                                    + "\nDate souhaitée : " + ModuleViews.formatDate(d.getDateSouhaitee())
                                    + "\nVolume estimé : " + String.format("%.1f m³", d.getVolumeEstimatif())
                                    + "\nLogement : " + (d.getTypeLogement() != null ? d.getTypeLogement() : "-")
                                    + "\nServices : " + (d.getServicesComplementaires() != null ? d.getServicesComplementaires() : "-")
                                    + "\nStatut : " + (d.getStatut() != null ? ModuleViews.formatStatusLabel(d.getStatut().name()) : "-"));
                }
            });
            return row;
        });

        nextStatusBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        deleteBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        addBtn.setOnAction(e -> openDemandeDialog(store));
        deleteBtn.setOnAction(e -> {
            DemandeDemenagement d = table.getSelectionModel().getSelectedItem();
            if (d != null && UiDialogs.confirmDelete("la demande " + d.getReference())) {
                try {
                    store.supprimerDemande(d);
                } catch (RuntimeException ex) {
                    ModuleViews.showError("Suppression impossible", ex.getMessage());
                }
            }
        });
        nextStatusBtn.setOnAction(e -> {
            DemandeDemenagement d = table.getSelectionModel().getSelectedItem();
            if (d == null) return;
            DemandeDemenagement.StatutDemande[] vals = DemandeDemenagement.StatutDemande.values();
            int nextIdx = Math.min(d.getStatut().ordinal() + 1, vals.length - 1);
            try {
                store.changerStatutDemande(d, vals[nextIdx]);
                table.refresh();
                applyFilter.run();
            } catch (RuntimeException ex) {
                ModuleViews.showError("Changement de statut impossible", ex.getMessage());
            }
        });

        root.getChildren().addAll(toolbar, table);
        return root;
    }

    private static void openDemandeDialog(MockDataStore store) {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));

        ComboBox<Client> clientCb = new ComboBox<>(store.getClients());
        clientCb.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Client item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getNom() + " " + item.getPrenom());
            }
        });
        clientCb.setButtonCell(clientCb.getCellFactory().call(null));
        if (!store.getClients().isEmpty()) clientCb.setValue(store.getClients().get(0));

        TextField departF = new TextField();
        TextField arriveeF = new TextField();
        DatePicker datePicker = new DatePicker(LocalDate.now().plusDays(3));
        TextField logementF = new TextField("Appartement 3 pièces");
        TextField volumeF = new TextField("15.0");
        TextField biensF = new TextField();
        TextField servicesF = new TextField("Emballage standard");

        grid.addRow(0, new Label("Client (RG02) *"), clientCb);
        grid.addRow(1, new Label("Adresse de départ (RG03) *"), departF);
        grid.addRow(2, new Label("Adresse d'arrivée (RG03) *"), arriveeF);
        grid.addRow(3, new Label("Date souhaitée *"), datePicker);
        grid.addRow(4, new Label("Type de logement"), logementF);
        grid.addRow(5, new Label("Volume estimatif (m³)"), volumeF);
        grid.addRow(6, new Label("Description des biens"), biensF);
        grid.addRow(7, new Label("Services complémentaires"), servicesF);

        UiDialogs.showForm("Nouvelle demande de déménagement", grid, () -> {
            try {
                ValidationUtil.exigerNonNull(clientCb.getValue(), "client");
                ValidationUtil.exigerNonVide(departF.getText(), "adresse de départ");
                ValidationUtil.exigerNonVide(arriveeF.getText(), "adresse d'arrivée");
                ValidationUtil.exigerNonNull(datePicker.getValue(), "date souhaitée");
                double vol = Double.parseDouble(volumeF.getText().trim().replace(",", "."));
                ValidationUtil.exigerMontantPositif(vol, "volume estimatif");

                store.ajouterDemande(new DemandeDemenagement(
                        0, null, clientCb.getValue().getId(),
                        departF.getText().trim(), arriveeF.getText().trim(),
                        datePicker.getValue(), logementF.getText().trim(),
                        biensF.getText().trim(), vol, servicesF.getText().trim(), "",
                        DemandeDemenagement.StatutDemande.NOUVELLE, LocalDateTime.now()));
                return null;
            } catch (NumberFormatException ex) {
                return "Le volume estimatif doit être un nombre valide.";
            } catch (RuntimeException ex) {
                return ex.getMessage();
            }
        });
    }

    // ==================== DEVIS (Calcul automatique RG09) ====================
    static Node buildDevisView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(12);
        root.getStyleClass().add("card");

        ComboBox<String> statutFilter = new ComboBox<>();
        statutFilter.getItems().add("Tous");
        for (Devis.StatutDevis s : Devis.StatutDevis.values()) {
            statutFilter.getItems().add(s.name());
        }
        statutFilter.setValue("Tous");
        statutFilter.setMinWidth(116);
        statutFilter.setPrefWidth(128);
        statutFilter.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : ("Tous".equals(item) ? "Tous" : ModuleViews.formatStatusLabel(item)));
            }
        });
        statutFilter.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : ("Tous".equals(item) ? "Tous les statuts" : ModuleViews.formatStatusLabel(item)));
            }
        });

        Label countBadge = new Label();
        countBadge.getStyleClass().add("pill-info");

        Button pdfBtn = new Button("PDF");
        pdfBtn.getStyleClass().add("btn-secondary");
        pdfBtn.setGraphic(UiIcons.coloredIcon("file-text", "#DC2626"));
        pdfBtn.setGraphicTextGap(5);
        pdfBtn.setTooltip(new Tooltip("Exporter le devis sélectionné en PDF officiel"));

        Button csvBtn = new Button("CSV");
        csvBtn.getStyleClass().add("btn-secondary");
        csvBtn.setGraphic(UiIcons.coloredIcon("download", "#17524E"));
        csvBtn.setGraphicTextGap(5);
        csvBtn.setTooltip(new Tooltip("Exporter les devis affichés en CSV (Excel)"));

        Button acceptBtn = new Button("Accepter");
        acceptBtn.getStyleClass().add("btn-accent");
        acceptBtn.setTooltip(new Tooltip("Sélectionnez un devis pour le marquer accepté"));

        Button addBtn = new Button("+ Nouveau devis");
        addBtn.getStyleClass().add("btn-primary");
        ModuleViews.keepFullWidth(countBadge, pdfBtn, csvBtn, acceptBtn, addBtn);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(8, statutFilter, countBadge, spacer, csvBtn, pdfBtn, acceptBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        FilteredList<Devis> filtered = new FilteredList<>(store.getDevisList(), d -> true);

        Label totalAffLbl = new Label();
        totalAffLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #17524E;");
        Label acceptesLbl = new Label();
        acceptesLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #047857; -fx-font-weight: bold;");
        Region footSpacer = new Region();
        HBox.setHgrow(footSpacer, Priority.ALWAYS);
        HBox summaryFooter = new HBox(12, totalAffLbl, footSpacer, acceptesLbl);
        summaryFooter.setAlignment(Pos.CENTER_LEFT);
        summaryFooter.getStyleClass().add("summary-footer");

        Runnable applyFilter = () -> {
            String st = statutFilter.getValue();
            filtered.setPredicate(d -> st == null || "Tous".equals(st)
                    || (d.getStatut() != null && d.getStatut().name().equals(st)));
            int n = filtered.size();
            countBadge.setText(n + " devis");
            double sum = filtered.stream().mapToDouble(Devis::getMontantTotal).sum();
            double sumAcc = filtered.stream()
                    .filter(d -> d.getStatut() == Devis.StatutDevis.ACCEPTE)
                    .mapToDouble(Devis::getMontantTotal).sum();
            totalAffLbl.setText("Total affiché : " + ModuleViews.formatMoney(sum));
            acceptesLbl.setText("Devis acceptés : " + ModuleViews.formatMoney(sumAcc));
        };
        statutFilter.valueProperty().addListener((o, ov, nv) -> applyFilter.run());
        store.getDevisList().addListener((javafx.collections.ListChangeListener<Devis>) c -> applyFilter.run());
        applyFilter.run();

        TableView<Devis> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.setPlaceholder(new Label("Aucun devis ne correspond au filtre."));

        // Référence + Demande sur 2 lignes pour libérer de la place à STATUT
        TableColumn<Devis, String> colRef = ModuleViews.col("Référence",
                d -> d.getReference() + "\n" + store.getDemandeRefById(d.getIdDemande()), 120, 132, 155);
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

        TableColumn<Devis, String> colClient = ModuleViews.col("Client", d -> store.getClientNameById(d.getIdClient()), 135, 175, 0);
        TableColumn<Devis, String> colTrans = ModuleViews.col("Transport", d -> ModuleViews.formatMoney(d.getCoutTransport()), 100, 114, 132);
        TableColumn<Devis, String> colTotal = ModuleViews.col("Total TTC", d -> ModuleViews.formatMoney(d.getMontantTotal()), 110, 124, 142);
        TableColumn<Devis, String> colVal = ModuleViews.col("Validité", d -> ModuleViews.formatDate(d.getDateValidite()), 104, 110, 122);
        TableColumn<Devis, String> colStat = ModuleViews.statusCol("Statut", d -> d.getStatut() != null ? d.getStatut().name() : "-");
        colStat.setMinWidth(108);
        colStat.setPrefWidth(118);
        colStat.setMaxWidth(138);

        table.getColumns().addAll(colRef, colClient, colTrans, colTotal, colVal, colStat);
        VBox.setVgrow(table, Priority.ALWAYS);

        table.setRowFactory(tv -> {
            TableRow<Devis> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    UiExports.showDevisDocument(row.getItem(), store);
                }
            });
            return row;
        });

        pdfBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        acceptBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

        pdfBtn.setOnAction(e -> {
            Devis sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) UiExports.exportDevisPdf(sel, store);
        });
        csvBtn.setOnAction(e -> {
            java.util.List<java.util.List<String>> rows = filtered.stream().map(d -> java.util.List.of(
                    d.getReference(),
                    store.getClientNameById(d.getIdClient()),
                    store.getDemandeRefById(d.getIdDemande()),
                    ModuleViews.formatMoney(d.getCoutTransport()),
                    ModuleViews.formatMoney(d.getMontantTotal()),
                    ModuleViews.formatDate(d.getDateValidite()),
                    d.getStatut() != null ? ModuleViews.formatStatusLabel(d.getStatut().name()) : "-"
            )).toList();
            UiExports.exportCsv("devis_allocamion.csv",
                    java.util.List.of("Référence", "Client", "Demande", "Transport", "Total TTC", "Validité", "Statut"), rows);
        });
        addBtn.setOnAction(e -> {
            openDevisDialog(store);
            applyFilter.run();
        });
        acceptBtn.setOnAction(e -> {
            Devis sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            try {
                store.accepterDevis(sel);
                UiAnimations.playStampCelebration("DEVIS ACCEPTÉ ✓",
                        sel.getReference() + " - " + store.getClientNameById(sel.getIdClient()));
                table.refresh();
                applyFilter.run();
            } catch (RuntimeException ex) {
                ModuleViews.showError("Validation impossible", ex.getMessage());
            }
        });

        root.getChildren().addAll(toolbar, table, summaryFooter);
        return root;
    }

    private static void openDevisDialog(MockDataStore store) {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));

        ComboBox<DemandeDemenagement> demandeCb = new ComboBox<>(store.getDemandes());
        demandeCb.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(DemandeDemenagement item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getReference() + " - " + store.getClientNameById(item.getIdClient()));
            }
        });
        demandeCb.setButtonCell(demandeCb.getCellFactory().call(null));
        if (!store.getDemandes().isEmpty()) demandeCb.setValue(store.getDemandes().get(0));

        TextField transportF = new TextField("150000");
        TextField manutF = new TextField("50000");
        TextField embalF = new TextField("25000");
        TextField installF = new TextField("20000");
        TextField autresF = new TextField("0");
        Label totalLbl = new Label("245 000 FCFA");
        totalLbl.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #17524E;");

        Runnable recalc = () -> {
            double total = parseDoubleSafe(transportF) + parseDoubleSafe(manutF)
                    + parseDoubleSafe(embalF) + parseDoubleSafe(installF) + parseDoubleSafe(autresF);
            totalLbl.setText(ModuleViews.formatMoney(total));
        };
        for (TextField tf : new TextField[]{transportF, manutF, embalF, installF, autresF}) {
            tf.textProperty().addListener((o, ov, nv) -> recalc.run());
        }

        grid.addRow(0, new Label("Demande concernée *"), demandeCb);
        grid.addRow(1, new Label("Coût transport (FCFA)"), transportF);
        grid.addRow(2, new Label("Coût manutention (FCFA)"), manutF);
        grid.addRow(3, new Label("Coût emballage (FCFA)"), embalF);
        grid.addRow(4, new Label("Coût installation (FCFA)"), installF);
        grid.addRow(5, new Label("Autres frais (FCFA)"), autresF);
        grid.addRow(6, new Label("Montant total calculé :"), totalLbl);

        UiDialogs.showForm("Création d'un devis (calcul automatique)", grid, () -> {
            if (demandeCb.getValue() == null) {
                return "Veuillez sélectionner une demande concernée.";
            }
            double cTrans = parseDoubleSafe(transportF);
            double cManut = parseDoubleSafe(manutF);
            double cEmb = parseDoubleSafe(embalF);
            double cInst = parseDoubleSafe(installF);
            double cAut = parseDoubleSafe(autresF);
            double total = cTrans + cManut + cEmb + cInst + cAut;
            if (total <= 0) {
                return "Le montant total du devis doit être strictement positif.";
            }
            try {
                DemandeDemenagement dem = demandeCb.getValue();
                store.ajouterDevis(new Devis(
                        0, null, dem.getIdClient(), dem.getId(),
                        cTrans, cManut, cEmb, cInst, cAut, total,
                        LocalDate.now(), LocalDate.now().plusDays(15), Devis.StatutDevis.EMIS));
                return null;
            } catch (RuntimeException ex) {
                return ex.getMessage();
            }
        });
    }

    private static double parseDoubleSafe(TextField tf) {
        try {
            return Math.max(0, Double.parseDouble(tf.getText().trim().replace(",", ".")));
        } catch (Exception e) {
            return 0;
        }
    }
}
