package com.allocamion.controller;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.util.Duration;

import java.util.List;

/**
 * Utilitaires d'animations et micro-interactions JavaFX fluides pour ALLÔCAMION.
 */
public final class UiAnimations {

    private UiAnimations() {
    }

    /**
     * Transition d'entrée douce (fondu + léger glissement vertical).
     */
    public static void fadeSlideIn(Node node, double fromY, double durationMs) {
        if (node == null) return;
        node.setOpacity(0);
        node.setTranslateY(fromY);

        FadeTransition fade = new FadeTransition(Duration.millis(durationMs), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(durationMs), node);
        slide.setFromY(fromY);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        new ParallelTransition(fade, slide).play();
    }

    /**
     * Apparition en cascade (stagger) pour une liste de cartes ou lignes.
     */
    public static void staggerFadeSlideIn(List<? extends Node> nodes, double delayStepMs) {
        if (nodes == null || nodes.isEmpty()) return;
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            n.setOpacity(0);
            n.setTranslateY(10);

            FadeTransition fade = new FadeTransition(Duration.millis(220), n);
            fade.setFromValue(0);
            fade.setToValue(1);
            fade.setInterpolator(Interpolator.EASE_OUT);

            TranslateTransition slide = new TranslateTransition(Duration.millis(220), n);
            slide.setFromY(10);
            slide.setToY(0);
            slide.setInterpolator(Interpolator.EASE_OUT);

            ParallelTransition pt = new ParallelTransition(fade, slide);
            pt.setDelay(Duration.millis(i * delayStepMs));
            pt.play();
        }
    }

    /**
     * Micro-interaction de survol (élévation douce) + léger retour tactile au clic.
     */
    public static void addHoverLift(Node node) {
        if (node == null) return;
        node.setOnMouseEntered(e -> {
            TranslateTransition up = new TranslateTransition(Duration.millis(140), node);
            up.setToY(-3);
            up.setInterpolator(Interpolator.EASE_OUT);
            up.play();
        });
        node.setOnMouseExited(e -> {
            TranslateTransition down = new TranslateTransition(Duration.millis(140), node);
            down.setToY(0);
            down.setInterpolator(Interpolator.EASE_OUT);
            down.play();
        });
        node.setOnMousePressed(e -> {
            ScaleTransition press = new ScaleTransition(Duration.millis(80), node);
            press.setToX(0.985);
            press.setToY(0.985);
            press.play();
        });
        node.setOnMouseReleased(e -> {
            ScaleTransition release = new ScaleTransition(Duration.millis(100), node);
            release.setToX(1.0);
            release.setToY(1.0);
            release.play();
        });
    }

    /**
     * Secousse horizontale (ex. erreur d'authentification).
     */
    public static void shake(Node node) {
        if (node == null) return;
        Timeline tl = new Timeline(
                new KeyFrame(Duration.millis(0), new KeyValue(node.translateXProperty(), 0)),
                new KeyFrame(Duration.millis(55), new KeyValue(node.translateXProperty(), -8)),
                new KeyFrame(Duration.millis(110), new KeyValue(node.translateXProperty(), 8)),
                new KeyFrame(Duration.millis(165), new KeyValue(node.translateXProperty(), -6)),
                new KeyFrame(Duration.millis(220), new KeyValue(node.translateXProperty(), 6)),
                new KeyFrame(Duration.millis(275), new KeyValue(node.translateXProperty(), -3)),
                new KeyFrame(Duration.millis(320), new KeyValue(node.translateXProperty(), 0))
        );
        tl.play();
    }

    /**
     * Ouverture / fermeture animée de la barre latérale.
     */
    public static void animateSidebar(Region sidebar, boolean show, double targetWidth) {
        if (sidebar == null) return;
        if (show) {
            sidebar.setVisible(true);
            sidebar.setManaged(true);
            sidebar.setMinWidth(0);
            sidebar.setPrefWidth(0);
            sidebar.setMaxWidth(targetWidth);
            sidebar.setOpacity(0);

            Timeline tl = new Timeline(
                    new KeyFrame(Duration.millis(200),
                            new KeyValue(sidebar.prefWidthProperty(), targetWidth, Interpolator.EASE_OUT),
                            new KeyValue(sidebar.opacityProperty(), 1, Interpolator.EASE_OUT))
            );
            tl.setOnFinished(e -> {
                sidebar.setMinWidth(200);
                sidebar.setPrefWidth(targetWidth);
            });
            tl.play();
        } else {
            sidebar.setMinWidth(0);
            Timeline tl = new Timeline(
                    new KeyFrame(Duration.millis(180),
                            new KeyValue(sidebar.prefWidthProperty(), 0, Interpolator.EASE_IN),
                            new KeyValue(sidebar.opacityProperty(), 0, Interpolator.EASE_IN))
            );
            tl.setOnFinished(e -> {
                sidebar.setVisible(false);
                sidebar.setManaged(false);
            });
            tl.play();
        }
    }
}
