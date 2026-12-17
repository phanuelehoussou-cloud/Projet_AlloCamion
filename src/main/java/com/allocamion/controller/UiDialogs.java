package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Modales personnalisées ALLÔCAMION (remplacent les Alert JavaFX Modena par défaut).
 */
public final class UiDialogs {

    private UiDialogs() {
    }

    public static boolean confirm(String title, String message, String confirmLabel,
                                  String cancelLabel, String iconKey, boolean danger) {
        AtomicBoolean confirmed = new AtomicBoolean(false);
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }

        // Badge icône circulaire
        String iconColor = danger ? "#DC2626" : "#17524E";
        String badgeStyle = danger
                ? "-fx-background-color: #FEF2F2; -fx-background-radius: 999;"
                : "-fx-background-color: #EBF7F5; -fx-background-radius: 999;";
        StackPane iconBadge = new StackPane(UiIcons.coloredIcon(iconKey, iconColor));
        iconBadge.setMinSize(44, 44);
        iconBadge.setPrefSize(44, 44);
        iconBadge.setMaxSize(44, 44);
        iconBadge.setStyle(badgeStyle);

        Label titleLbl = new Label(title);
        titleLbl.getStyleClass().add("modal-title");
        titleLbl.setWrapText(true);

        Label msgLbl = new Label(message);
        msgLbl.getStyleClass().add("modal-message");
        msgLbl.setWrapText(true);

        VBox textBox = new VBox(6, titleLbl, msgLbl);
        HBox.setHgrow(textBox, Priority.ALWAYS);

        HBox headerRow = new HBox(14, iconBadge, textBox);
        headerRow.setAlignment(Pos.TOP_LEFT);

        Button cancelBtn = new Button(cancelLabel);
        cancelBtn.getStyleClass().add("btn-secondary");
        cancelBtn.setMinWidth(100);
        cancelBtn.setOnAction(e -> {
            confirmed.set(false);
            modal.close();
        });

