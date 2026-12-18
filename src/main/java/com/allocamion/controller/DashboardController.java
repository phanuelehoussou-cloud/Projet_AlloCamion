package com.allocamion.controller;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tableau de bord allégé, 100 % basé sur les données réelles du store,
 * avec un espace dédié pour chaque rôle (Admin, Gestion / Aya Kouassi, Logistique, Finances).
 */
public class DashboardController {

    @FXML private ScrollPane dashboardScroll;
    @FXML private Label welcomeTitle;
    @FXML private Label welcomeSubtitle;
    @FXML private Label roleSpaceBadge;
    @FXML private TilePane kpiRow;
    @FXML private TilePane bottomGrid;

    @FXML private Label listTitle;
    @FXML private VBox recentOpsList;
    @FXML private Label chartTitle;
    @FXML private BarChart<String, Number> realChart;
    @FXML private CategoryAxis chartXAxis;
    @FXML private NumberAxis chartYAxis;

    @FXML
    public void initialize() {
        MockDataStore store = MockDataStore.getInstance();
        Utilisateur u = SessionManager.getCurrentUser();
        String role = SessionManager.getRoleName();
        String fullName = u != null ? (u.getPrenom() + " " + u.getNom()).trim() : "";

        kpiRow.getChildren().clear();
        recentOpsList.getChildren().clear();

        if (SessionManager.ROLE_GESTION.equalsIgnoreCase(role)) {
            buildGestionDashboard(store, fullName);
        } else if (SessionManager.ROLE_LOGISTIQUE.equalsIgnoreCase(role)) {
            buildLogistiqueDashboard(store, fullName);
        } else if (SessionManager.ROLE_FINANCIER.equalsIgnoreCase(role)) {
            buildFinanceDashboard(store, fullName);
        } else {
            buildAdminDashboard(store, fullName);
        }

        // Responsive : 4 KPI sur 1 ligne, 2 panneaux en dessous
        dashboardScroll.viewportBoundsProperty().addListener((obs, oldB, newB) -> {
            double w = newB.getWidth();
            if (w <= 0) return;

            int cols1 = w >= 720 ? 4 : (w >= 460 ? 2 : 1);
            kpiRow.setPrefColumns(cols1);
            kpiRow.setPrefTileWidth(Math.max(160, (w - (cols1 - 1) * 12 - 6) / cols1));

            int bottomCols = w >= 740 ? 2 : 1;
            bottomGrid.setPrefColumns(bottomCols);
            bottomGrid.setPrefTileWidth(Math.max(290, (w - (bottomCols - 1) * 14 - 6) / bottomCols));
        });
    }

    // ==================== 1. ESPACE ADMINISTRATEUR (Allégé) ====================
    private void buildAdminDashboard(MockDataStore store, String fullName) {
        welcomeTitle.setText("Bonjour " + fullName);
        welcomeSubtitle.setText("Vue globale allégée de l'activité ALLÔCAMION en temps réel.");
        roleSpaceBadge.setText("ESPACE ADMINISTRATEUR");

        long vehDispo = store.getVehicules().stream().filter(Vehicule::isDisponible).count();
        double ca = store.getPaiements().stream().mapToDouble(Paiement::getMontantPaye).sum();

        addKpis(List.of(
                kpiCard("Clients", String.valueOf(store.getClients().size()),
                        store.getClients().size() + " inscrits", "clients", "#17524E", false, "clients"),
                kpiCard("Demandes", String.valueOf(store.getDemandes().size()),
                        store.getReservations().size() + " réservation(s)", "demandes", "#17524E", false, "demandes"),
                kpiCard("Véhicules dispo", vehDispo + " / " + store.getVehicules().size(),
                        "Flotte opérationnelle", "vehicules", "#17524E", false, "vehicules"),
                kpiCard("Chiffre d'affaires", ModuleViews.formatMoney(ca),
                        store.getPaiements().size() + " encaissement(s)", "paiements", "#FFFFFF", true, "paiements")
        ));

        listTitle.setText("Demandes récentes");
        populateDemandesRows(store);

        chartTitle.setText("Demandes par statut");
        Map<String, Number> data = new LinkedHashMap<>();
        for (DemandeDemenagement.StatutDemande st : DemandeDemenagement.StatutDemande.values()) {
            long c = store.getDemandes().stream().filter(d -> d.getStatut() == st).count();
            if (c > 0) data.put(ModuleViews.formatStatusLabel(st.name()), c);
        }
        populateRealChart(data, "dossiers", false);
    }

