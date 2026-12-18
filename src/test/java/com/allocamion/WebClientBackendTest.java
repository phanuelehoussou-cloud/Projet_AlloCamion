package com.allocamion;

import com.allocamion.database.DatabaseConnection;
import com.allocamion.database.ServiceFactory;
import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import com.allocamion.web.AlloCamionWebServer;
import com.allocamion.web.JsonUtil;
import com.allocamion.web.WebExtensionStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Test d'intégration bout-en-bout du Portail Client Web & App Terrain PWA
 * connecté au backend PostgreSQL via AlloCamionWebServer.
 */
public class WebClientBackendTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    public static void main(String[] args) throws Exception {
        System.out.println("=== TEST D'INTÉGRATION PORTAIL CLIENT WEB + POSTGRESQL ===");
        MockDataStore ds = MockDataStore.getInstance();
        if (!ds.isPostgresConnected()) {
            throw new IllegalStateException("PostgreSQL doit être connecté pour ce test : " + ds.getConnectionError());
        }

        AlloCamionWebServer server = AlloCamionWebServer.getInstance();
        server.start();
        String base = server.getBaseUrl();

        Integer clientId = null;
        Integer demandeId = null;
        Integer devisId = null;
        Integer reservationId = null;
        Integer prestationId = null;
        Integer transporteurId = null;
        Integer vehiculeId = null;
        Integer affectationTransId = null;
        Integer affectationVehId = null;
        Integer paiementMmId = null;
        Integer paiementCashId = null;
        Integer reclamationId = null;

        ServiceFactory factory = ds.getServiceFactory();
        String[] webKeys = {
                "SYS_WEB_CLIENT_PASSWORDS", "SYS_WEB_TERRAIN_PASSWORDS",
                "SYS_WEB_GEO_DEMANDES", "SYS_WEB_PRESTATION_META",
                "SYS_WEB_PAIEMENT_META", "SYS_WEB_POSITIONS_GPS"
        };
        Map<String, String> savedWebParams = new java.util.LinkedHashMap<>();
        for (String k : webKeys) {
            savedWebParams.put(k, ds.getParametreSystemFromDb(k, ""));
        }
        String suffix = String.valueOf(System.currentTimeMillis() % 1_000_000L);
        String clientEmail = "webtest." + suffix + "@allocamion.ci";
        String clientTel = "07" + String.format("%08d", System.currentTimeMillis() % 100_000_000L);
        String transTel = "05" + String.format("%08d", (System.currentTimeMillis() + 777) % 100_000_000L);
        String immat = "WB-" + suffix.substring(Math.max(0, suffix.length() - 4)) + "-CI";

