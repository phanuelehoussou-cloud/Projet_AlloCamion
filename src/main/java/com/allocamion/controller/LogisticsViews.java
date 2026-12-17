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

        long total = store.getVehicules().size();
        long dispo = store.getVehicules().stream().filter(Vehicule::isDisponible).count();
        long enPanne = store.getVehicules().stream().filter(v -> v.getEtat() != Vehicule.EtatVehicule.BON).count();

        ProgressBar dispoBar = new ProgressBar(total > 0 ? (double) dispo / total : 0);
        dispoBar.setMaxWidth(Double.MAX_VALUE);
        VBox dispoCard = miniKpi("Disponibles", dispo + " / " + total);
        dispoCard.getChildren().add(dispoBar);

        HBox kpis = new HBox(12,
                miniKpi("Total du parc", String.valueOf(total)),
                dispoCard,
                miniKpi("En mission", String.valueOf(Math.max(0, total - dispo - enPanne))),
                miniKpi("À réviser / Panne", String.valueOf(enPanne))
        );
        kpis.getChildren().forEach(n -> HBox.setHgrow(n, Priority.ALWAYS));

        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        VBox.setVgrow(card, Priority.ALWAYS);

        Button addBtn = new Button("+ Nouveau véhicule");
        addBtn.getStyleClass().add("btn-primary");
        Button toggleBtn = new Button("Déclarer indisponible / disponible");
        toggleBtn.getStyleClass().add("btn-secondary");

        HBox bar = new HBox(10, new Label("Parc de véhicules"), new Region(), toggleBtn, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Vehicule> table = ModuleViews.styledTable();
        table.setItems(store.getVehicules());
        table.getColumns().addAll(
                ModuleViews.col("Immatriculation", Vehicule::getImmatriculation),
                ModuleViews.col("Véhicule", v -> v.getMarque() + " " + v.getModele()),
                ModuleViews.col("Type", v -> v.getTypeVehicule() != null ? v.getTypeVehicule().name() : "-"),
                ModuleViews.col("Capacité", v -> String.format("%.1f m³", v.getCapaciteChargement())),
                ModuleViews.col("Transporteur", v -> store.getTransporteurNameById(v.getIdTransporteur())),
                ModuleViews.statusCol("État", v -> v.getEtat() != null ? v.getEtat().name() : "-"),
                ModuleViews.statusCol("Disponibilité", v -> v.isDisponible() ? "DISPONIBLE" : "INDISPONIBLE")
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
            dlg.setTitle("Nouveau véhicule");
            dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            GridPane g = new GridPane();
            g.setHgap(10); g.setVgap(10); g.setPadding(new Insets(16));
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

        card.getChildren().addAll(bar, table, ModuleViews.rgCallout("RG05 : Un véhicule indisponible ne peut pas être affecté à une nouvelle prestation."));
        root.getChildren().addAll(kpis, card);
        return root;
    }

    // ==================== TRANSPORTEURS (Écran 08) ====================
    static Node buildTransporteursView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Button toggleBtn = new Button("Activer / Désactiver");
        toggleBtn.getStyleClass().add("btn-secondary");
        HBox bar = new HBox(10, new Label("Professionnels chargés du transport"), new Region(), toggleBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Transporteur> table = ModuleViews.styledTable();
        table.setItems(store.getTransporteurs());
        table.getColumns().addAll(
                ModuleViews.col("ID", t -> String.format("TRA-%03d", t.getId())),
                ModuleViews.col("Transporteur", t -> t.getNom() + " " + (t.getPrenom() != null ? t.getPrenom() : "")),
                ModuleViews.col("Téléphone", Transporteur::getTelephone),
                ModuleViews.col("Adresse", Transporteur::getAdresse),
                ModuleViews.col("Permis", Transporteur::getNumeroPermis),
                ModuleViews.statusCol("Disponibilité", t -> t.getDisponibilite() != null ? t.getDisponibilite().name() : "-"),
                ModuleViews.statusCol("Compte", t -> t.isActif() ? "ACTIF" : "INACTIF")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.setOnAction(e -> {
            Transporteur t = table.getSelectionModel().getSelectedItem();
            if (t != null) { t.setActif(!t.isActif()); table.refresh(); }
        });

        card.getChildren().addAll(bar, table);
        return card;
    }

    // ==================== MANUTENTIONNAIRES (Écran 12) ====================
    static Node buildManutentionnairesView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Button toggleBtn = new Button("Basculer disponibilité");
        toggleBtn.getStyleClass().add("btn-secondary");
        HBox bar = new HBox(10, new Label("Équipes de chargement, déchargement et installation"), new Region(), toggleBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Manutentionnaire> table = ModuleViews.styledTable();
        table.setItems(store.getManutentionnaires());
        table.getColumns().addAll(
                ModuleViews.col("ID", m -> String.format("MAN-%03d", m.getId())),
                ModuleViews.col("Manutentionnaire", m -> m.getNom() + " " + m.getPrenom()),
                ModuleViews.col("Compétences", Manutentionnaire::getCompetences),
                ModuleViews.col("Téléphone", Manutentionnaire::getTelephone),
                ModuleViews.col("Adresse", Manutentionnaire::getAdresse),
                ModuleViews.statusCol("Disponibilité", m -> m.isDisponible() ? "DISPONIBLE" : "INDISPONIBLE"),
                ModuleViews.statusCol("Statut", m -> m.getStatut() != null ? m.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        toggleBtn.setOnAction(e -> {
            Manutentionnaire m = table.getSelectionModel().getSelectedItem();
            if (m != null) { m.setDisponible(!m.isDisponible()); table.refresh(); }
        });

        card.getChildren().addAll(bar, table, ModuleViews.rgCallout("RG07 : Un manutentionnaire ne peut pas être affecté à deux prestations simultanées."));
        return card;
    }

    // ==================== RÉSERVATIONS (Écran 16) ====================
    static Node buildReservationsView() {
        MockDataStore store = MockDataStore.getInstance();
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Button confirmBtn = new Button("✓ Confirmer la réservation");
        confirmBtn.getStyleClass().add("btn-primary");
        HBox bar = new HBox(10, new Label("Liste des réservations planifiées"), new Region(), confirmBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(bar.getChildren().get(1), Priority.ALWAYS);

        TableView<Reservation> table = ModuleViews.styledTable();
        table.setItems(store.getReservations());
        table.getColumns().addAll(
                ModuleViews.col("Référence", Reservation::getReference),
                ModuleViews.col("Demande", r -> store.getDemandeRefById(r.getIdDemande())),
                ModuleViews.col("Début", r -> r.getDateHeureDebut() != null ? r.getDateHeureDebut().toString().replace("T", " ") : "-"),
                ModuleViews.col("Fin", r -> r.getDateHeureFin() != null ? r.getDateHeureFin().toString().replace("T", " ") : "-"),
                ModuleViews.statusCol("Statut", r -> r.getStatut() != null ? r.getStatut().name() : "-")
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        confirmBtn.setOnAction(e -> {
            Reservation r = table.getSelectionModel().getSelectedItem();
            if (r != null) { r.setStatut(Reservation.StatutReservation.CONFIRMEE); table.refresh(); }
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
                HBox header = new HBox(6, ModuleViews.statusPill(etat.name()), new Region(), new Label(String.valueOf(count)));
                header.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);
                colBox.getChildren().add(header);

                for (Prestation p : store.getPrestations()) {
                    if (p.getEtat() != etat) continue;
                    VBox card = new VBox(6);
                    card.getStyleClass().add("kanban-card");

                    Label title = new Label("PRE-" + String.format("%04d", p.getId()) + " • " + store.getClientNameById(p.getIdClient()));
                    title.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #111827;");
                    title.setWrapText(true);

                    Label veh = new Label("🚚 " + store.getVehiculeLabelById(p.getIdVehicule()));
                    veh.setStyle("-fx-font-size: 11px; -fx-text-fill: #134E46;");
                    veh.setWrapText(true);

                    Label obs = new Label(p.getObservations() != null ? p.getObservations() : "");
                    obs.setStyle("-fx-font-size: 11px; -fx-text-fill: #6B7280;");
                    obs.setWrapText(true);

                    card.getChildren().addAll(title, veh, obs);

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

    private static VBox miniKpi(String label, String value) {
        VBox box = new VBox(4);
        box.getStyleClass().add("kpi-card");
        Label l = new Label(label); l.getStyleClass().add("kpi-label");
        Label v = new Label(value); v.getStyleClass().add("kpi-value");
        box.getChildren().addAll(l, v);
        return box;
    }
}