    // ==================== 2. ESPACE DÉDIÉ GESTION (Aya Kouassi) ====================
    private void buildGestionDashboard(MockDataStore store, String fullName) {
        welcomeTitle.setText("Espace Gestion - " + fullName);
        welcomeSubtitle.setText("Votre tableau de bord dédié : clients, demandes, devis et suivi des réclamations.");
        roleSpaceBadge.setText("ESPACE GESTION");

        long devisAcc = store.getDevisList().stream().filter(d -> d.getStatut() == Devis.StatutDevis.ACCEPTE).count();
        long recsOuvertes = store.getReclamations().stream()
                .filter(r -> r.getStatut() != Reclamation.StatutReclamation.RESOLUE
                        && r.getStatut() != Reclamation.StatutReclamation.REJETEE).count();

        addKpis(List.of(
                kpiCard("Clients", String.valueOf(store.getClients().size()),
                        "Portefeuille actif", "clients", "#17524E", false, "clients"),
                kpiCard("Demandes", String.valueOf(store.getDemandes().size()),
                        "Dossiers enregistrés", "demandes", "#17524E", false, "demandes"),
                kpiCard("Devis acceptés", devisAcc + " / " + store.getDevisList().size(),
                        "Validations clients", "devis", "#FFFFFF", true, "devis"),
                kpiCard("Réclamations", String.valueOf(recsOuvertes),
                        "À traiter", "reclamations", "#B45309", false, "reclamations")
        ));

        listTitle.setText("Mes dossiers récents");
        populateDemandesRows(store);

        chartTitle.setText("Répartition des demandes");
        Map<String, Number> data = new LinkedHashMap<>();
        for (DemandeDemenagement.StatutDemande st : DemandeDemenagement.StatutDemande.values()) {
            long c = store.getDemandes().stream().filter(d -> d.getStatut() == st).count();
            if (c > 0) data.put(ModuleViews.formatStatusLabel(st.name()), c);
        }
        populateRealChart(data, "demande(s)", false);
    }

    // ==================== 3. ESPACE DÉDIÉ LOGISTIQUE (Moussa Koné) ====================
    private void buildLogistiqueDashboard(MockDataStore store, String fullName) {
        welcomeTitle.setText("Espace Logistique - " + fullName);
        welcomeSubtitle.setText("Pilotage en direct de la flotte, des transporteurs, manutentionnaires et prestations.");
        roleSpaceBadge.setText("ESPACE LOGISTIQUE");

        long vehDispo = store.getVehicules().stream().filter(Vehicule::isDisponible).count();
        long transActifs = store.getTransporteurs().stream().filter(Transporteur::isActif).count();
        long manutActifs = store.getManutentionnaires().stream()
                .filter(m -> m.getStatut() == Manutentionnaire.StatutManutentionnaire.ACTIF).count();
        long enCours = store.getPrestations().stream()
                .filter(p -> p.getEtat() == Prestation.EtatPrestation.EN_COURS).count();

        addKpis(List.of(
                kpiCard("Véhicules dispo", vehDispo + " / " + store.getVehicules().size(),
                        "Prêts au départ", "vehicules", "#FFFFFF", true, "vehicules"),
                kpiCard("Transporteurs", transActifs + " / " + store.getTransporteurs().size(),
                        "Comptes actifs", "transporteurs", "#17524E", false, "transporteurs"),
                kpiCard("Manutentionnaires", manutActifs + " / " + store.getManutentionnaires().size(),
                        "Agents actifs", "manutentionnaires", "#17524E", false, "manutentionnaires"),
                kpiCard("En cours", String.valueOf(enCours),
                        "Équipes sur terrain", "prestations", "#B45309", false, "prestations")
        ));

        listTitle.setText("Interventions & Flotte");
        for (Prestation p : store.getPrestations()) {
            VBox row = new VBox(5);
            row.getStyleClass().add("recent-op-row");

            Label refPill = new Label("PRE-" + String.format("%04d", p.getId()));
            refPill.getStyleClass().add("pill-info");
            ModuleViews.keepFullWidth(refPill);
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label statusPill = ModuleViews.statusPill(p.getEtat() != null ? p.getEtat().name() : "-");
            HBox topLine = new HBox(8, refPill, sp, statusPill);
            topLine.setAlignment(Pos.CENTER_LEFT);

            Label cliLbl = new Label(store.getClientNameById(p.getIdClient()));
            cliLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #0F172A;");
            cliLbl.setWrapText(true);
            Label vehLbl = new Label(store.getVehiculeLabelById(p.getIdVehicule()));
            vehLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");
            vehLbl.setWrapText(true);

            row.getChildren().addAll(topLine, cliLbl, vehLbl);
            row.setOnMouseClicked(e -> MainLayoutController.goTo("prestations"));
            recentOpsList.getChildren().add(row);
        }

        chartTitle.setText("Prestations par état");
        Map<String, Number> data = new LinkedHashMap<>();
        for (Prestation.EtatPrestation etat : Prestation.EtatPrestation.values()) {
            long c = store.getPrestations().stream().filter(p -> p.getEtat() == etat).count();
            if (c > 0) data.put(ModuleViews.formatStatusLabel(etat.name()), c);
        }
        populateRealChart(data, "prestation(s)", false);
    }

