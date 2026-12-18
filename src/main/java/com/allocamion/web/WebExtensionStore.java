package com.allocamion.web;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extensions métier Web, Terrain et Géolocalisation adossées à MockDataStore
 * sans casser les constructeurs des modèles JavaFX existants.
 */
public final class WebExtensionStore {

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
            this.repereDepart = repereDepart;
            this.latArrivee = latArrivee;
            this.lngArrivee = lngArrivee;
            this.repereArrivee = repereArrivee;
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
            this.phaseTrajet = phaseTrajet;
            this.horodatage = horodatage;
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

    private final Map<Integer, String> clientPasswords = new ConcurrentHashMap<>();
    private final Map<Integer, String> transporteurPasswords = new ConcurrentHashMap<>();
    private final Map<Integer, String> manutPasswords = new ConcurrentHashMap<>();
    private final Map<Integer, GeoDemande> geoDemandes = new ConcurrentHashMap<>();
    private final Map<Integer, PositionGps> positionsGps = new ConcurrentHashMap<>();
    private final Map<Integer, String> prestationPins = new ConcurrentHashMap<>();
    private final Map<String, Integer> shareTokenToPrestation = new ConcurrentHashMap<>();
    private final Map<Integer, String> prestationToShareToken = new ConcurrentHashMap<>();
    private final Map<Integer, PaiementMeta> paiementMetas = new ConcurrentHashMap<>();
    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();

    private WebExtensionStore() {
        // Mots de passe démo pour les clients, transporteurs et manutentionnaires pré-chargés
        for (int id = 1; id <= 4; id++) {
            clientPasswords.put(id, "client2026");
        }
        for (int id = 1; id <= 3; id++) {
            transporteurPasswords.put(id, "terrain2026");
            manutPasswords.put(id, "terrain2026");
        }

        // Coordonnées GPS réelles d'Abidjan pour les 3 demandes de démo
        // DEM-2026-001 : Cocody Riviera 3 -> Cocody Angré 8e Tranche
        geoDemandes.put(1, new GeoDemande(
                5.3572, -3.9522, "Carrefour Riviera 3, 2e rue après la pharmacie",
                5.3947, -3.9874, "Angré 8e Tranche, près du supermarché",
                6.8));
        // DEM-2026-002 : Plateau Avenue Chardy -> Marcory Zone 4
        geoDemandes.put(2, new GeoDemande(
                5.3235, -4.0218, "Immeuble Chardy, face à la banque",
                5.2912, -3.9791, "Rue Paul Langevin, Zone 4C",
                7.4));
        // DEM-2026-003 : Marcory Résidentiel -> Bingerville Cité Feh Kessé
        geoDemandes.put(3, new GeoDemande(
                5.3025, -3.9964, "Marcory Résidentiel, près du lycée",
                5.3558, -3.8902, "Cité Feh Kessé, entrée principale",
                14.2));

        // Codes PIN de confirmation client (RG22) et liens de partage
        prestationPins.put(1, "482910");
        prestationPins.put(2, "739104");
        ensureShareToken(1);
        ensureShareToken(2);

        // Position GPS initiale du camion de la Prestation #1 (en route entre Riviera 3 et Angré)
        positionsGps.put(1, new PositionGps(
                1, 1, 5.3745, -3.9688, 34.0, "EN_ROUTE_ARRIVEE", LocalDateTime.now()));

        // Méta paiement démo
        paiementMetas.put(1, new PaiementMeta("WAVE", "SIM-WAVE-2026-0001", null));
    }

    public static WebExtensionStore getInstance() {
        return INSTANCE;
    }

    public String createSession(String role, int userId, String displayName) {
        String token = UUID.randomUUID().toString().replace("-", "");
        sessions.put(token, new SessionInfo(role, userId, displayName));
        return token;
    }

    public SessionInfo getSession(String token) {
        return token == null ? null : sessions.get(token);
    }

    public void setClientPassword(int clientId, String password) {
        clientPasswords.put(clientId, password);
    }

    public boolean checkClientPassword(int clientId, String password) {
        String expected = clientPasswords.getOrDefault(clientId, "client2026");
        return expected.equals(password);
    }

    public boolean checkTransporteurPassword(int transporteurId, String password) {
        String expected = transporteurPasswords.getOrDefault(transporteurId, "terrain2026");
        return expected.equals(password);
    }

    public boolean checkManutPassword(int manutId, String password) {
        String expected = manutPasswords.getOrDefault(manutId, "terrain2026");
        return expected.equals(password);
    }

    public void setGeoDemande(int demandeId, GeoDemande geo) {
        geoDemandes.put(demandeId, geo);
    }

    public GeoDemande getGeoDemande(int demandeId) {
        return geoDemandes.get(demandeId);
    }

    public void setPositionGps(int prestationId, PositionGps pos) {
        positionsGps.put(prestationId, pos);
    }

    public PositionGps getPositionGps(int prestationId) {
        return positionsGps.get(prestationId);
    }

    public void clearPositionGps(int prestationId) {
        positionsGps.remove(prestationId);
    }

    public String getOrCreatePin(int prestationId) {
        return prestationPins.computeIfAbsent(prestationId,
                k -> String.format("%06d", 100000 + new Random().nextInt(900000)));
    }

    public String ensureShareToken(int prestationId) {
        return prestationToShareToken.computeIfAbsent(prestationId, id -> {
            String tok = "SUIVI-" + id + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            shareTokenToPrestation.put(tok, id);
            return tok;
        });
    }

    public Integer findPrestationByShareToken(String token) {
        return shareTokenToPrestation.get(token);
    }

    public void setPaiementMeta(int paiementId, PaiementMeta meta) {
        paiementMetas.put(paiementId, meta);
    }

    public PaiementMeta getPaiementMeta(int paiementId) {
        return paiementMetas.get(paiementId);
    }

    public boolean hasTransactionRef(String ref) {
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
}
