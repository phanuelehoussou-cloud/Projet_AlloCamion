package com.allocamion.app;

import com.allocamion.service.MockDataStore;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

/**
 * Point d'entrée JavaFX de l'application Desktop ALLÔCAMION.
 */
public class AlloCamionApp extends Application {

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        MockDataStore.getInstance(); // Initialise les données de démonstration

        stage.setTitle("ALLÔCAMION — Gestion des services de déménagement");
        var iconUrl = AlloCamionApp.class.getResource("/images/logo_allocamion.jpg");
        if (iconUrl != null) {
            stage.getIcons().add(new Image(iconUrl.toExternalForm()));
        }
        stage.setMinWidth(1080);
        stage.setMinHeight(680);

        showLoginView();
        stage.show();
    }

    public static void showLoginView() {
        loadScene("/fxml/login.fxml", 1080, 680);
    }

    public static void showMainView() {
        loadScene("/fxml/main_layout.fxml", 1280, 780);
    }

    private static void loadScene(String fxmlPath, double width, double height) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    AlloCamionApp.class.getResource(fxmlPath),
                    "FXML introuvable : " + fxmlPath));
            Parent root = loader.load();
            Scene scene = new Scene(root, width, height);
            scene.getStylesheets().add(Objects.requireNonNull(
                    AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());
            primaryStage.setScene(scene);
            primaryStage.centerOnScreen();
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors du chargement de la vue " + fxmlPath, e);
        }
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
