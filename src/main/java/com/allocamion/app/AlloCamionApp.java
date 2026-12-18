package com.allocamion.app;

import com.allocamion.controller.UiAnimations;
import com.allocamion.database.DatabaseConnection;
import com.allocamion.service.MockDataStore;
import com.allocamion.web.AlloCamionWebServer;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

/**
 * Point d'entrée JavaFX de l'application Desktop ALLÔCAMION (responsive).
 */
public class AlloCamionApp extends Application {

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        MockDataStore.getInstance(); // Initialise les données de démonstration
        AlloCamionWebServer.getInstance().start(); // Démarre le Portail Client Web & App Terrain PWA

        stage.setTitle("ALLÔCAMION - Gestion des services de déménagement");
        var iconUrl = AlloCamionApp.class.getResource("/images/icon_allocamion.jpg");
        if (iconUrl != null) {
            stage.getIcons().add(new Image(iconUrl.toExternalForm()));
        }
        stage.setResizable(true);
        stage.setMinWidth(700);
        stage.setMinHeight(520);

        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double initW = Math.min(1180, bounds.getWidth() * 0.88);
        double initH = Math.min(760, bounds.getHeight() * 0.88);
        stage.setWidth(initW);
        stage.setHeight(initH);

        showLoginView();
        stage.centerOnScreen();
        stage.setMaximized(true);
        stage.show();
    }

    public static void showLoginView() {
        loadRoot("/fxml/login.fxml");
    }

    public static void showMainView() {
        loadRoot("/fxml/main_layout.fxml");
    }

    private static void loadRoot(String fxmlPath) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    AlloCamionApp.class.getResource(fxmlPath),
                    "FXML introuvable : " + fxmlPath));
            Parent root = loader.load();
            if (primaryStage.getScene() == null) {
                Scene scene = new Scene(root);
                scene.getStylesheets().add(Objects.requireNonNull(
                        AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());
                primaryStage.setScene(scene);
            } else {
                primaryStage.getScene().setRoot(root);
                UiAnimations.fadeSlideIn(root, 6, 180);
            }
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors du chargement de la vue " + fxmlPath, e);
        }
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    @Override
    public void stop() {
        AlloCamionWebServer.getInstance().stop();
        MockDataStore.getInstance().shutdown();
        DatabaseConnection.closePool();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
