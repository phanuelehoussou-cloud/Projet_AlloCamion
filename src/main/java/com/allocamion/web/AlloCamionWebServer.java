package com.allocamion.web;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import javafx.application.Platform;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Serveur HTTP & API REST intégré pour l'écosystème Web ALLÔCAMION
 * (Site Vitrine, Espace Client, App Équipe Terrain PWA & Suivi GPS).
 * Synchronisé en temps réel avec MockDataStore (Back-Office JavaFX).
 */
public final class AlloCamionWebServer {

    private static final int DEFAULT_PORT = 8080;
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter D_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static AlloCamionWebServer instance;
    private HttpServer server;
    private int port = DEFAULT_PORT;

    private AlloCamionWebServer() {}

    public static synchronized AlloCamionWebServer getInstance() {
        if (instance == null) {
            instance = new AlloCamionWebServer();
        }
        return instance;
    }

    public synchronized void start() {
        if (server != null) return;
        MockDataStore.getInstance();
        WebExtensionStore.getInstance();

        int[] portsToTry = {8080, 8081, 8082, 8090};
        for (int p : portsToTry) {
            try {
                server = HttpServer.create(new InetSocketAddress("0.0.0.0", p), 0);
                port = p;
                break;
            } catch (IOException ignored) {
            }
        }
        if (server == null) {
            System.err.println("[AlloCamionWeb] Impossible de démarrer le serveur web (ports occupés).");
            return;
        }

        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("[AlloCamionWeb] Portail Client : http://localhost:" + port + "/");
        System.out.println("[AlloCamionWeb] App Terrain PWA : http://localhost:" + port + "/terrain.html");
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    public int getPort() {
        return port;
    }

    public String getBaseUrl() {
        return "http://localhost:" + port;
    }

    // =========================================================================
    // ROUTAGE API REST
    // =========================================================================
    private void handleApi(HttpExchange ex) throws IOException {
        addCorsHeaders(ex.getResponseHeaders());
        String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);
        if ("OPTIONS".equals(method)) {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }

        String path = ex.getRequestURI().getPath();
        try {
            if ("GET".equals(method) && "/api/public/info".equals(path)) {
                handlePublicInfo(ex);
            } else if ("GET".equals(method) && path.startsWith("/api/public/suivi/")) {
                String token = path.substring("/api/public/suivi/".length());
                handlePublicSuivi(ex, token);
            } else if ("POST".equals(method) && "/api/auth/client/register".equals(path)) {
                handleClientRegister(ex);
            } else if ("POST".equals(method) && "/api/auth/client/login".equals(path)) {
                handleClientLogin(ex);
            } else if ("POST".equals(method) && "/api/auth/terrain/login".equals(path)) {
                handleTerrainLogin(ex);
            } else if (path.startsWith("/api/client/")) {
                handleClientApi(ex, method, path);
            } else if (path.startsWith("/api/terrain/")) {
                handleTerrainApi(ex, method, path);
            } else {
                sendJson(ex, 404, JsonUtil.obj("error", "Endpoint introuvable : " + path));
            }
        } catch (ValidationException ve) {
            sendJson(ex, 400, JsonUtil.obj("error", ve.getMessage(), "field", ve.getChamp()));
        } catch (IllegalArgumentException iae) {
            sendJson(ex, 400, JsonUtil.obj("error", iae.getMessage()));
        } catch (SecurityException se) {
            sendJson(ex, 403, JsonUtil.obj("error", se.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(ex, 500, JsonUtil.obj("error", "Erreur serveur : " + e.getMessage()));
        }
    }

    // --- Public Info (Vitrine + Tarifs) ---
    private void handlePublicInfo(HttpExchange ex) throws IOException {
        MockDataStore ds = MockDataStore.getInstance();
        List<Map<String, Object>> tarifs = new ArrayList<>();
        for (MockDataStore.TarifCatalogue t : ds.getTarifsCatalogue()) {
            tarifs.add(JsonUtil.obj(
                    "code", t.getCode(),
                    "libelle", t.getLibelle(),
                    "categorie", t.getCategorie(),
                    "unite", t.getUnite(),
                    "prixUnitaire", t.getPrixUnitaire()
            ));
        }
        sendJson(ex, 200, JsonUtil.obj(
                "entreprise", "ALLÔCAMION CI",
                "devise", "FCFA",
                "telephoneSupport", "+225 27 22 00 11 22",
                "whatsapp", "+225 07 08 11 22 33",
                "nbVehicules", ds.getVehicules().size(),
                "nbClients", ds.getClients().size(),
                "nbPrestationsTerminees", ds.getPrestations().stream()
                        .filter(p -> p.getEtat() == Prestation.EtatPrestation.TERMINEE).count() + 148,
                "tarifs", tarifs
        ));
    }

    // --- Public Shared GPS Tracking (WhatsApp link) ---
    private void handlePublicSuivi(HttpExchange ex, String shareToken) throws IOException {
        WebExtensionStore ext = WebExtensionStore.getInstance();
        MockDataStore ds = MockDataStore.getInstance();
        Integer idPrestation = ext.findPrestationByShareToken(shareToken);
        if (idPrestation == null) {
            sendJson(ex, 404, JsonUtil.obj("error", "Lien de suivi invalide ou expiré."));
            return;
        }
        Prestation p = ds.getPrestations().stream().filter(x -> x.getId() == idPrestation).findFirst().orElse(null);
        if (p == null) {
            sendJson(ex, 404, JsonUtil.obj("error", "Prestation introuvable."));
            return;
        }
        Reservation r = ds.getReservations().stream().filter(x -> x.getId() == p.getIdReservation()).findFirst().orElse(null);
        DemandeDemenagement d = r == null ? null : ds.getDemandes().stream()
                .filter(x -> x.getId() == r.getIdDemande()).findFirst().orElse(null);
        WebExtensionStore.GeoDemande geo = d == null ? null : ext.getGeoDemande(d.getId());
        WebExtensionStore.PositionGps pos = (p.getEtat() == Prestation.EtatPrestation.EN_PREPARATION
                || p.getEtat() == Prestation.EtatPrestation.EN_COURS)
                ? ext.getPositionGps(p.getId()) : null;

        sendJson(ex, 200, JsonUtil.obj(
                "reference", d != null ? d.getReference() : "PREST-" + p.getId(),
                "etat", p.getEtat().name(),
                "adresseDepart", d != null ? d.getAdresseDepart() : "",
                "adresseArrivee", d != null ? d.getAdresseArrivee() : "",
                "vehicule", ds.getVehiculeLabelById(p.getIdVehicule()),
                "geo", geoToMap(geo),
                "positionGps", posToMap(pos)
        ));
    }

    // --- Auth Client ---
    private void handleClientRegister(HttpExchange ex) throws IOException {
        Map<String, String> body = JsonUtil.parseFlatObject(readBody(ex));
        String nom = trim(body.get("nom"));
        String prenom = trim(body.get("prenom"));
        String telephone = normalizePhone(body.get("telephone"));
        String email = trim(body.get("email"));
        String adresse = trim(body.get("adresse"));
        String typeStr = trim(body.get("typeClient"));
        String motDePasse = body.get("motDePasse");

        ValidationUtil.exigerNonVide(nom, "nom");
        ValidationUtil.exigerTelephone(telephone);
        ValidationUtil.exigerEmail(email);
        ValidationUtil.exigerNonVide(adresse, "adresse");
        ValidationUtil.exigerMotDePasseValide(motDePasse);

        Client.TypeClient typeClient = "ENTREPRISE".equalsIgnoreCase(typeStr)
                ? Client.TypeClient.ENTREPRISE : Client.TypeClient.PARTICULIER;

        MockDataStore ds = MockDataStore.getInstance();
        // RG15 : Unicité email et téléphone
        boolean dup = ds.getClients().stream().anyMatch(c ->
                email.equalsIgnoreCase(c.getEmail()) || telephone.equals(normalizePhone(c.getTelephone())));
        if (dup) {
            throw new IllegalArgumentException("Un compte existe déjà avec cet email ou ce numéro de téléphone (RG15).");
        }

        int newId = ds.nextId();
        Client client = new Client(newId, nom.toUpperCase(Locale.ROOT), prenom, telephone, email,
                adresse, typeClient, LocalDate.now());
        WebExtensionStore.getInstance().setClientPassword(newId, motDePasse);

        runOnFxSync(() -> {
            ds.getClients().add(0, client);
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "Nouveau client web : " + fullName(client),
                    "Inscription depuis le portail web (" + telephone + ").",
                    false, LocalDateTime.now()));
            ds.logAction("INSCRIPTION_WEB", "Client", newId, "Compte web créé : " + fullName(client));
        });

        String token = WebExtensionStore.getInstance().createSession("CLIENT", newId, fullName(client));
        sendJson(ex, 201, JsonUtil.obj(
                "token", token,
                "client", clientToMap(client)
        ));
    }