    // ==================== 4. ESPACE DÉDIÉ FINANCES (Mariam Diallo) ====================
    private void buildFinanceDashboard(MockDataStore store, String fullName) {
        welcomeTitle.setText("Espace Finances - " + fullName);
        welcomeSubtitle.setText("Suivi en temps réel des encaissements, dépenses opérationnelles et solde net.");
        roleSpaceBadge.setText("ESPACE FINANCES");

        double recu = store.getPaiements().stream().mapToDouble(Paiement::getMontantPaye).sum();
        double dep = store.getDepenses().stream().mapToDouble(Depense::getMontant).sum();
        double solde = recu - dep;
        long partiels = store.getPaiements().stream().filter(p -> p.getStatut() != Paiement.StatutPaiement.PAYE).count();

        addKpis(List.of(
                kpiCard("Paiements reçus", ModuleViews.formatMoney(recu),
                        store.getPaiements().size() + " règlement(s)", "paiements", "#17524E", false, "paiements"),
                kpiCard("Dépenses totales", ModuleViews.formatMoney(dep),
                        store.getDepenses().size() + " charge(s)", "devis", "#B45309", false, "paiements"),
                kpiCard("Solde net", ModuleViews.formatMoney(solde),
                        "Marge nette", "stats", "#FFFFFF", true, "stats"),
                kpiCard("Partiels / Attente", String.valueOf(partiels),
                        "À solder", "reclamations", "#B45309", false, "paiements")
        ));

        listTitle.setText("Derniers encaissements");
        for (Paiement p : store.getPaiements()) {
            VBox row = new VBox(5);
            row.getStyleClass().add("recent-op-row");

            Label refPill = new Label(p.getReference());
            refPill.getStyleClass().add("pill-info");
            ModuleViews.keepFullWidth(refPill);
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label statusPill = ModuleViews.statusPill(p.getStatut() != null ? p.getStatut().name() : "-");
            HBox topLine = new HBox(8, refPill, sp, statusPill);
            topLine.setAlignment(Pos.CENTER_LEFT);

            Label cliLbl = new Label(store.getClientNameById(p.getIdClient()));
            cliLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #0F172A;");
            cliLbl.setWrapText(true);
            Label amtLbl = new Label(ModuleViews.formatMoney(p.getMontantPaye()) + " · "
                    + (p.getModePaiement() != null ? ModuleViews.formatStatusLabel(p.getModePaiement().name()) : "-"));
            amtLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #17524E; -fx-font-weight: bold;");
            amtLbl.setWrapText(true);

            row.getChildren().addAll(topLine, cliLbl, amtLbl);
            row.setOnMouseClicked(e -> MainLayoutController.goTo("paiements"));
            recentOpsList.getChildren().add(row);
        }

        chartTitle.setText("Encaissements par mode (FCFA)");
        Map<String, Number> data = new LinkedHashMap<>();
        store.getPaiements().forEach(p -> {
            String k = p.getModePaiement() != null ? ModuleViews.formatStatusLabel(p.getModePaiement().name()) : "Autre";
            data.merge(k, p.getMontantPaye(), (a, b) -> a.doubleValue() + b.doubleValue());
        });
        populateRealChart(data, "FCFA", true);
    }