        try {
            // 1. Pages statiques & API publique
            assertEq(200, get(base + "/", null).statusCode(), "GET / (vitrine)");
            assertEq(200, get(base + "/app.html", null).statusCode(), "GET /app.html (PWA client)");
            assertEq(200, get(base + "/terrain.html", null).statusCode(), "GET /terrain.html (PWA terrain)");

            HttpResponse<String> pubRes = get(base + "/api/public/info", null);
            assertEq(200, pubRes.statusCode(), "GET /api/public/info");
            assertTrue(pubRes.body().contains("\"postgresConnected\":true"), "postgresConnected=true");
            System.out.println("[OK] 1. Pages statiques et /api/public/info vérifiés");

            // 2. Inscription client persistée en PostgreSQL + mot de passe PBKDF2
            String regJson = JsonUtil.toJson(JsonUtil.obj(
                    "nom", "KOUAME",
                    "prenom", "Amina",
                    "telephone", clientTel,
                    "email", clientEmail,
                    "adresse", "Cocody Riviera Palmeraie, Abidjan",
                    "typeClient", "PARTICULIER",
                    "motDePasse", "monPass2026"
            ));
            HttpResponse<String> regRes = post(base + "/api/auth/client/register", regJson, null);
            assertEq(201, regRes.statusCode(), "POST /api/auth/client/register: " + regRes.body());
            String token = extractJsonString(regRes.body(), "token");
            clientId = extractJsonInt(regRes.body(), "id");
            assertTrue(clientId != null && clientId > 0, "ID PostgreSQL du client créé");
            assertTrue(factory.getClientService().trouverParId(clientId).getEmail().equalsIgnoreCase(clientEmail),
                    "Client présent en BDD PostgreSQL");

            // Vérifier persistance du mot de passe après rechargement depuis PostgreSQL
            WebExtensionStore.getInstance().loadFromDatabase();
            HttpResponse<String> loginRes = post(base + "/api/auth/client/login",
                    JsonUtil.toJson(JsonUtil.obj("identifiant", clientEmail, "motDePasse", "monPass2026")), null);
            assertEq(200, loginRes.statusCode(), "POST /api/auth/client/login après reload BDD");
            token = extractJsonString(loginRes.body(), "token");
            System.out.println("[OK] 2. Inscription et connexion client persistées dans PostgreSQL (id=" + clientId + ")");

            // 3. Création d'une demande client + coordonnées GPS persistées
            String demJson = JsonUtil.toJson(JsonUtil.obj(
                    "adresseDepart", "Cocody Riviera Palmeraie",
                    "adresseArrivee", "Marcory Zone 4",
                    "repereDepart", "Près du rond-point",
                    "repereArrivee", "Rue des Majorettes",
                    "dateSouhaitee", LocalDate.now().plusDays(3).toString(),
                    "typeLogement", "Appartement 3 pièces",
                    "descriptionBiens", "Canapé, lit, frigo, 20 cartons",
                    "volumeEstimatif", "18.5",
                    "servicesComplementaires", "Emballage",
                    "latDepart", "5.3712",
                    "lngDepart", "-3.9588",
                    "latArrivee", "5.2912",
                    "lngArrivee", "-3.9791"
            ));
            HttpResponse<String> demRes = post(base + "/api/client/demandes", demJson, token);
            assertEq(201, demRes.statusCode(), "POST /api/client/demandes: " + demRes.body());
            demandeId = extractJsonInt(demRes.body(), "id");
            assertTrue(factory.getDemandeService().trouverParId(demandeId).getIdClient() == clientId,
                    "Demande persistée en PostgreSQL");
            WebExtensionStore.getInstance().loadFromDatabase();
            assertTrue(WebExtensionStore.getInstance().getGeoDemande(demandeId) != null,
                    "Coordonnées GPS persistées en PostgreSQL");
            System.out.println("[OK] 3. Demande web + GPS persistés dans PostgreSQL (id=" + demandeId + ")");

            // 4. Émission d'un devis côté Back-Office puis acceptation depuis l'Espace Client
            Devis dev = factory.getDevisService().ajouter(new Devis(
                    0, null, clientId, demandeId,
                    120000, 50000, 30000, 0, 0, 0,
                    LocalDate.now(), LocalDate.now().plusDays(15), Devis.StatutDevis.BROUILLON));
            devisId = dev.getId();
            factory.getDevisService().emettre(devisId);
            ds.refreshAll();

            HttpResponse<String> dossiersRes = get(base + "/api/client/dossiers", token);
            assertEq(200, dossiersRes.statusCode(), "GET /api/client/dossiers: " + dossiersRes.body());
            assertTrue(dossiersRes.body().contains(dev.getReference()), "Devis visible dans /api/client/dossiers");

            HttpResponse<String> accRes = post(base + "/api/client/devis/" + devisId + "/accepter", "{}", token);
            assertEq(200, accRes.statusCode(), "POST /api/client/devis/accepter: " + accRes.body());
            assertEq(Devis.StatutDevis.ACCEPTE, factory.getDevisService().trouverParId(devisId).getStatut(),
                    "Devis ACCEPTE en PostgreSQL");
            assertEq(DemandeDemenagement.StatutDemande.ACCEPTEE,
                    factory.getDemandeService().trouverParId(demandeId).getStatut(),
                    "Demande ACCEPTEE en PostgreSQL");
            Reservation createdRes = factory.getReservationService().trouverParDemande(demandeId).orElseThrow();
            reservationId = createdRes.getId();
            assertEq(Reservation.StatutReservation.CONFIRMEE, createdRes.getStatut(),
                    "Réservation CONFIRMEE auto-créée en PostgreSQL");
            System.out.println("[OK] 4. Acceptation devis client -> Devis/Demande/Réservation persistés en PostgreSQL");

            // 5. Paiement client : Acompte 30% Mobile Money + Déclaration Espèces NON_PAYE
            HttpResponse<String> payMmRes = post(base + "/api/client/paiements", JsonUtil.toJson(JsonUtil.obj(
                    "idReservation", String.valueOf(reservationId),
                    "typeMontant", "ACOMPTE_30",
                    "modePaiement", "MOBILE_MONEY",
                    "operateur", "WAVE",
                    "otp", "123456"
            )), token);
            assertEq(201, payMmRes.statusCode(), "POST /api/client/paiements MM: " + payMmRes.body());
            paiementMmId = extractJsonInt(payMmRes.body(), "id");
            assertEq(140000.0, factory.getPaiementService().calculerSoldeRestant(reservationId),
                    "Solde restant PostgreSQL après acompte 30% (60 000 sur 200 000)");

            HttpResponse<String> payCashDeclRes = post(base + "/api/client/paiements", JsonUtil.toJson(JsonUtil.obj(
                    "idReservation", String.valueOf(reservationId),
                    "typeMontant", "SOLDE",
                    "modePaiement", "ESPECES"
            )), token);
            assertEq(201, payCashDeclRes.statusCode(), "POST /api/client/paiements ESPECES: " + payCashDeclRes.body());
            paiementCashId = extractJsonInt(payCashDeclRes.body(), "id");
            assertEq(Paiement.StatutPaiement.NON_PAYE,
                    factory.getPaiementService().trouverParId(paiementCashId).getStatut(),
                    "Déclaration espèces en statut NON_PAYE");
            assertEq(140000.0, factory.getPaiementService().calculerSoldeRestant(reservationId),
                    "NON_PAYE ne diminue pas le solde restant");
            System.out.println("[OK] 5. Paiements Mobile Money & déclaration Espèces persistés en PostgreSQL");

            // 6. Équipe terrain : affectation, login, missions, GPS, encaissement espèces, clôture PIN
            Transporteur tr = factory.getTransporteurService().ajouter(new Transporteur(true,
                    Transporteur.StatutDisponibilite.DISPONIBLE, "Chauffeur test web",
                    "PERM-" + suffix, "Yopougon", transTel, "Moussa", "DIABATE", 0));
            transporteurId = tr.getId();
            Vehicule vh = factory.getVehiculeService().ajouter(new Vehicule(
                    0, immat, "Isuzu", "NPR", Vehicule.TypeVehicule.CAMION,
                    20.0, transporteurId, Vehicule.EtatVehicule.BON, true));
            vehiculeId = vh.getId();
            affectationVehId = factory.getAffectationService().affecterVehicule(reservationId, vehiculeId).getId();
            affectationTransId = factory.getAffectationService().affecterTransporteur(reservationId, transporteurId).getId();
            Prestation pr = factory.getPrestationService().ajouter(new Prestation(
                    0, clientId, reservationId, vehiculeId,
                    LocalDateTime.now().minusMinutes(30).withSecond(0).withNano(0), null,
                    Prestation.EtatPrestation.PLANIFIEE, "Test terrain web"));
            prestationId = pr.getId();
            ds.refreshAll();

            HttpResponse<String> terLogin = post(base + "/api/auth/terrain/login",
                    JsonUtil.toJson(JsonUtil.obj("telephone", transTel, "motDePasse", "terrain2026")), null);
            assertEq(200, terLogin.statusCode(), "POST /api/auth/terrain/login: " + terLogin.body());
            String terToken = extractJsonString(terLogin.body(), "token");

            HttpResponse<String> missionsRes = get(base + "/api/terrain/missions", terToken);
            assertEq(200, missionsRes.statusCode(), "GET /api/terrain/missions (avec dateFin=null !): " + missionsRes.body());
            assertTrue(missionsRes.body().contains("\"idPrestation\":" + prestationId), "Mission visible pour chauffeur");

            // Passage EN_COURS + envoi GPS + lien public suivi
            HttpResponse<String> enCoursRes = patch(base + "/api/terrain/prestations/" + prestationId + "/etat",
                    JsonUtil.toJson(JsonUtil.obj("etat", "EN_COURS")), terToken);
            assertEq(200, enCoursRes.statusCode(), "PATCH etat EN_COURS: " + enCoursRes.body());
            assertEq(Prestation.EtatPrestation.EN_COURS,
                    factory.getPrestationService().trouverParId(prestationId).getEtat(),
                    "Prestation EN_COURS en PostgreSQL");

            HttpResponse<String> gpsRes = post(base + "/api/terrain/prestations/" + prestationId + "/position",
                    JsonUtil.toJson(JsonUtil.obj("latitude", "5.34", "longitude", "-3.97", "vitesseKmh", "38", "phaseTrajet", "EN_ROUTE_ARRIVEE")),
                    terToken);
            assertEq(200, gpsRes.statusCode(), "POST GPS position");

            String shareToken = WebExtensionStore.getInstance().ensureShareToken(prestationId);
            HttpResponse<String> suiviRes = get(base + "/api/public/suivi/" + shareToken, null);
            assertEq(200, suiviRes.statusCode(), "GET /api/public/suivi/" + shareToken);
            assertTrue(suiviRes.body().contains("\"EN_COURS\""), "Suivi public renvoie EN_COURS + GPS");

            // Encaissement espèces terrain (solde 140 000 FCFA -> règle la déclaration NON_PAYE en PAYE)
            HttpResponse<String> cashCollectRes = post(base + "/api/terrain/prestations/" + prestationId + "/paiement-especes",
                    JsonUtil.toJson(JsonUtil.obj("montant", "140000")), terToken);
            assertEq(201, cashCollectRes.statusCode(), "POST paiement-especes terrain: " + cashCollectRes.body());
            assertEq(0.0, factory.getPaiementService().calculerSoldeRestant(reservationId),
                    "Solde restant PostgreSQL = 0 après encaissement espèces");

            // Clôture avec PIN client (RG22)
            String pin = WebExtensionStore.getInstance().getOrCreatePin(prestationId);
            HttpResponse<String> closeRes = patch(base + "/api/terrain/prestations/" + prestationId + "/etat",
                    JsonUtil.toJson(JsonUtil.obj("etat", "TERMINEE", "codeConfirmation", pin)), terToken);
            assertEq(200, closeRes.statusCode(), "PATCH etat TERMINEE avec PIN: " + closeRes.body());
            assertEq(Prestation.EtatPrestation.TERMINEE,
                    factory.getPrestationService().trouverParId(prestationId).getEtat(),
                    "Prestation TERMINEE en PostgreSQL");
            System.out.println("[OK] 6. Workflow Équipe Terrain (missions, GPS, espèces, clôture PIN) persisté en PostgreSQL");

            // 7. Réclamation client persistée en PostgreSQL
            HttpResponse<String> recRes = post(base + "/api/client/reclamations", JsonUtil.toJson(JsonUtil.obj(
                    "idPrestation", String.valueOf(prestationId),
                    "description", "Carton légèrement abîmé pendant le test."
            )), token);
            assertEq(201, recRes.statusCode(), "POST /api/client/reclamations: " + recRes.body());
            reclamationId = extractJsonInt(recRes.body(), "id");
            assertTrue(factory.getReclamationService().trouverParId(reclamationId).getIdClient() == clientId,
                    "Réclamation persistée en PostgreSQL");
            System.out.println("[OK] 7. Réclamation client persistée en PostgreSQL (id=" + reclamationId + ")");

            System.out.println("\n=== TOUS LES TESTS WEB CLIENT + POSTGRESQL RÉUSSIS (7/7) ===");
        } finally {
            server.stop();
            nettoyer(reclamationId, paiementCashId, paiementMmId, prestationId,
                    affectationTransId, affectationVehId, reservationId, devisId,
                    demandeId, vehiculeId, transporteurId, clientId);
            for (Map.Entry<String, String> e : savedWebParams.entrySet()) {
                ds.saveOrUpdateParametreSystem(e.getKey(), e.getValue(), "Métadonnées web (système)");
            }
            ds.shutdown();
            DatabaseConnection.closePool();
        }
    }

    private static void nettoyer(Integer recId, Integer payCashId, Integer payMmId, Integer prestId,
                                 Integer affTransId, Integer affVehId, Integer resId, Integer devisId,
                                 Integer demId, Integer vehId, Integer transId, Integer clientId) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            execDel(conn, "DELETE FROM reclamation WHERE id = ?", recId);
            execDel(conn, "DELETE FROM paiement WHERE id = ?", payCashId);
            execDel(conn, "DELETE FROM paiement WHERE id = ?", payMmId);
            execDel(conn, "DELETE FROM prestation WHERE id = ?", prestId);
            execDel(conn, "DELETE FROM affectation WHERE id = ?", affTransId);
            execDel(conn, "DELETE FROM affectation WHERE id = ?", affVehId);
            execDel(conn, "DELETE FROM reservation WHERE id = ?", resId);
            execDel(conn, "DELETE FROM devis WHERE id = ?", devisId);
            execDel(conn, "DELETE FROM demande_demenagement WHERE id = ?", demId);
            execDel(conn, "DELETE FROM vehicule WHERE id = ?", vehId);
            execDel(conn, "DELETE FROM transporteur WHERE id = ?", transId);
            execDel(conn, "DELETE FROM client WHERE id = ?", clientId);
            if (clientId != null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "DELETE FROM notification WHERE message LIKE ? OR titre LIKE ?")) {
                    ps.setString(1, "%KOUAME Amina%");
                    ps.setString(2, "%KOUAME Amina%");
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "DELETE FROM historique_action WHERE details LIKE ?")) {
                    ps.setString(1, "%KOUAME%");
                    ps.executeUpdate();
                }
            }
            System.out.println("[OK] Nettoyage PostgreSQL terminé");
        } catch (Exception e) {
            System.err.println("[WARN] Nettoyage incomplet : " + e.getMessage());
        }
    }

    private static void execDel(Connection conn, String sql, Integer id) throws Exception {
        if (id == null) return;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private static HttpResponse<String> get(String url, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).GET();
        if (token != null) b.header("Authorization", "Bearer " + token);
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String url, String json, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> patch(String url, String json, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String extractJsonString(String json, String key) {
        String needle = "\"" + key + "\":\"";
        int idx = json.indexOf(needle);
        if (idx < 0) return null;
        int start = idx + needle.length();
        int end = json.indexOf('"', start);
        return end < 0 ? null : json.substring(start, end);
    }

    private static Integer extractJsonInt(String json, String key) {
        String needle = "\"" + key + "\":";
        int idx = json.indexOf(needle);
        if (idx < 0) return null;
        int start = idx + needle.length();
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) end++;
        return end > start ? Integer.parseInt(json.substring(start, end)) : null;
    }

    private static void assertEq(Object expected, Object actual, String msg) {
        if (expected instanceof Double && actual instanceof Double) {
            if (Math.abs((Double) expected - (Double) actual) > 0.01) {
                throw new AssertionError(msg + " (attendu=" + expected + ", reçu=" + actual + ")");
            }
            return;
        }
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " (attendu=" + expected + ", reçu=" + actual + ")");
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("Échec assertion : " + msg);
    }
}
