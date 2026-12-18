package com.allocamion.controller;

import com.allocamion.app.AlloCamionApp;
import com.allocamion.model.Devis;
import com.allocamion.model.Paiement;
import com.allocamion.service.MockDataStore;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Objects;

/**
 * Exports CSV (compatible Excel UTF-8) et aperçus professionnels de Devis / Reçus ALLÔCAMION.
 */
public final class UiExports {

    private UiExports() {
    }

    public static void exportCsv(String defaultName, List<String> headers, List<List<String>> rows) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exporter en CSV (Excel)");
        chooser.setInitialFileName(defaultName.endsWith(".csv") ? defaultName : defaultName + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier CSV (*.csv)", "*.csv"));

        File file = chooser.showSaveDialog(AlloCamionApp.getPrimaryStage());
        if (file == null) return;

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // BOM UTF-8 pour Excel (accents français)
        sb.append(joinCsvLine(headers)).append("\r\n");
        for (List<String> row : rows) {
            sb.append(joinCsvLine(row)).append("\r\n");
        }
        try {
            Files.writeString(file.toPath(), sb.toString(), StandardCharsets.UTF_8);
            UiDialogs.info("Export réussi", "Le fichier a été enregistré :\n" + file.getAbsolutePath());
        } catch (IOException ex) {
            UiDialogs.error("Erreur d'export", "Impossible d'écrire le fichier : " + ex.getMessage());
        }
    }

