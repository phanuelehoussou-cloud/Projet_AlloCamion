package com.allocamion.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Region;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Function;

/**
 * Façade regroupant toutes les vues Figma (Écrans 01–25) et les helpers UI.
 */
public final class ModuleViews {

    private static final DateTimeFormatter DATE_FR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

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

    public static Node buildAffectationsView() { return ExtendedModuleViews.buildAffectationsView(); }
    public static Node buildMaintenanceView() { return ExtendedModuleViews.buildMaintenanceView(); }
    public static Node buildSimulateurView() { return ExtendedModuleViews.buildSimulateurView(); }
    public static Node buildTarifsView() { return ExtendedModuleViews.buildTarifsView(); }
    public static Node buildDepensesView() { return ExtendedModuleViews.buildDepensesView(); }
    public static Node buildNotificationsPageView() { return ExtendedModuleViews.buildNotificationsPageView(); }
    public static Node buildAuditLogView() { return ExtendedModuleViews.buildAuditLogView(); }
    public static Node buildProfilView() { return ExtendedModuleViews.buildProfilView(); }

    public static <T> TableColumn<T, String> col(String title, Function<T, String> extractor) {
        TableColumn<T, String> column = new TableColumn<>(title.toUpperCase());
        column.setCellValueFactory(data -> {
            String value = extractor.apply(data.getValue());
            return new SimpleStringProperty(value != null ? value : "-");
        });
        return column;
    }

    public static <T> TableColumn<T, String> col(String title, Function<T, String> extractor,
                                                 double minWidth, double prefWidth, double maxWidth) {
        TableColumn<T, String> column = col(title, extractor);
        if (minWidth > 0) column.setMinWidth(minWidth);
        if (prefWidth > 0) column.setPrefWidth(prefWidth);
        if (maxWidth > 0) column.setMaxWidth(maxWidth);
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

    /**
     * Empêche la troncature (« ... ») sur les boutons, badges et contrôles de barre d'outils.
     */
    public static void keepFullWidth(Region... nodes) {
        for (Region r : nodes) {
            if (r != null) {
                r.setMinWidth(Region.USE_PREF_SIZE);
            }
        }
    }

    public static Label statusPill(String status) {
        String s = status != null ? status.toUpperCase() : "-";
        Label pill = new Label("• " + formatStatusLabel(s));
        pill.setMinWidth(Label.USE_PREF_SIZE);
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

    public static String formatStatusLabel(String raw) {
        if (raw == null || raw.isBlank()) return "-";
        switch (raw.toUpperCase(Locale.ROOT)) {
            case "NOUVELLE": return "Nouvelle";
            case "EN_ETUDE": return "En étude";
            case "DEVIS_ETABLI": return "Devis établi";
            case "DEVIS_ENVOYE": return "Devis envoyé";
            case "ACCEPTEE": return "Acceptée";
            case "ACCEPTE": return "Accepté";
            case "REFUSEE": return "Refusée";
            case "REFUSE": return "Refusé";
            case "ANNULEE": return "Annulée";
            case "EN_ATTENTE": return "En attente";
            case "CONFIRMEE": return "Confirmée";
            case "PLANIFIEE": return "Planifiée";
            case "EN_PREPARATION": return "En préparation";
            case "EN_COURS": return "En cours";
            case "TERMINEE": return "Terminée";
            case "DISPONIBLE": return "Disponible";
            case "INDISPONIBLE": return "Indisponible";
            case "BON": return "Bon état";
            case "A_REVISER": return "À réviser";
            case "EN_PANNE": return "En panne";
            case "PARTICULIER": return "Particulier";
            case "ENTREPRISE": return "Entreprise";
            case "ACTIF": return "Actif";
            case "INACTIF": return "Inactif";
            case "PAYE": return "Payé";
            case "PARTIEL": return "Partiel";
            case "NON_PAYE": return "Non payé";
            case "EMIS": return "Émis";
            case "OUVERTE": return "Ouverte";
            case "RESOLUE": return "Résolue";
            case "CAMION": return "Camion";
            case "FOURGON": return "Fourgon";
            case "POIDS_LOURD": return "Poids lourd";
            case "CAMIONNETTE": return "Camionnette";
            case "ESPECES": return "Espèces";
            case "VIREMENT": return "Virement";
            case "CHEQUE": return "Chèque";
            case "MOBILE_MONEY": return "Mobile Money";
            case "CARTE_BANCAIRE": return "Carte bancaire";
            case "ADMINISTRATEUR": return "Administrateur";
            case "AGENT_GESTION": return "Agent de gestion";
            case "RESPONSABLE_LOGISTIQUE": return "Resp. logistique";
            case "AGENT_FINANCIER": return "Agent financier";
            default: {
                String clean = raw.replace("_", " ").toLowerCase(Locale.ROOT);
                return Character.toUpperCase(clean.charAt(0)) + clean.substring(1);
            }
        }
    }

    public static String formatDate(LocalDate date) {
        return date != null ? DATE_FR.format(date) : "-";
    }

    public static String formatDateTime(LocalDateTime dt) {
        return dt != null ? DATETIME_FR.format(dt) : "-";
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
        UiDialogs.error(title, message);
    }

    public static void showInfo(String title, String message) {
        UiDialogs.info(title, message);
    }
}
