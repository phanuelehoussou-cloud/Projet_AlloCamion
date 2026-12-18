package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.*;
import javafx.stage.Modality;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;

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

    /**
     * Transition signature ALLÔCAMION : un camion de déménagement animé (roues tournantes,
     * suspension, traînées de vitesse et route pointillée) traverse l'écran pendant
     * l'apparition fluide de la nouvelle vue.
     */
    public static void playTruckTransition(StackPane container, Node nextView, String destinationLabel, boolean extended) {
        if (container == null || nextView == null) return;

        double driveMs = extended ? 720 : 480;

        // Prépare la vue cible en fondu doux
        nextView.setOpacity(0);
        nextView.setTranslateY(6);

        // Route pointillée + camion vectoriel
        double trackW = 460;
        double trackH = 88;
        Pane track = new Pane();
        track.setMinSize(trackW, trackH);
        track.setPrefSize(trackW, trackH);
        track.setMaxSize(trackW, trackH);
        track.setClip(new Rectangle(trackW, trackH));

        Line road = new Line(16, 72, trackW - 16, 72);
        road.setStroke(Color.web("#99C4BC"));
        road.setStrokeWidth(2.4);
        road.setStrokeLineCap(StrokeLineCap.ROUND);
        road.getStrokeDashArray().addAll(14.0, 10.0);

        // Camion vectoriel ALLÔCAMION
        Group wheelRear = buildSpinningWheel(22, 62, 9.5);
        Group wheelFront = buildSpinningWheel(98, 62, 9.5);

        Group truck = buildMovingTruckGraphic(wheelRear, wheelFront);
        truck.setLayoutY(6);
        truck.setTranslateX(-140);

        track.getChildren().addAll(road, truck);

        Label destPill = new Label(destinationLabel != null && !destinationLabel.isBlank()
                ? destinationLabel : "ALLÔCAMION");
        destPill.setStyle("-fx-background-color: #17524E; -fx-text-fill: #FDE9A0; -fx-font-weight: bold;"
                + "-fx-font-size: 11.5px; -fx-padding: 4 14 4 14; -fx-background-radius: 999;");

        VBox centerBox = new VBox(8, track, destPill);
        centerBox.setAlignment(Pos.CENTER);

        StackPane overlay = new StackPane(centerBox);
        overlay.setMouseTransparent(true);
        overlay.setStyle("-fx-background-color: rgba(244, 248, 247, 0.84);");

        container.getChildren().setAll(nextView, overlay);

        // 1. Roues qui tournent réellement
        RotateTransition spinRear = new RotateTransition(Duration.millis(220), wheelRear);
        spinRear.setByAngle(360);
        spinRear.setCycleCount(Animation.INDEFINITE);
        spinRear.setInterpolator(Interpolator.LINEAR);

        RotateTransition spinFront = new RotateTransition(Duration.millis(220), wheelFront);
        spinFront.setByAngle(360);
        spinFront.setCycleCount(Animation.INDEFINITE);
        spinFront.setInterpolator(Interpolator.LINEAR);

        // 2. Léger rebond de suspension sur la route
        TranslateTransition bounce = new TranslateTransition(Duration.millis(110), truck);
        bounce.setFromY(0);
        bounce.setToY(-2.0);
        bounce.setAutoReverse(true);
        bounce.setCycleCount(Animation.INDEFINITE);

        // 3. Trajet horizontal du camion de gauche à droite
        TranslateTransition drive = new TranslateTransition(Duration.millis(driveMs), truck);
        drive.setFromX(-140);
        drive.setToX(trackW + 30);
        drive.setInterpolator(Interpolator.SPLINE(0.22, 0.1, 0.25, 1.0));

        // 4. Apparition de la nouvelle vue + disparition douce du voile
        FadeTransition viewFade = new FadeTransition(Duration.millis(220), nextView);
        viewFade.setDelay(Duration.millis(driveMs * 0.45));
        viewFade.setFromValue(0);
        viewFade.setToValue(1);
        viewFade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition viewSlide = new TranslateTransition(Duration.millis(220), nextView);
        viewSlide.setDelay(Duration.millis(driveMs * 0.45));
        viewSlide.setFromY(6);
        viewSlide.setToY(0);
        viewSlide.setInterpolator(Interpolator.EASE_OUT);

        FadeTransition overlayOut = new FadeTransition(Duration.millis(190), overlay);
        overlayOut.setDelay(Duration.millis(driveMs * 0.72));
        overlayOut.setFromValue(1);
        overlayOut.setToValue(0);
        overlayOut.setInterpolator(Interpolator.EASE_IN);

        ParallelTransition master = new ParallelTransition(drive, viewFade, viewSlide, overlayOut);
        master.setOnFinished(e -> {
            spinRear.stop();
            spinFront.stop();
            bounce.stop();
            container.getChildren().remove(overlay);
            nextView.setOpacity(1);
            nextView.setTranslateY(0);
        });

        spinRear.play();
        spinFront.play();
        bounce.play();
        master.play();
    }

    /**
     * Écran de transition plein écran ALLÔCAMION parfaitement synchronisé (3 secondes) :
     * une seule courbe maîtresse (t : 0 -> 1) pilote en exacte synchronisation le trajet du camion,
     * la rotation physique des roues (sans glissement), le défilement de la route, la barre de
     * progression alignée sous le camion, le pourcentage en direct et le fondu sur la vue cible.
     */
    public static void playTruckSplash(String title, String subtitle, double durationMs, Runnable onAfterClose) {
        playTruckSplash(title, subtitle, durationMs, null, onAfterClose);
    }

    public static void playTruckSplash(String title, String subtitle, double durationMs,
                                       Runnable onSwapBehind, Runnable onAfterClose) {
        playTruckSplash(title, subtitle, durationMs, false, onSwapBehind, onAfterClose);
    }

    public static void playTruckSplash(String title, String subtitle, double durationMs,
                                       boolean reverse, Runnable onSwapBehind, Runnable onAfterClose) {
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }

        double trackW = 640;
        double trackH = 148;
        double startX = 24;
        double endX = trackW - 166;
        double travelDist = endX - startX;

        // Scène de route cinématique (ciel menthe doux + skyline en parallaxe + route + camion)
        Pane track = new Pane();
        track.setMinSize(trackW, trackH);
        track.setPrefSize(trackW, trackH);
        track.setMaxSize(trackW, trackH);
        Rectangle trackClip = new Rectangle(trackW, trackH);
        trackClip.setArcWidth(18);
        trackClip.setArcHeight(18);
        track.setClip(trackClip);
        track.setStyle("-fx-background-color: linear-gradient(to bottom, #EBF7F5 0%, #F7FBFA 72%, #E3F0ED 100%);"
                + "-fx-background-radius: 18; -fx-border-color: #CFE4DF; -fx-border-radius: 18; -fx-border-width: 1.2;");

        // Skyline urbaine subtile en parallaxe (défile doucement en sens inverse)
        Group skyline = new Group();
        double[][] buildings = {
                {20, 48, 34, 66}, {62, 32, 28, 82}, {98, 56, 42, 58}, {152, 26, 36, 88},
                {200, 50, 30, 64}, {244, 38, 44, 76}, {304, 54, 32, 60}, {348, 28, 38, 86},
                {400, 46, 36, 68}, {452, 34, 40, 80}, {508, 52, 34, 62}, {556, 30, 42, 84},
                {612, 48, 36, 66}, {664, 36, 38, 78}, {718, 54, 34, 60}
        };
        for (double[] b : buildings) {
            Rectangle bld = new Rectangle(b[0], b[1], b[2], b[3]);
            bld.setArcWidth(4);
            bld.setArcHeight(4);
            bld.setFill(Color.web("#17524E", 0.075));
            skyline.getChildren().add(bld);
        }

        // Sol / asphalte épuré + ligne pointillée animée
        Rectangle asphalt = new Rectangle(0, 112, trackW, 36);
        asphalt.setFill(Color.web("#17524E", 0.08));

        Line road = new Line(24, 128, trackW - 24, 128);
        road.setStroke(Color.web("#17524E", 0.38));
        road.setStrokeWidth(2.6);
        road.setStrokeLineCap(StrokeLineCap.ROUND);
        road.getStrokeDashArray().addAll(16.0, 12.0);

        // Jalons départ et arrivée (inversés en mode déconnexion)
        Circle startPin = new Circle(reverse ? trackW - 28 : 28, 128, 5.5, Color.web("#17524E"));
        Circle endPinOuter = new Circle(reverse ? 28 : trackW - 28, 128, 8.5, Color.web("#D2955A", 0.25));
        Circle endPin = new Circle(reverse ? 28 : trackW - 28, 128, 5.5, Color.web("#D2955A"));

        // Nuages de vitesse / échappement subtils derrière le camion
        Circle puff1 = new Circle(0, 0, 5.5, Color.web("#99C4BC", 0.45));
        Circle puff2 = new Circle(reverse ? 12 : -12, -4, 4.0, Color.web("#99C4BC", 0.30));
        Group exhaustPuffs = new Group(puff1, puff2);
        exhaustPuffs.setLayoutY(104);

        Group wheelRear = buildSpinningWheel(22, 62, 9.5);
        Group wheelFront = buildSpinningWheel(98, 62, 9.5);
        Group truck = buildMovingTruckGraphic(wheelRear, wheelFront);
        truck.setScaleX(reverse ? -1.16 : 1.16);
        truck.setScaleY(1.16);
        truck.setLayoutY(40);
        truck.setTranslateX(reverse ? endX : startX);

        track.getChildren().addAll(skyline, asphalt, road, startPin, endPinOuter, endPin, exhaustPuffs, truck);

        // Logo officiel ALLÔCAMION en en-tête de la carte
        StackPane logoWrap = new StackPane();
        logoWrap.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 14; -fx-border-color: #DCECE8;"
                + "-fx-border-radius: 14; -fx-padding: 8 18 8 18;");
        var logoUrl = UiAnimations.class.getResource("/images/logo_allocamion.jpg");
        if (logoUrl != null) {
            ImageView logoIv = new ImageView(new Image(logoUrl.toExternalForm()));
            logoIv.setFitHeight(42);
            logoIv.setPreserveRatio(true);
            logoIv.setSmooth(true);
            logoWrap.getChildren().add(logoIv);
        } else {
            Label fallbackLogo = new Label("ALLÔCAMION");
            fallbackLogo.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
            logoWrap.getChildren().add(fallbackLogo);
        }

        Label titleLbl = new Label(title != null ? title : "ALLÔCAMION");
        titleLbl.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Label subLbl = new Label(subtitle != null ? subtitle : "Veuillez patienter...");
        subLbl.setStyle("-fx-font-size: 13.5px; -fx-text-fill: #64748B;");
        VBox headText = new VBox(4, titleLbl, subLbl);
        headText.setAlignment(Pos.CENTER);

        // Barre de progression pro dégradée (#17524E -> #D2955A) + étape + pourcentage
        double barWidth = trackW;
        Pane barPane = new Pane();
        barPane.setMinSize(barWidth, 9);
        barPane.setPrefSize(barWidth, 9);
        barPane.setMaxSize(barWidth, 9);

        Rectangle barBg = new Rectangle(0, 0, barWidth, 9);
        barBg.setArcWidth(9); barBg.setArcHeight(9);
        barBg.setFill(Color.web("#E2F0EC"));

        Rectangle barFill = new Rectangle(0, 0, 0, 9);
        barFill.setArcWidth(9); barFill.setArcHeight(9);
        barFill.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#17524E")),
                new Stop(0.7, Color.web("#226C65")),
                new Stop(1.0, Color.web("#D2955A"))));
        barPane.getChildren().addAll(barBg, barFill);

        Label stepLbl = new Label("Initialisation...");
        stepLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #475569;");
        Label pctLbl = new Label("0 %");
        pctLbl.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #17524E;"
                + "-fx-background-color: #EBF7F5; -fx-padding: 3 12 3 12; -fx-background-radius: 999;");
        Region barSp = new Region();
        HBox.setHgrow(barSp, Priority.ALWAYS);
        HBox statusRow = new HBox(10, stepLbl, barSp, pctLbl);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        statusRow.setMaxWidth(barWidth);

        VBox progressBlock = new VBox(8, barPane, statusRow);
        progressBlock.setAlignment(Pos.CENTER);

        VBox card = new VBox(18, logoWrap, headText, track, progressBlock);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(724);
        card.setMaxHeight(420);
        card.setPadding(new Insets(30, 40, 28, 40));

        StackPane wrapper = new StackPane(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setStyle("-fx-background-color: linear-gradient(to bottom right, rgba(16, 59, 56, 0.92), rgba(23, 82, 78, 0.90), rgba(15, 47, 44, 0.95));");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        modal.setScene(scene);
        if (owner != null) {
            modal.setX(owner.getX());
            modal.setY(owner.getY());
            modal.setWidth(owner.getWidth());
            modal.setHeight(owner.getHeight());
        }

        // Courbe maîtresse unique (0.0 -> 1.0) synchronisant 100% des éléments
        javafx.beans.property.SimpleDoubleProperty masterProgress = new javafx.beans.property.SimpleDoubleProperty(0.0);
        double wheelRadiusPx = 9.5 * 1.16;
        masterProgress.addListener((obs, oldV, newV) -> {
            double t = newV.doubleValue();
            double dx = t * travelDist;

            // 1. Position exacte du camion + rebond de suspension sinusoïdal (sens normal ou inversé)
            double curX = reverse ? (endX - dx) : (startX + dx);
            truck.setTranslateX(curX);
            truck.setTranslateY(-Math.abs(Math.sin(dx * 0.085)) * 2.2);

            // 2. Nuages d'échappement synchronisés derrière le camion
            exhaustPuffs.setTranslateX(reverse ? (curX + 148) : (curX - 10));
            double pulse = 0.4 + 0.6 * Math.abs(Math.sin(dx * 0.09));
            exhaustPuffs.setOpacity(t < 0.96 ? pulse : (1.0 - t) * 10);

            // 3. Rotation physique exacte des deux roues (arc = r * theta, zéro glissement)
            double angleDeg = (dx / wheelRadiusPx) * (180.0 / Math.PI);
            wheelRear.setRotate(angleDeg);
            wheelFront.setRotate(angleDeg);

            // 4. Parallaxe douce de la skyline + défilement de la route dans le bon sens
            skyline.setTranslateX(reverse ? (-travelDist * 0.18 + dx * 0.18) : (-dx * 0.18));
            road.setStrokeDashOffset(reverse ? (-dx * 0.62) : (dx * 0.62));

            // 5. Barre de progression dégradée exactement calée sur le sens du camion
            double filledW = t * barWidth;
            barFill.setWidth(filledW);
            barFill.setX(reverse ? (barWidth - filledW) : 0);

            // 6. Étapes et pourcentage en temps réel
            int pct = (int) Math.round(t * 100.0);
            pctLbl.setText(pct + " %");
            if (reverse) {
                if (pct < 35) {
                    stepLbl.setText("Sauvegarde de votre session...");
                } else if (pct < 75) {
                    stepLbl.setText("Fermeture sécurisée des modules...");
                } else if (pct < 100) {
                    stepLbl.setText("Retour à l'écran de connexion...");
                } else {
                    stepLbl.setText("Déconnecté ✓");
                    stepLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #047857;");
                    endPin.setFill(Color.web("#047857"));
                    endPinOuter.setFill(Color.web("#047857", 0.25));
                }
            } else {
                if (pct < 35) {
                    stepLbl.setText("Initialisation...");
                } else if (pct < 75) {
                    stepLbl.setText("Synchronisation des modules ALLÔCAMION...");
                } else if (pct < 100) {
                    stepLbl.setText("Finalisation de l'interface...");
                } else {
                    stepLbl.setText("Prêt ! ✓");
                    stepLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #047857;");
                    endPin.setFill(Color.web("#047857"));
                    endPinOuter.setFill(Color.web("#047857", 0.25));
                }
            }
        });

        // Entrée douce de l'écran plein écran
        wrapper.setOpacity(0);
        card.setScaleX(0.95);
        card.setScaleY(0.95);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), wrapper);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        ScaleTransition scaleIn = new ScaleTransition(Duration.millis(180), card);
        scaleIn.setFromX(0.95); scaleIn.setToX(1.0);
        scaleIn.setFromY(0.95); scaleIn.setToY(1.0);

        Timeline masterTl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(masterProgress, 0.0)),
                new KeyFrame(Duration.millis(durationMs), new KeyValue(masterProgress, 1.0, Interpolator.SPLINE(0.32, 0.04, 0.25, 1.0)))
        );

        masterTl.setOnFinished(e -> {
            // Change la vue derrière le voile opaque si demandé (Connexion / Déconnexion)
            if (onSwapBehind != null) {
                onSwapBehind.run();
            }
            FadeTransition fadeOut = new FadeTransition(Duration.millis(240), wrapper);
            fadeOut.setFromValue(1);
            fadeOut.setToValue(0);
            fadeOut.setInterpolator(Interpolator.EASE_OUT);
            fadeOut.setOnFinished(ev -> {
                modal.close();
                if (onAfterClose != null) {
                    javafx.application.Platform.runLater(onAfterClose);
                }
            });
            fadeOut.play();
        });

        modal.show();
        new ParallelTransition(fadeIn, scaleIn).play();
        masterTl.play();
    }

    private static Group buildSpinningWheel(double cx, double cy, double r) {
        Circle tire = new Circle(0, 0, r, Color.web("#0F172A"));
        Circle rim = new Circle(0, 0, r * 0.52, Color.web("#E2E8F0"));
        Line spoke1 = new Line(-r * 0.42, 0, r * 0.42, 0);
        spoke1.setStroke(Color.web("#17524E"));
        spoke1.setStrokeWidth(1.6);
        Line spoke2 = new Line(0, -r * 0.42, 0, r * 0.42);
        spoke2.setStroke(Color.web("#17524E"));
        spoke2.setStrokeWidth(1.6);
        Circle hub = new Circle(0, 0, 2.0, Color.web("#D2955A"));

        Group g = new Group(tire, rim, spoke1, spoke2, hub);
        g.setLayoutX(cx);
        g.setLayoutY(cy);
        return g;
    }

    private static Group buildMovingTruckGraphic(Group wheelRear, Group wheelFront) {
        // Traits de vitesse derrière le camion
        Line s1 = new Line(-32, 22, -6, 22);
        s1.setStroke(Color.web("#D2955A", 0.85));
        s1.setStrokeWidth(2.6);
        s1.setStrokeLineCap(StrokeLineCap.ROUND);

        Line s2 = new Line(-44, 34, -8, 34);
        s2.setStroke(Color.web("#17524E", 0.55));
        s2.setStrokeWidth(2.2);
        s2.setStrokeLineCap(StrokeLineCap.ROUND);

        Line s3 = new Line(-26, 46, -6, 46);
        s3.setStroke(Color.web("#D2955A", 0.65));
        s3.setStrokeWidth(2.0);
        s3.setStrokeLineCap(StrokeLineCap.ROUND);

        // Ombre portée sous le camion
        Ellipse groundShadow = new Ellipse(62, 70, 56, 4.5);
        groundShadow.setFill(Color.web("#17524E", 0.18));

        // Caisse / remorque vert pétrole ALLÔCAMION
        Rectangle cargo = new Rectangle(4, 10, 76, 48);
        cargo.setArcWidth(10);
        cargo.setArcHeight(10);
        cargo.setFill(Color.web("#17524E"));

        // Bande dorée signature sur la caisse
        Rectangle goldStripe = new Rectangle(4, 42, 76, 7);
        goldStripe.setFill(Color.web("#D2955A"));

        // Petit motif cartons stylisé sur la caisse
        Rectangle box1 = new Rectangle(16, 22, 14, 14);
        box1.setArcWidth(3); box1.setArcHeight(3);
        box1.setFill(Color.web("#FDE9A0", 0.92));
        Rectangle box2 = new Rectangle(33, 25, 11, 11);
        box2.setArcWidth(3); box2.setArcHeight(3);
        box2.setFill(Color.web("#E0F2EE", 0.85));

        // Châssis bas
        Rectangle chassis = new Rectangle(6, 55, 108, 6);
        chassis.setArcWidth(4); chassis.setArcHeight(4);
        chassis.setFill(Color.web("#0F3B38"));

        // Cabine dorée à l'avant
        Polygon cab = new Polygon(
                82, 22,
                104, 22,
                114, 36,
                116, 56,
                82, 56
        );
        cab.setFill(Color.web("#D2955A"));

        // Pare-brise menthe clair
        Polygon windshield = new Polygon(
                86, 26,
                102, 26,
                110, 37,
                86, 37
        );
        windshield.setFill(Color.web("#E6F7F4"));

        // Phare avant + faisceau doux
        Circle headlight = new Circle(114, 47, 2.8, Color.web("#FEF08A"));
        Polygon beam = new Polygon(
                116, 44,
                138, 39,
                138, 55,
                116, 50
        );
        beam.setFill(Color.web("#FDE9A0", 0.35));

        Group truck = new Group(s1, s2, s3, groundShadow, beam, cargo, goldStripe, box1, box2,
                chassis, cab, windshield, headlight, wheelRear, wheelFront);
        truck.setEffect(new DropShadow(10, 0, 4, Color.web("#17524E", 0.22)));
        return truck;
    }

    /**
     * Transition plein écran synchronisée (5 secondes) : 3 cartons de déménagement jonglent
     * en cascade harmonique au-dessus de leurs ombres puis s'empilent proprement à 100 %.
     * Utilisée lors de la programmation (Réservation, Prestation, Affectation).
     */
    public static void playJugglingBoxesSplash(String title, String subtitle, double durationMs, Runnable onAfterClose) {
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }

        double stageW = 640;
        double stageH = 172;
        Pane stagePane = new Pane();
        stagePane.setMinSize(stageW, stageH);
        stagePane.setPrefSize(stageW, stageH);
        stagePane.setMaxSize(stageW, stageH);
        Rectangle clip = new Rectangle(stageW, stageH);
        clip.setArcWidth(18); clip.setArcHeight(18);
        stagePane.setClip(clip);
        stagePane.setStyle("-fx-background-color: linear-gradient(to bottom, #EBF7F5 0%, #FAFDFC 74%, #E3F0ED 100%);"
                + "-fx-background-radius: 18; -fx-border-color: #CFE4DF; -fx-border-radius: 18; -fx-border-width: 1.2;");

        // Trajectoire pointillée subtile en arc de jonglage
        Arc arcGuide = new Arc(stageW / 2.0, 134, 155, 92, 0, 180);
        arcGuide.setType(ArcType.OPEN);
        arcGuide.setFill(Color.TRANSPARENT);
        arcGuide.setStroke(Color.web("#17524E", 0.14));
        arcGuide.setStrokeWidth(2.0);
        arcGuide.getStrokeDashArray().addAll(8.0, 8.0);

        // Sol épuré
        Line groundLine = new Line(60, 146, stageW - 60, 146);
        groundLine.setStroke(Color.web("#99C4BC", 0.55));
        groundLine.setStrokeWidth(2.2);

        // 3 cartons stylisés + leurs ombres au sol
        Group box1 = buildCartonBox(46, "#D2955A", "#FDE9A0", "#A86D36");
        Group box2 = buildCartonBox(46, "#17524E", "#D2955A", "#0F3B38");
        Group box3 = buildCartonBox(46, "#E3B278", "#17524E", "#B68247");
        Group[] boxes = {box1, box2, box3};

        Ellipse sh1 = new Ellipse(0, 146, 22, 4.5); sh1.setFill(Color.web("#17524E", 0.18));
        Ellipse sh2 = new Ellipse(0, 146, 22, 4.5); sh2.setFill(Color.web("#17524E", 0.18));
        Ellipse sh3 = new Ellipse(0, 146, 22, 4.5); sh3.setFill(Color.web("#17524E", 0.18));
        Ellipse[] shadows = {sh1, sh2, sh3};

        stagePane.getChildren().addAll(arcGuide, groundLine, sh1, sh2, sh3, box1, box2, box3);

        // Logo officiel ALLÔCAMION
        StackPane logoWrap = new StackPane();
        logoWrap.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 14; -fx-border-color: #DCECE8;"
                + "-fx-border-radius: 14; -fx-padding: 8 18 8 18;");
        var logoUrl = UiAnimations.class.getResource("/images/logo_allocamion.jpg");
        if (logoUrl != null) {
            ImageView logoIv = new ImageView(new Image(logoUrl.toExternalForm()));
            logoIv.setFitHeight(42);
            logoIv.setPreserveRatio(true);
            logoIv.setSmooth(true);
            logoWrap.getChildren().add(logoIv);
        }

        Label titleLbl = new Label(title != null ? title : "Programmation en cours...");
        titleLbl.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Label subLbl = new Label(subtitle != null ? subtitle : "Organisation de votre déménagement ALLÔCAMION...");
        subLbl.setStyle("-fx-font-size: 13.5px; -fx-text-fill: #64748B;");
        VBox headText = new VBox(4, titleLbl, subLbl);
        headText.setAlignment(Pos.CENTER);

        double barWidth = stageW;
        Pane barPane = new Pane();
        barPane.setMinSize(barWidth, 9);
        barPane.setPrefSize(barWidth, 9);
        barPane.setMaxSize(barWidth, 9);

        Rectangle barBg = new Rectangle(0, 0, barWidth, 9);
        barBg.setArcWidth(9); barBg.setArcHeight(9);
        barBg.setFill(Color.web("#E2F0EC"));

        Rectangle barFill = new Rectangle(0, 0, 0, 9);
        barFill.setArcWidth(9); barFill.setArcHeight(9);
        barFill.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.web("#17524E")),
                new Stop(0.65, Color.web("#226C65")),
                new Stop(1.0, Color.web("#D2955A"))));
        barPane.getChildren().addAll(barBg, barFill);

        Label stepLbl = new Label("Vérification des créneaux...");
        stepLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #475569;");
        Label pctLbl = new Label("0 %");
        pctLbl.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #17524E;"
                + "-fx-background-color: #EBF7F5; -fx-padding: 3 12 3 12; -fx-background-radius: 999;");
        Region barSp = new Region();
        HBox.setHgrow(barSp, Priority.ALWAYS);
        HBox statusRow = new HBox(10, stepLbl, barSp, pctLbl);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        statusRow.setMaxWidth(barWidth);

        VBox card = new VBox(16, logoWrap, headText, stagePane, new VBox(8, barPane, statusRow));
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(724);
        card.setMaxHeight(450);
        card.setPadding(new Insets(30, 40, 28, 40));

        StackPane wrapper = new StackPane(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setStyle("-fx-background-color: linear-gradient(to bottom right, rgba(16, 59, 56, 0.92), rgba(23, 82, 78, 0.90), rgba(15, 47, 44, 0.95));");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        modal.setScene(scene);
        if (owner != null) {
            modal.setX(owner.getX());
            modal.setY(owner.getY());
            modal.setWidth(owner.getWidth());
            modal.setHeight(owner.getHeight());
        }

        // Positions finales empilées en pyramide propre au centre
        double centerX = stageW / 2.0;
        double[][] stackTargets = {
                {centerX - 27, 118},
                {centerX + 27, 118},
                {centerX, 72}
        };

        javafx.beans.property.SimpleDoubleProperty master = new javafx.beans.property.SimpleDoubleProperty(0.0);
        master.addListener((obs, oldV, newV) -> {
            double t = newV.doubleValue();
            double cycles = 3.2; // Nombre de boucles de jonglage sur 5 secondes
            double settle = t > 0.84 ? (t - 0.84) / 0.16 : 0.0; // Empilement doux sur les derniers 16 %
            double easeSettle = settle * settle * (3 - 2 * settle);

            for (int i = 0; i < 3; i++) {
                double phase = (t * cycles * 2.0 * Math.PI) + (i * (2.0 * Math.PI / 3.0));
                double jX = centerX + Math.sin(phase) * 145.0;
                double arcHeight = Math.abs(Math.cos(phase * 0.5)) * 82.0;
                double jY = 120.0 - arcHeight;
                double jRot = Math.sin(phase) * 28.0 + (t * 360.0 * (i % 2 == 0 ? 1 : -1));

                double x = jX * (1.0 - easeSettle) + stackTargets[i][0] * easeSettle;
                double y = jY * (1.0 - easeSettle) + stackTargets[i][1] * easeSettle;
                double rot = jRot * (1.0 - easeSettle);

                boxes[i].setLayoutX(x);
                boxes[i].setLayoutY(y);
                boxes[i].setRotate(rot);

                shadows[i].setCenterX(x);
                double heightFactor = Math.max(0.35, 1.0 - ((120.0 - y) / 130.0));
                shadows[i].setRadiusX(22.0 * heightFactor);
                shadows[i].setOpacity(0.24 * heightFactor);
            }

            barFill.setWidth(t * barWidth);
            int pct = (int) Math.round(t * 100.0);
            pctLbl.setText(pct + " %");
            if (pct < 35) {
                stepLbl.setText("Vérification des créneaux disponibles...");
            } else if (pct < 70) {
                stepLbl.setText("Préparation des cartons & équipes terrain...");
            } else if (pct < 100) {
                stepLbl.setText("Validation finale de la programmation...");
            } else {
                stepLbl.setText("Programmation confirmée ! ✓");
                stepLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #047857;");
            }
        });

        wrapper.setOpacity(0);
        card.setScaleX(0.95); card.setScaleY(0.95);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(180), wrapper);
        fadeIn.setFromValue(0); fadeIn.setToValue(1);
        ScaleTransition scaleIn = new ScaleTransition(Duration.millis(180), card);
        scaleIn.setFromX(0.95); scaleIn.setToX(1.0);
        scaleIn.setFromY(0.95); scaleIn.setToY(1.0);

        Timeline masterTl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(master, 0.0)),
                new KeyFrame(Duration.millis(durationMs), new KeyValue(master, 1.0, Interpolator.LINEAR))
        );
        masterTl.setOnFinished(e -> {
            FadeTransition fadeOut = new FadeTransition(Duration.millis(240), wrapper);
            fadeOut.setFromValue(1); fadeOut.setToValue(0);
            fadeOut.setOnFinished(ev -> {
                modal.close();
                if (onAfterClose != null) {
                    javafx.application.Platform.runLater(onAfterClose);
                }
            });
            fadeOut.play();
        });

        modal.show();
        new ParallelTransition(fadeIn, scaleIn).play();
        masterTl.play();
    }

    private static Group buildCartonBox(double size, String bodyHex, String tapeHex, String flapHex) {
        double half = size / 2.0;
        Rectangle body = new Rectangle(-half, -half, size, size);
        body.setArcWidth(8); body.setArcHeight(8);
        body.setFill(Color.web(bodyHex));
        body.setStroke(Color.web(flapHex));
        body.setStrokeWidth(1.5);

        // Ruban adhésif central vertical + bande haute
        Rectangle tapeV = new Rectangle(-5, -half, 10, size * 0.48);
        tapeV.setFill(Color.web(tapeHex, 0.92));

        Line flapLine = new Line(-half + 3, -half + 10, half - 3, -half + 10);
        flapLine.setStroke(Color.web(flapHex, 0.65));
        flapLine.setStrokeWidth(1.4);

        // Petit symbole colis/flèche vers le haut
        Line mark1 = new Line(-half + 7, half - 9, -half + 15, half - 9);
        mark1.setStroke(Color.web("#FFFFFF", 0.72));
        mark1.setStrokeWidth(1.8);
        Line mark2 = new Line(-half + 7, half - 5, -half + 12, half - 5);
        mark2.setStroke(Color.web("#FFFFFF", 0.55));
        mark2.setStrokeWidth(1.4);

        Group g = new Group(body, tapeV, flapLine, mark1, mark2);
        g.setEffect(new DropShadow(8, 0, 3, Color.web("#0F172A", 0.20)));
        return g;
    }

    /**
     * Animation d'erreur de connexion ALLÔCAMION : le camion freine brusquement devant
     * une barrière de sécurité rouge / panneau STOP avec fumée de freinage et secousse.
     */
    public static void playLoginDeniedBrake(String message, Runnable onFinished) {
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }

        double trackW = 500;
        double trackH = 128;
        Pane track = new Pane();
        track.setMinSize(trackW, trackH);
        track.setPrefSize(trackW, trackH);
        track.setMaxSize(trackW, trackH);
        Rectangle clip = new Rectangle(trackW, trackH);
        clip.setArcWidth(16); clip.setArcHeight(16);
        track.setClip(clip);
        track.setStyle("-fx-background-color: linear-gradient(to bottom, #FEF2F2 0%, #FFF8F8 72%, #FEE2E2 100%);"
                + "-fx-background-radius: 16; -fx-border-color: #FECACA; -fx-border-radius: 16; -fx-border-width: 1.4;");

        Line road = new Line(20, 108, trackW - 20, 108);
        road.setStroke(Color.web("#DC2626", 0.35));
        road.setStrokeWidth(2.6);
        road.getStrokeDashArray().addAll(14.0, 10.0);

        // Barrière rouge / panneau STOP à droite
        Rectangle post = new Rectangle(trackW - 96, 54, 10, 54);
        post.setArcWidth(4); post.setArcHeight(4);
        post.setFill(Color.web("#475569"));

        Rectangle barrierArm = new Rectangle(trackW - 144, 62, 54, 9);
        barrierArm.setArcWidth(5); barrierArm.setArcHeight(5);
        barrierArm.setFill(Color.web("#DC2626"));

        Circle stopSign = new Circle(trackW - 91, 42, 18, Color.web("#DC2626"));
        stopSign.setStroke(Color.WHITE);
        stopSign.setStrokeWidth(2.5);
        Label stopTxt = new Label("STOP");
        stopTxt.setStyle("-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 9.5px;");
        stopTxt.setLayoutX(trackW - 104);
        stopTxt.setLayoutY(35);

        // Fumée de freinage sous les pneus
        Circle smoke1 = new Circle(0, 104, 7, Color.web("#94A3B8", 0.55));
        Circle smoke2 = new Circle(-14, 100, 5.5, Color.web("#94A3B8", 0.40));
        Group brakeSmoke = new Group(smoke1, smoke2);
        brakeSmoke.setOpacity(0);

        Group wheelRear = buildSpinningWheel(22, 62, 9.5);
        Group wheelFront = buildSpinningWheel(98, 62, 9.5);
        Group truck = buildMovingTruckGraphic(wheelRear, wheelFront);
        truck.setScaleX(1.08);
        truck.setScaleY(1.08);
        truck.setLayoutY(26);
        truck.setTranslateX(-120);

        track.getChildren().addAll(road, post, barrierArm, stopSign, stopTxt, brakeSmoke, truck);

        Label titleLbl = new Label("Accès refusé - Freinage d'urgence !");
        titleLbl.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: #B91C1C;");
        Label msgLbl = new Label(message != null ? message : "Identifiant ou mot de passe incorrect.");
        msgLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #475569;");
        msgLbl.setWrapText(true);

        VBox card = new VBox(14, titleLbl, msgLbl, track);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(580);
        card.setMaxHeight(295);
        card.setPadding(new Insets(26, 32, 24, 32));
        card.setStyle("-fx-border-color: #FCA5A5; -fx-border-width: 1.8;");

        StackPane wrapper = new StackPane(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setStyle("-fx-background-color: rgba(15, 23, 42, 0.58);");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        modal.setScene(scene);
        if (owner != null) {
            modal.setX(owner.getX());
            modal.setY(owner.getY());
            modal.setWidth(owner.getWidth());
            modal.setHeight(owner.getHeight());
        }

        double stopX = trackW - 266;
        javafx.beans.property.SimpleDoubleProperty prog = new javafx.beans.property.SimpleDoubleProperty(0.0);
        prog.addListener((obs, oldV, newV) -> {
            double t = newV.doubleValue();
            if (t <= 0.52) {
                // Phase 1 : approche rapide jusqu'à la barrière
                double p = t / 0.52;
                double ease = 1.0 - Math.pow(1.0 - p, 2.2);
                double x = -110 + ease * (stopX + 110);
                truck.setTranslateX(x);
                double ang = ((x + 110) / 10.2) * (180.0 / Math.PI);
                wheelRear.setRotate(ang);
                wheelFront.setRotate(ang);
                road.setStrokeDashOffset((x + 110) * 0.5);
                if (p > 0.72) {
                    // Plongée vers l'avant au freinage + fumée de pneus
                    double b = (p - 0.72) / 0.28;
                    truck.setRotate(b * 6.5);
                    brakeSmoke.setTranslateX(x + 20);
                    brakeSmoke.setOpacity(b * 0.85);
                }
            } else {
                // Phase 2 : retour suspension + clignotement panneau STOP
                double p2 = (t - 0.52) / 0.48;
                truck.setRotate(Math.max(0, 6.5 * (1.0 - p2 * 2.5)));
                brakeSmoke.setOpacity(Math.max(0, 0.85 * (1.0 - p2 * 1.4)));
                stopSign.setOpacity(0.55 + 0.45 * Math.abs(Math.cos(p2 * Math.PI * 3.0)));
            }
        });

        Timeline tl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(prog, 0.0)),
                new KeyFrame(Duration.millis(1750), new KeyValue(prog, 1.0, Interpolator.LINEAR))
        );
        tl.setOnFinished(e -> {
            FadeTransition out = new FadeTransition(Duration.millis(200), wrapper);
            out.setFromValue(1); out.setToValue(0);
            out.setOnFinished(ev -> {
                modal.close();
                if (onFinished != null) javafx.application.Platform.runLater(onFinished);
            });
            out.play();
        });

        modal.show();
        shake(card);
        tl.play();
    }

    /**
     * 1. Compteur KPI animé (0 -> valeur réelle) avec formatage français.
     * Prend automatiquement en charge les nombres simples ("4"), montants ("590 000 FCFA") et ratios ("2 / 4").
     */
    public static void animateKpiText(Label label, String finalText, double durationMs) {
        if (label == null || finalText == null || finalText.isBlank()) return;
        String trimmed = finalText.trim();
        // Extrait le premier nombre (ex. "590 000" de "590 000 FCFA" ou "2" de "2 / 4")
        int splitIdx = 0;
        StringBuilder numBuf = new StringBuilder();
        boolean sawDigit = false;
        while (splitIdx < trimmed.length()) {
            char ch = trimmed.charAt(splitIdx);
            if (Character.isDigit(ch)) {
                numBuf.append(ch);
                sawDigit = true;
                splitIdx++;
            } else if ((ch == ' ' || ch == '\u00A0' || ch == '\u202F') && sawDigit) {
                // Regarde si le caractère suivant est aussi un chiffre (séparateur de milliers)
                if (splitIdx + 1 < trimmed.length() && Character.isDigit(trimmed.charAt(splitIdx + 1))) {
                    splitIdx++;
                } else {
                    break;
                }
            } else {
                break;
            }
        }
        if (!sawDigit || numBuf.isEmpty()) {
            label.setText(finalText);
            return;
        }
        long target;
        try {
            target = Long.parseLong(numBuf.toString());
        } catch (NumberFormatException e) {
            label.setText(finalText);
            return;
        }
        String suffix = trimmed.substring(splitIdx);
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.FRANCE);
        if (target <= 0) {
            label.setText(finalText);
            return;
        }

        javafx.beans.property.SimpleDoubleProperty val = new javafx.beans.property.SimpleDoubleProperty(0);
        val.addListener((obs, ov, nv) -> {
            long cur = Math.round(nv.doubleValue());
            label.setText(nf.format(cur) + suffix);
        });
        Timeline tl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(val, 0)),
                new KeyFrame(Duration.millis(durationMs), new KeyValue(val, target, Interpolator.EASE_OUT))
        );
        tl.setOnFinished(e -> label.setText(finalText));
        tl.play();
    }

    /**
     * 2. Tampon officiel animé (« PAYÉ ✓ » / « DEVIS ACCEPTÉ ✓ ») avec impact + confettis discrets.
     */
    public static void playStampCelebration(String stampText, String subtitle) {
        Stage owner = AlloCamionApp.getPrimaryStage();

        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.NONE);
        if (owner != null) {
            modal.initOwner(owner);
        }

        Pane confettiPane = new Pane();
        confettiPane.setMinSize(420, 220);
        confettiPane.setPrefSize(420, 220);
        confettiPane.setMouseTransparent(true);

        String[] colors = {"#17524E", "#D2955A", "#059669", "#FDE9A0", "#226C65"};
        ParallelTransition confettiAnim = new ParallelTransition();
        for (int i = 0; i < 16; i++) {
            double angle = (i / 16.0) * Math.PI * 2.0;
            double dist = 75 + (i % 3) * 32;
            Rectangle piece = new Rectangle(8, 4.5, Color.web(colors[i % colors.length]));
            piece.setArcWidth(3); piece.setArcHeight(3);
            piece.setLayoutX(210);
            piece.setLayoutY(104);
            confettiPane.getChildren().add(piece);

            TranslateTransition tt = new TranslateTransition(Duration.millis(750), piece);
            tt.setToX(Math.cos(angle) * dist);
            tt.setToY(Math.sin(angle) * dist + 18);
            tt.setInterpolator(Interpolator.EASE_OUT);

            RotateTransition rt = new RotateTransition(Duration.millis(750), piece);
            rt.setByAngle((i % 2 == 0 ? 1 : -1) * 240);

            FadeTransition ft = new FadeTransition(Duration.millis(750), piece);
            ft.setFromValue(1.0);
            ft.setToValue(0.0);

            confettiAnim.getChildren().add(new ParallelTransition(tt, rt, ft));
        }

        Label stamp = new Label(stampText != null ? stampText : "VALIDÉ ✓");
        stamp.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #047857;"
                + "-fx-background-color: #ECFDF5; -fx-border-color: #059669; -fx-border-width: 3;"
                + "-fx-border-radius: 12; -fx-background-radius: 12; -fx-padding: 10 26 10 26;");
        stamp.setRotate(-6);

        Label sub = new Label(subtitle != null ? subtitle : "Opération enregistrée avec succès");
        sub.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #17524E;");

        VBox content = new VBox(12, stamp, sub);
        content.setAlignment(Pos.CENTER);

        StackPane card = new StackPane(confettiPane, content);
        card.getStyleClass().add("modal-card");
        card.setPrefSize(420, 210);
        card.setMaxSize(420, 210);
        card.setStyle("-fx-border-color: #6EE7B7; -fx-border-width: 1.8;");

        StackPane wrapper = new StackPane(card);
        wrapper.setPadding(new Insets(24));
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());

        modal.setScene(scene);
        if (owner != null) {
            modal.setOnShown(e -> {
                modal.setX(owner.getX() + (owner.getWidth() - modal.getWidth()) / 2.0);
                modal.setY(owner.getY() + (owner.getHeight() - modal.getHeight()) / 2.0);
            });
        }

        // Effet d'impact du tampon (scale 1.65 -> 0.94 -> 1.0)
        stamp.setScaleX(1.65);
        stamp.setScaleY(1.65);
        stamp.setOpacity(0);
        Timeline stampDrop = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(stamp.scaleXProperty(), 1.65),
                        new KeyValue(stamp.scaleYProperty(), 1.65),
                        new KeyValue(stamp.opacityProperty(), 0)),
                new KeyFrame(Duration.millis(180),
                        new KeyValue(stamp.scaleXProperty(), 0.92, Interpolator.EASE_IN),
                        new KeyValue(stamp.scaleYProperty(), 0.92, Interpolator.EASE_IN),
                        new KeyValue(stamp.opacityProperty(), 1.0)),
                new KeyFrame(Duration.millis(290),
                        new KeyValue(stamp.scaleXProperty(), 1.0, Interpolator.EASE_OUT),
                        new KeyValue(stamp.scaleYProperty(), 1.0, Interpolator.EASE_OUT))
        );

        PauseTransition hold = new PauseTransition(Duration.millis(1150));
        FadeTransition out = new FadeTransition(Duration.millis(240), wrapper);
        out.setFromValue(1);
        out.setToValue(0);
        out.setOnFinished(e -> modal.close());

        modal.show();
        stampDrop.setOnFinished(e -> {
            confettiAnim.play();
            new SequentialTransition(hold, out).play();
        });
        stampDrop.play();
    }

    /**
     * 3. Balancement subtil de la cloche de notifications lorsqu'il y a des alertes non lues.
     */
    public static void startBellRingLoop(Node bellNode, BooleanSupplier hasUnread) {
        if (bellNode == null || hasUnread == null) return;
        Timeline ring = new Timeline(
                new KeyFrame(Duration.millis(0), new KeyValue(bellNode.rotateProperty(), 0)),
                new KeyFrame(Duration.millis(90), new KeyValue(bellNode.rotateProperty(), -14)),
                new KeyFrame(Duration.millis(180), new KeyValue(bellNode.rotateProperty(), 14)),
                new KeyFrame(Duration.millis(270), new KeyValue(bellNode.rotateProperty(), -9)),
                new KeyFrame(Duration.millis(360), new KeyValue(bellNode.rotateProperty(), 9)),
                new KeyFrame(Duration.millis(450), new KeyValue(bellNode.rotateProperty(), 0))
        );

        Timeline periodic = new Timeline(new KeyFrame(Duration.seconds(4.5), e -> {
            if (bellNode.getScene() != null && hasUnread.getAsBoolean()) {
                ring.playFromStart();
            }
        }));
        periodic.setCycleCount(Animation.INDEFINITE);
        periodic.play();
    }

    /**
     * 5. Toast flottant non bloquant en bas à droite pour confirmations rapides.
     */
    public static void showToast(String title, String message, boolean success) {
        Stage owner = AlloCamionApp.getPrimaryStage();
        if (owner == null || !owner.isShowing()) return;

        Popup toast = new Popup();
        toast.setAutoHide(false);

        String accent = success ? "#059669" : "#DC2626";
        String bgBadge = success ? "#ECFDF5" : "#FEF2F2";
        StackPane badge = new StackPane(UiIcons.coloredIcon(success ? "check-circle" : "reclamations", accent));
        badge.setMinSize(32, 32); badge.setPrefSize(32, 32); badge.setMaxSize(32, 32);
        badge.setStyle("-fx-background-color: " + bgBadge + "; -fx-background-radius: 999;");

        Label tLbl = new Label(title != null ? title : "Information");
        tLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #0F172A;");
        Label mLbl = new Label(message != null ? message : "");
        mLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #475569;");
        mLbl.setWrapText(true);
        mLbl.setMaxWidth(260);

        VBox txt = new VBox(2, tLbl, mLbl);
        HBox card = new HBox(12, badge, txt);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setStyle("-fx-background-color: #FFFFFF; -fx-border-color: " + accent + "; -fx-border-width: 1 1 1 4;"
                + "-fx-background-radius: 12; -fx-border-radius: 12; -fx-padding: 12 16 12 14;"
                + "-fx-effect: dropshadow(gaussian, rgba(15, 23, 42, 0.20), 18, 0, 0, 6);");

        toast.getContent().add(card);
        toast.show(owner);

        // Positionne proprement en bas à droite de la fenêtre principale
        double x = owner.getX() + owner.getWidth() - card.getWidth() - 28;
        double y = owner.getY() + owner.getHeight() - card.getHeight() - 28;
        toast.setX(Math.max(owner.getX() + 16, x));
        toast.setY(Math.max(owner.getY() + 16, y));

        card.setOpacity(0);
        card.setTranslateY(16);
        FadeTransition in = new FadeTransition(Duration.millis(200), card);
        in.setFromValue(0); in.setToValue(1);
        TranslateTransition slideUp = new TranslateTransition(Duration.millis(200), card);
        slideUp.setFromY(16); slideUp.setToY(0);

        PauseTransition wait = new PauseTransition(Duration.millis(2600));
        FadeTransition out = new FadeTransition(Duration.millis(240), card);
        out.setFromValue(1); out.setToValue(0);
        out.setOnFinished(e -> toast.hide());

        new SequentialTransition(new ParallelTransition(in, slideUp), wait, out).play();
    }

    /**
     * Halo / onde radar pulsante autour du badge de notifications non lues.
     */
    public static void attachPulseHalo(StackPane notifContainer, Label notifBadge) {
        if (notifContainer == null || notifBadge == null) return;
        Circle halo = new Circle(9, Color.web("#DC2626", 0.55));
        halo.setMouseTransparent(true);
        halo.setTranslateX(notifBadge.getTranslateX());
        halo.setTranslateY(notifBadge.getTranslateY());
        halo.visibleProperty().bind(notifBadge.visibleProperty());

        int badgeIdx = notifContainer.getChildren().indexOf(notifBadge);
        if (badgeIdx >= 0) {
            notifContainer.getChildren().add(badgeIdx, halo);
        } else {
            notifContainer.getChildren().add(halo);
        }

        ScaleTransition expand = new ScaleTransition(Duration.millis(1250), halo);
        expand.setFromX(1.0); expand.setToX(2.35);
        expand.setFromY(1.0); expand.setToY(2.35);
        expand.setInterpolator(Interpolator.EASE_OUT);

        FadeTransition fade = new FadeTransition(Duration.millis(1250), halo);
        fade.setFromValue(0.65);
        fade.setToValue(0.0);
        fade.setInterpolator(Interpolator.EASE_OUT);

        ParallelTransition pulse = new ParallelTransition(expand, fade);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();
    }

    /**
     * Carillon doux à deux notes (non bloquant, sans fichier externe) pour signaler des alertes non lues.
     */
    public static void playSoftNotifChime() {
        Thread audioThread = new Thread(() -> {
            try {
                float sampleRate = 22050f;
                javax.sound.sampled.AudioFormat fmt = new javax.sound.sampled.AudioFormat(sampleRate, 8, 1, true, false);
                try (javax.sound.sampled.SourceDataLine line = javax.sound.sampled.AudioSystem.getSourceDataLine(fmt)) {
                    line.open(fmt);
                    line.start();
                    writeTone(line, sampleRate, 784.0, 95, 0.22);  // Sol5 doux
                    writeTone(line, sampleRate, 1046.5, 160, 0.20); // Do6 clair
                    line.drain();
                }
            } catch (Exception ignored) {
                // Silencieux si aucun périphérique audio disponible
            }
        });
        audioThread.setDaemon(true);
        audioThread.start();
    }

    private static void writeTone(javax.sound.sampled.SourceDataLine line, float sampleRate,
                                  double freqHz, int ms, double volume) {
        int samples = (int) (sampleRate * ms / 1000.0);
        byte[] buf = new byte[samples];
        for (int i = 0; i < samples; i++) {
            double env = Math.sin(Math.PI * i / samples); // Enveloppe douce sans clic
            double angle = 2.0 * Math.PI * i * freqHz / sampleRate;
            buf[i] = (byte) (Math.sin(angle) * 127.0 * volume * env);
        }
        line.write(buf, 0, buf.length);
    }
}