    private static String joinCsvLine(List<String> cells) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) line.append(';');
            String val = cells.get(i) != null ? cells.get(i).replace("\"", "\"\"") : "";
            line.append('"').append(val).append('"');
        }
        return line.toString();
    }

    /**
     * Génère un vrai fichier PDF officiel ALLÔCAMION via Edge/Chrome headless (fallback HTML si absent).
     */
    public static void exportHtmlAsPdf(String defaultPdfName, String htmlContent) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exporter en PDF officiel ALLÔCAMION");
        chooser.setInitialFileName(defaultPdfName.endsWith(".pdf") ? defaultPdfName : defaultPdfName + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Document PDF (*.pdf)", "*.pdf"));

        File targetPdf = chooser.showSaveDialog(AlloCamionApp.getPrimaryStage());
        if (targetPdf == null) return;

        String browser = findHeadlessBrowser();
        if (browser == null) {
            UiDialogs.error("Export PDF indisponible",
                    "Microsoft Edge ou Google Chrome est requis pour générer un PDF automatiquement.");
            return;
        }

        // Lance la génération PDF en arrière-plan pendant la transition camion de 3 secondes
        final String[] errorHolder = new String[1];
        Thread worker = new Thread(() -> {
            try {
                File tmpHtml = File.createTempFile("allocamion_doc_", ".html");
                tmpHtml.deleteOnExit();
                Files.writeString(tmpHtml.toPath(), htmlContent, StandardCharsets.UTF_8);

                File tmpProfile = Files.createTempDirectory("allocamion_pdf_profile_").toFile();
                tmpProfile.deleteOnExit();

                ProcessBuilder pb = new ProcessBuilder(
                        browser,
                        "--headless=new",
                        "--disable-gpu",
                        "--no-first-run",
                        "--no-pdf-header-footer",
                        "--user-data-dir=" + tmpProfile.getAbsolutePath(),
                        "--print-to-pdf=" + targetPdf.getAbsolutePath(),
                        tmpHtml.toURI().toString()
                );
                pb.redirectErrorStream(true);
                Process proc = pb.start();
                proc.waitFor();
            } catch (Exception ex) {
                errorHolder[0] = ex.getMessage();
            }
        });
        worker.setDaemon(true);
        worker.start();

        UiAnimations.playTruckSplash(
                "Génération du PDF officiel",
                "Mise en page du document ALLÔCAMION en cours...",
                5000,
                () -> {
                    try {
                        worker.join(4000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    if (errorHolder[0] != null) {
                        UiDialogs.error("Erreur PDF", "Impossible de générer le PDF : " + errorHolder[0]);
                    } else if (targetPdf.exists() && targetPdf.length() > 0) {
                        UiDialogs.info("PDF généré avec succès",
                                "Le document PDF officiel a été enregistré :\n" + targetPdf.getAbsolutePath());
                    } else {
                        UiDialogs.error("Erreur PDF", "La génération du PDF n'a pas abouti.");
                    }
                }
        );
    }

    private static String findHeadlessBrowser() {
        String[] candidates = {
                "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
                "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
                "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
                "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe"
        };
        for (String path : candidates) {
            if (new File(path).exists()) return path;
        }
        return null;
    }

    public static void exportDevisPdf(Devis d, MockDataStore store) {
        String clientName = store.getClientNameById(d.getIdClient());
        String demRef = store.getDemandeRefById(d.getIdDemande());
        String statut = d.getStatut() != null ? ModuleViews.formatStatusLabel(d.getStatut().name()) : "-";
        String html = buildSimpleHtml("Devis " + d.getReference(),
                "Client : " + clientName + " | Demande : " + demRef + " | Émis le " + ModuleViews.formatDate(d.getDateEmission())
                        + " | Validité : " + ModuleViews.formatDate(d.getDateValidite()),
                List.of(
                        new String[]{"Transport", ModuleViews.formatMoney(d.getCoutTransport())},
                        new String[]{"Manutention", ModuleViews.formatMoney(d.getCoutManutention())},
                        new String[]{"Emballage", ModuleViews.formatMoney(d.getCoutEmballage())},
                        new String[]{"Installation", ModuleViews.formatMoney(d.getCoutInstallation())},
                        new String[]{"Autres frais", ModuleViews.formatMoney(d.getAutresFrais())}
                ),
                "TOTAL TTC", ModuleViews.formatMoney(d.getMontantTotal()), statut);
        exportHtmlAsPdf(d.getReference() + ".pdf", html);
    }

    public static void exportPaiementPdf(Paiement p, MockDataStore store) {
        String clientName = store.getClientNameById(p.getIdClient());
        String resRef = store.getReservationRefById(p.getIdReservation());
        String mode = p.getModePaiement() != null ? ModuleViews.formatStatusLabel(p.getModePaiement().name()) : "-";
        String statut = p.getStatut() != null ? ModuleViews.formatStatusLabel(p.getStatut().name()) : "-";
        String html = buildSimpleHtml("Reçu de paiement " + p.getReference(),
                "Client : " + clientName + " | Réservation : " + resRef,
                List.of(
                        new String[]{"Date de règlement", ModuleViews.formatDate(p.getDatePaiement())},
                        new String[]{"Mode de paiement", mode},
                        new String[]{"Statut", statut}
                ),
                "MONTANT PAYÉ", ModuleViews.formatMoney(p.getMontantPaye()), statut);
        exportHtmlAsPdf(p.getReference() + ".pdf", html);
    }

    public static void showDevisDocument(Devis d, MockDataStore store) {
        String clientName = store.getClientNameById(d.getIdClient());
        String demRef = store.getDemandeRefById(d.getIdDemande());
        String statut = d.getStatut() != null ? ModuleViews.formatStatusLabel(d.getStatut().name()) : "-";

        VBox lines = new VBox(8,
                docLine("Transport", ModuleViews.formatMoney(d.getCoutTransport())),
                docLine("Manutention", ModuleViews.formatMoney(d.getCoutManutention())),
                docLine("Emballage", ModuleViews.formatMoney(d.getCoutEmballage())),
                docLine("Installation", ModuleViews.formatMoney(d.getCoutInstallation())),
                docLine("Autres frais", ModuleViews.formatMoney(d.getAutresFrais()))
        );
        lines.setStyle("-fx-background-color: #F8FBFA; -fx-border-color: #E2ECE9; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 14;");

        String html = buildSimpleHtml("Devis " + d.getReference(),
                "Client : " + clientName + " | Demande : " + demRef + " | Validité : " + ModuleViews.formatDate(d.getDateValidite()),
                List.of(
                        new String[]{"Transport", ModuleViews.formatMoney(d.getCoutTransport())},
                        new String[]{"Manutention", ModuleViews.formatMoney(d.getCoutManutention())},
                        new String[]{"Emballage", ModuleViews.formatMoney(d.getCoutEmballage())},
                        new String[]{"Installation", ModuleViews.formatMoney(d.getCoutInstallation())},
                        new String[]{"Autres frais", ModuleViews.formatMoney(d.getAutresFrais())}
                ),
                "TOTAL TTC", ModuleViews.formatMoney(d.getMontantTotal()), statut);

        showDocumentModal("DEVIS", d.getReference(), d.getStatut() != null ? d.getStatut().name() : "-",
                "Client : " + clientName + "  ·  Demande : " + demRef + "\nÉmis le " + ModuleViews.formatDate(d.getDateEmission())
                        + "  ·  Valable jusqu'au " + ModuleViews.formatDate(d.getDateValidite()),
                lines, "TOTAL TTC", ModuleViews.formatMoney(d.getMontantTotal()),
                d.getReference() + ".html", html);
    }

    public static void showPaiementReceipt(Paiement p, MockDataStore store) {
        String clientName = store.getClientNameById(p.getIdClient());
        String resRef = store.getReservationRefById(p.getIdReservation());
        String mode = p.getModePaiement() != null ? ModuleViews.formatStatusLabel(p.getModePaiement().name()) : "-";
        String statut = p.getStatut() != null ? ModuleViews.formatStatusLabel(p.getStatut().name()) : "-";

        VBox lines = new VBox(8,
                docLine("Réservation associée", resRef),
                docLine("Date de règlement", ModuleViews.formatDate(p.getDatePaiement())),
                docLine("Mode de paiement", mode),
                docLine("Statut du règlement", statut)
        );
        lines.setStyle("-fx-background-color: #F8FBFA; -fx-border-color: #E2ECE9; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 14;");

        String html = buildSimpleHtml("Reçu de paiement " + p.getReference(),
                "Client : " + clientName + " | Réservation : " + resRef,
                List.of(
                        new String[]{"Date de règlement", ModuleViews.formatDate(p.getDatePaiement())},
                        new String[]{"Mode de paiement", mode},
                        new String[]{"Statut", statut}
                ),
                "MONTANT PAYÉ", ModuleViews.formatMoney(p.getMontantPaye()), statut);

        showDocumentModal("REÇU DE PAIEMENT", p.getReference(), p.getStatut() != null ? p.getStatut().name() : "-",
                "Client : " + clientName + "  ·  Réservation : " + resRef,
                lines, "MONTANT PAYÉ", ModuleViews.formatMoney(p.getMontantPaye()),
                p.getReference() + ".html", html);
    }

    private static HBox docLine(String label, String value) {
        Label l = new Label(label);
        l.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #475569;");
        Label v = new Label(value);
        v.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        return new HBox(10, l, sp, v);
    }

    private static void showDocumentModal(String docType, String ref, String statusRaw, String metaText,
                                          VBox detailLines, String totalLabel, String totalAmount,
                                          String exportFileName, String htmlContent) {
        Stage owner = AlloCamionApp.getPrimaryStage();
        Stage modal = new Stage(StageStyle.TRANSPARENT);
        modal.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) modal.initOwner(owner);

        HBox brandRow = new HBox(12);
        brandRow.setAlignment(Pos.CENTER_LEFT);
        var logoUrl = AlloCamionApp.class.getResource("/images/logo_allocamion.jpg");
        if (logoUrl != null) {
            ImageView iv = new ImageView(new Image(logoUrl.toExternalForm()));
            iv.setFitWidth(96);
            iv.setPreserveRatio(true);
            iv.setSmooth(true);
            brandRow.getChildren().add(iv);
        }
        VBox titleBox = new VBox(2);
        Label typeLbl = new Label(docType);
        typeLbl.setStyle("-fx-font-size: 10.5px; -fx-font-weight: bold; -fx-text-fill: #D2955A;");
        Label refLbl = new Label(ref);
        refLbl.getStyleClass().add("modal-title");
        titleBox.getChildren().addAll(typeLbl, refLbl);

        Region sp1 = new Region();
        HBox.setHgrow(sp1, Priority.ALWAYS);
        Button closeBtn = new Button("✕");
        closeBtn.getStyleClass().add("modal-close-btn");
        closeBtn.setOnAction(e -> modal.close());

        brandRow.getChildren().addAll(titleBox, sp1, ModuleViews.statusPill(statusRaw), closeBtn);

        Label metaLbl = new Label(metaText);
        metaLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569; -fx-line-spacing: 3;");
        metaLbl.setWrapText(true);

        Label totLbl = new Label(totalLabel);
        totLbl.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Label totVal = new Label(totalAmount);
        totVal.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #17524E;");
        Region sp2 = new Region();
        HBox.setHgrow(sp2, Priority.ALWAYS);
        HBox totalBar = new HBox(10, totLbl, sp2, totVal);
        totalBar.setAlignment(Pos.CENTER_LEFT);
        totalBar.setStyle("-fx-background-color: #EBF7F5; -fx-border-color: #99CFC5; -fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 12 16 12 16;");

        Button exportPdfBtn = new Button("Exporter PDF");
        exportPdfBtn.getStyleClass().add("btn-accent");
        exportPdfBtn.setGraphic(UiIcons.whiteIcon("download"));
        exportPdfBtn.setGraphicTextGap(8);
        exportPdfBtn.setOnAction(e -> exportHtmlAsPdf(exportFileName.replace(".html", ".pdf"), htmlContent));

        Button closeFooterBtn = new Button("Fermer");
        closeFooterBtn.getStyleClass().add("btn-primary");
        closeFooterBtn.setOnAction(e -> modal.close());

        Region sp3 = new Region();
        HBox.setHgrow(sp3, Priority.ALWAYS);
        HBox footer = new HBox(10, exportPdfBtn, sp3, closeFooterBtn);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(14, brandRow, new Separator(), metaLbl, detailLines, totalBar, new Separator(), footer);
        card.getStyleClass().add("modal-card");
        card.setPrefWidth(500);

        StackPane wrapper = new StackPane(card);
        wrapper.setPadding(new Insets(26));
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                AlloCamionApp.class.getResource("/css/allocamion.css")).toExternalForm());
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) modal.close();
        });

        modal.setScene(scene);
        if (owner != null) {
            modal.setOnShown(e -> {
                modal.setX(owner.getX() + (owner.getWidth() - modal.getWidth()) / 2.0);
                modal.setY(owner.getY() + (owner.getHeight() - modal.getHeight()) / 2.0);
            });
        }
        UiAnimations.fadeSlideIn(card, 10, 170);
        modal.showAndWait();
    }

    private static String buildSimpleHtml(String title, String subtitle, List<String[]> rows,
                                          String totalLabel, String totalValue, String statut) {
        StringBuilder tr = new StringBuilder();
        for (String[] r : rows) {
            tr.append("<tr><td style='padding:10px;border-bottom:1px solid #E2ECE9;'>")
              .append(r[0]).append("</td><td style='padding:10px;border-bottom:1px solid #E2ECE9;text-align:right;font-weight:600;'>")
              .append(r[1]).append("</td></tr>");
        }
        return "<!DOCTYPE html><html lang='fr'><head><meta charset='UTF-8'><title>" + title + "</title>"
                + "<style>body{font-family:Segoe UI,Arial,sans-serif;background:#F4F8F7;padding:32px;color:#0F172A}"
                + ".sheet{max-width:680px;margin:auto;background:#fff;border-radius:14px;padding:32px;box-shadow:0 8px 28px rgba(0,0,0,.08)}"
                + "h1{color:#17524E;margin:0 0 6px} .sub{color:#64748B;font-size:13px;margin-bottom:24px}"
                + "table{width:100%;border-collapse:collapse;margin-bottom:20px}"
                + ".tot{background:#EBF7F5;padding:14px 18px;border-radius:10px;display:flex;justify-content:space-between;font-size:18px;font-weight:700;color:#17524E}"
                + ".foot{margin-top:24px;font-size:12px;color:#64748B;text-align:center}</style></head>"
                + "<body><div class='sheet'><h1>ALLÔCAMION - " + title + "</h1><div class='sub'>" + subtitle + " | Statut : <b>" + statut + "</b></div>"
                + "<table>" + tr + "</table>"
                + "<div class='tot'><span>" + totalLabel + "</span><span>" + totalValue + "</span></div>"
                + "<div class='foot'>ALLÔCAMION CI - Abidjan - Document généré automatiquement</div></div></body></html>";
    }
}