        Button confirmBtn = new Button(confirmLabel);
        confirmBtn.getStyleClass().add(danger ? "btn-danger" : "btn-primary");
        confirmBtn.setMinWidth(120);
        confirmBtn.setDefaultButton(true);
        confirmBtn.setOnAction(e -> {
            confirmed.set(true);
            modal.close();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, spacer, cancelBtn, confirmBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setPadding(new Insets(6, 0, 0, 0));

        VBox card = new VBox(18, headerRow, actions);
        card.getStyleClass().add("modal-card");
        card.setPrefWidth(410);
        card.setMaxWidth(430);

        StackPane wrapper = new StackPane(card);
        wrapper.setPadding(new Insets(24));
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                confirmed.set(false);
                modal.close();
            }
        });

        modal.setScene(scene);
        centerOnOwner(modal, owner);
        playModalEntrance(card);
        modal.showAndWait();
        return confirmed.get();
    }

    public static void info(String title, String message) {
        showSimple(title, message, "check-circle", false);
    }

    public static void error(String title, String message) {
        showSimple(title, message, "reclamations", true);
    }

    /**
     * Applique la charte ALLÔCAMION (CSS, owner, boutons stylisés) à un Dialog de formulaire.
     */
    public static void styleFormDialog(Dialog<?> dialog) {
        Stage owner = AlloCamionApp.getPrimaryStage();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());
        pane.getStyleClass().add("form-dialog-pane");

        for (ButtonType bt : pane.getButtonTypes()) {
            javafx.scene.Node btnNode = pane.lookupButton(bt);
            if (btnNode instanceof Button b) {
                if (bt.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                    b.setText("Enregistrer");
                    b.getStyleClass().setAll("button", "btn-primary");
                } else if (bt.getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE) {
                    b.setText("Annuler");
                    b.getStyleClass().setAll("button", "btn-secondary");
                }
            }
        }
    }

    /**
     * Affiche une modale de formulaire personnalisée ALLÔCAMION (sans bordure Windows),
     * avec alignement automatique des champs, en-tête stylisé et validation sans perte de saisie.
     *
     * @param onSubmit retourne null si tout est valide et enregistré, sinon le message d'erreur.
     */
    public static void showForm(String title, Node formContent, Supplier<String> onSubmit) {
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }

        // Normalise automatiquement les GridPane de formulaires (labels + largeur uniforme des champs)
        if (formContent instanceof GridPane grid) {
            grid.setHgap(16);
            grid.setVgap(12);
            grid.setPadding(new Insets(4, 0, 4, 0));
            grid.getColumnConstraints().clear();
            ColumnConstraints labelCol = new ColumnConstraints();
            labelCol.setMinWidth(145);
            labelCol.setPrefWidth(155);
            ColumnConstraints fieldCol = new ColumnConstraints();
            fieldCol.setMinWidth(240);
            fieldCol.setPrefWidth(285);
            fieldCol.setHgrow(Priority.ALWAYS);
            fieldCol.setFillWidth(true);
            grid.getColumnConstraints().addAll(labelCol, fieldCol);

            for (Node child : grid.getChildren()) {
                Integer colIdx = GridPane.getColumnIndex(child);
                if (colIdx == null || colIdx == 0) {
                    if (child instanceof Label lbl && !lbl.getStyleClass().contains("form-label")) {
                        lbl.getStyleClass().add("form-label");
                    }
                } else if (child instanceof Control ctrl) {
                    ctrl.setMaxWidth(Double.MAX_VALUE);
                }
            }
        }

        // En-tête moderne avec badge icône, titre, sous-titre et bouton fermer
        StackPane iconBadge = new StackPane(UiIcons.coloredIcon("demandes", "#17524E"));
        iconBadge.setMinSize(40, 40);
        iconBadge.setPrefSize(40, 40);
        iconBadge.setMaxSize(40, 40);
        iconBadge.setStyle("-fx-background-color: #EBF7F5; -fx-background-radius: 12;");

        Label titleLbl = new Label(title);
        titleLbl.getStyleClass().add("modal-title");
        Label subLbl = new Label("Renseignez les informations ci-dessous (* champs obligatoires)");
        subLbl.getStyleClass().add("modal-subtitle");
        VBox titleBox = new VBox(2, titleLbl, subLbl);

        Button closeBtn = new Button("✕");
        closeBtn.getStyleClass().add("modal-close-btn");
        closeBtn.setOnAction(e -> modal.close());

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox header = new HBox(12, iconBadge, titleBox, headerSpacer, closeBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        // Permet de déplacer la modale par l'en-tête
        final double[] dragOffset = new double[2];
        header.setOnMousePressed(e -> {
            dragOffset[0] = e.getSceneX();
            dragOffset[1] = e.getSceneY();
        });
        header.setOnMouseDragged(e -> {
            modal.setX(e.getScreenX() - dragOffset[0]);
            modal.setY(e.getScreenY() - dragOffset[1]);
        });

        Label errorBanner = new Label();
        errorBanner.getStyleClass().add("alert-danger-box");
        errorBanner.setWrapText(true);
        errorBanner.setMaxWidth(Double.MAX_VALUE);
        errorBanner.setVisible(false);
        errorBanner.setManaged(false);

        Button cancelBtn = new Button("Annuler");
        cancelBtn.getStyleClass().add("btn-secondary");
        cancelBtn.setMinWidth(104);
        cancelBtn.setOnAction(e -> modal.close());

        Button saveBtn = new Button("Enregistrer");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setGraphic(UiIcons.whiteIcon("check-circle"));
        saveBtn.setGraphicTextGap(8);
        saveBtn.setMinWidth(134);
        saveBtn.setDefaultButton(true);

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);
        HBox footer = new HBox(10, footerSpacer, cancelBtn, saveBtn);
        footer.setAlignment(Pos.CENTER_RIGHT);

        VBox card = new VBox(16, header, new Separator(), formContent, errorBanner, new Separator(), footer);
        card.getStyleClass().add("modal-card");
        card.setMinWidth(480);

        saveBtn.setOnAction(e -> {
            String error = onSubmit.get();
            if (error != null && !error.isBlank()) {
                errorBanner.setText(error);
                errorBanner.setVisible(true);
                errorBanner.setManaged(true);
                modal.sizeToScene();
                UiAnimations.shake(card);
            } else {
                modal.close();
            }
        });

        StackPane wrapper = new StackPane(card);
        wrapper.setPadding(new Insets(26));
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                modal.close();
            }
        });

        modal.setScene(scene);
        centerOnOwner(modal, owner);
        playModalEntrance(card);
        modal.showAndWait();
    }

    /**
     * Confirmation de suppression standardisée (RG13).
     */
    public static boolean confirmDelete(String itemDescription) {
        return confirm(
                "Confirmer la suppression (RG13)",
                "Voulez-vous vraiment supprimer " + itemDescription + " ?\nCette action est irréversible.",
                "Supprimer",
                "Annuler",
                "reclamations",
                true
        );
    }

    private static void showSimple(String title, String message, String iconKey, boolean isError) {
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }

        String iconColor = isError ? "#DC2626" : "#17524E";
        String badgeStyle = isError
                ? "-fx-background-color: #FEF2F2; -fx-background-radius: 999;"
                : "-fx-background-color: #EBF7F5; -fx-background-radius: 999;";
        StackPane iconBadge = new StackPane(UiIcons.coloredIcon(iconKey, iconColor));
        iconBadge.setMinSize(44, 44);
        iconBadge.setPrefSize(44, 44);
        iconBadge.setMaxSize(44, 44);
        iconBadge.setStyle(badgeStyle);

        Label titleLbl = new Label(title);
        titleLbl.getStyleClass().add("modal-title");
        titleLbl.setWrapText(true);

        Label msgLbl = new Label(message);
        msgLbl.getStyleClass().add("modal-message");
        msgLbl.setWrapText(true);

        VBox textBox = new VBox(6, titleLbl, msgLbl);
        HBox.setHgrow(textBox, Priority.ALWAYS);

        HBox headerRow = new HBox(14, iconBadge, textBox);
        headerRow.setAlignment(Pos.TOP_LEFT);

        Button okBtn = new Button("Fermer");
        okBtn.getStyleClass().add(isError ? "btn-danger" : "btn-primary");
        okBtn.setMinWidth(104);
        okBtn.setDefaultButton(true);
        okBtn.setOnAction(e -> modal.close());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, spacer, okBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setPadding(new Insets(6, 0, 0, 0));

        VBox card = new VBox(18, headerRow, actions);
        card.getStyleClass().add("modal-card");
        card.setPrefWidth(420);
        card.setMaxWidth(460);

        StackPane wrapper = new StackPane(card);
        wrapper.setPadding(new Insets(24));
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE || e.getCode() == KeyCode.ENTER) {
                modal.close();
            }
        });

        modal.setScene(scene);
        centerOnOwner(modal, owner);
        playModalEntrance(card);
        modal.showAndWait();
    }

    private static void centerOnOwner(Stage modal, Stage owner) {
        if (owner == null) return;
        modal.setOnShown(e -> {
            modal.setX(owner.getX() + (owner.getWidth() - modal.getWidth()) / 2.0);
            modal.setY(owner.getY() + (owner.getHeight() - modal.getHeight()) / 2.0);
        });
    }

    private static void playModalEntrance(VBox card) {
        card.setOpacity(0);
        card.setScaleX(0.94);
        card.setScaleY(0.94);

        FadeTransition fade = new FadeTransition(Duration.millis(160), card);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);

        ScaleTransition scale = new ScaleTransition(Duration.millis(160), card);
        scale.setFromX(0.94);
        scale.setFromY(0.94);
        scale.setToX(1.0);
        scale.setToY(1.0);
        scale.setInterpolator(Interpolator.EASE_OUT);

        new ParallelTransition(fade, scale).play();
    }
}
