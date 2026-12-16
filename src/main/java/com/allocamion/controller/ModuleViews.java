package com.allocamion.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Function;

/**
 * Façade regroupant les vues des 13 modules fonctionnels d'ALLÔCAMION
 * ainsi que des utilitaires UI communs.
 */
public final class ModuleViews {

    private ModuleViews() {
    }

    public static Node buildClientsView() { return CommercialViews.buildClientsView(); }
    public static Node buildDemandesView() { return CommercialViews.buildDemandesView(); }
    public static Node buildDevisView() { return CommercialViews.buildDevisView(); }

    public static Node buildRessourcesView() { return LogisticsViews.buildRessourcesView(); }
    public static Node buildOperationsView() { return LogisticsViews.buildOperationsView(); }

    public static Node buildFinanceView() { return FinanceAdminViews.buildFinanceView(); }
    public static Node buildReclamationsView() { return FinanceAdminViews.buildReclamationsView(); }
    public static Node buildStatsView() { return FinanceAdminViews.buildStatsView(); }
    public static Node buildAdminView() { return FinanceAdminViews.buildAdminView(); }

    public static <T> TableColumn<T, String> col(String title, Function<T, String> extractor) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> {
            String value = extractor.apply(data.getValue());
            return new SimpleStringProperty(value != null ? value : "-");
        });
        return column;
    }

    public static <T> TableView<T> styledTable() {
        TableView<T> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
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