    private void handleClientLogin(HttpExchange ex) throws IOException {
        Map<String, String> body = JsonUtil.parseFlatObject(readBody(ex));
        String identifiant = trim(body.get("identifiant"));
        String motDePasse = body.get("motDePasse");
        ValidationUtil.exigerNonVide(identifiant, "identifiant");
        ValidationUtil.exigerNonVide(motDePasse, "motDePasse");

        String normPhone = normalizePhone(identifiant);
        MockDataStore ds = MockDataStore.getInstance();
        Client client = ds.getClients().stream()
                .filter(c -> identifiant.equalsIgnoreCase(c.getEmail())
                        || normPhone.equals(normalizePhone(c.getTelephone())))
                .findFirst()
                .orElse(null);

        if (client == null || !WebExtensionStore.getInstance().checkClientPassword(client.getId(), motDePasse)) {
            sendJson(ex, 401, JsonUtil.obj("error", "Identifiant ou mot de passe incorrect."));
            return;
        }
        String token = WebExtensionStore.getInstance().createSession("CLIENT", client.getId(), fullName(client));
        sendJson(ex, 200, JsonUtil.obj("token", token, "client", clientToMap(client)));
    }

    // --- Auth Équipe Terrain ---
    private void handleTerrainLogin(HttpExchange ex) throws IOException {
        Map<String, String> body = JsonUtil.parseFlatObject(readBody(ex));
        String telephone = normalizePhone(body.get("telephone"));
        String motDePasse = body.get("motDePasse");
        ValidationUtil.exigerNonVide(telephone, "telephone");
        ValidationUtil.exigerNonVide(motDePasse, "motDePasse");

        MockDataStore ds = MockDataStore.getInstance();
        WebExtensionStore ext = WebExtensionStore.getInstance();

        // 1. Chercher parmi les Transporteurs (Chauffeurs)
        Transporteur t = ds.getTransporteurs().stream()
                .filter(x -> telephone.equals(normalizePhone(x.getTelephone())))
                .findFirst().orElse(null);
        if (t != null) {
            if (!t.isActif()) {
                sendJson(ex, 403, JsonUtil.obj("error", "Compte transporteur désactivé."));
                return;
            }
            if (!ext.checkTransporteurPassword(t.getId(), motDePasse)) {
                sendJson(ex, 401, JsonUtil.obj("error", "Mot de passe incorrect."));
                return;
            }
            String name = (t.getNom() + " " + (t.getPrenom() != null ? t.getPrenom() : "")).trim();
            String token = ext.createSession("TRANSPORTEUR", t.getId(), name);
            sendJson(ex, 200, JsonUtil.obj(
                    "token", token,
                    "role", "TRANSPORTEUR",
                    "profil", JsonUtil.obj(
                            "id", t.getId(),
                            "nom", name,
                            "telephone", t.getTelephone(),
                            "permis", t.getNumeroPermis(),
                            "disponible", t.getDisponibilite() == Transporteur.StatutDisponibilite.DISPONIBLE
                    )
            ));
            return;
        }

        // 2. Chercher parmi les Manutentionnaires
        Manutentionnaire m = ds.getManutentionnaires().stream()
                .filter(x -> telephone.equals(normalizePhone(x.getTelephone())))
                .findFirst().orElse(null);
        if (m != null) {
            if (m.getStatut() != Manutentionnaire.StatutManutentionnaire.ACTIF) {
                sendJson(ex, 403, JsonUtil.obj("error", "Compte manutentionnaire inactif."));
                return;
            }
            if (!ext.checkManutPassword(m.getId(), motDePasse)) {
                sendJson(ex, 401, JsonUtil.obj("error", "Mot de passe incorrect."));
                return;
            }
            String name = (m.getNom() + " " + m.getPrenom()).trim();
            String token = ext.createSession("MANUTENTIONNAIRE", m.getId(), name);
            sendJson(ex, 200, JsonUtil.obj(
                    "token", token,
                    "role", "MANUTENTIONNAIRE",
                    "profil", JsonUtil.obj(
                            "id", m.getId(),
                            "nom", name,
                            "telephone", m.getTelephone(),
                            "competences", m.getCompetences(),
                            "disponible", m.isDisponible()
                    )
            ));
            return;
        }

        sendJson(ex, 401, JsonUtil.obj("error", "Aucun compte chauffeur ou manutentionnaire trouvé pour ce numéro."));
    }

