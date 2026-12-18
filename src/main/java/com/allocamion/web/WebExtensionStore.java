package com.allocamion.web;

import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.Prestation;
import com.allocamion.service.MockDataStore;
import com.allocamion.util.PasswordUtil;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Extensions métier Web, Terrain et Géolocalisation adossées au backend PostgreSQL
 * (persistées via la table {@code parametre}) sans altérer le schéma relationnel de base.
 */
public final class WebExtensionStore {

    private static final String KEY_CLIENT_PASSWORDS = "SYS_WEB_CLIENT_PASSWORDS";
    private static final String KEY_TERRAIN_PASSWORDS = "SYS_WEB_TERRAIN_PASSWORDS";
    private static final String KEY_GEO_DEMANDES = "SYS_WEB_GEO_DEMANDES";
    private static final String KEY_PRESTATION_META = "SYS_WEB_PRESTATION_META";
    private static final String KEY_PAIEMENT_META = "SYS_WEB_PAIEMENT_META";
    private static final String KEY_POSITIONS_GPS = "SYS_WEB_POSITIONS_GPS";

    private static final String DEFAULT_CLIENT_PASSWORD = "client2026";
    private static final String DEFAULT_TERRAIN_PASSWORD = "terrain2026";

    public static final class GeoDemande {
        public double latDepart;
        public double lngDepart;
        public String repereDepart;
        public double latArrivee;
        public double lngArrivee;
        public String repereArrivee;
        public double distanceKm;

        public GeoDemande(double latDepart, double lngDepart, String repereDepart,
                          double latArrivee, double lngArrivee, String repereArrivee, double distanceKm) {
            this.latDepart = latDepart;
            this.lngDepart = lngDepart;
            this.repereDepart = repereDepart == null ? "" : repereDepart;
            this.latArrivee = latArrivee;
            this.lngArrivee = lngArrivee;
            this.repereArrivee = repereArrivee == null ? "" : repereArrivee;
            this.distanceKm = distanceKm;
        }
    }

    public static final class PositionGps {
        public int idPrestation;
        public int idTransporteur;
        public double latitude;
        public double longitude;
        public double vitesseKmh;
        public String phaseTrajet; // APPROCHE_DEPART, CHARGEMENT, EN_ROUTE_ARRIVEE
        public LocalDateTime horodatage;

        public PositionGps(int idPrestation, int idTransporteur, double latitude, double longitude,
                           double vitesseKmh, String phaseTrajet, LocalDateTime horodatage) {
            this.idPrestation = idPrestation;
            this.idTransporteur = idTransporteur;
            this.latitude = latitude;
            this.longitude = longitude;
            this.vitesseKmh = vitesseKmh;
            this.phaseTrajet = phaseTrajet == null ? "EN_ROUTE_ARRIVEE" : phaseTrajet;
            this.horodatage = horodatage == null ? LocalDateTime.now() : horodatage;
        }
    }

    public static final class PaiementMeta {
        public String operateur; // WAVE, ORANGE_MONEY, MTN_MOMO, MOOV_MONEY
        public String referenceTransaction;
        public Integer encaisseParTransporteurId;

        public PaiementMeta(String operateur, String referenceTransaction, Integer encaisseParTransporteurId) {
            this.operateur = operateur;
            this.referenceTransaction = referenceTransaction;
            this.encaisseParTransporteurId = encaisseParTransporteurId;
        }
    }

    public static final class SessionInfo {
        public final String role; // CLIENT, TRANSPORTEUR, MANUTENTIONNAIRE
        public final int userId;
        public final String displayName;

        public SessionInfo(String role, int userId, String displayName) {
            this.role = role;
            this.userId = userId;
            this.displayName = displayName;
        }
    }

    private static final WebExtensionStore INSTANCE = new WebExtensionStore();

    private final AtomicBoolean loadedFromDb = new AtomicBoolean(false);
    private final Map<Integer, String> clientPasswordHashes = new ConcurrentHashMap<>();
    private final Map<Integer, String> transporteurPasswordHashes = new ConcurrentHashMap<>();
    private final Map<Integer, String> manutPasswordHashes = new ConcurrentHashMap<>();
    private final Map<Integer, GeoDemande> geoDemandes = new ConcurrentHashMap<>();
    private final Map<Integer, PositionGps> positionsGps = new ConcurrentHashMap<>();
    private final Map<Integer, String> prestationPins = new ConcurrentHashMap<>();
    private final Map<String, Integer> shareTokenToPrestation = new ConcurrentHashMap<>();
    private final Map<Integer, String> prestationToShareToken = new ConcurrentHashMap<>();
    private final Map<Integer, PaiementMeta> paiementMetas = new ConcurrentHashMap<>();
    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();

