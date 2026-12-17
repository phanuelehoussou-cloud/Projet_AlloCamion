package com.allocamion.util;

import com.allocamion.model.Client;
import com.allocamion.model.DetailDevis;
import com.allocamion.model.Devis;
import com.allocamion.model.Prestation;
import com.allocamion.model.Transporteur;
import com.allocamion.model.Vehicule;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class RapportExportUtil {

    private RapportExportUtil() {
    }

    public static String formaterDevisTexte(Devis devis, Client client, List<DetailDevis> details) {
        ValidationUtil.exigerNonNull(devis, "devis");
        ValidationUtil.exigerNonNull(client, "client");

        StringBuilder sb = new StringBuilder();
        sb.append("============================================================\n");
        sb.append("                    ALLÔCAMION — DEVIS                      \n");
        sb.append("============================================================\n");
        sb.append("Référence      : ").append(devis.getReference()).append('\n');
        sb.append("Date d'émission: ").append(devis.getDateEmission()).append('\n');
        sb.append("Valable jusqu'à: ").append(devis.getDateValidite()).append('\n');
        sb.append("Statut         : ").append(devis.getStatut()).append('\n');
        sb.append("------------------------------------------------------------\n");
        sb.append("Client         : ").append(client.getNom());
        if (client.getPrenom() != null && !client.getPrenom().isEmpty()) {
            sb.append(' ').append(client.getPrenom());
        }
        sb.append('\n');
        sb.append("Téléphone      : ").append(client.getTelephone()).append('\n');
        sb.append("------------------------------------------------------------\n");
        sb.append(String.format("Transport      : %.0f FCFA%n", devis.getCoutTransport()));
        sb.append(String.format("Manutention    : %.0f FCFA%n", devis.getCoutManutention()));
        sb.append(String.format("Emballage      : %.0f FCFA%n", devis.getCoutEmballage()));
        sb.append(String.format("Installation   : %.0f FCFA%n", devis.getCoutInstallation()));
        sb.append(String.format("Autres frais   : %.0f FCFA%n", devis.getAutresFrais()));

        if (details != null && !details.isEmpty()) {
            sb.append("------------------------------------------------------------\n");
            sb.append("Détails complémentaires :\n");
            for (DetailDevis d : details) {
                sb.append(String.format(" - %s (%d x %.0f) = %.0f FCFA%n",
                        d.getDesignation(), d.getQuantite(), d.getPrixUnitaire(), d.getMontant()));
            }
        }

        sb.append("============================================================\n");
        sb.append(String.format("MONTANT TOTAL  : %.0f FCFA%n", devis.getMontantTotal()));
        sb.append("============================================================\n");
        return sb.toString();
    }

    public static String formaterRapportActiviteTexte(
            LocalDate debut,
            LocalDate fin,
            int totalClients,
            int demandesEnAttente,
            int reservationsConfirmees,
            int prestationsTerminees,
            double chiffreAffaires,
            double paiementsRecus,
            double paiementsRestants,
            double totalDepenses,
            Map<Vehicule, Integer> topVehicules,
            Map<Transporteur, Integer> activiteTransporteurs) {

        StringBuilder sb = new StringBuilder();
        sb.append("============================================================\n");
        sb.append("           ALLÔCAMION — RAPPORT D'ACTIVITÉ                  \n");
        sb.append("============================================================\n");
        sb.append("Période : ").append(debut).append(" au ").append(fin).append('\n');
        sb.append("------------------------------------------------------------\n");
        sb.append("Clients enregistrés     : ").append(totalClients).append('\n');
        sb.append("Demandes en attente     : ").append(demandesEnAttente).append('\n');
        sb.append("Réservations confirmées : ").append(reservationsConfirmees).append('\n');
        sb.append("Prestations terminées   : ").append(prestationsTerminees).append('\n');
        sb.append("------------------------------------------------------------\n");
        sb.append(String.format("Chiffre d'affaires      : %.0f FCFA%n", chiffreAffaires));
        sb.append(String.format("Paiements reçus         : %.0f FCFA%n", paiementsRecus));
        sb.append(String.format("Paiements restants      : %.0f FCFA%n", paiementsRestants));
        sb.append(String.format("Dépenses de la période  : %.0f FCFA%n", totalDepenses));

        if (topVehicules != null && !topVehicules.isEmpty()) {
            sb.append("------------------------------------------------------------\n");
            sb.append("Véhicules les plus utilisés :\n");
            for (Map.Entry<Vehicule, Integer> entry : topVehicules.entrySet()) {
                Vehicule v = entry.getKey();
                sb.append(String.format(" - %s (%s %s) : %d prestation(s)%n",
                        v.getImmatriculation(), v.getMarque(), v.getModele(), entry.getValue()));
            }
        }

        if (activiteTransporteurs != null && !activiteTransporteurs.isEmpty()) {
            sb.append("------------------------------------------------------------\n");
            sb.append("Activité des transporteurs :\n");
            for (Map.Entry<Transporteur, Integer> entry : activiteTransporteurs.entrySet()) {
                Transporteur t = entry.getKey();
                sb.append(String.format(" - %s : %d prestation(s)%n",
                        t.getNom(), entry.getValue()));
            }
        }

        sb.append("============================================================\n");
        return sb.toString();
    }

    public static String exporterPrestationsCsv(List<Prestation> prestations) {
        ValidationUtil.exigerNonNull(prestations, "prestations");
        StringBuilder sb = new StringBuilder();
        sb.append("id;id_client;id_reservation;id_vehicule;date_debut;date_fin;etat;observations\n");
        for (Prestation p : prestations) {
            sb.append(p.getId()).append(';')
                    .append(p.getIdClient()).append(';')
                    .append(p.getIdReservation()).append(';')
                    .append(p.getIdVehicule()).append(';')
                    .append(p.getDateDebut()).append(';')
                    .append(p.getDateFin() != null ? p.getDateFin() : "").append(';')
                    .append(p.getEtat()).append(';')
                    .append(echapperCsv(p.getObservations()))
                    .append('\n');
        }
        return sb.toString();
    }

    public static void sauvegarderFichier(Path destination, String contenu) throws IOException {
        ValidationUtil.exigerNonNull(destination, "destination");
        ValidationUtil.exigerNonNull(contenu, "contenu");
        if (destination.getParent() != null) {
            Files.createDirectories(destination.getParent());
        }
        Files.writeString(destination, contenu, StandardCharsets.UTF_8);
    }

    private static String echapperCsv(String valeur) {
        if (valeur == null) {
            return "";
        }
        return "\"" + valeur.replace("\"", "\"\"") + "\"";
    }
}