    // =========================================================================
    // API ESPACE CLIENT (RG18 : Isolement strict par client connecté)
    // =========================================================================
    private void handleClientApi(HttpExchange ex, String method, String path) throws IOException {
        WebExtensionStore.SessionInfo session = requireSession(ex, "CLIENT");
        int clientId = session.userId;

        if ("GET".equals(method) && "/api/client/dossiers".equals(path)) {
            handleClientDossiers(ex, clientId);
        } else if ("POST".equals(method) && "/api/client/demandes".equals(path)) {
            handleClientCreateDemande(ex, clientId);
        } else if ("POST".equals(method) && path.matches("^/api/client/devis/\\d+/(accepter|refuser)$")) {
            String[] parts = path.split("/");
            int devisId = Integer.parseInt(parts[4]);
            boolean accept = "accepter".equals(parts[5]);
            handleClientDevisDecision(ex, clientId, devisId, accept);
        } else if ("POST".equals(method) && "/api/client/paiements".equals(path)) {
            handleClientPaiement(ex, clientId);
        } else if ("POST".equals(method) && "/api/client/reclamations".equals(path)) {
            handleClientCreateReclamation(ex, clientId);
        } else {
            sendJson(ex, 404, JsonUtil.obj("error", "Route client inconnue : " + path));
        }
    }

    private void handleClientDossiers(HttpExchange ex, int clientId) throws IOException {
        MockDataStore ds = MockDataStore.getInstance();
        WebExtensionStore ext = WebExtensionStore.getInstance();
        Client client = ds.getClients().stream().filter(c -> c.getId() == clientId).findFirst().orElse(null);
        if (client == null) {
            sendJson(ex, 404, JsonUtil.obj("error", "Client introuvable."));
            return;
        }

        List<Map<String, Object>> dossiers = new ArrayList<>();
        for (DemandeDemenagement d : ds.getDemandes()) {
            if (d.getIdClient() != clientId) continue;

            Devis devis = ds.getDevisList().stream()
                    .filter(dv -> dv.getIdDemande() == d.getId()).findFirst().orElse(null);
            Reservation res = ds.getReservations().stream()
                    .filter(r -> r.getIdDemande() == d.getId()).findFirst().orElse(null);
            Prestation prest = res == null ? null : ds.getPrestations().stream()
                    .filter(p -> p.getIdReservation() == res.getId()).findFirst().orElse(null);

            List<Map<String, Object>> paiementsList = new ArrayList<>();
            double totalPaye = 0;
            if (res != null) {
                for (Paiement pay : ds.getPaiements()) {
                    if (pay.getIdReservation() == res.getId()) {
                        totalPaye += pay.getMontantPaye();
                        WebExtensionStore.PaiementMeta meta = ext.getPaiementMeta(pay.getId());
                        paiementsList.add(JsonUtil.obj(
                                "id", pay.getId(),
                                "reference", pay.getReference(),
                                "montantPaye", pay.getMontantPaye(),
                                "datePaiement", pay.getDatePaiement().format(D_FMT),
                                "modePaiement", pay.getModePaiement().name(),
                                "statut", pay.getStatut().name(),
                                "operateur", meta != null ? meta.operateur : null,
                                "referenceTransaction", meta != null ? meta.referenceTransaction : null
                        ));
                    }
                }
            }

            Map<String, Object> devisMap = null;
            if (devis != null) {
                List<Map<String, Object>> lignes = new ArrayList<>();
                for (DetailDevis det : ds.getDetailsDevis()) {
                    if (det.getIdDevis() == devis.getId()) {
                        lignes.add(JsonUtil.obj(
                                "designation", det.getDesignation(),
                                "quantite", det.getQuantite(),
                                "prixUnitaire", det.getPrixUnitaire(),
                                "sousTotal", det.getMontant()
                        ));
                    }
                }
                devisMap = JsonUtil.obj(
                        "id", devis.getId(),
                        "reference", devis.getReference(),
                        "coutTransport", devis.getCoutTransport(),
                        "coutManutention", devis.getCoutManutention(),
                        "coutEmballage", devis.getCoutEmballage(),
                        "coutInstallation", devis.getCoutInstallation(),
                        "autresFrais", devis.getAutresFrais(),
                        "montantTotal", devis.getMontantTotal(),
                        "dateEmission", devis.getDateEmission().format(D_FMT),
                        "dateValidite", devis.getDateValidite().format(D_FMT),
                        "statut", devis.getStatut().name(),
                        "lignes", lignes
                );
            }

            Map<String, Object> prestMap = null;
            if (prest != null) {
                // Trouver le chauffeur affecté
                Transporteur chauffeur = ds.getAffectations().stream()
                        .filter(a -> a.getIdReservation() == res.getId()
                                && a.getTypeRessource() == Affectation.TypeRessource.TRANSPORTEUR)
                        .map(a -> ds.getTransporteurs().stream().filter(t -> t.getId() == a.getIdRessource()).findFirst().orElse(null))
                        .filter(Objects::nonNull)
                        .findFirst().orElse(null);

                // RG23 : position GPS visible uniquement si EN_PREPARATION ou EN_COURS
                WebExtensionStore.PositionGps gps = (prest.getEtat() == Prestation.EtatPrestation.EN_PREPARATION
                        || prest.getEtat() == Prestation.EtatPrestation.EN_COURS)
                        ? ext.getPositionGps(prest.getId()) : null;

                prestMap = JsonUtil.obj(
                        "id", prest.getId(),
                        "etat", prest.getEtat().name(),
                        "dateDebut", prest.getDateDebut().format(DT_FMT),
                        "dateFin", prest.getDateFin().format(DT_FMT),
                        "observations", prest.getObservations(),
                        "vehicule", ds.getVehiculeLabelById(prest.getIdVehicule()),
                        "chauffeurNom", chauffeur != null ? (chauffeur.getNom() + " " + chauffeur.getPrenom()).trim() : "Assignation en cours",
                        "chauffeurTel", chauffeur != null ? chauffeur.getTelephone() : "",
                        "codeConfirmation", ext.getOrCreatePin(prest.getId()),
                        "shareToken", ext.ensureShareToken(prest.getId()),
                        "positionGps", posToMap(gps)
                );
            }

            double montantDevis = devis != null ? devis.getMontantTotal() : 0;
            dossiers.add(JsonUtil.obj(
                    "id", d.getId(),
                    "reference", d.getReference(),
                    "adresseDepart", d.getAdresseDepart(),
                    "adresseArrivee", d.getAdresseArrivee(),
                    "dateSouhaitee", d.getDateSouhaitee().format(D_FMT),
                    "typeLogement", d.getTypeLogement(),
                    "descriptionBiens", d.getDescriptionBiens(),
                    "volumeEstimatif", d.getVolumeEstimatif(),
                    "servicesComplementaires", d.getServicesComplementaires(),
                    "observations", d.getObservations(),
                    "statut", d.getStatut().name(),
                    "dateCreation", d.getDateCreation().format(DT_FMT),
                    "geo", geoToMap(ext.getGeoDemande(d.getId())),
                    "devis", devisMap,
                    "reservation", res == null ? null : JsonUtil.obj(
                            "id", res.getId(),
                            "reference", res.getReference(),
                            "dateHeureDebut", res.getDateHeureDebut().format(DT_FMT),
                            "dateHeureFin", res.getDateHeureFin().format(DT_FMT),
                            "statut", res.getStatut().name()
                    ),
                    "prestation", prestMap,
                    "paiements", paiementsList,
                    "totalPaye", totalPaye,
                    "resteAPayer", Math.max(0, montantDevis - totalPaye)
            ));
        }

        List<Map<String, Object>> recs = new ArrayList<>();
        for (Reclamation rec : ds.getReclamations()) {
            if (rec.getIdClient() == clientId) {
                recs.add(JsonUtil.obj(
                        "id", rec.getId(),
                        "reference", rec.getReference(),
                        "idPrestation", rec.getIdPrestation(),
                        "description", rec.getDescription(),
                        "dateEnregistrement", rec.getDateEnregistrement().format(D_FMT),
                        "statut", rec.getStatut().name(),
                        "commentaireTraitement", rec.getCommentaireTraitement()
                ));
            }
        }

        sendJson(ex, 200, JsonUtil.obj(
                "client", clientToMap(client),
                "dossiers", dossiers,
                "reclamations", recs
        ));
    }