    private WebExtensionStore() {
    }

    public static WebExtensionStore getInstance() {
        return INSTANCE;
    }

    /**
     * Charge les extensions persistées dans PostgreSQL (appelé au démarrage du serveur web).
     */
    public synchronized void loadFromDatabase() {
        MockDataStore ds = MockDataStore.getInstance();
        if (!ds.isPostgresConnected()) {
            return;
        }
        clientPasswordHashes.clear();
        transporteurPasswordHashes.clear();
        manutPasswordHashes.clear();
        geoDemandes.clear();
        positionsGps.clear();
        prestationPins.clear();
        shareTokenToPrestation.clear();
        prestationToShareToken.clear();
        paiementMetas.clear();

        loadClientPasswords(ds.getParametreSystemFromDb(KEY_CLIENT_PASSWORDS, ""));
        loadTerrainPasswords(ds.getParametreSystemFromDb(KEY_TERRAIN_PASSWORDS, ""));
        loadGeoDemandes(ds.getParametreSystemFromDb(KEY_GEO_DEMANDES, ""));
        loadPrestationMeta(ds.getParametreSystemFromDb(KEY_PRESTATION_META, ""));
        loadPaiementMeta(ds.getParametreSystemFromDb(KEY_PAIEMENT_META, ""));
        loadPositionsGps(ds.getParametreSystemFromDb(KEY_POSITIONS_GPS, ""));

        // Si des données de démo Abidjan existent déjà en BDD sans métadonnées géo, les enrichir une fois
        if (geoDemandes.isEmpty() && !ds.getDemandes().isEmpty()) {
            enrichExistingDemoData(ds);
        }
        loadedFromDb.set(true);
    }

    public void ensureLoadedFromDb() {
        if (!loadedFromDb.get()) {
            loadFromDatabase();
        }
    }

    /**
     * Vide les extensions opérationnelles lors d'une remise à neuf de la base PostgreSQL.
     */
    public synchronized void resetForFreshDb() {
        clientPasswordHashes.clear();
        transporteurPasswordHashes.clear();
        manutPasswordHashes.clear();
        geoDemandes.clear();
        positionsGps.clear();
        prestationPins.clear();
        shareTokenToPrestation.clear();
        prestationToShareToken.clear();
        paiementMetas.clear();
        sessions.clear();
        loadedFromDb.set(true);

        persistClientPasswords();
        persistTerrainPasswords();
        persistGeoDemandes();
        persistPrestationMeta();
        persistPaiementMeta();
        persistPositionsGps();
    }

    /**
     * Initialise les coordonnées GPS d'Abidjan, codes PIN et métadonnées du jeu de démonstration.
     */
    public synchronized void seedDemoExtensions(int d1Id, int d2Id, int d3Id,
                                                int p1Id, int p2Id, int t1Id, int pay1Id) {
        geoDemandes.put(d1Id, new GeoDemande(
                5.3572, -3.9522, "Carrefour Riviera 3, 2e rue après la pharmacie",
                5.3947, -3.9874, "Angré 8e Tranche, près du supermarché",
                6.8));
        geoDemandes.put(d2Id, new GeoDemande(
                5.3235, -4.0218, "Immeuble Chardy, face à la banque",
                5.2912, -3.9791, "Rue Paul Langevin, Zone 4C",
                7.4));
        geoDemandes.put(d3Id, new GeoDemande(
                5.3025, -3.9964, "Marcory Résidentiel, près du lycée",
                5.3558, -3.8902, "Cité Feh Kessé, entrée principale",
                14.2));

        prestationPins.put(p1Id, "482910");
        prestationPins.put(p2Id, "739104");
        ensureShareTokenInternal(p1Id);
        ensureShareTokenInternal(p2Id);

        positionsGps.put(p1Id, new PositionGps(
                p1Id, t1Id, 5.3745, -3.9688, 34.0, "EN_ROUTE_ARRIVEE", LocalDateTime.now()));
        paiementMetas.put(pay1Id, new PaiementMeta("WAVE", "SIM-WAVE-2026-0001", null));

        loadedFromDb.set(true);
        persistGeoDemandes();
        persistPrestationMeta();
        persistPositionsGps();
        persistPaiementMeta();
    }

