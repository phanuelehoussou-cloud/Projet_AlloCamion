package com.allocamion.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Function;

/**
 * Façade regroupant toutes les vues Figma (Écrans 01–25) et les helpers UI.
 */
public final class ModuleViews {

    private ModuleViews() {
    }

    public static Node buildClientsView() { return CommercialViews.buildClientsView(); }
    public static Node buildDemandesView() { return CommercialViews.buildDemandesView(); }
    public static Node buildDevisView() { return CommercialViews.buildDevisView(); }

    public static Node buildTransporteursView() { return LogisticsViews.buildTransporteursView(); }
    public static Node buildVehiculesView() { return LogisticsViews.buildVehiculesView(); }
    public static Node buildManutentionnairesView() { return LogisticsViews.buildManutentionnairesView(); }
    public static Node buildReservationsView() { return LogisticsViews.buildReservationsView(); }
    public static Node buildCalendrierView() { return LogisticsViews.buildCalendrierView(); }
    public static Node buildPrestationsKanbanView() { return LogisticsViews.buildPrestationsKanbanView(); }

    public static Node buildFinanceView() { return FinanceAdminViews.buildFinanceView(); }
    public static Node buildReclamationsView() { return FinanceAdminViews.buildReclamationsView(); }
    public static Node buildStatsView() { return FinanceAdminViews.buildStatsView(); }
    public static Node buildUsersView() { return FinanceAdminViews.buildUsersView(); }
    public static Node buildRolesView() { return FinanceAdminViews.buildRolesView(); }
    public static Node buildParametresView() { return FinanceAdminViews.buildParametresView(); }

    public static <T> TableColumn<T, String> col(String title, Function<T, String> extractor) {
        TableColumn<T, String> column = new TableColumn<>(title.toUpperCase());
        column.setCellValueFactory(data -> {
            String value = extractor.apply(data.getValue());
            return new SimpleStringProperty(value != null ? value : "-");
        });
        return column;
    }

    public static <T> TableColumn<T, String> statusCol(String title, Function<T, String> extractor) {
        TableColumn<T, String> column = col(title, extractor);
        column.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setText(null);
                    setGraphic(statusPill(item));
                }
            }
        });
        return column;
    }

    public static <T> TableView<T> styledTable() {
        TableView<T> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
    }

    public static Label statusPill(String status) {
        String s = status != null ? status.toUpperCase() : "-";
        Label pill = new Label("• " + s.replace("_", " "));
        if (s.contains("ACTIF") || s.contains("DISPONIBLE") || s.equals("BON")
                || s.contains("ACCEPTE") || s.equals("PAYE") || s.contains("CONFIRMEE")
                || s.contains("RESOLUE") || s.contains("TERMINEE")) {
            pill.getStyleClass().add("pill-success");
        } else if (s.contains("NOUVELLE") || s.contains("PLANIFIEE") || s.contains("PARTICULIER")) {
            pill.getStyleClass().add("pill-info");
        } else if (s.contains("ETUDE") || s.contains("ATTENTE") || s.contains("COURS")
                || s.contains("REVISER") || s.contains("PARTIEL") || s.contains("PREPARATION")
                || s.contains("EMIS") || s.contains("DEVIS")) {
            pill.getStyleClass().add("pill-warning");
        } else if (s.contains("INDISPONIBLE") || s.contains("PANNE") || s.contains("REFUSE")
                || s.contains("NON_PAYE") || s.contains("OUVERTE") || s.contains("ANNULE")) {
            pill.getStyleClass().add("pill-danger");
        } else {
            pill.getStyleClass().add("pill-neutral");
        }
        return pill;
    }

    public static Label rgCallout(String text) {
        Label lbl = new Label("⚠  " + text);
        lbl.getStyleClass().add("callout-rg");
        lbl.setWrapText(true);
        lbl.setMaxWidth(Double.MAX_VALUE);
        return lbl;
    }

    public static String formatMoney(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.FRANCE);
        return nf.format(Math.round(amount)) + " FCFA";
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