    private void handleClientCreateDemande(HttpExchange ex, int clientId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        String adresseDepart = trim(b.get("adresseDepart"));
        String adresseArrivee = trim(b.get("adresseArrivee"));
        String repereDepart = trim(b.get("repereDepart"));
        String repereArrivee = trim(b.get("repereArrivee"));
        String dateStr = trim(b.get("dateSouhaitee"));
        String typeLogement = trim(b.get("typeLogement"));
        String descriptionBiens = trim(b.get("descriptionBiens"));
        String services = trim(b.get("servicesComplementaires"));
        String observations = trim(b.get("observations"));

        ValidationUtil.exigerNonVide(adresseDepart, "adresseDepart");
        ValidationUtil.exigerNonVide(adresseArrivee, "adresseArrivee");
        ValidationUtil.exigerNonVide(dateStr, "dateSouhaitee");

        LocalDate dateSouhaitee = LocalDate.parse(dateStr);
        if (dateSouhaitee.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("La date souhaitée doit être aujourd'hui ou ultérieure (RG16).");
        }

        double latD = parseDouble(b.get("latDepart"), 5.3572);
        double lngD = parseDouble(b.get("lngDepart"), -3.9522);
        double latA = parseDouble(b.get("latArrivee"), 5.3235);
        double lngA = parseDouble(b.get("lngArrivee"), -4.0218);
        double volume = Math.max(1.0, parseDouble(b.get("volumeEstimatif"), 15.0));
        double distKm = WebExtensionStore.haversineKm(latD, lngD, latA, lngA);

        MockDataStore ds = MockDataStore.getInstance();
        int newId = ds.nextId();
        String ref = String.format("DEM-2026-%03d", newId);
        DemandeDemenagement dem = new DemandeDemenagement(
                newId, ref, clientId, adresseDepart, adresseArrivee,
                dateSouhaitee, typeLogement.isEmpty() ? "Appartement" : typeLogement,
                descriptionBiens, volume, services, observations,
                DemandeDemenagement.StatutDemande.NOUVELLE, LocalDateTime.now());

        WebExtensionStore.getInstance().setGeoDemande(newId,
                new WebExtensionStore.GeoDemande(latD, lngD, repereDepart, latA, lngA, repereArrivee, distKm));

        runOnFxSync(() -> {
            ds.getDemandes().add(0, dem);
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "Nouvelle commande web " + ref,
                    ds.getClientNameById(clientId) + " : " + adresseDepart + " → " + adresseArrivee + " (" + distKm + " km)",
                    false, LocalDateTime.now()));
            ds.logAction("CREATION_WEB", "DemandeDemenagement", newId,
                    "Demande web " + ref + " (" + distKm + " km, " + volume + " m3)");
        });

        sendJson(ex, 201, JsonUtil.obj(
                "id", newId,
                "reference", ref,
                "distanceKm", distKm,
                "message", "Votre demande " + ref + " a été transmise à l'équipe AllôCamion !"
        ));
    }

    private void handleClientDevisDecision(HttpExchange ex, int clientId, int devisId, boolean accept) throws IOException {
        MockDataStore ds = MockDataStore.getInstance();
        Devis devis = ds.getDevisList().stream().filter(dv -> dv.getId() == devisId).findFirst().orElse(null);
        if (devis == null || devis.getIdClient() != clientId) {
            throw new SecurityException("Devis introuvable ou non autorisé (RG18).");
        }
        if (devis.getStatut() != Devis.StatutDevis.EMIS) {
            throw new IllegalArgumentException("Ce devis ne peut plus être modifié (statut actuel : " + devis.getStatut() + ").");
        }
        if (accept && devis.getDateValidite().isBefore(LocalDate.now())) {
            runOnFxSync(() -> devis.setStatut(Devis.StatutDevis.EXPIRE));
            throw new IllegalArgumentException("Ce devis est expiré (RG17).");
        }

        DemandeDemenagement dem = ds.getDemandes().stream()
                .filter(d -> d.getId() == devis.getIdDemande()).findFirst().orElse(null);

        runOnFxSync(() -> {
            devis.setStatut(accept ? Devis.StatutDevis.ACCEPTE : Devis.StatutDevis.REFUSE);
            if (dem != null) {
                dem.setStatut(accept ? DemandeDemenagement.StatutDemande.ACCEPTEE : DemandeDemenagement.StatutDemande.REFUSEE);
            }
            if (accept && dem != null) {
                boolean hasRes = ds.getReservations().stream().anyMatch(r -> r.getIdDemande() == dem.getId());
                if (!hasRes) {
                    int resId = ds.nextId();
                    LocalDateTime start = dem.getDateSouhaitee().atTime(8, 0);
                    Reservation res = new Reservation(resId, String.format("RES-2026-%03d", resId),
                            dem.getId(), start, start.plusHours(6),
                            Reservation.StatutReservation.CONFIRMEE, LocalDateTime.now());
                    ds.getReservations().add(0, res);
                }
            }
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "Devis " + devis.getReference() + (accept ? " accepté !" : " refusé"),
                    ds.getClientNameById(clientId) + " a " + (accept ? "accepté" : "refusé")
                            + " le devis de " + Math.round(devis.getMontantTotal()) + " FCFA depuis le portail web.",
                    false, LocalDateTime.now()));
            ds.logAction(accept ? "VALIDATION_WEB" : "REFUS_WEB", "Devis", devis.getId(),
                    "Devis " + devis.getReference() + (accept ? " accepté" : " refusé") + " par le client");
        });

        sendJson(ex, 200, JsonUtil.obj(
                "statut", devis.getStatut().name(),
                "message", accept ? "Devis accepté ! Votre réservation est prête pour le paiement." : "Devis refusé."
        ));
    }

    private void handleClientPaiement(HttpExchange ex, int clientId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        int idReservation = (int) parseDouble(b.get("idReservation"), 0);
        String modeStr = trim(b.get("modePaiement")); // MOBILE_MONEY ou ESPECES
        String operateur = trim(b.get("operateur"));  // WAVE, ORANGE_MONEY, MTN_MOMO, MOOV_MONEY
        String typeMontant = trim(b.get("typeMontant")); // ACOMPTE_30, SOLDE, TOTAL
        String otp = trim(b.get("otp"));

        MockDataStore ds = MockDataStore.getInstance();
        Reservation res = ds.getReservations().stream().filter(r -> r.getId() == idReservation).findFirst().orElse(null);
        if (res == null) throw new IllegalArgumentException("Réservation introuvable.");
        DemandeDemenagement dem = ds.getDemandes().stream().filter(d -> d.getId() == res.getIdDemande()).findFirst().orElse(null);
        if (dem == null || dem.getIdClient() != clientId) {
            throw new SecurityException("Accès refusé à cette réservation (RG18).");
        }
        Devis devis = ds.getDevisList().stream().filter(dv -> dv.getIdDemande() == dem.getId()).findFirst().orElse(null);
        if (devis == null) throw new IllegalArgumentException("Aucun devis associé à cette réservation.");

        double dejaPaye = ds.getPaiements().stream()
                .filter(p -> p.getIdReservation() == res.getId())
                .mapToDouble(Paiement::getMontantPaye).sum();
        double reste = Math.max(0, devis.getMontantTotal() - dejaPaye);
        if (reste <= 0) throw new IllegalArgumentException("Cette réservation est déjà entièrement soldée (RG19).");

        // Montant verrouillé côté serveur (Sécurité anti-fraude)
        double montant;
        if ("ACOMPTE_30".equalsIgnoreCase(typeMontant)) {
            montant = Math.min(reste, Math.round(devis.getMontantTotal() * 0.30));
        } else {
            montant = reste;
        }

        Paiement.ModePaiement mode = "ESPECES".equalsIgnoreCase(modeStr)
                ? Paiement.ModePaiement.ESPECES : Paiement.ModePaiement.MOBILE_MONEY;

        if (mode == Paiement.ModePaiement.MOBILE_MONEY) {
            if (operateur.isEmpty()) operateur = "WAVE";
            if (otp.length() < 4) {
                throw new IllegalArgumentException("Veuillez saisir le code OTP de confirmation (ex. 123456).");
            }
        }

        Prestation prest = ds.getPrestations().stream()
                .filter(p -> p.getIdReservation() == res.getId()).findFirst().orElse(null);

        int newId = ds.nextId();
        String refPay = String.format("PAY-2026-%03d", newId);
        String refTx = mode == Paiement.ModePaiement.MOBILE_MONEY
                ? "SIM-" + operateur.toUpperCase(Locale.ROOT) + "-2026-" + newId
                : "CASH-DECL-" + newId;

        double nouveauTotal = dejaPaye + montant;
        Paiement.StatutPaiement statutPay = mode == Paiement.ModePaiement.ESPECES
                ? Paiement.StatutPaiement.NON_PAYE
                : (nouveauTotal >= devis.getMontantTotal() - 1
                        ? Paiement.StatutPaiement.PAYE : Paiement.StatutPaiement.PARTIELLEMENT_PAYE);

        Paiement paiement = new Paiement(
                newId, refPay, clientId, res.getId(),
                prest != null ? prest.getId() : null,
                montant, LocalDate.now(), mode, statutPay);

        WebExtensionStore.getInstance().setPaiementMeta(newId,
                new WebExtensionStore.PaiementMeta(mode == Paiement.ModePaiement.MOBILE_MONEY ? operateur : null, refTx, null));

        final String finalOp = operateur;
        runOnFxSync(() -> {
            ds.getPaiements().add(0, paiement);
            if (res.getStatut() == Reservation.StatutReservation.EN_ATTENTE) {
                res.setStatut(Reservation.StatutReservation.CONFIRMEE);
            }
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    (mode == Paiement.ModePaiement.MOBILE_MONEY ? "Paiement " + finalOp : "Paiement Espèces prévu") + " " + refPay,
                    ds.getClientNameById(clientId) + " — " + Math.round(montant) + " FCFA (" + refTx + ")",
                    false, LocalDateTime.now()));
            ds.logAction("PAIEMENT_WEB", "Paiement", newId,
                    refPay + " (" + mode.name() + " " + Math.round(montant) + " FCFA)");
        });

        sendJson(ex, 201, JsonUtil.obj(
                "reference", refPay,
                "referenceTransaction", refTx,
                "montantPaye", montant,
                "statut", statutPay.name(),
                "message", mode == Paiement.ModePaiement.MOBILE_MONEY
                        ? "Paiement Mobile Money confirmé ! Reçu " + refPay + " généré."
                        : "Paiement en espèces enregistré (à régler le jour du déménagement)."
        ));
    }

    private void handleClientCreateReclamation(HttpExchange ex, int clientId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        int idPrestation = (int) parseDouble(b.get("idPrestation"), 0);
        String description = trim(b.get("description"));
        ValidationUtil.exigerNonVide(description, "description");

        MockDataStore ds = MockDataStore.getInstance();
        Prestation prest = ds.getPrestations().stream().filter(p -> p.getId() == idPrestation).findFirst().orElse(null);
        if (prest == null || prest.getIdClient() != clientId) {
            throw new SecurityException("Prestation invalide ou non rattachée à votre compte (RG20).");
        }

        int newId = ds.nextId();
        String ref = String.format("REC-2026-%03d", newId);
        Reclamation rec = new Reclamation(newId, ref, clientId, idPrestation, description,
                LocalDate.now(), Reclamation.StatutReclamation.OUVERTE, "En attente de prise en charge.");

        runOnFxSync(() -> {
            ds.getReclamations().add(0, rec);
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "Nouvelle réclamation web " + ref,
                    ds.getClientNameById(clientId) + " : " + description,
                    false, LocalDateTime.now()));
            ds.logAction("RECLAMATION_WEB", "Reclamation", newId, ref + " créée depuis l'Espace Client");
        });

        sendJson(ex, 201, JsonUtil.obj("reference", ref, "message", "Réclamation " + ref + " transmise au service client."));
    }

    // =========================================================================
    // API APPLICATION ÉQUIPE TERRAIN (PWA — RG21, RG22, RG23)
    // =========================================================================
    private void handleTerrainApi(HttpExchange ex, String method, String path) throws IOException {
        WebExtensionStore.SessionInfo session = requireSession(ex, "TRANSPORTEUR", "MANUTENTIONNAIRE");

        if ("GET".equals(method) && "/api/terrain/missions".equals(path)) {
            handleTerrainMissions(ex, session);
        } else if ("PATCH".equals(method) && "/api/terrain/disponibilite".equals(path)) {
            handleTerrainDisponibilite(ex, session);
        } else if ("PATCH".equals(method) && path.matches("^/api/terrain/prestations/\\d+/etat$")) {
            int prestId = Integer.parseInt(path.split("/")[4]);
            handleTerrainChangeEtat(ex, session, prestId);
        } else if ("POST".equals(method) && path.matches("^/api/terrain/prestations/\\d+/position$")) {
            int prestId = Integer.parseInt(path.split("/")[4]);
            handleTerrainUpdateGps(ex, session, prestId);
        } else if ("POST".equals(method) && path.matches("^/api/terrain/prestations/\\d+/paiement-especes$")) {
            int prestId = Integer.parseInt(path.split("/")[4]);
            handleTerrainCash(ex, session, prestId);
        } else if ("POST".equals(method) && "/api/terrain/incidents".equals(path)) {
            handleTerrainIncident(ex, session);
        } else {
            sendJson(ex, 404, JsonUtil.obj("error", "Route terrain inconnue : " + path));
        }
    }

    private void handleTerrainMissions(HttpExchange ex, WebExtensionStore.SessionInfo session) throws IOException {
        MockDataStore ds = MockDataStore.getInstance();
        WebExtensionStore ext = WebExtensionStore.getInstance();

        Affectation.TypeRessource expectedType = "TRANSPORTEUR".equals(session.role)
                ? Affectation.TypeRessource.TRANSPORTEUR : Affectation.TypeRessource.MANUTENTIONNAIRE;

        // RG21 : uniquement les réservations affectées à cet agent
        Set<Integer> resIds = new HashSet<>();
        for (Affectation a : ds.getAffectations()) {
            if (a.getTypeRessource() == expectedType && a.getIdRessource() == session.userId) {
                resIds.add(a.getIdReservation());
            }
        }

        List<Map<String, Object>> missions = new ArrayList<>();
        for (Prestation p : ds.getPrestations()) {
            if (!resIds.contains(p.getIdReservation())) continue;
            Reservation r = ds.getReservations().stream().filter(x -> x.getId() == p.getIdReservation()).findFirst().orElse(null);
            DemandeDemenagement d = r == null ? null : ds.getDemandes().stream()
                    .filter(x -> x.getId() == r.getIdDemande()).findFirst().orElse(null);
            Client c = ds.getClients().stream().filter(x -> x.getId() == p.getIdClient()).findFirst().orElse(null);
            Devis dv = d == null ? null : ds.getDevisList().stream()
                    .filter(x -> x.getIdDemande() == d.getId()).findFirst().orElse(null);

            double totalPaye = ds.getPaiements().stream()
                    .filter(pay -> pay.getIdReservation() == p.getIdReservation()
                            && pay.getStatut() != Paiement.StatutPaiement.NON_PAYE)
                    .mapToDouble(Paiement::getMontantPaye).sum();
            double reste = dv != null ? Math.max(0, dv.getMontantTotal() - totalPaye) : 0;

            List<String> coequipiers = new ArrayList<>();
            for (Affectation a : ds.getAffectations()) {
                if (a.getIdReservation() == p.getIdReservation()) {
                    if (a.getTypeRessource() == Affectation.TypeRessource.TRANSPORTEUR) {
                        coequipiers.add("Chauffeur : " + ds.getTransporteurNameById(a.getIdRessource()));
                    } else if (a.getTypeRessource() == Affectation.TypeRessource.MANUTENTIONNAIRE) {
                        coequipiers.add("Manut. : " + ds.getManutentionnaireNameById(a.getIdRessource()));
                    }
                }
            }

            missions.add(JsonUtil.obj(
                    "idPrestation", p.getId(),
                    "idReservation", p.getIdReservation(),
                    "reference", d != null ? d.getReference() : "PREST-" + p.getId(),
                    "etat", p.getEtat().name(),
                    "dateDebut", p.getDateDebut().format(DT_FMT),
                    "dateFin", p.getDateFin().format(DT_FMT),
                    "clientNom", c != null ? fullName(c) : "Client",
                    "clientTel", c != null ? c.getTelephone() : "",
                    "adresseDepart", d != null ? d.getAdresseDepart() : "",
                    "adresseArrivee", d != null ? d.getAdresseArrivee() : "",
                    "typeLogement", d != null ? d.getTypeLogement() : "",
                    "volumeEstimatif", d != null ? d.getVolumeEstimatif() : 0,
                    "descriptionBiens", d != null ? d.getDescriptionBiens() : "",
                    "services", d != null ? d.getServicesComplementaires() : "",
                    "observations", p.getObservations(),
                    "vehicule", ds.getVehiculeLabelById(p.getIdVehicule()),
                    "coequipiers", coequipiers,
                    "resteAPayer", reste,
                    "geo", d != null ? geoToMap(ext.getGeoDemande(d.getId())) : null,
                    "positionGps", posToMap(ext.getPositionGps(p.getId()))
            ));
        }

        boolean dispo = false;
        if ("TRANSPORTEUR".equals(session.role)) {
            dispo = ds.getTransporteurs().stream().filter(t -> t.getId() == session.userId)
                    .map(t -> t.getDisponibilite() == Transporteur.StatutDisponibilite.DISPONIBLE)
                    .findFirst().orElse(false);
        } else {
            dispo = ds.getManutentionnaires().stream().filter(m -> m.getId() == session.userId)
                    .map(Manutentionnaire::isDisponible).findFirst().orElse(false);
        }

        sendJson(ex, 200, JsonUtil.obj(
                "role", session.role,
                "nom", session.displayName,
                "disponible", dispo,
                "missions", missions
        ));
    }

    private void handleTerrainDisponibilite(HttpExchange ex, WebExtensionStore.SessionInfo session) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        boolean dispo = "true".equalsIgnoreCase(b.get("disponible"));
        MockDataStore ds = MockDataStore.getInstance();
        runOnFxSync(() -> {
            if ("TRANSPORTEUR".equals(session.role)) {
                ds.getTransporteurs().stream().filter(t -> t.getId() == session.userId).findFirst()
                        .ifPresent(t -> t.setDisponibilite(dispo
                                ? Transporteur.StatutDisponibilite.DISPONIBLE
                                : Transporteur.StatutDisponibilite.INDISPONIBLE));
            } else {
                ds.getManutentionnaires().stream().filter(m -> m.getId() == session.userId).findFirst()
                        .ifPresent(m -> m.setDisponible(dispo));
            }
            ds.logAction("DISPONIBILITE_TERRAIN", session.role, session.userId,
                    session.displayName + " → " + (dispo ? "DISPONIBLE" : "INDISPONIBLE"));
        });
        sendJson(ex, 200, JsonUtil.obj("disponible", dispo));
    }

    private void handleTerrainChangeEtat(HttpExchange ex, WebExtensionStore.SessionInfo session, int prestId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        String etatStr = trim(b.get("etat"));
        String pin = trim(b.get("codeConfirmation"));

        MockDataStore ds = MockDataStore.getInstance();
        WebExtensionStore ext = WebExtensionStore.getInstance();
        Prestation p = ds.getPrestations().stream().filter(x -> x.getId() == prestId).findFirst().orElse(null);
        if (p == null) throw new IllegalArgumentException("Prestation introuvable.");

        Prestation.EtatPrestation next = Prestation.EtatPrestation.valueOf(etatStr);
        // RG11 : pas de retour arrière
        if (next.ordinal() < p.getEtat().ordinal() && next != Prestation.EtatPrestation.ANNULEE) {
            throw new IllegalArgumentException("Retour arrière interdit sur l'état de la prestation (RG11).");
        }
        // RG22 : PIN client obligatoire pour clôturer
        if (next == Prestation.EtatPrestation.TERMINEE) {
            String expectedPin = ext.getOrCreatePin(prestId);
            if (!expectedPin.equals(pin)) {
                throw new IllegalArgumentException("Code de confirmation client incorrect (RG22). Demandez le code à 6 chiffres au client.");
            }
        }

        runOnFxSync(() -> {
            p.setEtat(next);
            if (next == Prestation.EtatPrestation.TERMINEE || next == Prestation.EtatPrestation.ANNULEE) {
                ext.clearPositionGps(prestId); // RG23 : arrêt automatique GPS
            }
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "Prestation #" + prestId + " → " + next.name(),
                    "Mise à jour terrain par " + session.displayName,
                    false, LocalDateTime.now()));
            ds.logAction("AVANCEMENT_TERRAIN", "Prestation", prestId, "Statut → " + next.name());
        });

        sendJson(ex, 200, JsonUtil.obj("etat", next.name(), "message", "Statut mis à jour : " + next.name()));
    }

    private void handleTerrainUpdateGps(HttpExchange ex, WebExtensionStore.SessionInfo session, int prestId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        double lat = parseDouble(b.get("latitude"), 5.36);
        double lng = parseDouble(b.get("longitude"), -3.96);
        double vitesse = parseDouble(b.get("vitesseKmh"), 30.0);
        String phase = trim(b.get("phaseTrajet"));
        if (phase.isEmpty()) phase = "EN_ROUTE_ARRIVEE";

        WebExtensionStore.PositionGps pos = new WebExtensionStore.PositionGps(
                prestId, session.userId, lat, lng, vitesse, phase, LocalDateTime.now());
        WebExtensionStore.getInstance().setPositionGps(prestId, pos);
        sendJson(ex, 200, JsonUtil.obj("ok", true, "positionGps", posToMap(pos)));
    }

    private void handleTerrainCash(HttpExchange ex, WebExtensionStore.SessionInfo session, int prestId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        double montant = parseDouble(b.get("montant"), 0);
        ValidationUtil.exigerMontantPositif(montant, "montant");

        MockDataStore ds = MockDataStore.getInstance();
        Prestation p = ds.getPrestations().stream().filter(x -> x.getId() == prestId).findFirst().orElse(null);
        if (p == null) throw new IllegalArgumentException("Prestation introuvable.");

        int newId = ds.nextId();
        String refPay = String.format("PAY-2026-%03d", newId);
        Paiement pay = new Paiement(newId, refPay, p.getIdClient(), p.getIdReservation(), prestId,
                montant, LocalDate.now(), Paiement.ModePaiement.ESPECES, Paiement.StatutPaiement.PAYE);
        WebExtensionStore.getInstance().setPaiementMeta(newId,
                new WebExtensionStore.PaiementMeta(null, "CASH-TERRAIN-" + newId, session.userId));

        runOnFxSync(() -> {
            ds.getPaiements().add(0, pay);
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "Encaissement Espèces terrain " + refPay,
                    session.displayName + " a encaissé " + Math.round(montant) + " FCFA (Prestation #" + prestId + ").",
                    false, LocalDateTime.now()));
            ds.logAction("ENCAISSEMENT_TERRAIN", "Paiement", newId,
                    refPay + " (" + Math.round(montant) + " FCFA espèces par " + session.displayName + ")");
        });

        sendJson(ex, 201, JsonUtil.obj("reference", refPay, "message", "Encaissement de " + Math.round(montant) + " FCFA enregistré."));
    }

    private void handleTerrainIncident(HttpExchange ex, WebExtensionStore.SessionInfo session) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        String type = trim(b.get("type"));
        String details = trim(b.get("details"));
        ValidationUtil.exigerNonVide(details, "details");

        MockDataStore ds = MockDataStore.getInstance();
        runOnFxSync(() -> {
            ds.getNotifications().add(0, new Notification(
                    ds.nextId(), 1,
                    "INCIDENT TERRAIN : " + (type.isEmpty() ? "Alerte" : type),
                    session.displayName + " signale : " + details,
                    false, LocalDateTime.now()));
            ds.logAction("INCIDENT_TERRAIN", session.role, session.userId, type + " - " + details);
        });
        sendJson(ex, 201, JsonUtil.obj("message", "Incident transmis immédiatement au Responsable logistique !"));
    }

    // =========================================================================
    // FICHIERS STATIQUES (/web/* et /images/*)
    // =========================================================================
    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path == null || "/".equals(path)) path = "/index.html";
        if (path.contains("..")) {
            sendText(ex, 403, "Accès interdit");
            return;
        }

        String resourcePath = path.startsWith("/images/") ? path : "/web" + path;
        try (InputStream is = AlloCamionWebServer.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                sendText(ex, 404, "Fichier introuvable : " + path);
                return;
            }
            byte[] bytes = is.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", contentType(path));
            ex.getResponseHeaders().set("Cache-Control", "no-cache");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    // =========================================================================
    // HELPERS
    // =========================================================================
    private WebExtensionStore.SessionInfo requireSession(HttpExchange ex, String... allowedRoles) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        String token = (auth != null && auth.startsWith("Bearer ")) ? auth.substring(7).trim() : null;
        WebExtensionStore.SessionInfo s = WebExtensionStore.getInstance().getSession(token);
        if (s == null) throw new SecurityException("Authentification requise. Veuillez vous reconnecter.");
        for (String r : allowedRoles) {
            if (r.equals(s.role)) return s;
        }
        throw new SecurityException("Accès refusé pour le rôle " + s.role);
    }

    private void runOnFxSync(Runnable task) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RuntimeException> err = new AtomicReference<>();
        try {
            Platform.runLater(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    err.set(e);
                } finally {
                    latch.countDown();
                }
            });
            latch.await(5, TimeUnit.SECONDS);
        } catch (IllegalStateException notInitialized) {
            task.run();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        if (err.get() != null) throw err.get();
    }

    private static Map<String, Object> clientToMap(Client c) {
        return JsonUtil.obj(
                "id", c.getId(),
                "nom", c.getNom(),
                "prenom", c.getPrenom() == null ? "" : c.getPrenom(),
                "nomComplet", fullName(c),
                "telephone", c.getTelephone(),
                "email", c.getEmail(),
                "adresse", c.getAdresse(),
                "typeClient", c.getTypeClient().name()
        );
    }

    private static Map<String, Object> geoToMap(WebExtensionStore.GeoDemande g) {
        if (g == null) return null;
        return JsonUtil.obj(
                "latDepart", g.latDepart, "lngDepart", g.lngDepart, "repereDepart", g.repereDepart,
                "latArrivee", g.latArrivee, "lngArrivee", g.lngArrivee, "repereArrivee", g.repereArrivee,
                "distanceKm", g.distanceKm
        );
    }

    private static Map<String, Object> posToMap(WebExtensionStore.PositionGps p) {
        if (p == null) return null;
        return JsonUtil.obj(
                "latitude", p.latitude,
                "longitude", p.longitude,
                "vitesseKmh", p.vitesseKmh,
                "phaseTrajet", p.phaseTrajet,
                "horodatage", p.horodatage.format(DT_FMT)
        );
    }

    private static String fullName(Client c) {
        return (c.getNom() + (c.getPrenom() != null && !c.getPrenom().isBlank() ? " " + c.getPrenom() : "")).trim();
    }

    private static String normalizePhone(String raw) {
        if (raw == null) return "";
        String clean = raw.replaceAll("[\\s.-]", "");
        if (clean.startsWith("+225")) clean = clean.substring(4);
        else if (clean.startsWith("00225")) clean = clean.substring(5);
        return clean;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static double parseDouble(String s, double def) {
        if (s == null || s.isBlank()) return def;
        try {
            return Double.parseDouble(s.replace(",", ".").trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void addCorsHeaders(Headers h) {
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private static void sendJson(HttpExchange ex, int status, Object data) throws IOException {
        byte[] bytes = JsonUtil.toJson(data).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendText(HttpExchange ex, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css")) return "text/css; charset=UTF-8";
        if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (path.endsWith(".json")) return "application/json; charset=UTF-8";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    /** Permet aussi de lancer uniquement le serveur web en mode autonome pour les tests. */
    public static void main(String[] args) {
        AlloCamionWebServer.getInstance().start();
    }
}