    private void enrichExistingDemoData(MockDataStore ds) {
        boolean changedGeo = false;
        for (DemandeDemenagement d : ds.getDemandes()) {
            String dep = d.getAdresseDepart() != null ? d.getAdresseDepart().toLowerCase() : "";
            String arr = d.getAdresseArrivee() != null ? d.getAdresseArrivee().toLowerCase() : "";
            if (dep.contains("riviera") && arr.contains("angr")) {
                geoDemandes.put(d.getId(), new GeoDemande(
                        5.3572, -3.9522, "Carrefour Riviera 3, 2e rue après la pharmacie",
                        5.3947, -3.9874, "Angré 8e Tranche, près du supermarché", 6.8));
                changedGeo = true;
            } else if (dep.contains("chardy") && arr.contains("zone 4")) {
                geoDemandes.put(d.getId(), new GeoDemande(
                        5.3235, -4.0218, "Immeuble Chardy, face à la banque",
                        5.2912, -3.9791, "Rue Paul Langevin, Zone 4C", 7.4));
                changedGeo = true;
            } else if (dep.contains("marcory") && arr.contains("bingerville")) {
                geoDemandes.put(d.getId(), new GeoDemande(
                        5.3025, -3.9964, "Marcory Résidentiel, près du lycée",
                        5.3558, -3.8902, "Cité Feh Kessé, entrée principale", 14.2));
                changedGeo = true;
            }
        }
        if (changedGeo) {
            persistGeoDemandes();
        }
        for (Prestation p : ds.getPrestations()) {
            if (p.getEtat() == Prestation.EtatPrestation.EN_COURS && !prestationPins.containsKey(p.getId())) {
                prestationPins.put(p.getId(), "482910");
                ensureShareTokenInternal(p.getId());
                if (!positionsGps.containsKey(p.getId())) {
                    positionsGps.put(p.getId(), new PositionGps(
                            p.getId(), 1, 5.3745, -3.9688, 34.0, "EN_ROUTE_ARRIVEE", LocalDateTime.now()));
                }
                persistPrestationMeta();
                persistPositionsGps();
                break;
            }
        }
    }

    // ==================== SESSIONS ====================

    public String createSession(String role, int userId, String displayName) {
        String token = UUID.randomUUID().toString().replace("-", "");
        sessions.put(token, new SessionInfo(role, userId, displayName));
        return token;
    }

    public SessionInfo getSession(String token) {
        return token == null ? null : sessions.get(token);
    }

    // ==================== MOTS DE PASSE (PBKDF2 PERSISTÉS) ====================

    public void setClientPassword(int clientId, String password) {
        ensureLoadedFromDb();
        clientPasswordHashes.put(clientId, PasswordUtil.hasher(password));
        persistClientPasswords();
    }

    public boolean checkClientPassword(int clientId, String password) {
        ensureLoadedFromDb();
        if (password == null || password.isEmpty()) return false;
        String stored = clientPasswordHashes.get(clientId);
        if (stored == null) {
            return DEFAULT_CLIENT_PASSWORD.equals(password);
        }
        return verifyPasswordOrPlain(password, stored);
    }

    public boolean checkTransporteurPassword(int transporteurId, String password) {
        ensureLoadedFromDb();
        if (password == null || password.isEmpty()) return false;
        String stored = transporteurPasswordHashes.get(transporteurId);
        if (stored == null) {
            return DEFAULT_TERRAIN_PASSWORD.equals(password);
        }
        return verifyPasswordOrPlain(password, stored);
    }

    public boolean checkManutPassword(int manutId, String password) {
        ensureLoadedFromDb();
        if (password == null || password.isEmpty()) return false;
        String stored = manutPasswordHashes.get(manutId);
        if (stored == null) {
            return DEFAULT_TERRAIN_PASSWORD.equals(password);
        }
        return verifyPasswordOrPlain(password, stored);
    }

    private static boolean verifyPasswordOrPlain(String raw, String stored) {
        if (stored.contains(":")) {
            return PasswordUtil.verifier(raw, stored);
        }
        return stored.equals(raw);
    }

