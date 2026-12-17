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
                ModuleViews.statusCol("Statut", p -> p.getStatut() != null ? p.getStatut().name() : "-")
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

        box.getChildren().addAll(bar, table, ModuleViews.rgCallout("RG14 : Les informations financières sont protégées contre les modifications non autorisées."));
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

    // ==================== RÉCLAMATIONS MASTER-DETAIL (Écran 23) ====================
    static Node buildReclamationsView() {
        MockDataStore store = MockDataStore.getInstance();
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.62);

        VBox leftCard = new VBox(12);
        leftCard.getStyleClass().add("card");

        TableView<Reclamation> table = ModuleViews.styledTable();
        table.setItems(store.getReclamations());
        table.getColumns().addAll(
                ModuleViews.col("Référence", Reclamation::getReference),
                ModuleViews.col("Client", r -> store.getClientNameById(r.getIdClient())),
                ModuleViews.col("Problème", Reclamation::getDescription),
                ModuleViews.col("Date", r -> r.getDateEnregistrement() != null ? r.getDateEnregistrement().toString() : "-"),
                ModuleViews.statusCol("Statut", r -> r.getStatut() != null ? r.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);
        leftCard.getChildren().addAll(new Label("Liste des réclamations"), table);

        // Panneau droit de traitement (Figma Écran 23)
        VBox detailCard = new VBox(12);
        detailCard.getStyleClass().add("card");
        Label refTitle = new Label("Sélectionnez une réclamation");
        refTitle.getStyleClass().add("section-title");
        Label clientInfo = new Label("");
        Label descInfo = new Label("");
        descInfo.setWrapText(true);
        TextArea commentArea = new TextArea();
        commentArea.setPromptText("Commentaire de traitement...");
        commentArea.setPrefRowCount(4);
        ComboBox<Reclamation.StatutReclamation> statutCb = new ComboBox<>();
        statutCb.getItems().setAll(Reclamation.StatutReclamation.values());
        Button saveBtn = new Button("✓ Enregistrer le traitement");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setMaxWidth(Double.MAX_VALUE);

        table.getSelectionModel().selectedItemProperty().addListener((obs, o, r) -> {
            if (r == null) return;
            refTitle.setText(r.getReference());
            clientInfo.setText("Client : " + store.getClientNameById(r.getIdClient()) + " • " + r.getDateEnregistrement());
            descInfo.setText(r.getDescription());
            commentArea.setText(r.getCommentaireTraitement() != null ? r.getCommentaireTraitement() : "");
            statutCb.setValue(r.getStatut());
        });

        saveBtn.setOnAction(e -> {
            Reclamation r = table.getSelectionModel().getSelectedItem();
            if (r == null) { ModuleViews.showInfo("Sélection requise", "Sélectionnez une réclamation."); return; }
            r.setStatut(statutCb.getValue());
            r.setCommentaireTraitement(commentArea.getText().trim());
            table.refresh();
            ModuleViews.showInfo("Traitement enregistré", "La réclamation " + r.getReference() + " a été mise à jour.");
        });

        if (!store.getReclamations().isEmpty()) {
            table.getSelectionModel().select(0);
        }

        detailCard.getChildren().addAll(refTitle, clientInfo, descInfo, new Separator(),
                new Label("Changer le statut"), statutCb,
                new Label("Commentaire de traitement"), commentArea, saveBtn);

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

        TilePane kpis = new TilePane(14, 14,
                metricCard("PAIEMENTS REÇUS", ModuleViews.formatMoney(totalRecu)),
                metricCard("DÉPENSES TOTALES", ModuleViews.formatMoney(totalDepenses)),
                metricCard("SOLDE NET", ModuleViews.formatMoney(marge))
        );
        kpis.setPrefColumns(3);

        Map<String, Long> byStatus = store.getDemandes().stream()
                .collect(Collectors.groupingBy(d -> d.getStatut().name(), Collectors.counting()));
        PieChart pie = new PieChart(FXCollections.observableArrayList(
                byStatus.entrySet().stream()
                        .map(en -> new PieChart.Data(en.getKey() + " (" + en.getValue() + ")", en.getValue()))
                        .collect(Collectors.toList())));
        pie.setTitle("Demandes par statut");
        pie.setMinHeight(260);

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

    // ==================== UTILISATEURS (Écran 03) ====================
    static Node buildUsersView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox box = new VBox(12);
        box.getStyleClass().add("card");

        TableView<Utilisateur> table = ModuleViews.styledTable();
        table.setItems(store.getUtilisateurs());
        table.getColumns().addAll(
                ModuleViews.col("Utilisateur", u -> u.getPrenom() + " " + u.getNom()),
                ModuleViews.col("Identifiant", Utilisateur::getLogin),
                ModuleViews.col("Email", Utilisateur::getEmail),
                ModuleViews.col("Rôle", u -> {
                    Role r = store.findRoleById(u.getIdRole());
                    return r != null ? r.getNom() : "-";
                }),
                ModuleViews.statusCol("Statut", u -> u.isActif() ? "ACTIF" : "INACTIF")
        );
        VBox.setVgrow(table, Priority.ALWAYS);
        box.getChildren().addAll(new Label("Comptes utilisateurs ALLÔCAMION"), table);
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

        Runnable[] showRole = new Runnable[1];
        for (Role role : store.getRoles()) {
            VBox roleCard = new VBox(4);
            roleCard.setStyle("-fx-padding: 10 12 10 12; -fx-background-color: #F8FAFC; -fx-border-color: #DCE6E3; -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand;");
            Label rn = new Label(role.getNom().replace("_", " "));
            rn.setStyle("-fx-font-weight: bold; -fx-text-fill: #134E46;");
            Label rd = new Label(role.getDescription());
            rd.setWrapText(true);
            rd.setStyle("-fx-font-size: 11px; -fx-text-fill: #6B7280;");
            roleCard.getChildren().addAll(rn, rd);

            roleCard.setOnMouseClicked(e -> {
                matrixTitle.setText("Permissions — " + role.getNom().replace("_", " "));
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
        form.setHgap(12); form.setVgap(10);
        TextField nomF = new TextField("ALLÔCAMION CI");
        TextField telF = new TextField("+225 27 22 00 11 22");
        TextField emailF = new TextField("contact@allocamion.ci");
        TextField deviseF = new TextField("Franc CFA (FCFA)");
        TextField tvaF = new TextField("18");
        TextField validF = new TextField("15");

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
}