    // ==================== HELPERS ====================
    private void addKpis(List<VBox> cards) {
        kpiRow.getChildren().setAll(cards);
        UiAnimations.staggerFadeSlideIn(cards, 40);
    }

    private VBox kpiCard(String label, String value, String hint, String iconKey,
                         String iconColor, boolean accent, String targetModule) {
        VBox card = new VBox(6);
        card.getStyleClass().addAll("kpi-card", "kpi-card-clickable");
        if (accent) card.getStyleClass().add("kpi-card-accent");

        StackPane badge = new StackPane(UiIcons.coloredIcon(iconKey, iconColor));
        badge.getStyleClass().add("kpi-icon-badge");
        if (accent) badge.getStyleClass().add("kpi-icon-badge-accent");
        else if ("#B45309".equals(iconColor)) badge.getStyleClass().add("kpi-icon-badge-amber");

        Label lbl = new Label(label);
        lbl.getStyleClass().add("kpi-label");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox top = new HBox(6, lbl, sp, badge);
        top.setAlignment(Pos.CENTER_LEFT);

        Label val = new Label(value);
        val.getStyleClass().add("kpi-value");
        if (value.length() > 10) val.setStyle("-fx-font-size: 20px;");
        UiAnimations.animateKpiText(val, value, 680);

        Label h = new Label(hint);
        h.getStyleClass().add("kpi-hint");

        card.getChildren().addAll(top, val, h);
        UiAnimations.addHoverLift(card);
        if (SessionManager.canAccessModule(targetModule)) {
            Tooltip.install(card, new Tooltip("Ouvrir " + label));
            card.setOnMouseClicked(e -> MainLayoutController.goTo(targetModule));
        }
        return card;
    }

    private void populateDemandesRows(MockDataStore store) {
        for (DemandeDemenagement d : store.getDemandes()) {
            VBox row = new VBox(5);
            row.getStyleClass().add("recent-op-row");

            Label refPill = new Label(d.getReference());
            refPill.getStyleClass().add("pill-info");
            ModuleViews.keepFullWidth(refPill);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Label statusPill = ModuleViews.statusPill(d.getStatut() != null ? d.getStatut().name() : "-");
            HBox topLine = new HBox(8, refPill, spacer, statusPill);
            topLine.setAlignment(Pos.CENTER_LEFT);

            Label clientLbl = new Label(store.getClientNameById(d.getIdClient()));
            clientLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #0F172A;");
            clientLbl.setWrapText(true);
            Label routeLbl = new Label(d.getAdresseDepart() + " → " + d.getAdresseArrivee());
            routeLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");
            routeLbl.setWrapText(true);

            row.getChildren().addAll(topLine, clientLbl, routeLbl);

            if (SessionManager.canAccessModule("demandes")) {
                Tooltip.install(row, new Tooltip("Voir la demande " + d.getReference()));
                row.setOnMouseClicked(e -> MainLayoutController.goTo("demandes"));
            }
            recentOpsList.getChildren().add(row);
        }
    }

    private void populateRealChart(Map<String, Number> dataMap, String unit, boolean isMoney) {
        realChart.setCategoryGap(48);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        String[] palette = {"#17524E", "#D2955A", "#2B9A8E", "#EAB308", "#64748B"};
        List<XYChart.Data<String, Number>> items = new ArrayList<>();

        int idx = 0;
        for (Map.Entry<String, Number> entry : dataMap.entrySet()) {
            String color = palette[idx++ % palette.length];
            XYChart.Data<String, Number> item = new XYChart.Data<>(entry.getKey(), entry.getValue());
            items.add(item);
            String tooltipTxt = entry.getKey() + " : " + (isMoney
                    ? ModuleViews.formatMoney(entry.getValue().doubleValue())
                    : entry.getValue().intValue() + " " + unit);

            item.nodeProperty().addListener((o, ov, nv) -> {
                if (nv != null) {
                    nv.setStyle("-fx-bar-fill: " + color + "; -fx-background-radius: 7 7 0 0; -fx-cursor: hand;");
                    Tooltip.install(nv, new Tooltip(tooltipTxt));
                    nv.setOnMouseEntered(ev -> nv.setOpacity(0.86));
                    nv.setOnMouseExited(ev -> nv.setOpacity(1.0));
                }
            });
            series.getData().add(item);
        }
        realChart.getData().setAll(series);
    }
}