    // ==================== GÉOLOCALISATION, PIN, PARTAGE, PAIEMENTS ====================

    public void setGeoDemande(int demandeId, GeoDemande geo) {
        ensureLoadedFromDb();
        geoDemandes.put(demandeId, geo);
        persistGeoDemandes();
    }

    public GeoDemande getGeoDemande(int demandeId) {
        ensureLoadedFromDb();
        return geoDemandes.get(demandeId);
    }

    public void setPositionGps(int prestationId, PositionGps pos) {
        ensureLoadedFromDb();
        positionsGps.put(prestationId, pos);
        persistPositionsGps();
    }

    public PositionGps getPositionGps(int prestationId) {
        ensureLoadedFromDb();
        return positionsGps.get(prestationId);
    }

    public void clearPositionGps(int prestationId) {
        ensureLoadedFromDb();
        if (positionsGps.remove(prestationId) != null) {
            persistPositionsGps();
        }
    }

    public String getOrCreatePin(int prestationId) {
        ensureLoadedFromDb();
        String existing = prestationPins.get(prestationId);
        if (existing != null) return existing;
        String created = String.format("%06d", 100000 + new Random().nextInt(900000));
        String prev = prestationPins.putIfAbsent(prestationId, created);
        if (prev == null) {
            persistPrestationMeta();
            return created;
        }
        return prev;
    }

    public String ensureShareToken(int prestationId) {
        ensureLoadedFromDb();
        String existing = prestationToShareToken.get(prestationId);
        if (existing != null) return existing;
        String tok = ensureShareTokenInternal(prestationId);
        persistPrestationMeta();
        return tok;
    }

    private String ensureShareTokenInternal(int prestationId) {
        return prestationToShareToken.computeIfAbsent(prestationId, id -> {
            String tok = "SUIVI-" + id + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            shareTokenToPrestation.put(tok, id);
            return tok;
        });
    }

    public Integer findPrestationByShareToken(String token) {
        ensureLoadedFromDb();
        return token == null ? null : shareTokenToPrestation.get(token);
    }

    public void setPaiementMeta(int paiementId, PaiementMeta meta) {
        ensureLoadedFromDb();
        paiementMetas.put(paiementId, meta);
        persistPaiementMeta();
    }

    public PaiementMeta getPaiementMeta(int paiementId) {
        ensureLoadedFromDb();
        return paiementMetas.get(paiementId);
    }

    public boolean hasTransactionRef(String ref) {
        ensureLoadedFromDb();
        if (ref == null || ref.isBlank()) return false;
        return paiementMetas.values().stream()
                .anyMatch(m -> ref.equalsIgnoreCase(m.referenceTransaction));
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(r * c * 1.25 * 10.0) / 10.0; // facteur routier urbain x1.25
    }

    // ==================== PERSISTANCE POSTGRESQL (TABLE parametre) ====================

