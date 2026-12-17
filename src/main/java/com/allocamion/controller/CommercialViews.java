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

        HBox toolbar = new HBox(10, searchField, new Region(), editBtn, addBtn);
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
        table.getColumns().addAll(
                ModuleViews.col("ID", c -> String.format("CLI-%04d", c.getId())),
                ModuleViews.col("Nom / Raison sociale", Client::getNom),
                ModuleViews.col("Prénom", Client::getPrenom),
                ModuleViews.statusCol("Type", c -> c.getTypeClient() != null ? c.getTypeClient().name() : "-"),
                ModuleViews.col("Téléphone", Client::getTelephone),
                ModuleViews.col("Email", Client::getEmail),
                ModuleViews.col("Adresse", Client::getAdresse),
                ModuleViews.col("Inscription", c -> c.getDateInscription() != null ? c.getDateInscription().toString() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        addBtn.setOnAction(e -> openClientDialog(null, store, table));
        editBtn.setOnAction(e -> {
            Client sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                ModuleViews.showInfo("Sélection requise", "Sélectionnez un client à modifier.");
                return;
            }
            openClientDialog(sel, store, table);
        });

        root.getChildren().addAll(toolbar, table);
        return root;
    }

    private static void openClientDialog(Client existing, MockDataStore store, TableView<Client> table) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nouveau client" : "Modifier le client");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField nomF = new TextField(existing != null ? existing.getNom() : "");
        TextField prenomF = new TextField(existing != null ? existing.getPrenom() : "");
        TextField telF = new TextField(existing != null ? existing.getTelephone() : "");
        telF.setPromptText("Ex : 0707123456");
        TextField emailF = new TextField(existing != null ? existing.getEmail() : "");
        TextField adrF = new TextField(existing != null ? existing.getAdresse() : "");
        ComboBox<Client.TypeClient> typeCb = new ComboBox<>();
        typeCb.getItems().setAll(Client.TypeClient.values());
        typeCb.setValue(existing != null ? existing.getTypeClient() : Client.TypeClient.PARTICULIER);

        grid.addRow(0, new Label("Nom / Raison sociale *"), nomF);
        grid.addRow(1, new Label("Prénom"), prenomF);
        grid.addRow(2, new Label("Téléphone *"), telF);
        grid.addRow(3, new Label("Email *"), emailF);
        grid.addRow(4, new Label("Adresse *"), adrF);
        grid.addRow(5, new Label("Type de client *"), typeCb);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try {
                    ValidationUtil.exigerNonVide(nomF.getText(), "nom");
                    ValidationUtil.exigerTelephone(telF.getText());
                    ValidationUtil.exigerEmail(emailF.getText());
                    ValidationUtil.exigerNonVide(adrF.getText(), "adresse");

                    if (existing == null) {
                        Client c = new Client(store.nextId(), nomF.getText().trim(), prenomF.getText().trim(),
                                telF.getText().trim(), emailF.getText().trim(), adrF.getText().trim(),
                                typeCb.getValue(), LocalDate.now());
                        store.getClients().add(c);
                    } else {
                        existing.setNom(nomF.getText().trim());
                        existing.setPrenom(prenomF.getText().trim());
                        existing.setTelephone(telF.getText().trim());
                        existing.setEmail(emailF.getText().trim());
                        existing.setAdresse(adrF.getText().trim());
                        existing.setTypeClient(typeCb.getValue());
                        table.refresh();
                    }
                } catch (ValidationException ex) {
                    ModuleViews.showError("Erreur de validation", ex.getMessage());
                }
            }
        });
    }

    // ==================== DEMANDES DE DÉMÉNAGEMENT ====================
    static Node buildDemandesView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);
        root.getStyleClass().add("card");

        ComboBox<String> statutFilter = new ComboBox<>();
        statutFilter.getItems().add("TOUS");
        for (DemandeDemenagement.StatutDemande s : DemandeDemenagement.StatutDemande.values()) {
            statutFilter.getItems().add(s.name());
        }
        statutFilter.setValue("TOUS");

        Button addBtn = new Button("+ Nouvelle demande");
        addBtn.getStyleClass().add("btn-primary");
        Button nextStatusBtn = new Button("Avancer le statut");
        nextStatusBtn.getStyleClass().add("btn-accent");

        HBox toolbar = new HBox(10, new Label("Filtrer par statut :"), statutFilter, new Region(), nextStatusBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(toolbar.getChildren().get(2), Priority.ALWAYS);

        FilteredList<DemandeDemenagement> filtered = new FilteredList<>(store.getDemandes(), d -> true);
        statutFilter.valueProperty().addListener((obs, o, n) ->
                filtered.setPredicate(d -> "TOUS".equals(n) || (d.getStatut() != null && d.getStatut().name().equals(n))));

        TableView<DemandeDemenagement> table = ModuleViews.styledTable();
        table.setItems(filtered);
        table.getColumns().addAll(
                ModuleViews.col("Référence", DemandeDemenagement::getReference),
                ModuleViews.col("Client", d -> store.getClientNameById(d.getIdClient())),
                ModuleViews.col("Départ", DemandeDemenagement::getAdresseDepart),
                ModuleViews.col("Arrivée", DemandeDemenagement::getAdresseArrivee),
                ModuleViews.col("Date souhaitée", d -> d.getDateSouhaitee() != null ? d.getDateSouhaitee().toString() : "-"),
                ModuleViews.col("Volume (m³)", d -> String.format("%.1f m³", d.getVolumeEstimatif())),
                ModuleViews.statusCol("Statut", d -> d.getStatut() != null ? d.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        addBtn.setOnAction(e -> openDemandeDialog(store));
        nextStatusBtn.setOnAction(e -> {
            DemandeDemenagement d = table.getSelectionModel().getSelectedItem();
            if (d == null) {
                ModuleViews.showInfo("Sélection requise", "Sélectionnez une demande.");
                return;
            }
            DemandeDemenagement.StatutDemande[] vals = DemandeDemenagement.StatutDemande.values();
            int nextIdx = Math.min(d.getStatut().ordinal() + 1, vals.length - 1);
            d.setStatut(vals[nextIdx]);
            table.refresh();
        });

        root.getChildren().addAll(toolbar, table);
        return root;
    }

    private static void openDemandeDialog(MockDataStore store) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Nouvelle demande de déménagement");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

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
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try {
                    ValidationUtil.exigerNonNull(clientCb.getValue(), "client");
                    ValidationUtil.exigerNonVide(departF.getText(), "adresse de départ");
                    ValidationUtil.exigerNonVide(arriveeF.getText(), "adresse d'arrivée");
                    double vol = Double.parseDouble(volumeF.getText().trim().replace(",", "."));
                    ValidationUtil.exigerMontantPositif(vol, "volume estimatif");

                    int id = store.nextId();
                    String ref = String.format("DEM-2026-%03d", id);
                    store.getDemandes().add(new DemandeDemenagement(
                            id, ref, clientCb.getValue().getId(),
                            departF.getText().trim(), arriveeF.getText().trim(),
                            datePicker.getValue(), logementF.getText().trim(),
                            biensF.getText().trim(), vol, servicesF.getText().trim(), "",
                            DemandeDemenagement.StatutDemande.NOUVELLE, LocalDateTime.now()));
                } catch (NumberFormatException ex) {
                    ModuleViews.showError("Erreur de saisie", "Le volume doit être un nombre valide.");
                } catch (ValidationException ex) {
                    ModuleViews.showError("Erreur de validation", ex.getMessage());
                }
            }
        });
    }

    // ==================== DEVIS (Calcul automatique RG09) ====================
    static Node buildDevisView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);
        root.getStyleClass().add("card");

        Button addBtn = new Button("+ Créer un devis");
        addBtn.getStyleClass().add("btn-primary");
        Button acceptBtn = new Button("Marquer Accepté");
        acceptBtn.getStyleClass().add("btn-accent");

        HBox toolbar = new HBox(10, new Label("Estimation financière des prestations (RG08, RG09)"), new Region(), acceptBtn, addBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(toolbar.getChildren().get(1), Priority.ALWAYS);

        TableView<Devis> table = ModuleViews.styledTable();
        table.setItems(store.getDevisList());
        table.getColumns().addAll(
                ModuleViews.col("Référence", Devis::getReference),
                ModuleViews.col("Client", d -> store.getClientNameById(d.getIdClient())),
                ModuleViews.col("Demande", d -> store.getDemandeRefById(d.getIdDemande())),
                ModuleViews.col("Transport", d -> ModuleViews.formatMoney(d.getCoutTransport())),
                ModuleViews.col("Manutention", d -> ModuleViews.formatMoney(d.getCoutManutention())),
                ModuleViews.col("Total (RG09)", d -> ModuleViews.formatMoney(d.getMontantTotal())),
                ModuleViews.col("Validité", d -> d.getDateValidite() != null ? d.getDateValidite().toString() : "-"),
                ModuleViews.statusCol("Statut", d -> d.getStatut() != null ? d.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        addBtn.setOnAction(e -> openDevisDialog(store));
        acceptBtn.setOnAction(e -> {
            Devis sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                ModuleViews.showInfo("Sélection requise", "Sélectionnez un devis.");
                return;
            }
            sel.setStatut(Devis.StatutDevis.ACCEPTE);
            table.refresh();
        });

        root.getChildren().addAll(toolbar, table);
        return root;
    }

    private static void openDevisDialog(MockDataStore store) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Création d'un devis (calcul automatique)");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<DemandeDemenagement> demandeCb = new ComboBox<>(store.getDemandes());
        demandeCb.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(DemandeDemenagement item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getReference() + " — " + store.getClientNameById(item.getIdClient()));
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
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK && demandeCb.getValue() != null) {
                double cTrans = parseDoubleSafe(transportF);
                double cManut = parseDoubleSafe(manutF);
                double cEmb = parseDoubleSafe(embalF);
                double cInst = parseDoubleSafe(installF);
                double cAut = parseDoubleSafe(autresF);
                double total = cTrans + cManut + cEmb + cInst + cAut;
                int id = store.nextId();
                DemandeDemenagement dem = demandeCb.getValue();
                store.getDevisList().add(new Devis(
                        id, String.format("DEV-2026-%03d", id), dem.getIdClient(), dem.getId(),
                        cTrans, cManut, cEmb, cInst, cAut, total,
                        LocalDate.now(), LocalDate.now().plusDays(15), Devis.StatutDevis.EMIS));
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
