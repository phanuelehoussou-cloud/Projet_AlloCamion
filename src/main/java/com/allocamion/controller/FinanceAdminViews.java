package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Vues Finances, Réclamations, Statistiques & Rapports, et Administration.
 */
final class FinanceAdminViews {

    private FinanceAdminViews() {
    }

    // ==================== PAIEMENTS & DÉPENSES ====================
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

        Button addBtn = new Button("+ Enregistrer un paiement");
        addBtn.getStyleClass().add("btn-primary");
        HBox bar = new HBox(10, new Label("Suivi des encaissements (Espèces, Virement, Chèque, Mobile Money — RG10)"), new Region(), addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Paiement> table = ModuleViews.styledTable();
        table.setItems(store.getPaiements());
        table.getColumns().addAll(
                ModuleViews.col("Référence", Paiement::getReference),
                ModuleViews.col("Client", p -> store.getClientNameById(p.getIdClient())),
                ModuleViews.col("Réservation", p -> store.getReservationRefById(p.getIdReservation())),
                ModuleViews.col("Montant payé", p -> ModuleViews.formatMoney(p.getMontantPaye())),
                ModuleViews.col("Date", p -> p.getDatePaiement() != null ? p.getDatePaiement().toString() : "-"),
                ModuleViews.col("Mode", p -> p.getModePaiement() != null ? p.getModePaiement().name() : "-"),
                ModuleViews.col("Statut", p -> p.getStatut() != null ? p.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        addBtn.setOnAction(e -> {
            Dialog<ButtonType> dlg = new Dialog<>();
            dlg.setTitle("Enregistrer un paiement");
            dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            GridPane g = new GridPane();
            g.setHgap(10); g.setVgap(10); g.setPadding(new Insets(16));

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
            dlg.getDialogPane().setContent(g);

            dlg.showAndWait().ifPresent(btn -> {
                if (btn == ButtonType.OK && clientCb.getValue() != null) {
                    try {
                        double m = Double.parseDouble(montantF.getText().trim().replace(",", "."));
                        int id = store.nextId();
                        int idRes = store.getReservations().isEmpty() ? 1 : store.getReservations().get(0).getId();
                        store.getPaiements().add(new Paiement(id, String.format("PAY-2026-%03d", id),
                                clientCb.getValue().getId(), idRes, null, m, LocalDate.now(),
                                modeCb.getValue(), statutCb.getValue()));
                    } catch (NumberFormatException ex) {
                        ModuleViews.showError("Erreur", "Montant invalide.");
                    }
                }
            });
        });

        box.getChildren().addAll(bar, table);
        return box;
    }

    private static Node buildDepensesTab() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));

        TableView<Depense> table = ModuleViews.styledTable();
        table.setItems(store.getDepenses());
        table.getColumns().addAll(
                ModuleViews.col("Libellé", Depense::getLibelle),
                ModuleViews.col("Catégorie", Depense::getCategorie),
                ModuleViews.col("Montant", d -> ModuleViews.formatMoney(d.getMontant())),
                ModuleViews.col("Date", d -> d.getDateDepense() != null ? d.getDateDepense().toString() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);
        box.getChildren().addAll(new Label("Dépenses opérationnelles liées aux prestations"), table);
        return box;
    }

    // ==================== RÉCLAMATIONS ====================
    static Node buildReclamationsView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox root = new VBox(14);
        root.getStyleClass().add("card");