    private void persistClientPasswords() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : clientPasswordHashes.entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append('|').append(enc(e.getValue()));
        }
        MockDataStore.getInstance().saveOrUpdateParametreSystem(
                KEY_CLIENT_PASSWORDS, sb.toString(), "Mots de passe hachés des clients web (système)");
    }

    private void loadClientPasswords(String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 2) {
                try {
                    clientPasswordHashes.put(Integer.parseInt(p[0]), dec(p[1]));
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void persistTerrainPasswords() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : transporteurPasswordHashes.entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("T|").append(e.getKey()).append('|').append(enc(e.getValue()));
        }
        for (Map.Entry<Integer, String> e : manutPasswordHashes.entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("M|").append(e.getKey()).append('|').append(enc(e.getValue()));
        }
        MockDataStore.getInstance().saveOrUpdateParametreSystem(
                KEY_TERRAIN_PASSWORDS, sb.toString(), "Mots de passe hachés équipe terrain (système)");
    }

    private void loadTerrainPasswords(String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 3) {
                try {
                    int id = Integer.parseInt(p[1]);
                    String hash = dec(p[2]);
                    if ("T".equals(p[0])) transporteurPasswordHashes.put(id, hash);
                    else if ("M".equals(p[0])) manutPasswordHashes.put(id, hash);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void persistGeoDemandes() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, GeoDemande> e : geoDemandes.entrySet()) {
            GeoDemande g = e.getValue();
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append('|')
                    .append(g.latDepart).append('|')
                    .append(g.lngDepart).append('|')
                    .append(enc(g.repereDepart)).append('|')
                    .append(g.latArrivee).append('|')
                    .append(g.lngArrivee).append('|')
                    .append(enc(g.repereArrivee)).append('|')
                    .append(g.distanceKm);
        }
        MockDataStore.getInstance().saveOrUpdateParametreSystem(
                KEY_GEO_DEMANDES, sb.toString(), "Coordonnées GPS des demandes web (système)");
    }

    private void loadGeoDemandes(String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 8) {
                try {
                    geoDemandes.put(Integer.parseInt(p[0]), new GeoDemande(
                            Double.parseDouble(p[1]), Double.parseDouble(p[2]), dec(p[3]),
                            Double.parseDouble(p[4]), Double.parseDouble(p[5]), dec(p[6]),
                            Double.parseDouble(p[7])));
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void persistPrestationMeta() {
        java.util.Set<Integer> ids = new java.util.HashSet<>(prestationPins.keySet());
        ids.addAll(prestationToShareToken.keySet());
        StringBuilder sb = new StringBuilder();
        for (Integer id : ids) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(id).append('|')
                    .append(enc(prestationPins.getOrDefault(id, ""))).append('|')
                    .append(enc(prestationToShareToken.getOrDefault(id, "")));
        }
        MockDataStore.getInstance().saveOrUpdateParametreSystem(
                KEY_PRESTATION_META, sb.toString(), "Codes PIN et jetons de suivi prestations (système)");
    }

    private void loadPrestationMeta(String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 3) {
                try {
                    int id = Integer.parseInt(p[0]);
                    String pin = dec(p[1]);
                    String tok = dec(p[2]);
                    if (!pin.isEmpty()) prestationPins.put(id, pin);
                    if (!tok.isEmpty()) {
                        prestationToShareToken.put(id, tok);
                        shareTokenToPrestation.put(tok, id);
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void persistPaiementMeta() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, PaiementMeta> e : paiementMetas.entrySet()) {
            PaiementMeta m = e.getValue();
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append('|')
                    .append(enc(m.operateur)).append('|')
                    .append(enc(m.referenceTransaction)).append('|')
                    .append(m.encaisseParTransporteurId != null ? m.encaisseParTransporteurId : "");
        }
        MockDataStore.getInstance().saveOrUpdateParametreSystem(
                KEY_PAIEMENT_META, sb.toString(), "Métadonnées Mobile Money / Espèces web (système)");
    }

    private void loadPaiementMeta(String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 4) {
                try {
                    int id = Integer.parseInt(p[0]);
                    String op = dec(p[1]);
                    String refTx = dec(p[2]);
                    Integer encPar = p[3].isBlank() ? null : Integer.parseInt(p[3]);
                    paiementMetas.put(id, new PaiementMeta(
                            op.isEmpty() ? null : op,
                            refTx.isEmpty() ? null : refTx,
                            encPar));
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void persistPositionsGps() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, PositionGps> e : positionsGps.entrySet()) {
            PositionGps pos = e.getValue();
            if (sb.length() > 0) sb.append('\n');
            sb.append(pos.idPrestation).append('|')
                    .append(pos.idTransporteur).append('|')
                    .append(pos.latitude).append('|')
                    .append(pos.longitude).append('|')
                    .append(pos.vitesseKmh).append('|')
                    .append(enc(pos.phaseTrajet)).append('|')
                    .append(pos.horodatage != null ? pos.horodatage.toString() : "");
        }
        MockDataStore.getInstance().saveOrUpdateParametreSystem(
                KEY_POSITIONS_GPS, sb.toString(), "Positions GPS temps réel des prestations (système)");
    }

    private void loadPositionsGps(String raw) {
        if (raw == null || raw.isBlank()) return;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 7) {
                try {
                    int prestId = Integer.parseInt(p[0]);
                    LocalDateTime dt = p[6].isBlank() ? LocalDateTime.now() : LocalDateTime.parse(p[6]);
                    positionsGps.put(prestId, new PositionGps(
                            prestId, Integer.parseInt(p[1]),
                            Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                            Double.parseDouble(p[4]), dec(p[5]), dt));
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static String enc(String s) {
        return Base64.getEncoder().encodeToString((s == null ? "" : s).getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String s) {
        if (s == null || s.isEmpty()) return "";
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }
}
