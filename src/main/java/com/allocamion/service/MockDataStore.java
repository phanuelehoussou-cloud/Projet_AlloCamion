package com.allocamion.service;

import com.allocamion.controller.SessionManager;
import com.allocamion.database.DatabaseConnection;
import com.allocamion.database.ServiceFactory;
import com.allocamion.model.*;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.DaoException;
import com.allocamion.util.ValidationException;
import com.allocamion.web.WebExtensionStore;
import javafx.application.Platform;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Pont central temps réel entre l'interface JavaFX et le backend PostgreSQL ({@link ServiceFactory}).
 *
 * <p>Fonctionnalités :</p>
 * <ul>
 *   <li>Persistance intégrale dans PostgreSQL (18 tables + tarifs catalogue, maintenances et paramètres).</li>
 *   <li>Synchronisation asynchrone non bloquante + auto-synchronisation périodique multi-postes.</li>
 *   <li>Notification réactive via {@link #syncVersionProperty()} et {@link #syncStateProperty()}.</li>
 *   <li>Mode « Base neuve » (réinitialisation propre sans ré-injection involontaire de données de démo).</li>
 * </ul>
 */
public final class MockDataStore {

    public enum SyncState {
        CONNECTED,
        SYNCING,
        OFFLINE
    }

    private static final String KEY_SEED_DONE = "SYS_INITIAL_SEED_DONE";
    private static final String KEY_TARIFS_DATA = "SYS_TARIFS_CATALOGUE";
    private static final String KEY_MAINT_DATA = "SYS_MAINTENANCES_FLOTTE";
    private static final DateTimeFormatter SYNC_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static MockDataStore instance;

    private final ServiceFactory factory = new ServiceFactory();
    private final AtomicInteger localSeq = new AtomicInteger(100);
    private final AtomicBoolean syncInProgress = new AtomicBoolean(false);
    private final ExecutorService syncExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "allocamion-sync-worker");
        t.setDaemon(true);
        return t;
    });
    private ScheduledExecutorService autoSyncScheduler;

    private volatile boolean postgresConnected;
    private volatile String connectionError;
    private volatile long lastSyncEpochMs;

    private final ObjectProperty<SyncState> syncState = new SimpleObjectProperty<>(SyncState.OFFLINE);
    private final StringProperty lastSyncTime = new SimpleStringProperty("-");
    private final LongProperty syncVersion = new SimpleLongProperty(0);

    private final ObservableList<Role> roles = FXCollections.observableArrayList();
    private final ObservableList<Utilisateur> utilisateurs = FXCollections.observableArrayList();
    private final ObservableList<Client> clients = FXCollections.observableArrayList();
    private final ObservableList<Transporteur> transporteurs = FXCollections.observableArrayList();
    private final ObservableList<Vehicule> vehicules = FXCollections.observableArrayList();
    private final ObservableList<Manutentionnaire> manutentionnaires = FXCollections.observableArrayList();
    private final ObservableList<DemandeDemenagement> demandes = FXCollections.observableArrayList();
    private final ObservableList<Devis> devisList = FXCollections.observableArrayList();
    private final ObservableList<Reservation> reservations = FXCollections.observableArrayList();
    private final ObservableList<Affectation> affectations = FXCollections.observableArrayList();
    private final ObservableList<Prestation> prestations = FXCollections.observableArrayList();
    private final ObservableList<Paiement> paiements = FXCollections.observableArrayList();
    private final ObservableList<Depense> depenses = FXCollections.observableArrayList();
    private final ObservableList<Reclamation> reclamations = FXCollections.observableArrayList();
    private final ObservableList<Parametre> parametres = FXCollections.observableArrayList();
    private final ObservableList<DetailDevis> detailsDevis = FXCollections.observableArrayList();
    private final ObservableList<HistoriqueAction> historiqueActions = FXCollections.observableArrayList();
    private final ObservableList<Notification> notifications = FXCollections.observableArrayList();
    private final ObservableList<TarifCatalogue> tarifsCatalogue = FXCollections.observableArrayList();
    private final ObservableList<MaintenanceVehicule> maintenances = FXCollections.observableArrayList();

    public static final class TarifCatalogue {
        private final int id;
        private String code;
        private String libelle;
        private String categorie;
        private String unite;
        private double prixUnitaire;

        public TarifCatalogue(int id, String code, String libelle, String categorie, String unite, double prixUnitaire) {
            this.id = id;
            this.code = code;
            this.libelle = libelle;
            this.categorie = categorie;
            this.unite = unite;
            this.prixUnitaire = prixUnitaire;
        }

        public int getId() { return id; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getLibelle() { return libelle; }
        public void setLibelle(String libelle) { this.libelle = libelle; }
        public String getCategorie() { return categorie; }
        public void setCategorie(String categorie) { this.categorie = categorie; }
        public String getUnite() { return unite; }
        public void setUnite(String unite) { this.unite = unite; }
        public double getPrixUnitaire() { return prixUnitaire; }
        public void setPrixUnitaire(double prixUnitaire) { this.prixUnitaire = prixUnitaire; }
    }

    public static final class MaintenanceVehicule {
        private final int id;
        private int idVehicule;
        private String typeIntervention;
        private String description;
        private LocalDate dateIntervention;
        private double cout;
        private String statut; // PLANIFIEE, EN_COURS, TERMINEE
        private String garage;

        public MaintenanceVehicule(int id, int idVehicule, String typeIntervention, String description,
                                   LocalDate dateIntervention, double cout, String statut, String garage) {
            this.id = id;
            this.idVehicule = idVehicule;
            this.typeIntervention = typeIntervention;
            this.description = description;
            this.dateIntervention = dateIntervention;
            this.cout = cout;
            this.statut = statut;
            this.garage = garage;
        }

        public int getId() { return id; }
        public int getIdVehicule() { return idVehicule; }
        public void setIdVehicule(int idVehicule) { this.idVehicule = idVehicule; }
        public String getTypeIntervention() { return typeIntervention; }
        public void setTypeIntervention(String typeIntervention) { this.typeIntervention = typeIntervention; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public LocalDate getDateIntervention() { return dateIntervention; }
        public void setDateIntervention(LocalDate dateIntervention) { this.dateIntervention = dateIntervention; }
        public double getCout() { return cout; }
        public void setCout(double cout) { this.cout = cout; }
        public String getStatut() { return statut; }
        public void setStatut(String statut) { this.statut = statut; }
        public String getGarage() { return garage; }
        public void setGarage(String garage) { this.garage = garage; }
    }

    private static final class Snapshot {
        List<Role> roles;
        List<Utilisateur> utilisateurs;
        List<Client> clients;
        List<Transporteur> transporteurs;
        List<Vehicule> vehicules;
        List<Manutentionnaire> manutentionnaires;
        List<DemandeDemenagement> demandes;
        List<Devis> devis;
        List<DetailDevis> detailsDevis;
        List<Reservation> reservations;
        List<Affectation> affectations;
        List<Prestation> prestations;
        List<Paiement> paiements;
        List<Depense> depenses;
        List<Reclamation> reclamations;
        List<Parametre> parametres;
        List<HistoriqueAction> historique;
        List<Notification> notifications;
        List<TarifCatalogue> tarifs;
        List<MaintenanceVehicule> maintenances;
    }

    private MockDataStore() {
        initPostgres();
    }

    public static synchronized MockDataStore getInstance() {
        if (instance == null) {
            instance = new MockDataStore();
        }
        return instance;
    }

    public ServiceFactory getServiceFactory() { return factory; }
    public boolean isPostgresConnected() { return postgresConnected; }
    public String getConnectionError() { return connectionError; }
    public String getDatabaseUrl() { return DatabaseConnection.getUrl(); }
    public ReadOnlyObjectProperty<SyncState> syncStateProperty() { return syncState; }
    public ReadOnlyStringProperty lastSyncTimeProperty() { return lastSyncTime; }
    public ReadOnlyLongProperty syncVersionProperty() { return syncVersion; }

    public int nextId() {
        return localSeq.incrementAndGet();
    }

    // ==================== INITIALISATION POSTGRESQL ====================

    private void initPostgres() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (conn == null || !conn.isValid(3)) {
                throw new DaoException("Connexion PostgreSQL invalide.");
            }
            postgresConnected = true;
            connectionError = null;
            ensureBaseReferentiel();
            Snapshot snap = fetchSnapshot();
            applySnapshotDirect(snap);
            syncState.set(SyncState.CONNECTED);
            lastSyncEpochMs = System.currentTimeMillis();
            lastSyncTime.set(LocalTime.now().format(SYNC_TIME_FMT));
            syncVersion.set(syncVersion.get() + 1);
        } catch (Exception ex) {
            postgresConnected = false;
            connectionError = ex.getMessage();
            syncState.set(SyncState.OFFLINE);
            seedDefaultTarifsMemoryOnly();
            System.err.println("[ALLÔCAMION] Impossible de se connecter à PostgreSQL : " + ex.getMessage());
        }
    }

    private void ensureBaseReferentiel() {
        Role rAdmin = ensureRole(SessionManager.ROLE_ADMIN, "Gestion globale de l'application, utilisateurs et paramètres");
        Role rGestion = ensureRole(SessionManager.ROLE_GESTION, "Clients, demandes, devis, réservations et dossiers");
        Role rLogistique = ensureRole(SessionManager.ROLE_LOGISTIQUE, "Véhicules, transporteurs, manutentionnaires et interventions");
        Role rFinancier = ensureRole(SessionManager.ROLE_FINANCIER, "Paiements, dépenses, soldes et rapports financiers");

        ensureParam("ENTREPRISE_NOM", "ALLÔCAMION CI", "Nom commercial affiché sur les documents");
        ensureParam("DEVISE", "FCFA", "Devise utilisée dans les devis et paiements");
        ensureParam("VALIDITE_DEVIS_JOURS", "15", "Durée de validité par défaut d'un devis (en jours)");
        ensureParam("TELEPHONE_SUPPORT", "+225 27 22 00 11 22", "Numéro du service client");
        ensureParam("ENTREPRISE_EMAIL", "contact@allocamion.ci", "Adresse email officielle de l'entreprise");
        ensureParam("ENTREPRISE_ADRESSE", "Abidjan, Cocody Riviera 3, Côte d'Ivoire", "Adresse du siège social");
        ensureParam("ENTREPRISE_RCCM", "CI-ABJ-2026-B-04812", "Numéro RCCM / Contribuable");
        ensureParam("TAUX_TVA", "18", "Taux de TVA par défaut (%)");
        ensureParam("SEC_AUTO_LOGOUT", "true", "Déconnexion automatique après inactivité");
        ensureParam("SEC_CONFIRM_DELETE", "true", "Confirmation obligatoire avant suppression (RG13)");
        ensureParam("SEC_LOCK_FINANCE", "true", "Protection des écritures financières (RG14)");
        ensureParam("SEC_BLOCK_VEHICULE", "true", "Blocage des véhicules indisponibles (RG05)");
        ensureParam("SEC_LOCK_PRESTATION", "true", "Verrouillage des prestations clôturées (RG11)");

        // Initialiser les tarifs catalogue par défaut en BDD s'ils n'existent pas encore
        if (factory.getParametreService().getValeur(KEY_TARIFS_DATA, "").isEmpty()) {
            persistTarifsList(defaultTarifs());
        }

        // Garantir l'existence des 4 comptes de base uniquement si la table utilisateur est vide
        if (factory.getUtilisateurService().listerTous().isEmpty()) {
            factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "EZOUA", "Christ", "admin", "allocamion2026",
                    "admin@allocamion.ci", "0708112233", rAdmin.getId(), true, null, null));
            factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "KOUASSI", "Aya", "gestion", "allocamion2026",
                    "gestion@allocamion.ci", "0708223344", rGestion.getId(), true, null, null));
            factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "KONÉ", "Moussa", "logistique", "allocamion2026",
                    "logistique@allocamion.ci", "0708334455", rLogistique.getId(), true, null, null));
            factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "DIALLO", "Mariam", "finance", "allocamion2026",
                    "finance@allocamion.ci", "0708445566", rFinancier.getId(), true, null, null));
        }

        // Marquer la base comme initialisée (ne jamais ré-injecter de fausses données après remise à neuf)
        ensureParam(KEY_SEED_DONE, "true", "Indicateur d'initialisation de la base");
    }

    private Role ensureRole(String nom, String description) {
        try {
            return factory.getRoleService().trouverParNom(nom);
        } catch (Exception ignored) {
            return factory.getRoleService().ajouter(new Role(0, nom, description));
        }
    }

    private void ensureParam(String cle, String valeur, String description) {
        try {
            factory.getParametreService().trouverParCle(cle);
        } catch (Exception ignored) {
            factory.getParametreService().ajouter(new Parametre(0, cle, valeur, description));
        }
    }

    // ==================== BASE NEUVE & JEU DE DÉMONSTRATION ====================

    /**
     * Vide proprement toutes les tables opérationnelles (clients, demandes, devis, réservations,
     * prestations, paiements, dépenses, réclamations, flotte, notifications, audit) pour repartir
     * d'une base PostgreSQL 100 % neuve, tout en conservant les rôles, les comptes utilisateurs,
     * les paramètres et le catalogue tarifaire.
     */
    public void reinitialiserBaseNeuve() {
        exigerConnexion();
        String sql = "TRUNCATE notification, historique_action, reclamation, depense, paiement, "
                + "prestation, affectation, reservation, detail_devis, devis, demande_demenagement, "
                + "manutentionnaire, vehicule, transporteur, client RESTART IDENTITY CASCADE";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw new DaoException("Erreur lors de la remise à neuf de la base de données.", e);
        }
        saveOrUpdateParametreInternal(KEY_MAINT_DATA, "", "Maintenances flotte sérialisées");
        saveOrUpdateParametreInternal(KEY_SEED_DONE, "true", "Indicateur d'initialisation de la base");
        WebExtensionStore.getInstance().resetForFreshDb();
        refreshAll();
        logAction("SYSTEME", "Parametre", 0, "Base opérationnelle remise à neuf (prête pour la production)");
    }

    /**
     * Charge un jeu de données de démonstration réaliste (Abidjan) dans une base neuve.
     */
    public void chargerJeuDeDemonstration() {
        exigerConnexion();
        reinitialiserBaseNeuve();

        List<Utilisateur> users = factory.getUtilisateurService().listerTous();
        Utilisateur uAdmin = users.stream().filter(u -> "admin".equalsIgnoreCase(u.getLogin())).findFirst().orElse(users.get(0));
        Utilisateur uGestion = users.stream().filter(u -> "gestion".equalsIgnoreCase(u.getLogin())).findFirst().orElse(uAdmin);
        Utilisateur uLog = users.stream().filter(u -> "logistique".equalsIgnoreCase(u.getLogin())).findFirst().orElse(uAdmin);
        Utilisateur uFin = users.stream().filter(u -> "finance".equalsIgnoreCase(u.getLogin())).findFirst().orElse(uAdmin);

        LocalDateTime now = LocalDateTime.now();

        Client c1 = factory.getClientService().ajouter(new Client(
                0, "YAO", "Kouadio Jean", "0707123456", "j.yao@email.ci",
                "Cocody Riviera 3, Abidjan", Client.TypeClient.PARTICULIER, LocalDate.now().minusDays(25)));
        Client c2 = factory.getClientService().ajouter(new Client(
                0, "IVOIRE TECH SARL", "", "2722456789", "contact@ivoiretech.ci",
                "Plateau Avenue Chardy, Abidjan", Client.TypeClient.ENTREPRISE, LocalDate.now().minusDays(19)));
        Client c3 = factory.getClientService().ajouter(new Client(
                0, "BAMBA", "Fatoumata", "0505987654", "f.bamba@email.ci",
                "Marcory Zone 4, Abidjan", Client.TypeClient.PARTICULIER, LocalDate.now().minusDays(12)));
        Client c4 = factory.getClientService().ajouter(new Client(
                0, "GROUPE LAGUNE", "", "2721334455", "logistique@groupelagune.ci",
                "Treichville Boulevard VGE, Abidjan", Client.TypeClient.ENTREPRISE, LocalDate.now().minusDays(5)));

        Transporteur t1 = factory.getTransporteurService().ajouter(new Transporteur(true,
                Transporteur.StatutDisponibilite.DISPONIBLE, "Chauffeur poids lourd 8 ans d'expérience",
                "CI-ABJ-88412", "Yopougon Niangon", "0709112233", "Ibrahim", "TRAORÉ", 0));
        Transporteur t2 = factory.getTransporteurService().ajouter(new Transporteur(true,
                Transporteur.StatutDisponibilite.DISPONIBLE, "Spécialiste déménagements bureaux & entreprises",
                "CI-ABJ-55190", "Abobo Dokui", "0504778899", "Serge", "N'GUESSAN", 0));
        Transporteur t3 = factory.getTransporteurService().ajouter(new Transporteur(true,
                Transporteur.StatutDisponibilite.INDISPONIBLE, "Transport urbain et interurbain",
                "CI-ABJ-66201", "Koumassi Remblais", "0102334455", "Adama", "COULIBALY", 0));

        Vehicule v1 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "AA-452-CI", "Isuzu", "NPR 75", Vehicule.TypeVehicule.CAMION,
                22.0, t1.getId(), Vehicule.EtatVehicule.BON, true));
        factory.getVehiculeService().ajouter(new Vehicule(
                0, "BB-819-CI", "Renault", "Master L3H2", Vehicule.TypeVehicule.FOURGON,
                14.0, t2.getId(), Vehicule.EtatVehicule.BON, true));
        Vehicule v3 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "CC-104-CI", "Mercedes", "Atego 1218", Vehicule.TypeVehicule.POIDS_LOURD,
                35.0, t1.getId(), Vehicule.EtatVehicule.BON, true));
        Vehicule v4 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "DD-309-CI", "Toyota", "Dyna 150", Vehicule.TypeVehicule.CAMIONNETTE,
                9.5, t3.getId(), Vehicule.EtatVehicule.A_REVISER, false));

        Manutentionnaire m1 = factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "OUATTARA", "Lassina", "0701122334", "Abobo",
                "Emballage fragile, montage meubles", true, Manutentionnaire.StatutManutentionnaire.ACTIF));
        factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "GBA", "Franck", "0502233445", "Yopougon",
                "Port charges lourdes, électroménager", true, Manutentionnaire.StatutManutentionnaire.ACTIF));
        factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "KOFFI", "Arnaud", "0103344556", "Koumassi",
                "Démontage bureaux & matériel IT", false, Manutentionnaire.StatutManutentionnaire.ACTIF));

        DemandeDemenagement d1 = factory.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, c1.getId(), "Cocody Riviera 3", "Cocody Angré 8e Tranche",
                LocalDate.now().plusDays(2), "Appartement 4 pièces", "Salon complet, 3 chambres, électroménager",
                18.5, "Emballage + Montage", "Accès ascenseur disponible", null, null));
        DemandeDemenagement d2 = factory.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, c2.getId(), "Plateau Avenue Chardy", "Marcory Zone 4",
                LocalDate.now().plusDays(5), "Bureaux 150m²", "15 postes informatiques, armoires, tables de réunion",
                30.0, "Emballage IT + Installation", "Intervention souhaitée le week-end", null, null));
        DemandeDemenagement d3 = factory.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, c3.getId(), "Marcory Résidentiel", "Bingerville Cité Feh Kessé",
                LocalDate.now().plusDays(7), "Villa duplex", "Mobilier complet et piano droit",
                26.0, "Emballage fragile", "Prévoir couverture de protection", null, null));
        DemandeDemenagement d4 = factory.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, c4.getId(), "Treichville Boulevard VGE", "Zone 4 Rue Lumière",
                LocalDate.now().plusDays(1), "Entrepôt & Bureaux", "Archives, bureaux direction et matériel logistique",
                32.0, "Emballage complet + Installation", "Transfert inter-sites", null, null));

        Devis dev1 = factory.getDevisService().ajouter(new Devis(
                0, null, c1.getId(), d1.getId(), 150000, 60000, 35000, 25000, 10000, 0,
                LocalDate.now().minusDays(3), LocalDate.now().plusDays(12), Devis.StatutDevis.BROUILLON));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev1.getId(), "Forfait camion 22 m3 + chauffeur (Abidjan)", 1, 150000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev1.getId(), "Main d'oeuvre manutentionnaires (2 agents)", 2, 30000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev1.getId(), "Kit cartons renforcés & film bulle", 1, 35000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev1.getId(), "Montage et démontage mobilier", 1, 25000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev1.getId(), "Assurance transport standard", 1, 10000, 0));
        factory.getDevisService().emettre(dev1.getId());
        factory.getDevisService().accepter(dev1.getId());

        Devis dev2 = factory.getDevisService().ajouter(new Devis(
                0, null, c2.getId(), d2.getId(), 320000, 140000, 80000, 60000, 25000, 0,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(14), Devis.StatutDevis.BROUILLON));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev2.getId(), "Poids lourd 35 m3 + transport bureaux", 1, 320000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev2.getId(), "Équipe manutention IT spécialisée (4 agents)", 4, 35000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev2.getId(), "Emballage antistatique & caisses sécurisées", 1, 80000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev2.getId(), "Installation postes & armoires", 1, 60000, 0));
        factory.getDevisService().ajouterDetail(new DetailDevis(0, dev2.getId(), "Supplément intervention week-end", 1, 25000, 0));
        factory.getDevisService().emettre(dev2.getId());

        Devis dev3 = factory.getDevisService().ajouter(new Devis(
                0, null, c4.getId(), d4.getId(), 250000, 100000, 50000, 40000, 10000, 0,
                LocalDate.now().minusDays(6), LocalDate.now().plusDays(10), Devis.StatutDevis.BROUILLON));
        factory.getDevisService().emettre(dev3.getId());
        factory.getDevisService().accepter(dev3.getId());

        Reservation res1 = factory.getReservationService().ajouter(new Reservation(
                0, null, d1.getId(),
                now.plusDays(2).withHour(8).withMinute(0).withSecond(0).withNano(0),
                now.plusDays(2).withHour(16).withMinute(0).withSecond(0).withNano(0),
                Reservation.StatutReservation.CONFIRMEE, null));
        factory.getReservationService().ajouter(new Reservation(
                0, null, d2.getId(),
                now.plusDays(5).withHour(7).withMinute(30).withSecond(0).withNano(0),
                now.plusDays(5).withHour(18).withMinute(0).withSecond(0).withNano(0),
                Reservation.StatutReservation.EN_ATTENTE, null));
        Reservation res3 = factory.getReservationService().ajouter(new Reservation(
                0, null, d4.getId(),
                now.minusDays(4).withHour(8).withMinute(0).withSecond(0).withNano(0),
                now.minusDays(4).withHour(17).withMinute(0).withSecond(0).withNano(0),
                Reservation.StatutReservation.CONFIRMEE, null));

        factory.getAffectationService().affecterVehicule(res1.getId(), v1.getId());
        factory.getAffectationService().affecterTransporteur(res1.getId(), t1.getId());
        factory.getAffectationService().affecterManutentionnaire(res1.getId(), m1.getId());

        Prestation p1 = factory.getPrestationService().ajouter(new Prestation(
                0, c1.getId(), res1.getId(), v1.getId(),
                now.minusHours(3).withSecond(0).withNano(0), null,
                Prestation.EtatPrestation.PLANIFIEE,
                "Chargement effectué à Riviera 3, en route vers Angré"));
        factory.getPrestationService().changerEtat(p1.getId(), Prestation.EtatPrestation.EN_COURS);

        Prestation p2 = factory.getPrestationService().ajouter(new Prestation(
                0, c4.getId(), res3.getId(), v3.getId(),
                now.minusDays(4).withSecond(0).withNano(0), now.minusDays(3).withSecond(0).withNano(0),
                Prestation.EtatPrestation.PLANIFIEE,
                "Prestation clôturée avec signature client"));
        factory.getPrestationService().changerEtat(p2.getId(), Prestation.EtatPrestation.TERMINEE);
        factory.getVehiculeService().declarerIndisponible(v3.getId());

        Paiement pay1 = factory.getPaiementService().enregistrer(new Paiement(
                0, null, c1.getId(), res1.getId(), p1.getId(), 140000,
                LocalDate.now().minusDays(1), Paiement.ModePaiement.MOBILE_MONEY, null));
        factory.getPaiementService().enregistrer(new Paiement(
                0, null, c4.getId(), res3.getId(), p2.getId(), 450000,
                LocalDate.now().minusDays(3), Paiement.ModePaiement.VIREMENT, null));

        factory.getDepenseService().ajouter(new Depense(
                0, "Carburant Diesel Camion AA-452-CI", 45000,
                LocalDate.now().minusDays(1), "Carburant", p1.getId(), uFin.getId()));
        factory.getDepenseService().ajouter(new Depense(
                0, "Cartons renforcés & film bulle", 32000,
                LocalDate.now().minusDays(2), "Matériel emballage", p1.getId(), uFin.getId()));

        Reclamation rec1 = factory.getReclamationService().ajouter(new Reclamation(
                0, null, c4.getId(), p2.getId(),
                "Légère rayure constatée sur un bureau lors du déchargement.",
                LocalDate.now().minusDays(2), null, null));
        factory.getReclamationService().traiter(rec1.getId(), Reclamation.StatutReclamation.EN_COURS,
                "Prise de contact avec le client effectuée.");

        List<MaintenanceVehicule> demoMaint = List.of(
                new MaintenanceVehicule(1, v4.getId(), "Révision freins & vidange",
                        "Contrôle plaquettes avant, vidange 10W40 et filtres",
                        LocalDate.now().plusDays(1), 115000, "EN_COURS", "Garage Ivoire Auto - Marcory"),
                new MaintenanceVehicule(2, v1.getId(), "Visite technique annuelle",
                        "Contrôle SICTA validé sans anomalie",
                        LocalDate.now().minusDays(18), 45000, "TERMINEE", "Centre SICTA Vridi"),
                new MaintenanceVehicule(3, v3.getId(), "Remplacement pneumatiques arrière",
                        "Pose de 2 pneus poids lourd renforcés",
                        LocalDate.now().minusDays(9), 280000, "TERMINEE", "Abidjan Pneus Pro - Treichville")
        );
        persistMaintenancesList(demoMaint);

        factory.getHistoriqueService().enregistrer(uGestion.getId(), "CREATION", "DemandeDemenagement", d3.getId(),
                "Création de la demande " + d3.getReference() + " (BAMBA Fatoumata)");
        factory.getHistoriqueService().enregistrer(uGestion.getId(), "VALIDATION", "Devis", dev1.getId(),
                "Devis " + dev1.getReference() + " accepté (280 000 FCFA)");
        factory.getHistoriqueService().enregistrer(uLog.getId(), "AFFECTATION", "Affectation", res1.getId(),
                "Camion AA-452-CI affecté à " + res1.getReference());
        factory.getHistoriqueService().enregistrer(uFin.getId(), "ENCAISSEMENT", "Paiement", pay1.getId(),
                "Paiement partiel " + pay1.getReference() + " (140 000 FCFA - Mobile Money)");

        factory.getNotificationService().envoyer(uAdmin.getId(),
                "Nouvelle demande " + d3.getReference(),
                "BAMBA Fatoumata souhaite un déménagement Marcory -> Bingerville (26 m3).");
        factory.getNotificationService().envoyer(uAdmin.getId(),
                "Véhicule DD-309-CI à réviser",
                "Toyota Dyna 150 en révision chez Garage Ivoire Auto (indisponible).");
        factory.getNotificationService().envoyer(uAdmin.getId(),
                "Paiement partiel " + pay1.getReference(),
                "140 000 FCFA encaissés sur 280 000 FCFA - solde en attente.");

        WebExtensionStore.getInstance().seedDemoExtensions(
                d1.getId(), d2.getId(), d3.getId(),
                p1.getId(), p2.getId(), t1.getId(), pay1.getId());

        refreshAll();
    }

    // ==================== SYNCHRONISATION ASYNCHRONE & AUTO-SYNC ====================

    public synchronized void startAutoSync(int intervalSeconds) {
        stopAutoSync();
        int period = Math.max(5, intervalSeconds);
        autoSyncScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "allocamion-auto-sync");
            t.setDaemon(true);
            return t;
        });
        autoSyncScheduler.scheduleWithFixedDelay(
                () -> syncAsync(null, null),
                period, period, TimeUnit.SECONDS);
    }

    public synchronized void stopAutoSync() {
        if (autoSyncScheduler != null) {
            autoSyncScheduler.shutdownNow();
            autoSyncScheduler = null;
        }
    }

    public void shutdown() {
        stopAutoSync();
        syncExecutor.shutdownNow();
    }

    /**
     * Synchronise avec PostgreSQL si la dernière synchro date de plus de {@code maxAgeMs}.
     * Sécurisé pour les threads HTTP (lecture BDD hors thread JavaFX, mise à jour listes sur FX).
     */
    public void refreshFromDbIfStale(long maxAgeMs) {
        if (!postgresConnected) {
            initPostgres();
            return;
        }
        if (System.currentTimeMillis() - lastSyncEpochMs < maxAgeMs) {
            return;
        }
        if (!syncInProgress.compareAndSet(false, true)) {
            return;
        }
        try {
            Snapshot snap = fetchSnapshot();
            runOnFxAndWait(() -> {
                applySnapshotDirect(snap);
                syncState.set(SyncState.CONNECTED);
                lastSyncEpochMs = System.currentTimeMillis();
                lastSyncTime.set(LocalTime.now().format(SYNC_TIME_FMT));
                syncVersion.set(syncVersion.get() + 1);
            });
        } catch (Exception ex) {
            System.err.println("[SYNC] Erreur rafraîchissement PostgreSQL : " + ex.getMessage());
        } finally {
            syncInProgress.set(false);
        }
    }

    /**
     * Synchronise toutes les données depuis PostgreSQL en arrière-plan (sans bloquer l'interface)
     * et met à jour atomiquement les listes observables sur le thread JavaFX.
     */
    public void syncAsync(Runnable onSuccess, Consumer<String> onError) {
        if (!syncInProgress.compareAndSet(false, true)) {
            return;
        }
        runOnFx(() -> syncState.set(SyncState.SYNCING));
        syncExecutor.submit(() -> {
            try {
                if (!postgresConnected) {
                    try (Connection conn = DatabaseConnection.getConnection()) {
                        if (conn != null && conn.isValid(3)) {
                            postgresConnected = true;
                            connectionError = null;
                            ensureBaseReferentiel();
                        }
                    }
                }
                if (!postgresConnected) {
                    throw new DaoException(connectionError != null ? connectionError : "Base PostgreSQL hors ligne.");
                }
                Snapshot snap = fetchSnapshot();
                runOnFx(() -> {
                    applySnapshotDirect(snap);
                    syncState.set(SyncState.CONNECTED);
                    lastSyncEpochMs = System.currentTimeMillis();
                    lastSyncTime.set(LocalTime.now().format(SYNC_TIME_FMT));
                    syncVersion.set(syncVersion.get() + 1);
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (Exception ex) {
                postgresConnected = false;
                connectionError = ex.getMessage();
                runOnFx(() -> {
                    syncState.set(SyncState.OFFLINE);
                    if (onError != null) onError.accept(ex.getMessage());
                });
            } finally {
                syncInProgress.set(false);
            }
        });
    }

    public void refreshAll() {
        if (!postgresConnected) return;
        Snapshot snap = fetchSnapshot();
        applySnapshotDirect(snap);
        markSyncedNow();
    }

    private Snapshot fetchSnapshot() {
        Snapshot s = new Snapshot();
        s.roles = factory.getRoleService().listerTous();
        s.utilisateurs = factory.getUtilisateurService().listerTous();
        s.clients = factory.getClientService().lister(0, 1000);
        s.transporteurs = factory.getTransporteurService().listerTous();
        s.vehicules = factory.getVehiculeService().listerTous();
        s.manutentionnaires = factory.getManutentionnaireService().listerTous();
        s.demandes = factory.getDemandeService().listerTous();
        s.devis = factory.getDevisService().listerTous();
        List<DetailDevis> allDetails = new ArrayList<>();
        for (Devis d : s.devis) {
            allDetails.addAll(factory.getDevisService().trouverDetails(d.getId()));
        }
        s.detailsDevis = allDetails;
        s.reservations = factory.getReservationService().listerTous();
        s.affectations = factory.getAffectationService().lister(0, 1000);
        s.prestations = factory.getPrestationService().listerTous();
        s.paiements = factory.getPaiementService().listerTous();
        s.depenses = factory.getDepenseService().listerTous();
        s.reclamations = factory.getReclamationService().listerTous();
        s.parametres = factory.getParametreService().listerTous();
        s.historique = factory.getHistoriqueService().trouverRecents(200);
        s.notifications = factory.getNotificationService().lister(0, 500);

        String rawTarifs = extractParamValue(s.parametres, KEY_TARIFS_DATA);
        s.tarifs = rawTarifs.isEmpty() ? defaultTarifs() : deserializeTarifs(rawTarifs);
        String rawMaint = extractParamValue(s.parametres, KEY_MAINT_DATA);
        s.maintenances = deserializeMaintenances(rawMaint);
        return s;
    }

    private void applySnapshotDirect(Snapshot s) {
        roles.setAll(s.roles);
        utilisateurs.setAll(s.utilisateurs);
        clients.setAll(s.clients);
        transporteurs.setAll(s.transporteurs);
        vehicules.setAll(s.vehicules);
        manutentionnaires.setAll(s.manutentionnaires);
        demandes.setAll(s.demandes);
        devisList.setAll(s.devis);
        detailsDevis.setAll(s.detailsDevis);
        reservations.setAll(s.reservations);
        affectations.setAll(s.affectations);
        prestations.setAll(s.prestations);
        paiements.setAll(s.paiements);
        depenses.setAll(s.depenses);
        reclamations.setAll(s.reclamations);
        parametres.setAll(s.parametres);
        historiqueActions.setAll(s.historique);
        notifications.setAll(s.notifications);
        tarifsCatalogue.setAll(s.tarifs);
        maintenances.setAll(s.maintenances);
    }

    private void markSyncedNow() {
        lastSyncEpochMs = System.currentTimeMillis();
        runOnFx(() -> {
            syncState.set(postgresConnected ? SyncState.CONNECTED : SyncState.OFFLINE);
            lastSyncTime.set(LocalTime.now().format(SYNC_TIME_FMT));
            syncVersion.set(syncVersion.get() + 1);
        });
    }

    private static void runOnFxAndWait(Runnable action) {
        try {
            if (Platform.isFxApplicationThread()) {
                action.run();
                return;
            }
            CountDownLatch latch = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    action.run();
                } finally {
                    latch.countDown();
                }
            });
            latch.await(10, TimeUnit.SECONDS);
        } catch (IllegalStateException notInitialized) {
            action.run();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static void runOnFx(Runnable action) {
        try {
            if (Platform.isFxApplicationThread()) {
                action.run();
            } else {
                Platform.runLater(action);
            }
        } catch (IllegalStateException notInitialized) {
            // Mode hors-JavaFX (tests CLI / intégration)
            action.run();
        }
    }

    private void exigerConnexion() {
        if (!postgresConnected) {
            throw new DaoException("Base de données PostgreSQL indisponible : "
                    + (connectionError != null ? connectionError : "vérifiez le serveur PostgreSQL."));
        }
    }

    // ==================== AUTHENTIFICATION & SESSION ====================

    public Optional<Utilisateur> authenticate(String login, String password) {
        if (!postgresConnected) {
            initPostgres();
        }
        if (!postgresConnected) {
            return Optional.empty();
        }
        try {
            Utilisateur connecte = factory.getAuthService()
                    .connecter(login, password, factory.getSessionService());
            refreshAll();
            Utilisateur fresh = utilisateurs.stream()
                    .filter(u -> u.getId() == connecte.getId())
                    .findFirst().orElse(connecte);
            try {
                factory.getHistoriqueService().enregistrer(
                        fresh.getId(), "CONNEXION", "Utilisateur", fresh.getId(),
                        "Connexion de " + fresh.getPrenom() + " " + fresh.getNom());
                historiqueActions.setAll(factory.getHistoriqueService().trouverRecents(200));
            } catch (Exception ignored) {
            }
            return Optional.of(fresh);
        } catch (ValidationException | AccesRefuseException ex) {
            return Optional.empty();
        }
    }

    public void logout() {
        stopAutoSync();
        factory.getAuthService().deconnecter(factory.getSessionService());
    }

    // ==================== CRUD PERSISTÉ : CLIENTS ====================

    public Client ajouterClient(Client c) {
        exigerConnexion();
        Client saved = factory.getClientService().ajouter(c);
        clients.setAll(factory.getClientService().lister(0, 1000));
        logAction("CREATION", "Client", saved.getId(), "Nouveau client : " + saved.getNom());
        markSyncedNow();
        return saved;
    }

    public void modifierClient(Client c) {
        exigerConnexion();
        factory.getClientService().modifier(c);
        clients.setAll(factory.getClientService().lister(0, 1000));
        logAction("MODIFICATION", "Client", c.getId(), "Modification client : " + c.getNom());
        markSyncedNow();
    }

    public void supprimerClient(Client c) {
        exigerConnexion();
        factory.getClientService().supprimer(c.getId());
        clients.setAll(factory.getClientService().lister(0, 1000));
        logAction("SUPPRESSION", "Client", c.getId(), "Suppression client : " + c.getNom());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : TRANSPORTEURS ====================

    public Transporteur ajouterTransporteur(Transporteur t) {
        exigerConnexion();
        Transporteur saved = factory.getTransporteurService().ajouter(t);
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("CREATION", "Transporteur", saved.getId(), "Nouveau transporteur : " + saved.getNom());
        markSyncedNow();
        return saved;
    }

    public void modifierTransporteur(Transporteur t) {
        exigerConnexion();
        factory.getTransporteurService().modifier(t);
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("MODIFICATION", "Transporteur", t.getId(), "Modification transporteur : " + t.getNom());
        markSyncedNow();
    }

    public void toggleTransporteurActif(Transporteur t) {
        exigerConnexion();
        if (t.isActif()) {
            factory.getTransporteurService().desactiver(t.getId());
            t.setActif(false);
        } else {
            factory.getTransporteurService().activer(t.getId());
            t.setActif(true);
        }
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        markSyncedNow();
    }

    public void changerDisponibiliteTransporteur(int idTransporteur, Transporteur.StatutDisponibilite disponibilite) {
        exigerConnexion();
        factory.getTransporteurService().changerDisponibilite(idTransporteur, disponibilite);
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("DISPONIBILITE_TERRAIN", "Transporteur", idTransporteur,
                getTransporteurNameById(idTransporteur) + " -> " + disponibilite.name());
        markSyncedNow();
    }

    public void supprimerTransporteur(Transporteur t) {
        exigerConnexion();
        factory.getTransporteurService().supprimer(t.getId());
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("SUPPRESSION", "Transporteur", t.getId(), "Suppression transporteur : " + t.getNom());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : VÉHICULES ====================

    public Vehicule ajouterVehicule(Vehicule v) {
        exigerConnexion();
        Vehicule saved = factory.getVehiculeService().ajouter(v);
        vehicules.setAll(factory.getVehiculeService().listerTous());
        logAction("CREATION", "Vehicule", saved.getId(), "Nouveau véhicule : " + saved.getImmatriculation());
        markSyncedNow();
        return saved;
    }

    public void modifierVehicule(Vehicule v) {
        exigerConnexion();
        factory.getVehiculeService().modifier(v);
        vehicules.setAll(factory.getVehiculeService().listerTous());
        markSyncedNow();
    }

    public void toggleVehiculeDisponible(Vehicule v) {
        exigerConnexion();
        if (v.isDisponible()) {
            factory.getVehiculeService().declarerIndisponible(v.getId());
            v.setDisponible(false);
        } else {
            factory.getVehiculeService().declarerDisponible(v.getId());
            v.setDisponible(true);
        }
        vehicules.setAll(factory.getVehiculeService().listerTous());
        markSyncedNow();
    }

    public void supprimerVehicule(Vehicule v) {
        exigerConnexion();
        factory.getVehiculeService().supprimer(v.getId());
        vehicules.setAll(factory.getVehiculeService().listerTous());
        logAction("SUPPRESSION", "Vehicule", v.getId(), "Suppression véhicule : " + v.getImmatriculation());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : MANUTENTIONNAIRES ====================

    public Manutentionnaire ajouterManutentionnaire(Manutentionnaire m) {
        exigerConnexion();
        Manutentionnaire saved = factory.getManutentionnaireService().ajouter(m);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        logAction("CREATION", "Manutentionnaire", saved.getId(), "Nouvel agent : " + saved.getNom());
        markSyncedNow();
        return saved;
    }

    public void modifierManutentionnaire(Manutentionnaire m) {
        exigerConnexion();
        factory.getManutentionnaireService().modifier(m);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        markSyncedNow();
    }

    public void toggleManutentionnaireDisponible(Manutentionnaire m) {
        exigerConnexion();
        boolean next = !m.isDisponible();
        factory.getManutentionnaireService().changerDisponibilite(m.getId(), next);
        m.setDisponible(next);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        markSyncedNow();
    }

    public void changerDisponibiliteManutentionnaire(int idManutentionnaire, boolean disponible) {
        exigerConnexion();
        factory.getManutentionnaireService().changerDisponibilite(idManutentionnaire, disponible);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        logAction("DISPONIBILITE_TERRAIN", "Manutentionnaire", idManutentionnaire,
                getManutentionnaireNameById(idManutentionnaire) + " -> " + (disponible ? "DISPONIBLE" : "INDISPONIBLE"));
        markSyncedNow();
    }

    public void toggleManutentionnaireStatut(Manutentionnaire m) {
        exigerConnexion();
        Manutentionnaire.StatutManutentionnaire next =
                m.getStatut() == Manutentionnaire.StatutManutentionnaire.ACTIF
                        ? Manutentionnaire.StatutManutentionnaire.INACTIF
                        : Manutentionnaire.StatutManutentionnaire.ACTIF;
        factory.getManutentionnaireService().changerStatut(m.getId(), next);
        if (next == Manutentionnaire.StatutManutentionnaire.INACTIF && m.isDisponible()) {
            factory.getManutentionnaireService().changerDisponibilite(m.getId(), false);
        }
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        markSyncedNow();
    }

    public void supprimerManutentionnaire(Manutentionnaire m) {
        exigerConnexion();
        factory.getManutentionnaireService().supprimer(m.getId());
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : DEMANDES ====================

    public DemandeDemenagement ajouterDemande(DemandeDemenagement d) {
        exigerConnexion();
        DemandeDemenagement saved = factory.getDemandeService().ajouter(d);
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("CREATION", "DemandeDemenagement", saved.getId(),
                "Demande " + saved.getReference() + " (" + getClientNameById(saved.getIdClient()) + ")");
        markSyncedNow();
        return saved;
    }

    public void changerStatutDemande(DemandeDemenagement d, DemandeDemenagement.StatutDemande statut) {
        exigerConnexion();
        factory.getDemandeService().changerStatut(d.getId(), statut);
        d.setStatut(statut);
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("STATUT", "DemandeDemenagement", d.getId(),
                "Demande " + d.getReference() + " -> " + statut.name());
        markSyncedNow();
    }

    public void supprimerDemande(DemandeDemenagement d) {
        exigerConnexion();
        factory.getDemandeService().supprimer(d.getId());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("SUPPRESSION", "DemandeDemenagement", d.getId(), "Suppression demande " + d.getReference());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : DEVIS & DÉTAILS ====================

    public Devis ajouterDevis(Devis d) {
        exigerConnexion();
        Devis saved = factory.getDevisService().ajouter(d);
        devisList.setAll(factory.getDevisService().listerTous());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("CREATION", "Devis", saved.getId(),
                "Devis " + saved.getReference() + " (" + saved.getMontantTotal() + " FCFA)");
        markSyncedNow();
        return saved;
    }

    public void accepterDevis(Devis d) {
        exigerConnexion();
        factory.getDevisService().accepter(d.getId());
        d.setStatut(Devis.StatutDevis.ACCEPTE);
        devisList.setAll(factory.getDevisService().listerTous());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("VALIDATION", "Devis", d.getId(), "Devis " + d.getReference() + " accepté");
        markSyncedNow();
    }

    public void refuserDevis(Devis d) {
        exigerConnexion();
        factory.getDevisService().refuser(d.getId());
        d.setStatut(Devis.StatutDevis.REFUSE);
        devisList.setAll(factory.getDevisService().listerTous());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("REFUS", "Devis", d.getId(), "Devis " + d.getReference() + " refusé");
        markSyncedNow();
    }

    public DetailDevis ajouterDetailDevis(DetailDevis detail) {
        exigerConnexion();
        DetailDevis saved = factory.getDevisService().ajouterDetail(detail);
        refreshDetailsDevis();
        markSyncedNow();
        return saved;
    }

    public void supprimerDetailDevis(DetailDevis detail) {
        exigerConnexion();
        factory.getDevisService().supprimerDetail(detail.getId());
        refreshDetailsDevis();
        markSyncedNow();
    }

    private void refreshDetailsDevis() {
        List<DetailDevis> all = new ArrayList<>();
        for (Devis d : devisList) {
            all.addAll(factory.getDevisService().trouverDetails(d.getId()));
        }
        detailsDevis.setAll(all);
    }

    // ==================== CRUD PERSISTÉ : RÉSERVATIONS ====================

    public Reservation ajouterReservation(Reservation r) {
        exigerConnexion();
        Reservation saved = factory.getReservationService().ajouter(r);
        reservations.setAll(factory.getReservationService().listerTous());
        logAction("CREATION", "Reservation", saved.getId(), "Réservation " + saved.getReference());
        markSyncedNow();
        return saved;
    }

    public void confirmerReservation(Reservation r) {
        exigerConnexion();
        factory.getReservationService().confirmer(r.getId());
        r.setStatut(Reservation.StatutReservation.CONFIRMEE);
        reservations.setAll(factory.getReservationService().listerTous());
        logAction("VALIDATION", "Reservation", r.getId(), "Réservation " + r.getReference() + " confirmée");
        markSyncedNow();
    }

    public void supprimerReservation(Reservation r) {
        exigerConnexion();
        factory.getReservationService().supprimer(r.getId());
        reservations.setAll(factory.getReservationService().listerTous());
        affectations.setAll(factory.getAffectationService().lister(0, 1000));
        logAction("SUPPRESSION", "Reservation", r.getId(), "Suppression réservation " + r.getReference());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : AFFECTATIONS ====================

    public Affectation ajouterAffectation(int idReservation, Affectation.TypeRessource type, int idRessource) {
        exigerConnexion();
        Affectation saved;
        switch (type) {
            case VEHICULE:
                saved = factory.getAffectationService().affecterVehicule(idReservation, idRessource);
                break;
            case TRANSPORTEUR:
                saved = factory.getAffectationService().affecterTransporteur(idReservation, idRessource);
                break;
            case MANUTENTIONNAIRE:
                saved = factory.getAffectationService().affecterManutentionnaire(idReservation, idRessource);
                break;
            default:
                throw new ValidationException("Type de ressource inconnu.");
        }
        affectations.setAll(factory.getAffectationService().lister(0, 1000));
        logAction("AFFECTATION", "Affectation", saved.getId(),
                type.name() + " #" + idRessource + " affecté à " + getReservationRefById(idReservation));
        markSyncedNow();
        return saved;
    }

    public void supprimerAffectation(Affectation a) {
        exigerConnexion();
        factory.getAffectationService().supprimer(a.getId());
        affectations.setAll(factory.getAffectationService().lister(0, 1000));
        logAction("SUPPRESSION", "Affectation", a.getId(),
                "Retrait affectation sur " + getReservationRefById(a.getIdReservation()));
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : PRESTATIONS ====================

    public Prestation ajouterPrestation(Prestation p) {
        exigerConnexion();
        Prestation saved = factory.getPrestationService().ajouter(p);
        prestations.setAll(factory.getPrestationService().listerTous());
        logAction("CREATION", "Prestation", saved.getId(),
                "Prestation PRE-" + String.format("%04d", saved.getId()) + " créée");
        markSyncedNow();
        return saved;
    }

    public void changerEtatPrestation(Prestation p, Prestation.EtatPrestation etat) {
        exigerConnexion();
        factory.getPrestationService().changerEtat(p.getId(), etat);
        prestations.setAll(factory.getPrestationService().listerTous());
        logAction("STATUT", "Prestation", p.getId(),
                "Prestation PRE-" + String.format("%04d", p.getId()) + " -> " + etat.name());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : PAIEMENTS ====================

    public Paiement enregistrerPaiement(Paiement p) {
        exigerConnexion();
        Paiement saved = factory.getPaiementService().enregistrer(p);
        paiements.setAll(factory.getPaiementService().listerTous());
        logAction("ENCAISSEMENT", "Paiement", saved.getId(),
                "Paiement " + saved.getReference() + " (" + saved.getMontantPaye() + " FCFA)");
        markSyncedNow();
        return saved;
    }

    public void modifierPaiement(Paiement p) {
        exigerConnexion();
        factory.getPaiementService().modifier(p);
        paiements.setAll(factory.getPaiementService().listerTous());
        logAction("ENCAISSEMENT", "Paiement", p.getId(),
                "Mise à jour paiement " + p.getReference() + " (" + p.getMontantPaye() + " FCFA - " + p.getStatut() + ")");
        markSyncedNow();
    }

    public double getSoldeRestantReservation(int idReservation) {
        try {
            return factory.getPaiementService().calculerSoldeRestant(idReservation);
        } catch (Exception e) {
            return 0.0;
        }
    }

    // ==================== CRUD PERSISTÉ : DÉPENSES ====================

    public Depense ajouterDepense(Depense d) {
        exigerConnexion();
        Depense saved = factory.getDepenseService().ajouter(d);
        depenses.setAll(factory.getDepenseService().listerTous());
        logAction("DEPENSE", "Depense", saved.getId(),
                saved.getLibelle() + " (" + saved.getMontant() + " FCFA)");
        markSyncedNow();
        return saved;
    }

    public void supprimerDepense(Depense d) {
        exigerConnexion();
        factory.getDepenseService().supprimer(d.getId());
        depenses.setAll(factory.getDepenseService().listerTous());
        logAction("SUPPRESSION", "Depense", d.getId(), "Suppression dépense : " + d.getLibelle());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : RÉCLAMATIONS ====================

    public Reclamation ajouterReclamation(Reclamation r) {
        exigerConnexion();
        Reclamation saved = factory.getReclamationService().ajouter(r);
        reclamations.setAll(factory.getReclamationService().listerTous());
        logAction("CREATION", "Reclamation", saved.getId(), "Réclamation " + saved.getReference());
        markSyncedNow();
        return saved;
    }

    public void traiterReclamation(Reclamation r, Reclamation.StatutReclamation statut, String commentaire) {
        exigerConnexion();
        factory.getReclamationService().traiter(r.getId(), statut, commentaire);
        reclamations.setAll(factory.getReclamationService().listerTous());
        logAction("TRAITEMENT", "Reclamation", r.getId(),
                "Réclamation " + r.getReference() + " -> " + statut.name());
        markSyncedNow();
    }

    public void supprimerReclamation(Reclamation r) {
        exigerConnexion();
        factory.getReclamationService().supprimer(r.getId());
        reclamations.setAll(factory.getReclamationService().listerTous());
        logAction("SUPPRESSION", "Reclamation", r.getId(), "Suppression réclamation " + r.getReference());
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : UTILISATEURS ====================

    public Utilisateur ajouterUtilisateur(Utilisateur u) {
        exigerConnexion();
        Utilisateur saved = factory.getUtilisateurService().ajouter(u);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("CREATION", "Utilisateur", saved.getId(), "Nouvel utilisateur : @" + saved.getLogin());
        markSyncedNow();
        return saved;
    }

    public void modifierUtilisateur(Utilisateur u) {
        exigerConnexion();
        factory.getUtilisateurService().modifier(u);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        markSyncedNow();
    }

    public void setUtilisateurActif(Utilisateur u, boolean actif) {
        exigerConnexion();
        if (actif) {
            factory.getUtilisateurService().activer(u.getId());
        } else {
            factory.getUtilisateurService().desactiver(u.getId());
        }
        u.setActif(actif);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("SECURITE", "Utilisateur", u.getId(),
                "Compte @" + u.getLogin() + (actif ? " activé" : " désactivé"));
        markSyncedNow();
    }

    public void supprimerUtilisateur(Utilisateur u) {
        exigerConnexion();
        factory.getUtilisateurService().supprimer(u.getId());
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("SUPPRESSION", "Utilisateur", u.getId(), "Suppression utilisateur : @" + u.getLogin());
        markSyncedNow();
    }

    public void changerMotDePasse(int idUtilisateur, String ancien, String nouveau) {
        exigerConnexion();
        factory.getAuthService().changerMotDePasse(idUtilisateur, ancien, nouveau);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("SECURITE", "Utilisateur", idUtilisateur, "Changement de mot de passe réussi");
        markSyncedNow();
    }

    // ==================== CRUD PERSISTÉ : PARAMÈTRES ====================

    public void saveOrUpdateParametre(String cle, String valeur, String description) {
        exigerConnexion();
        saveOrUpdateParametreInternal(cle, valeur, description);
        parametres.setAll(factory.getParametreService().listerTous());
        markSyncedNow();
    }

    /**
     * Persiste une clé système dans la table {@code parametre} sans dépendre du thread JavaFX.
     */
    public void saveOrUpdateParametreSystem(String cle, String valeur, String description) {
        if (!postgresConnected) return;
        saveOrUpdateParametreInternal(cle, valeur, description);
    }

    public String getParametreValeur(String cle, String defaut) {
        String val = extractParamValue(parametres, cle);
        if (!val.isEmpty()) return val;
        if (postgresConnected) {
            try {
                String dbVal = factory.getParametreService().getValeur(cle, "");
                if (!dbVal.isEmpty()) return dbVal;
            } catch (Exception ignored) {
            }
        }
        return defaut;
    }

    /**
     * Lit une clé système directement depuis PostgreSQL (évite les valeurs en cache obsolètes).
     */
    public String getParametreSystemFromDb(String cle, String defaut) {
        if (postgresConnected) {
            try {
                return factory.getParametreService().getValeur(cle, defaut);
            } catch (Exception ignored) {
            }
        }
        return getParametreValeur(cle, defaut);
    }

    public int getAdminUserId() {
        Role adminRole = roles.stream()
                .filter(r -> SessionManager.ROLE_ADMIN.equalsIgnoreCase(r.getNom()))
                .findFirst().orElse(null);
        if (adminRole != null) {
            Optional<Utilisateur> admin = utilisateurs.stream()
                    .filter(u -> u.getIdRole() == adminRole.getId() && u.isActif())
                    .findFirst();
            if (admin.isPresent()) {
                return admin.get().getId();
            }
        }
        return utilisateurs.isEmpty() ? 1 : utilisateurs.get(0).getId();
    }

    private void saveOrUpdateParametreInternal(String cle, String valeur, String description) {
        try {
            factory.getParametreService().trouverParCle(cle);
            factory.getParametreService().modifierValeur(cle, valeur);
        } catch (Exception ignored) {
            factory.getParametreService().ajouter(new Parametre(0, cle, valeur, description));
        }
    }

    // ==================== CRUD PERSISTÉ : TARIFS & MAINTENANCES ====================

    public void ajouterTarif(TarifCatalogue t) {
        exigerConnexion();
        List<TarifCatalogue> copy = new ArrayList<>(tarifsCatalogue);
        copy.add(t);
        persistTarifsList(copy);
        tarifsCatalogue.setAll(copy);
        logAction("CREATION", "Parametre", t.getId(), "Nouveau tarif catalogue : " + t.getCode());
        markSyncedNow();
    }

    public void sauvegarderTarifs() {
        exigerConnexion();
        persistTarifsList(new ArrayList<>(tarifsCatalogue));
        markSyncedNow();
    }

    public void supprimerTarif(TarifCatalogue t) {
        exigerConnexion();
        List<TarifCatalogue> copy = new ArrayList<>(tarifsCatalogue);
        copy.remove(t);
        persistTarifsList(copy);
        tarifsCatalogue.setAll(copy);
        logAction("SUPPRESSION", "Parametre", t.getId(), "Suppression tarif catalogue : " + t.getCode());
        markSyncedNow();
    }

    public void ajouterMaintenance(MaintenanceVehicule m, Vehicule vehicule) {
        exigerConnexion();
        if (vehicule != null && "EN_COURS".equals(m.getStatut())) {
            vehicule.setEtat(Vehicule.EtatVehicule.A_REVISER);
            vehicule.setDisponible(false);
            factory.getVehiculeService().modifier(vehicule);
            vehicules.setAll(factory.getVehiculeService().listerTous());
        }
        List<MaintenanceVehicule> copy = new ArrayList<>(maintenances);
        copy.add(0, m);
        persistMaintenancesList(copy);
        maintenances.setAll(copy);
        logAction("MAINTENANCE", "Vehicule", m.getIdVehicule(),
                m.getTypeIntervention() + " sur " + getVehiculeLabelById(m.getIdVehicule()));
        markSyncedNow();
    }

    public void cloturerMaintenance(MaintenanceVehicule m) {
        exigerConnexion();
        m.setStatut("TERMINEE");
        vehicules.stream().filter(v -> v.getId() == m.getIdVehicule()).findFirst().ifPresent(v -> {
            v.setEtat(Vehicule.EtatVehicule.BON);
            v.setDisponible(true);
            factory.getVehiculeService().modifier(v);
        });
        vehicules.setAll(factory.getVehiculeService().listerTous());
        persistMaintenancesList(new ArrayList<>(maintenances));
        logAction("MAINTENANCE", "Vehicule", m.getIdVehicule(),
                "Intervention clôturée : " + getVehiculeLabelById(m.getIdVehicule()) + " remis en service");
        markSyncedNow();
    }

    public void supprimerMaintenance(MaintenanceVehicule m) {
        exigerConnexion();
        List<MaintenanceVehicule> copy = new ArrayList<>(maintenances);
        copy.remove(m);
        persistMaintenancesList(copy);
        maintenances.setAll(copy);
        markSyncedNow();
    }

    private void persistTarifsList(List<TarifCatalogue> list) {
        StringBuilder sb = new StringBuilder();
        for (TarifCatalogue t : list) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(t.getId()).append('|')
                    .append(enc(t.getCode())).append('|')
                    .append(enc(t.getLibelle())).append('|')
                    .append(enc(t.getCategorie())).append('|')
                    .append(enc(t.getUnite())).append('|')
                    .append(t.getPrixUnitaire());
        }
        saveOrUpdateParametreInternal(KEY_TARIFS_DATA, sb.toString(), "Catalogue des tarifs unitaires (système)");
    }

    private void persistMaintenancesList(List<MaintenanceVehicule> list) {
        StringBuilder sb = new StringBuilder();
        for (MaintenanceVehicule m : list) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(m.getId()).append('|')
                    .append(m.getIdVehicule()).append('|')
                    .append(enc(m.getTypeIntervention())).append('|')
                    .append(enc(m.getDescription())).append('|')
                    .append(m.getDateIntervention() != null ? m.getDateIntervention().toString() : "").append('|')
                    .append(m.getCout()).append('|')
                    .append(enc(m.getStatut())).append('|')
                    .append(enc(m.getGarage()));
        }
        saveOrUpdateParametreInternal(KEY_MAINT_DATA, sb.toString(), "Journal des maintenances flotte (système)");
    }

    private static List<TarifCatalogue> deserializeTarifs(String raw) {
        List<TarifCatalogue> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) return out;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 6) {
                try {
                    out.add(new TarifCatalogue(Integer.parseInt(p[0]), dec(p[1]), dec(p[2]),
                            dec(p[3]), dec(p[4]), Double.parseDouble(p[5])));
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    private static List<MaintenanceVehicule> deserializeMaintenances(String raw) {
        List<MaintenanceVehicule> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) return out;
        for (String line : raw.split("\n")) {
            if (line.isBlank()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length >= 8) {
                try {
                    LocalDate d = p[4].isBlank() ? LocalDate.now() : LocalDate.parse(p[4]);
                    out.add(new MaintenanceVehicule(Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                            dec(p[2]), dec(p[3]), d, Double.parseDouble(p[5]), dec(p[6]), dec(p[7])));
                } catch (Exception ignored) {
                }
            }
        }
        return out;
    }

    private static String enc(String s) {
        return Base64.getEncoder().encodeToString((s == null ? "" : s).getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String s) {
        if (s == null || s.isEmpty()) return "";
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }

    private static String extractParamValue(List<Parametre> list, String key) {
        return list.stream()
                .filter(p -> key.equalsIgnoreCase(p.getCle()))
                .map(p -> p.getValeur() != null ? p.getValeur() : "")
                .findFirst().orElse("");
    }

    private static List<TarifCatalogue> defaultTarifs() {
        return List.of(
                new TarifCatalogue(1, "TRF-CAM-22", "Location Camion 22 m3 avec chauffeur", "Transport", "Forfait / jour", 150000),
                new TarifCatalogue(2, "TRF-FRG-14", "Location Fourgon 14 m3 avec chauffeur", "Transport", "Forfait / jour", 95000),
                new TarifCatalogue(3, "TRF-PL-35", "Location Poids Lourd 35 m3", "Transport", "Forfait / jour", 260000),
                new TarifCatalogue(4, "TRF-KM", "Kilométrage interurbain supplémentaire", "Transport", "Par km", 1200),
                new TarifCatalogue(5, "TRF-MAN", "Agent manutentionnaire qualifié", "Main d'oeuvre", "Agent / jour", 30000),
                new TarifCatalogue(6, "TRF-EMB-STD", "Kit emballage standard (20 cartons + adhésif)", "Emballage", "Kit", 35000),
                new TarifCatalogue(7, "TRF-EMB-FRG", "Protection fragile & film bulle renforcé", "Emballage", "Forfait", 25000),
                new TarifCatalogue(8, "TRF-ETG", "Supplément étage sans ascenseur", "Logistique", "Par étage", 15000),
                new TarifCatalogue(9, "TRF-MNT", "Démontage & remontage mobilier", "Service", "Forfait", 25000)
        );
    }

    private void seedDefaultTarifsMemoryOnly() {
        tarifsCatalogue.setAll(defaultTarifs());
    }

    // ==================== CRUD PERSISTÉ : NOTIFICATIONS ====================

    public Notification envoyerNotification(int idUtilisateur, String titre, String message) {
        exigerConnexion();
        Notification saved = factory.getNotificationService().envoyer(idUtilisateur, titre, message);
        notifications.setAll(factory.getNotificationService().lister(0, 500));
        logAction("NOTIFICATION", "Notification", saved.getId(), "Diffusion alerte : " + titre);
        markSyncedNow();
        return saved;
    }

    public void toggleNotificationLue(Notification n) {
        exigerConnexion();
        boolean next = !n.isLue();
        factory.getNotificationService().changerEtatLecture(n.getId(), next);
        n.setLue(next);
        notifications.setAll(factory.getNotificationService().lister(0, 500));
        markSyncedNow();
    }

    public void marquerToutesNotificationsLues() {
        exigerConnexion();
        for (Notification n : new ArrayList<>(notifications)) {
            if (!n.isLue()) {
                factory.getNotificationService().marquerCommeLue(n.getId());
            }
        }
        notifications.setAll(factory.getNotificationService().lister(0, 500));
        markSyncedNow();
    }

    public void supprimerNotification(Notification n) {
        exigerConnexion();
        factory.getNotificationService().supprimer(n.getId());
        notifications.setAll(factory.getNotificationService().lister(0, 500));
        markSyncedNow();
    }

    // ==================== JOURNAL D'AUDIT ====================

    public void logAction(String action, String entite, int idEntite, String details) {
        Utilisateur current = SessionManager.getCurrentUser();
        int uid = current != null ? current.getId()
                : (!utilisateurs.isEmpty() ? utilisateurs.get(0).getId() : 1);
        if (postgresConnected) {
            try {
                factory.getHistoriqueService().enregistrer(uid, action, entite, Math.max(0, idEntite), details);
                historiqueActions.setAll(factory.getHistoriqueService().trouverRecents(200));
                return;
            } catch (Exception ex) {
                System.err.println("[AUDIT] Erreur enregistrement historique : " + ex.getMessage());
            }
        }
        historiqueActions.add(0, new HistoriqueAction(
                nextId(), uid, action, entite, Math.max(0, idEntite), details, LocalDateTime.now()));
    }

    // ==================== LOOKUPS UTILITAIRES ====================

    public Role findRoleById(int idRole) {
        return roles.stream().filter(r -> r.getId() == idRole).findFirst().orElse(null);
    }

    public String getClientNameById(int idClient) {
        return clients.stream()
                .filter(c -> c.getId() == idClient)
                .map(c -> (c.getNom() + (c.getPrenom() != null && !c.getPrenom().isBlank() ? " " + c.getPrenom() : "")).trim())
                .findFirst()
                .orElse("Client #" + idClient);
    }

    public String getVehiculeLabelById(int idVehicule) {
        return vehicules.stream()
                .filter(v -> v.getId() == idVehicule)
                .map(v -> v.getImmatriculation() + " (" + v.getMarque() + " " + v.getModele() + ")")
                .findFirst()
                .orElse("Véhicule #" + idVehicule);
    }

    public String getTransporteurNameById(int idTransporteur) {
        return transporteurs.stream()
                .filter(t -> t.getId() == idTransporteur)
                .map(t -> (t.getNom() + " " + (t.getPrenom() != null ? t.getPrenom() : "")).trim())
                .findFirst()
                .orElse("Transporteur #" + idTransporteur);
    }

    public String getDemandeRefById(int idDemande) {
        return demandes.stream()
                .filter(d -> d.getId() == idDemande)
                .map(DemandeDemenagement::getReference)
                .findFirst()
                .orElse("DEM-#" + idDemande);
    }

    public String getReservationRefById(int idReservation) {
        return reservations.stream()
                .filter(r -> r.getId() == idReservation)
                .map(Reservation::getReference)
                .findFirst()
                .orElse("RES-#" + idReservation);
    }

    public String getManutentionnaireNameById(int idManutentionnaire) {
        return manutentionnaires.stream()
                .filter(m -> m.getId() == idManutentionnaire)
                .map(m -> (m.getNom() + " " + (m.getPrenom() != null ? m.getPrenom() : "")).trim())
                .findFirst()
                .orElse("Manutentionnaire #" + idManutentionnaire);
    }

    public String getUtilisateurNameById(int idUtilisateur) {
        return utilisateurs.stream()
                .filter(u -> u.getId() == idUtilisateur)
                .map(u -> (u.getPrenom() + " " + u.getNom()).trim())
                .findFirst()
                .orElse("Utilisateur #" + idUtilisateur);
    }

    public String getDevisRefById(int idDevis) {
        return devisList.stream()
                .filter(d -> d.getId() == idDevis)
                .map(Devis::getReference)
                .findFirst()
                .orElse("DEV-#" + idDevis);
    }

    // ==================== GETTERS LISTES OBSERVABLES ====================

    public ObservableList<Role> getRoles() { return roles; }
    public ObservableList<Utilisateur> getUtilisateurs() { return utilisateurs; }
    public ObservableList<Client> getClients() { return clients; }
    public ObservableList<Transporteur> getTransporteurs() { return transporteurs; }
    public ObservableList<Vehicule> getVehicules() { return vehicules; }
    public ObservableList<Manutentionnaire> getManutentionnaires() { return manutentionnaires; }
    public ObservableList<DemandeDemenagement> getDemandes() { return demandes; }
    public ObservableList<Devis> getDevisList() { return devisList; }
    public ObservableList<Reservation> getReservations() { return reservations; }
    public ObservableList<Affectation> getAffectations() { return affectations; }
    public ObservableList<Prestation> getPrestations() { return prestations; }
    public ObservableList<Paiement> getPaiements() { return paiements; }
    public ObservableList<Depense> getDepenses() { return depenses; }
    public ObservableList<Reclamation> getReclamations() { return reclamations; }
    public ObservableList<Parametre> getParametres() { return parametres; }
    public ObservableList<DetailDevis> getDetailsDevis() { return detailsDevis; }
    public ObservableList<HistoriqueAction> getHistoriqueActions() { return historiqueActions; }
    public ObservableList<Notification> getNotifications() { return notifications; }
    public ObservableList<TarifCatalogue> getTarifsCatalogue() { return tarifsCatalogue; }
    public ObservableList<MaintenanceVehicule> getMaintenances() { return maintenances; }
}