        Button resolveBtn = new Button("Marquer Résolue");
        resolveBtn.getStyleClass().add("btn-primary");
        HBox bar = new HBox(10, new Label("Suivi et traitement des réclamations clients"), new Region(), resolveBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Reclamation> table = ModuleViews.styledTable();
        table.setItems(store.getReclamations());
        table.getColumns().addAll(
                ModuleViews.col("Référence", Reclamation::getReference),
                ModuleViews.col("Client", r -> store.getClientNameById(r.getIdClient())),
                ModuleViews.col("Description", Reclamation::getDescription),
                ModuleViews.col("Date", r -> r.getDateEnregistrement() != null ? r.getDateEnregistrement().toString() : "-"),
                ModuleViews.col("Statut", r -> r.getStatut() != null ? r.getStatut().name() : "-"),
                ModuleViews.col("Traitement", Reclamation::getCommentaireTraitement)
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        resolveBtn.setOnAction(e -> {
            Reclamation r = table.getSelectionModel().getSelectedItem();
            if (r != null) {
                r.setStatut(Reclamation.StatutReclamation.RESOLUE);
                r.setCommentaireTraitement("Résolue par " + SessionManager.getCurrentUser().getPrenom());
                table.refresh();
            }
        });

        root.getChildren().addAll(bar, table);
        return root;
    }

    // ==================== STATISTIQUES & RAPPORTS ====================
    static Node buildStatsView() {
        MockDataStore store = MockDataStore.getInstance();
        ScrollPane scroll = new ScrollPane();
        scroll.setFitToWidth(true);

        VBox content = new VBox(18);

        double totalRecu = store.getPaiements().stream().mapToDouble(Paiement::getMontantPaye).sum();
        double totalDepenses = store.getDepenses().stream().mapToDouble(Depense::getMontant).sum();
        double marge = totalRecu - totalDepenses;

        TilePane kpis = new TilePane(14, 14,
                metricCard("PAIEMENTS REÇUS", ModuleViews.formatMoney(totalRecu)),
                metricCard("DÉPENSES TOTALES", ModuleViews.formatMoney(totalDepenses)),
                metricCard("SOLDE NET", ModuleViews.formatMoney(marge))
        );
        kpis.setPrefColumns(3);

        // Graphique 1 : Répartition des demandes par statut
        Map<String, Long> byStatus = store.getDemandes().stream()
                .collect(Collectors.groupingBy(d -> d.getStatut().name(), Collectors.counting()));
        PieChart pie = new PieChart(FXCollections.observableArrayList(
                byStatus.entrySet().stream()
                        .map(en -> new PieChart.Data(en.getKey() + " (" + en.getValue() + ")", en.getValue()))
                        .collect(Collectors.toList())));
        pie.setTitle("Demandes par statut");
        pie.setMinHeight(260);

        // Graphique 2 : Encaissements par mode de paiement
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("Paiements par mode (FCFA)");
        barChart.setLegendVisible(false);
        barChart.setMinHeight(260);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        store.getPaiements().stream()
                .collect(Collectors.groupingBy(p -> p.getModePaiement().name(), Collectors.summingDouble(Paiement::getMontantPaye)))
                .forEach((mode, sum) -> series.getData().add(new XYChart.Data<>(mode, sum)));
        barChart.getData().add(series);

        TilePane charts = new TilePane(16, 16, wrapCard(pie), wrapCard(barChart));
        charts.setPrefColumns(2);

        scroll.viewportBoundsProperty().addListener((obs, oldB, newB) -> {
            double w = newB.getWidth();
            if (w <= 0) return;
            int kpiCols = w >= 720 ? 3 : 1;
            kpis.setPrefColumns(kpiCols);
            kpis.setPrefTileWidth(Math.max(200, (w - (kpiCols - 1) * 14 - 8) / kpiCols));

            int chartCols = w >= 820 ? 2 : 1;
            charts.setPrefColumns(chartCols);
            charts.setPrefTileWidth(Math.max(280, (w - (chartCols - 1) * 16 - 8) / chartCols));
        });

        content.getChildren().addAll(kpis, charts);
        scroll.setContent(content);
        return scroll;
    }

    private static VBox metricCard(String label, String value) {
        VBox box = new VBox(6);
        box.getStyleClass().add("kpi-card");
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

    // ==================== ADMINISTRATION ====================
    static Node buildAdminView() {
        MockDataStore store = MockDataStore.getInstance();
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // Utilisateurs
        TableView<Utilisateur> usersTable = ModuleViews.styledTable();
        usersTable.setItems(store.getUtilisateurs());
        usersTable.getColumns().addAll(
                ModuleViews.col("Login", Utilisateur::getLogin),
                ModuleViews.col("Nom complet", u -> u.getPrenom() + " " + u.getNom()),
                ModuleViews.col("Email", Utilisateur::getEmail),
                ModuleViews.col("Rôle", u -> {
                    Role r = store.findRoleById(u.getIdRole());
                    return r != null ? r.getNom() : "-";
                }),
                ModuleViews.col("Statut", u -> u.isActif() ? "Actif" : "Inactif")
        );
        VBox usersBox = new VBox(12, new Label("Comptes utilisateurs ALLÔCAMION"), usersTable);
        usersBox.getStyleClass().add("card");
        VBox.setVgrow(usersTable, Priority.ALWAYS);

        // Rôles
        TableView<Role> rolesTable = ModuleViews.styledTable();
        rolesTable.setItems(store.getRoles());
        rolesTable.getColumns().addAll(
                ModuleViews.col("ID", r -> String.valueOf(r.getId())),
                ModuleViews.col("Nom du rôle", Role::getNom),
                ModuleViews.col("Description", Role::getDescription)
        );
        VBox rolesBox = new VBox(12, new Label("Rôles et permissions (RG12)"), rolesTable);
        rolesBox.getStyleClass().add("card");
        VBox.setVgrow(rolesTable, Priority.ALWAYS);

        // Paramètres
        TableView<Parametre> paramsTable = ModuleViews.styledTable();
        paramsTable.setItems(store.getParametres());
        paramsTable.getColumns().addAll(
                ModuleViews.col("Clé", Parametre::getCle),
                ModuleViews.col("Valeur", Parametre::getValeur),
                ModuleViews.col("Description", Parametre::getDescription)
        );
        VBox paramsBox = new VBox(12, new Label("Paramètres généraux de l'application"), paramsTable);
        paramsBox.getStyleClass().add("card");
        VBox.setVgrow(paramsTable, Priority.ALWAYS);

        tabs.getTabs().addAll(
                new Tab("Utilisateurs", usersBox),
                new Tab("Rôles", rolesBox),
                new Tab("Paramètres", paramsBox)
        );
        return tabs;
    }
}
