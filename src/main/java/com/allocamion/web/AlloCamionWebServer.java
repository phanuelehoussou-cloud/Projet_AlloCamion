package com.allocamion.web;

import com.allocamion.model.*;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.DaoException;
import com.allocamion.util.RegleGestionException;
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
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Serveur HTTP & API REST intégré pour l'écosystème Web ALLÔCAMION
 * (Site Vitrine, Espace Client, App Client PWA 12 écrans, App Équipe Terrain PWA & Suivi GPS).
 * Persiste intégralement ses données dans PostgreSQL via {@link MockDataStore} et se synchronise
 * en temps réel avec le Back-Office JavaFX.
 */
public final class AlloCamionWebServer {

    private static final int DEFAULT_PORT = 8080;
    private static final long READ_REFRESH_COOLDOWN_MS = 2_000L;
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter D_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static AlloCamionWebServer instance;
    private HttpServer server;
    private ExecutorService executor;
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
        WebExtensionStore.getInstance().loadFromDatabase();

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
        executor = Executors.newFixedThreadPool(8, r -> {
            Thread t = new Thread(r, "allocamion-web-http");
            t.setDaemon(true);
            return t;
        });
        server.setExecutor(executor);
        server.start();
        System.out.println("[AlloCamionWeb] Portail Client : http://localhost:" + port + "/");
        System.out.println("[AlloCamionWeb] App Client PWA : http://localhost:" + port + "/app.html");
        System.out.println("[AlloCamionWeb] App Terrain PWA : http://localhost:" + port + "/terrain.html");
        System.out.println("[AlloCamionWeb] Backend PostgreSQL : "
                + (MockDataStore.getInstance().isPostgresConnected() ? "CONNECTÉ (" + MockDataStore.getInstance().getDatabaseUrl() + ")" : "HORS LIGNE"));
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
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
        } catch (RegleGestionException rge) {
            sendJson(ex, 400, JsonUtil.obj("error", rge.getMessage(), "code", rge.getCodeRegle().name()));
        } catch (IllegalArgumentException iae) {
            sendJson(ex, 400, JsonUtil.obj("error", iae.getMessage()));
        } catch (AccesRefuseException are) {
            sendJson(ex, 403, JsonUtil.obj("error", are.getMessage()));
        } catch (SecurityException se) {
            sendJson(ex, 403, JsonUtil.obj("error", se.getMessage()));
        } catch (DaoException de) {
            sendJson(ex, 503, JsonUtil.obj("error", de.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(ex, 500, JsonUtil.obj("error", "Erreur serveur : " + e.getMessage()));
        }
    }

    // --- Public Info (Vitrine + Tarifs) ---
    private void handlePublicInfo(HttpExchange ex) throws IOException {
        MockDataStore ds = MockDataStore.getInstance();
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        List<Map<String, Object>> tarifs = new ArrayList<>();
        for (MockDataStore.TarifCatalogue t : new ArrayList<>(ds.getTarifsCatalogue())) {
            tarifs.add(JsonUtil.obj(
                    "code", t.getCode(),
                    "libelle", t.getLibelle(),
                    "categorie", t.getCategorie(),
                    "unite", t.getUnite(),
                    "prixUnitaire", t.getPrixUnitaire()
            ));
        }
        sendJson(ex, 200, JsonUtil.obj(
                "entreprise", ds.getParametreValeur("ENTREPRISE_NOM", "ALLÔCAMION CI"),
                "devise", ds.getParametreValeur("DEVISE", "FCFA"),
                "telephoneSupport", ds.getParametreValeur("TELEPHONE_SUPPORT", "+225 27 22 00 11 22"),
                "whatsapp", "+225 07 08 11 22 33",
                "postgresConnected", ds.isPostgresConnected(),
                "nbVehicules", ds.getVehicules().size(),
                "nbClients", ds.getClients().size(),
                "nbPrestationsTerminees", new ArrayList<>(ds.getPrestations()).stream()
                        .filter(p -> p.getEtat() == Prestation.EtatPrestation.TERMINEE).count() + 148,
                "tarifs", tarifs
        ));
    }

    // --- Public Shared GPS Tracking (WhatsApp link) ---
    private void handlePublicSuivi(HttpExchange ex, String shareToken) throws IOException {
        WebExtensionStore ext = WebExtensionStore.getInstance();
        MockDataStore ds = MockDataStore.getInstance();
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        Integer idPrestation = ext.findPrestationByShareToken(shareToken);
        if (idPrestation == null) {
            sendJson(ex, 404, JsonUtil.obj("error", "Lien de suivi invalide ou expiré."));
            return;
        }
        Prestation p = new ArrayList<>(ds.getPrestations()).stream()
                .filter(x -> x.getId() == idPrestation).findFirst().orElse(null);
        if (p == null) {
            sendJson(ex, 404, JsonUtil.obj("error", "Prestation introuvable."));
            return;
        }
        Reservation r = new ArrayList<>(ds.getReservations()).stream()
                .filter(x -> x.getId() == p.getIdReservation()).findFirst().orElse(null);
        DemandeDemenagement d = r == null ? null : new ArrayList<>(ds.getDemandes()).stream()
                .filter(x -> x.getId() == r.getIdDemande()).findFirst().orElse(null);
        WebExtensionStore.GeoDemande geo = d == null ? null : ext.getGeoDemande(d.getId());
        WebExtensionStore.PositionGps pos = (p.getEtat() == Prestation.EtatPrestation.EN_PREPARATION
                || p.getEtat() == Prestation.EtatPrestation.EN_COURS)
                ? ext.getPositionGps(p.getId()) : null;

        sendJson(ex, 200, JsonUtil.obj(
                "reference", d != null ? d.getReference() : "PREST-" + p.getId(),
                "etat", p.getEtat().name(),
                "adresseDepart", d != null ? safeStr(d.getAdresseDepart()) : "",
                "adresseArrivee", d != null ? safeStr(d.getAdresseArrivee()) : "",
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
        if (typeClient == Client.TypeClient.PARTICULIER) {
            ValidationUtil.exigerNonVide(prenom, "prenom");
        }

        MockDataStore ds = MockDataStore.getInstance();
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        // RG15 : Unicité email et téléphone
        boolean dup = new ArrayList<>(ds.getClients()).stream().anyMatch(c ->
                (c.getEmail() != null && email.equalsIgnoreCase(c.getEmail()))
                        || telephone.equals(normalizePhone(c.getTelephone())));
        if (dup) {
            throw new IllegalArgumentException("Un compte existe déjà avec cet email ou ce numéro de téléphone (RG15).");
        }

        Client toSave = new Client(0, nom.toUpperCase(Locale.ROOT), prenom, telephone, email,
                adresse, typeClient, LocalDate.now());

        AtomicReference<Client> savedRef = new AtomicReference<>();
        runOnFxSync(() -> {
            Client saved = ds.ajouterClient(toSave);
            savedRef.set(saved);
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "Nouveau client web : " + fullName(saved),
                    "Inscription depuis le portail web (" + telephone + ").");
            ds.logAction("INSCRIPTION_WEB", "Client", saved.getId(), "Compte web créé : " + fullName(saved));
        });

        Client saved = savedRef.get();
        WebExtensionStore.getInstance().setClientPassword(saved.getId(), motDePasse);
        String token = WebExtensionStore.getInstance().createSession("CLIENT", saved.getId(), fullName(saved));
        sendJson(ex, 201, JsonUtil.obj(
                "token", token,
                "client", clientToMap(saved)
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
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        Client client = new ArrayList<>(ds.getClients()).stream()
                .filter(c -> (c.getEmail() != null && identifiant.equalsIgnoreCase(c.getEmail()))
                        || (!normPhone.isEmpty() && normPhone.equals(normalizePhone(c.getTelephone()))))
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
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);
        WebExtensionStore ext = WebExtensionStore.getInstance();

        // 1. Chercher parmi les Transporteurs (Chauffeurs)
        Transporteur t = new ArrayList<>(ds.getTransporteurs()).stream()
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
            String name = (t.getNom() + " " + safeStr(t.getPrenom())).trim();
            String token = ext.createSession("TRANSPORTEUR", t.getId(), name);
            sendJson(ex, 200, JsonUtil.obj(
                    "token", token,
                    "role", "TRANSPORTEUR",
                    "profil", JsonUtil.obj(
                            "id", t.getId(),
                            "nom", name,
                            "telephone", safeStr(t.getTelephone()),
                            "permis", safeStr(t.getNumeroPermis()),
                            "disponible", t.getDisponibilite() == Transporteur.StatutDisponibilite.DISPONIBLE
                    )
            ));
            return;
        }

        // 2. Chercher parmi les Manutentionnaires
        Manutentionnaire m = new ArrayList<>(ds.getManutentionnaires()).stream()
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
            String name = (m.getNom() + " " + safeStr(m.getPrenom())).trim();
            String token = ext.createSession("MANUTENTIONNAIRE", m.getId(), name);
            sendJson(ex, 200, JsonUtil.obj(
                    "token", token,
                    "role", "MANUTENTIONNAIRE",
                    "profil", JsonUtil.obj(
                            "id", m.getId(),
                            "nom", name,
                            "telephone", safeStr(m.getTelephone()),
                            "competences", safeStr(m.getCompetences()),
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
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);
        WebExtensionStore ext = WebExtensionStore.getInstance();

        List<Client> allClients = new ArrayList<>(ds.getClients());
        List<DemandeDemenagement> allDemandes = new ArrayList<>(ds.getDemandes());
        List<Devis> allDevis = new ArrayList<>(ds.getDevisList());
        List<DetailDevis> allDetails = new ArrayList<>(ds.getDetailsDevis());
        List<Reservation> allReservations = new ArrayList<>(ds.getReservations());
        List<Prestation> allPrestations = new ArrayList<>(ds.getPrestations());
        List<Paiement> allPaiements = new ArrayList<>(ds.getPaiements());
        List<Affectation> allAffectations = new ArrayList<>(ds.getAffectations());
        List<Transporteur> allTransporteurs = new ArrayList<>(ds.getTransporteurs());
        List<Reclamation> allReclamations = new ArrayList<>(ds.getReclamations());

        Client client = allClients.stream().filter(c -> c.getId() == clientId).findFirst().orElse(null);
        if (client == null) {
            sendJson(ex, 404, JsonUtil.obj("error", "Client introuvable."));
            return;
        }

        List<Map<String, Object>> dossiers = new ArrayList<>();
        for (DemandeDemenagement d : allDemandes) {
            if (d.getIdClient() != clientId) continue;

            Devis devis = allDevis.stream()
                    .filter(dv -> dv.getIdDemande() == d.getId()).findFirst().orElse(null);
            Reservation res = allReservations.stream()
                    .filter(r -> r.getIdDemande() == d.getId() && r.getStatut() != Reservation.StatutReservation.ANNULEE)
                    .findFirst()
                    .orElseGet(() -> allReservations.stream()
                            .filter(r -> r.getIdDemande() == d.getId()).findFirst().orElse(null));
            Prestation prest = res == null ? null : allPrestations.stream()
                    .filter(p -> p.getIdReservation() == res.getId()).findFirst().orElse(null);

            List<Map<String, Object>> paiementsList = new ArrayList<>();
            double totalPaye = 0;
            if (res != null) {
                for (Paiement pay : allPaiements) {
                    if (pay.getIdReservation() == res.getId()) {
                        if (pay.getStatut() != Paiement.StatutPaiement.NON_PAYE) {
                            totalPaye += pay.getMontantPaye();
                        }
                        WebExtensionStore.PaiementMeta meta = ext.getPaiementMeta(pay.getId());
                        paiementsList.add(JsonUtil.obj(
                                "id", pay.getId(),
                                "reference", safeStr(pay.getReference()),
                                "montantPaye", pay.getMontantPaye(),
                                "datePaiement", fmtDate(pay.getDatePaiement()),
                                "modePaiement", pay.getModePaiement() != null ? pay.getModePaiement().name() : "",
                                "statut", pay.getStatut() != null ? pay.getStatut().name() : "",
                                "operateur", meta != null ? meta.operateur : null,
                                "referenceTransaction", meta != null ? meta.referenceTransaction : null
                        ));
                    }
                }
            }

            Map<String, Object> devisMap = null;
            if (devis != null) {
                List<Map<String, Object>> lignes = new ArrayList<>();
                for (DetailDevis det : allDetails) {
                    if (det.getIdDevis() == devis.getId()) {
                        lignes.add(JsonUtil.obj(
                                "designation", safeStr(det.getDesignation()),
                                "quantite", det.getQuantite(),
                                "prixUnitaire", det.getPrixUnitaire(),
                                "sousTotal", det.getMontant()
                        ));
                    }
                }
                devisMap = JsonUtil.obj(
                        "id", devis.getId(),
                        "reference", safeStr(devis.getReference()),
                        "coutTransport", devis.getCoutTransport(),
                        "coutManutention", devis.getCoutManutention(),
                        "coutEmballage", devis.getCoutEmballage(),
                        "coutInstallation", devis.getCoutInstallation(),
                        "autresFrais", devis.getAutresFrais(),
                        "montantTotal", devis.getMontantTotal(),
                        "dateEmission", fmtDate(devis.getDateEmission()),
                        "dateValidite", fmtDate(devis.getDateValidite()),
                        "statut", devis.getStatut() != null ? devis.getStatut().name() : "",
                        "lignes", lignes
                );
            }

            Map<String, Object> prestMap = null;
            if (prest != null) {
                Transporteur chauffeur = allAffectations.stream()
                        .filter(a -> a.getIdReservation() == res.getId()
                                && a.getTypeRessource() == Affectation.TypeRessource.TRANSPORTEUR)
                        .map(a -> allTransporteurs.stream().filter(t -> t.getId() == a.getIdRessource()).findFirst().orElse(null))
                        .filter(Objects::nonNull)
                        .findFirst().orElse(null);

                // RG23 : position GPS visible uniquement si EN_PREPARATION ou EN_COURS
                WebExtensionStore.PositionGps gps = (prest.getEtat() == Prestation.EtatPrestation.EN_PREPARATION
                        || prest.getEtat() == Prestation.EtatPrestation.EN_COURS)
                        ? ext.getPositionGps(prest.getId()) : null;

                prestMap = JsonUtil.obj(
                        "id", prest.getId(),
                        "etat", prest.getEtat() != null ? prest.getEtat().name() : "",
                        "dateDebut", fmtDateTime(prest.getDateDebut()),
                        "dateFin", fmtDateTime(prest.getDateFin()),
                        "observations", safeStr(prest.getObservations()),
                        "vehicule", ds.getVehiculeLabelById(prest.getIdVehicule()),
                        "chauffeurNom", chauffeur != null ? (chauffeur.getNom() + " " + safeStr(chauffeur.getPrenom())).trim() : "Assignation en cours",
                        "chauffeurTel", chauffeur != null ? safeStr(chauffeur.getTelephone()) : "",
                        "codeConfirmation", ext.getOrCreatePin(prest.getId()),
                        "shareToken", ext.ensureShareToken(prest.getId()),
                        "positionGps", posToMap(gps)
                );
            }

            double montantDevis = devis != null ? devis.getMontantTotal() : 0;
            dossiers.add(JsonUtil.obj(
                    "id", d.getId(),
                    "reference", safeStr(d.getReference()),
                    "adresseDepart", safeStr(d.getAdresseDepart()),
                    "adresseArrivee", safeStr(d.getAdresseArrivee()),
                    "dateSouhaitee", fmtDate(d.getDateSouhaitee()),
                    "typeLogement", safeStr(d.getTypeLogement()),
                    "descriptionBiens", safeStr(d.getDescriptionBiens()),
                    "volumeEstimatif", d.getVolumeEstimatif(),
                    "servicesComplementaires", safeStr(d.getServicesComplementaires()),
                    "observations", safeStr(d.getObservations()),
                    "statut", d.getStatut() != null ? d.getStatut().name() : "",
                    "dateCreation", fmtDateTime(d.getDateCreation()),
                    "geo", geoToMap(ext.getGeoDemande(d.getId())),
                    "devis", devisMap,
                    "reservation", res == null ? null : JsonUtil.obj(
                            "id", res.getId(),
                            "reference", safeStr(res.getReference()),
                            "dateHeureDebut", fmtDateTime(res.getDateHeureDebut()),
                            "dateHeureFin", fmtDateTime(res.getDateHeureFin()),
                            "statut", res.getStatut() != null ? res.getStatut().name() : ""
                    ),
                    "prestation", prestMap,
                    "paiements", paiementsList,
                    "totalPaye", totalPaye,
                    "resteAPayer", Math.max(0, montantDevis - totalPaye)
            ));
        }

        List<Map<String, Object>> recs = new ArrayList<>();
        for (Reclamation rec : allReclamations) {
            if (rec.getIdClient() == clientId) {
                recs.add(JsonUtil.obj(
                        "id", rec.getId(),
                        "reference", safeStr(rec.getReference()),
                        "idPrestation", rec.getIdPrestation(),
                        "description", safeStr(rec.getDescription()),
                        "dateEnregistrement", fmtDate(rec.getDateEnregistrement()),
                        "statut", rec.getStatut() != null ? rec.getStatut().name() : "",
                        "commentaireTraitement", safeStr(rec.getCommentaireTraitement())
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

        LocalDate dateSouhaitee;
        try {
            dateSouhaitee = LocalDate.parse(dateStr);
        } catch (DateTimeParseException dtpe) {
            throw new ValidationException("dateSouhaitee", "Format de date invalide (AAAA-MM-JJ attendu).");
        }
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
        DemandeDemenagement toSave = new DemandeDemenagement(
                0, null, clientId, adresseDepart, adresseArrivee,
                dateSouhaitee, typeLogement.isEmpty() ? "Appartement" : typeLogement,
                descriptionBiens, volume, services, observations,
                DemandeDemenagement.StatutDemande.NOUVELLE, null);

        AtomicReference<DemandeDemenagement> savedRef = new AtomicReference<>();
        runOnFxSync(() -> {
            DemandeDemenagement saved = ds.ajouterDemande(toSave);
            savedRef.set(saved);
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "Nouvelle commande web " + saved.getReference(),
                    ds.getClientNameById(clientId) + " : " + adresseDepart + " -> " + adresseArrivee + " (" + distKm + " km)");
            ds.logAction("CREATION_WEB", "DemandeDemenagement", saved.getId(),
                    "Demande web " + saved.getReference() + " (" + distKm + " km, " + volume + " m3)");
        });

        DemandeDemenagement saved = savedRef.get();
        WebExtensionStore.getInstance().setGeoDemande(saved.getId(),
                new WebExtensionStore.GeoDemande(latD, lngD, repereDepart, latA, lngA, repereArrivee, distKm));

        sendJson(ex, 201, JsonUtil.obj(
                "id", saved.getId(),
                "reference", saved.getReference(),
                "distanceKm", distKm,
                "message", "Votre demande " + saved.getReference() + " a été transmise à l'équipe AllôCamion !"
        ));
    }

    private void handleClientDevisDecision(HttpExchange ex, int clientId, int devisId, boolean accept) throws IOException {
        MockDataStore ds = MockDataStore.getInstance();
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        Devis devis = new ArrayList<>(ds.getDevisList()).stream()
                .filter(dv -> dv.getId() == devisId).findFirst().orElse(null);
        if (devis == null || devis.getIdClient() != clientId) {
            throw new SecurityException("Devis introuvable ou non autorisé (RG18).");
        }
        if (devis.getStatut() != Devis.StatutDevis.EMIS) {
            throw new IllegalArgumentException("Ce devis ne peut plus être modifié (statut actuel : " + devis.getStatut() + ").");
        }
        if (accept && devis.getDateValidite() != null && devis.getDateValidite().isBefore(LocalDate.now())) {
            // DevisService.accepter() marquera aussi le devis EXPIRE en PostgreSQL avant de lever ValidationException
            runOnFxSync(() -> ds.accepterDevis(devis));
            throw new IllegalArgumentException("Ce devis est expiré (RG17).");
        }

        DemandeDemenagement dem = new ArrayList<>(ds.getDemandes()).stream()
                .filter(d -> d.getId() == devis.getIdDemande()).findFirst().orElse(null);

        runOnFxSync(() -> {
            if (accept) {
                ds.accepterDevis(devis);
                if (dem != null) {
                    Reservation existingRes = ds.getReservations().stream()
                            .filter(r -> r.getIdDemande() == dem.getId()
                                    && r.getStatut() != Reservation.StatutReservation.ANNULEE)
                            .findFirst().orElse(null);
                    if (existingRes == null) {
                        LocalDate dateBase = dem.getDateSouhaitee() != null ? dem.getDateSouhaitee() : LocalDate.now().plusDays(1);
                        LocalDateTime start = dateBase.atTime(8, 0);
                        Reservation res = new Reservation(0, null,
                                dem.getId(), start, start.plusHours(6),
                                Reservation.StatutReservation.CONFIRMEE, null);
                        ds.ajouterReservation(res);
                    } else if (existingRes.getStatut() == Reservation.StatutReservation.EN_ATTENTE) {
                        ds.confirmerReservation(existingRes);
                    }
                }
            } else {
                ds.refuserDevis(devis);
            }
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "Devis " + devis.getReference() + (accept ? " accepté !" : " refusé"),
                    ds.getClientNameById(clientId) + " a " + (accept ? "accepté" : "refusé")
                            + " le devis de " + Math.round(devis.getMontantTotal()) + " FCFA depuis le portail web.");
            ds.logAction(accept ? "VALIDATION_WEB" : "REFUS_WEB", "Devis", devis.getId(),
                    "Devis " + devis.getReference() + (accept ? " accepté" : " refusé") + " par le client");
        });

        sendJson(ex, 200, JsonUtil.obj(
                "statut", accept ? Devis.StatutDevis.ACCEPTE.name() : Devis.StatutDevis.REFUSE.name(),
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
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        Reservation res = new ArrayList<>(ds.getReservations()).stream()
                .filter(r -> r.getId() == idReservation).findFirst().orElse(null);
        if (res == null) throw new IllegalArgumentException("Réservation introuvable.");
        DemandeDemenagement dem = new ArrayList<>(ds.getDemandes()).stream()
                .filter(d -> d.getId() == res.getIdDemande()).findFirst().orElse(null);
        if (dem == null || dem.getIdClient() != clientId) {
            throw new SecurityException("Accès refusé à cette réservation (RG18).");
        }
        Devis devis = new ArrayList<>(ds.getDevisList()).stream()
                .filter(dv -> dv.getIdDemande() == dem.getId()).findFirst().orElse(null);
        if (devis == null) throw new IllegalArgumentException("Aucun devis associé à cette réservation.");

        double dejaPaye = new ArrayList<>(ds.getPaiements()).stream()
                .filter(p -> p.getIdReservation() == res.getId()
                        && p.getStatut() != Paiement.StatutPaiement.NON_PAYE)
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

        Prestation prest = new ArrayList<>(ds.getPrestations()).stream()
                .filter(p -> p.getIdReservation() == res.getId()).findFirst().orElse(null);

        Paiement.StatutPaiement initialStatut = mode == Paiement.ModePaiement.ESPECES
                ? Paiement.StatutPaiement.NON_PAYE
                : null; // Calculé automatiquement par PaiementService (PAYE / PARTIELLEMENT_PAYE)

        Paiement toSave = new Paiement(
                0, null, clientId, res.getId(),
                prest != null ? prest.getId() : null,
                montant, LocalDate.now(), mode, initialStatut);

        final String finalOp = operateur;
        AtomicReference<Paiement> savedRef = new AtomicReference<>();
        AtomicReference<String> refTxRef = new AtomicReference<>();

        runOnFxSync(() -> {
            Paiement saved;
            if (mode == Paiement.ModePaiement.ESPECES) {
                // Si une déclaration espèces NON_PAYE existe déjà pour cette réservation, la mettre à jour
                Paiement existingDecl = ds.getPaiements().stream()
                        .filter(p -> p.getIdReservation() == res.getId()
                                && p.getModePaiement() == Paiement.ModePaiement.ESPECES
                                && p.getStatut() == Paiement.StatutPaiement.NON_PAYE)
                        .findFirst().orElse(null);
                if (existingDecl != null) {
                    existingDecl.setMontantPaye(montant);
                    existingDecl.setDatePaiement(LocalDate.now());
                    if (prest != null) existingDecl.setIdPrestation(prest.getId());
                    ds.modifierPaiement(existingDecl);
                    saved = existingDecl;
                } else {
                    saved = ds.enregistrerPaiement(toSave);
                }
            } else {
                saved = ds.enregistrerPaiement(toSave);
            }
            savedRef.set(saved);

            String refTx = mode == Paiement.ModePaiement.MOBILE_MONEY
                    ? "SIM-" + finalOp.toUpperCase(Locale.ROOT) + "-" + LocalDate.now().getYear() + "-" + saved.getId()
                    : "CASH-DECL-" + saved.getId();
            refTxRef.set(refTx);

            if (res.getStatut() == Reservation.StatutReservation.EN_ATTENTE
                    && dem.getStatut() == DemandeDemenagement.StatutDemande.ACCEPTEE) {
                ds.confirmerReservation(res);
            }
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    (mode == Paiement.ModePaiement.MOBILE_MONEY ? "Paiement " + finalOp : "Paiement Espèces prévu") + " " + saved.getReference(),
                    ds.getClientNameById(clientId) + " - " + Math.round(montant) + " FCFA (" + refTx + ")");
            ds.logAction("PAIEMENT_WEB", "Paiement", saved.getId(),
                    saved.getReference() + " (" + mode.name() + " " + Math.round(montant) + " FCFA)");
        });

        Paiement saved = savedRef.get();
        String refTx = refTxRef.get();
        WebExtensionStore.getInstance().setPaiementMeta(saved.getId(),
                new WebExtensionStore.PaiementMeta(mode == Paiement.ModePaiement.MOBILE_MONEY ? finalOp : null, refTx, null));

        sendJson(ex, 201, JsonUtil.obj(
                "id", saved.getId(),
                "reference", saved.getReference(),
                "referenceTransaction", refTx,
                "montantPaye", saved.getMontantPaye(),
                "statut", saved.getStatut().name(),
                "message", mode == Paiement.ModePaiement.MOBILE_MONEY
                        ? "Paiement Mobile Money confirmé ! Reçu " + saved.getReference() + " généré."
                        : "Paiement en espèces enregistré (à régler le jour du déménagement)."
        ));
    }

    private void handleClientCreateReclamation(HttpExchange ex, int clientId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        int idPrestation = (int) parseDouble(b.get("idPrestation"), 0);
        String description = trim(b.get("description"));
        ValidationUtil.exigerNonVide(description, "description");

        MockDataStore ds = MockDataStore.getInstance();
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        Prestation prest = new ArrayList<>(ds.getPrestations()).stream()
                .filter(p -> p.getId() == idPrestation).findFirst().orElse(null);
        if (prest == null || prest.getIdClient() != clientId) {
            throw new SecurityException("Prestation invalide ou non rattachée à votre compte (RG20).");
        }

        Reclamation toSave = new Reclamation(0, null, clientId, idPrestation, description,
                LocalDate.now(), Reclamation.StatutReclamation.OUVERTE, "En attente de prise en charge.");

        AtomicReference<Reclamation> savedRef = new AtomicReference<>();
        runOnFxSync(() -> {
            Reclamation saved = ds.ajouterReclamation(toSave);
            savedRef.set(saved);
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "Nouvelle réclamation web " + saved.getReference(),
                    ds.getClientNameById(clientId) + " : " + description);
            ds.logAction("RECLAMATION_WEB", "Reclamation", saved.getId(),
                    saved.getReference() + " créée depuis l'Espace Client");
        });

        Reclamation saved = savedRef.get();
        sendJson(ex, 201, JsonUtil.obj(
                "id", saved.getId(),
                "reference", saved.getReference(),
                "message", "Réclamation " + saved.getReference() + " transmise au service client."
        ));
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
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);
        WebExtensionStore ext = WebExtensionStore.getInstance();

        List<Affectation> allAffectations = new ArrayList<>(ds.getAffectations());
        List<Prestation> allPrestations = new ArrayList<>(ds.getPrestations());
        List<Reservation> allReservations = new ArrayList<>(ds.getReservations());
        List<DemandeDemenagement> allDemandes = new ArrayList<>(ds.getDemandes());
        List<Client> allClients = new ArrayList<>(ds.getClients());
        List<Devis> allDevis = new ArrayList<>(ds.getDevisList());
        List<Paiement> allPaiements = new ArrayList<>(ds.getPaiements());

        Affectation.TypeRessource expectedType = "TRANSPORTEUR".equals(session.role)
                ? Affectation.TypeRessource.TRANSPORTEUR : Affectation.TypeRessource.MANUTENTIONNAIRE;

        // RG21 : uniquement les réservations affectées à cet agent
        Set<Integer> resIds = new HashSet<>();
        for (Affectation a : allAffectations) {
            if (a.getTypeRessource() == expectedType && a.getIdRessource() == session.userId) {
                resIds.add(a.getIdReservation());
            }
        }

        List<Map<String, Object>> missions = new ArrayList<>();
        for (Prestation p : allPrestations) {
            if (!resIds.contains(p.getIdReservation())) continue;
            Reservation r = allReservations.stream().filter(x -> x.getId() == p.getIdReservation()).findFirst().orElse(null);
            DemandeDemenagement d = r == null ? null : allDemandes.stream()
                    .filter(x -> x.getId() == r.getIdDemande()).findFirst().orElse(null);
            Client c = allClients.stream().filter(x -> x.getId() == p.getIdClient()).findFirst().orElse(null);
            Devis dv = d == null ? null : allDevis.stream()
                    .filter(x -> x.getIdDemande() == d.getId()).findFirst().orElse(null);

            double totalPaye = allPaiements.stream()
                    .filter(pay -> pay.getIdReservation() == p.getIdReservation()
                            && pay.getStatut() != Paiement.StatutPaiement.NON_PAYE)
                    .mapToDouble(Paiement::getMontantPaye).sum();
            double reste = dv != null ? Math.max(0, dv.getMontantTotal() - totalPaye) : 0;

            List<String> coequipiers = new ArrayList<>();
            for (Affectation a : allAffectations) {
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
                    "reference", d != null ? safeStr(d.getReference()) : "PREST-" + p.getId(),
                    "etat", p.getEtat() != null ? p.getEtat().name() : "",
                    "dateDebut", fmtDateTime(p.getDateDebut()),
                    "dateFin", fmtDateTime(p.getDateFin()),
                    "clientNom", c != null ? fullName(c) : "Client",
                    "clientTel", c != null ? safeStr(c.getTelephone()) : "",
                    "adresseDepart", d != null ? safeStr(d.getAdresseDepart()) : "",
                    "adresseArrivee", d != null ? safeStr(d.getAdresseArrivee()) : "",
                    "typeLogement", d != null ? safeStr(d.getTypeLogement()) : "",
                    "volumeEstimatif", d != null ? d.getVolumeEstimatif() : 0,
                    "descriptionBiens", d != null ? safeStr(d.getDescriptionBiens()) : "",
                    "services", d != null ? safeStr(d.getServicesComplementaires()) : "",
                    "observations", safeStr(p.getObservations()),
                    "vehicule", ds.getVehiculeLabelById(p.getIdVehicule()),
                    "coequipiers", coequipiers,
                    "resteAPayer", reste,
                    "geo", d != null ? geoToMap(ext.getGeoDemande(d.getId())) : null,
                    "positionGps", posToMap(ext.getPositionGps(p.getId()))
            ));
        }

        boolean dispo;
        if ("TRANSPORTEUR".equals(session.role)) {
            dispo = new ArrayList<>(ds.getTransporteurs()).stream().filter(t -> t.getId() == session.userId)
                    .map(t -> t.getDisponibilite() == Transporteur.StatutDisponibilite.DISPONIBLE)
                    .findFirst().orElse(false);
        } else {
            dispo = new ArrayList<>(ds.getManutentionnaires()).stream().filter(m -> m.getId() == session.userId)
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
                ds.changerDisponibiliteTransporteur(session.userId,
                        dispo ? Transporteur.StatutDisponibilite.DISPONIBLE
                                : Transporteur.StatutDisponibilite.INDISPONIBLE);
            } else {
                ds.changerDisponibiliteManutentionnaire(session.userId, dispo);
            }
        });
        sendJson(ex, 200, JsonUtil.obj("disponible", dispo));
    }

    private void handleTerrainChangeEtat(HttpExchange ex, WebExtensionStore.SessionInfo session, int prestId) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        String etatStr = trim(b.get("etat"));
        String pin = trim(b.get("codeConfirmation"));

        MockDataStore ds = MockDataStore.getInstance();
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);
        WebExtensionStore ext = WebExtensionStore.getInstance();

        Prestation p = new ArrayList<>(ds.getPrestations()).stream()
                .filter(x -> x.getId() == prestId).findFirst().orElse(null);
        if (p == null) throw new IllegalArgumentException("Prestation introuvable.");
        exigerAffectationTerrain(ds, session, p.getIdReservation());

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
            ds.changerEtatPrestation(p, next);
            if (next == Prestation.EtatPrestation.TERMINEE || next == Prestation.EtatPrestation.ANNULEE) {
                ext.clearPositionGps(prestId); // RG23 : arrêt automatique GPS
            }
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "Prestation #" + prestId + " -> " + next.name(),
                    "Mise à jour terrain par " + session.displayName);
            ds.logAction("AVANCEMENT_TERRAIN", "Prestation", prestId, "Statut -> " + next.name());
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
        ds.refreshFromDbIfStale(READ_REFRESH_COOLDOWN_MS);

        Prestation p = new ArrayList<>(ds.getPrestations()).stream()
                .filter(x -> x.getId() == prestId).findFirst().orElse(null);
        if (p == null) throw new IllegalArgumentException("Prestation introuvable.");
        exigerAffectationTerrain(ds, session, p.getIdReservation());

        double resteAvant = ds.getSoldeRestantReservation(p.getIdReservation());
        if (resteAvant > 0 && montant > resteAvant + 0.01) {
            throw new ValidationException("montant",
                    "Le montant encaissé dépasse le solde restant (" + Math.round(resteAvant) + " FCFA).");
        }

        AtomicReference<Paiement> savedRef = new AtomicReference<>();
        runOnFxSync(() -> {
            Paiement existingPending = ds.getPaiements().stream()
                    .filter(pay -> pay.getIdReservation() == p.getIdReservation()
                            && pay.getModePaiement() == Paiement.ModePaiement.ESPECES
                            && pay.getStatut() == Paiement.StatutPaiement.NON_PAYE)
                    .findFirst().orElse(null);

            Paiement saved;
            if (existingPending != null) {
                existingPending.setMontantPaye(montant);
                existingPending.setIdPrestation(prestId);
                existingPending.setDatePaiement(LocalDate.now());
                existingPending.setStatut(resteAvant <= 0 || montant >= resteAvant - 0.01
                        ? Paiement.StatutPaiement.PAYE
                        : Paiement.StatutPaiement.PARTIELLEMENT_PAYE);
                ds.modifierPaiement(existingPending);
                saved = existingPending;
            } else {
                Paiement toSave = new Paiement(0, null, p.getIdClient(), p.getIdReservation(), prestId,
                        montant, LocalDate.now(), Paiement.ModePaiement.ESPECES, null);
                saved = ds.enregistrerPaiement(toSave);
            }
            savedRef.set(saved);

            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "Encaissement Espèces terrain " + saved.getReference(),
                    session.displayName + " a encaissé " + Math.round(montant) + " FCFA (Prestation #" + prestId + ").");
            ds.logAction("ENCAISSEMENT_TERRAIN", "Paiement", saved.getId(),
                    saved.getReference() + " (" + Math.round(montant) + " FCFA espèces par " + session.displayName + ")");
        });

        Paiement saved = savedRef.get();
        WebExtensionStore.getInstance().setPaiementMeta(saved.getId(),
                new WebExtensionStore.PaiementMeta(null, "CASH-TERRAIN-" + saved.getId(), session.userId));

        sendJson(ex, 201, JsonUtil.obj(
                "id", saved.getId(),
                "reference", saved.getReference(),
                "statut", saved.getStatut().name(),
                "message", "Encaissement de " + Math.round(montant) + " FCFA enregistré."
        ));
    }

    private void handleTerrainIncident(HttpExchange ex, WebExtensionStore.SessionInfo session) throws IOException {
        Map<String, String> b = JsonUtil.parseFlatObject(readBody(ex));
        String type = trim(b.get("type"));
        String details = trim(b.get("details"));
        ValidationUtil.exigerNonVide(details, "details");

        MockDataStore ds = MockDataStore.getInstance();
        runOnFxSync(() -> {
            ds.envoyerNotification(
                    ds.getAdminUserId(),
                    "INCIDENT TERRAIN : " + (type.isEmpty() ? "Alerte" : type),
                    session.displayName + " signale : " + details);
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

    private static void exigerAffectationTerrain(MockDataStore ds, WebExtensionStore.SessionInfo session, int idReservation) {
        Affectation.TypeRessource expectedType = "TRANSPORTEUR".equals(session.role)
                ? Affectation.TypeRessource.TRANSPORTEUR : Affectation.TypeRessource.MANUTENTIONNAIRE;
        boolean assigned = new ArrayList<>(ds.getAffectations()).stream()
                .anyMatch(a -> a.getIdReservation() == idReservation
                        && a.getTypeRessource() == expectedType
                        && a.getIdRessource() == session.userId);
        if (!assigned) {
            throw new SecurityException("Cette mission ne vous est pas affectée (RG21).");
        }
    }

    private void runOnFxSync(Runnable task) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RuntimeException> err = new AtomicReference<>();
        try {
            if (Platform.isFxApplicationThread()) {
                task.run();
                return;
            }
            Platform.runLater(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    err.set(e);
                } finally {
                    latch.countDown();
                }
            });
            boolean finished = latch.await(15, TimeUnit.SECONDS);
            if (!finished) {
                throw new RuntimeException("Délai dépassé lors de la synchronisation avec l'interface.");
            }
        } catch (IllegalStateException notInitialized) {
            task.run();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Opération interrompue.", ie);
        }
        if (err.get() != null) throw err.get();
    }

    private static Map<String, Object> clientToMap(Client c) {
        return JsonUtil.obj(
                "id", c.getId(),
                "nom", safeStr(c.getNom()),
                "prenom", safeStr(c.getPrenom()),
                "nomComplet", fullName(c),
                "telephone", safeStr(c.getTelephone()),
                "email", safeStr(c.getEmail()),
                "adresse", safeStr(c.getAdresse()),
                "typeClient", c.getTypeClient() != null ? c.getTypeClient().name() : Client.TypeClient.PARTICULIER.name()
        );
    }

    private static Map<String, Object> geoToMap(WebExtensionStore.GeoDemande g) {
        if (g == null) return null;
        return JsonUtil.obj(
                "latDepart", g.latDepart, "lngDepart", g.lngDepart, "repereDepart", safeStr(g.repereDepart),
                "latArrivee", g.latArrivee, "lngArrivee", g.lngArrivee, "repereArrivee", safeStr(g.repereArrivee),
                "distanceKm", g.distanceKm
        );
    }

    private static Map<String, Object> posToMap(WebExtensionStore.PositionGps p) {
        if (p == null) return null;
        return JsonUtil.obj(
                "latitude", p.latitude,
                "longitude", p.longitude,
                "vitesseKmh", p.vitesseKmh,
                "phaseTrajet", safeStr(p.phaseTrajet),
                "horodatage", fmtDateTime(p.horodatage)
        );
    }

    private static String fmtDate(LocalDate d) {
        return d == null ? "" : d.format(D_FMT);
    }

    private static String fmtDateTime(LocalDateTime dt) {
        return dt == null ? "" : dt.format(DT_FMT);
    }

    private static String safeStr(String s) {
        return s == null ? "" : s;
    }

    private static String fullName(Client c) {
        return (safeStr(c.getNom()) + (c.getPrenom() != null && !c.getPrenom().isBlank() ? " " + c.getPrenom() : "")).trim();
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
