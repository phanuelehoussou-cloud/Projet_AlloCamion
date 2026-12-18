package com.allocamion.service;

import com.allocamion.controller.SessionManager;
import com.allocamion.database.DatabaseConnection;
import com.allocamion.database.ServiceFactory;
import com.allocamion.model.*;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.DaoException;
import com.allocamion.util.ValidationException;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pont central entre l'interface JavaFX et le backend PostgreSQL ({@link ServiceFactory}).
 *
 * <p>Conserve les listes observables JavaFX utilisées par les écrans tout en persistant
 * chaque création, modification, suppression et changement d'état dans PostgreSQL via
 * les services métier (application des règles RG01 à RG14, hachage PBKDF2, références uniques).</p>
 */
public final class MockDataStore {

    private static MockDataStore instance;

    private final ServiceFactory factory = new ServiceFactory();
    private final AtomicInteger localSeq = new AtomicInteger(100);
    private boolean postgresConnected;
    private String connectionError;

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

    private MockDataStore() {
        seedUiHelpers();
        initPostgres();
    }

    public static synchronized MockDataStore getInstance() {
        if (instance == null) {
            instance = new MockDataStore();
        }
        return instance;
    }

    public ServiceFactory getServiceFactory() {
        return factory;
    }

    public boolean isPostgresConnected() {
        return postgresConnected;
    }

    public String getConnectionError() {
        return connectionError;
    }

    public String getDatabaseUrl() {
        return DatabaseConnection.getUrl();
    }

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
            ensureRolesAndSeedIfEmpty();
            refreshAll();
            alignMaintenancesWithVehicles();
        } catch (Exception ex) {
            postgresConnected = false;
            connectionError = ex.getMessage();
            System.err.println("[ALLÔCAMION] Impossible de se connecter à PostgreSQL : " + ex.getMessage());
            ex.printStackTrace(System.err);
        }
    }

    private void ensureRolesAndSeedIfEmpty() {
        Role rAdmin = ensureRole(SessionManager.ROLE_ADMIN, "Gestion globale de l'application, utilisateurs et paramètres");
        Role rGestion = ensureRole(SessionManager.ROLE_GESTION, "Clients, demandes, devis, réservations et dossiers");
        Role rLogistique = ensureRole(SessionManager.ROLE_LOGISTIQUE, "Véhicules, transporteurs, manutentionnaires et interventions");
        Role rFinancier = ensureRole(SessionManager.ROLE_FINANCIER, "Paiements, dépenses, soldes et rapports financiers");

        // Paramètres d'entreprise par défaut (sans écraser les existants)
        ensureParam("ENTREPRISE_NOM", "ALLÔCAMION CI", "Nom commercial affiché sur les documents");
        ensureParam("DEVISE", "FCFA", "Devise utilisée dans les devis et paiements");
        ensureParam("VALIDITE_DEVIS_JOURS", "15", "Durée de validité par défaut d'un devis (en jours)");
        ensureParam("TELEPHONE_SUPPORT", "+225 27 22 00 11 22", "Numéro du service client");

        // Créer les 4 comptes de démonstration si aucun utilisateur n'existe encore en base
        if (factory.getUtilisateurService().listerTous().isEmpty()) {
            Utilisateur uAdmin = factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "EZOUA", "Christ", "admin", "allocamion2026",
                    "admin@allocamion.ci", "0708112233", rAdmin.getId(), true, null, null));
            Utilisateur uGestion = factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "KOUASSI", "Aya", "gestion", "allocamion2026",
                    "gestion@allocamion.ci", "0708223344", rGestion.getId(), true, null, null));
            Utilisateur uLog = factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "KONÉ", "Moussa", "logistique", "allocamion2026",
                    "logistique@allocamion.ci", "0708334455", rLogistique.getId(), true, null, null));
            Utilisateur uFin = factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "DIALLO", "Mariam", "finance", "allocamion2026",
                    "finance@allocamion.ci", "0708445566", rFinancier.getId(), true, null, null));

            if (factory.getClientService().lister(0, 10).isEmpty()) {
                seedInitialBusinessData(uAdmin, uGestion, uLog, uFin);
            }
        }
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

    private void seedInitialBusinessData(Utilisateur uAdmin, Utilisateur uGestion,
                                         Utilisateur uLog, Utilisateur uFin) {
        LocalDateTime now = LocalDateTime.now();

        // 1. Clients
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

        // 2. Transporteurs
        Transporteur t1 = new Transporteur(true, Transporteur.StatutDisponibilite.DISPONIBLE,
                "Chauffeur poids lourd 8 ans d'expérience", "CI-ABJ-88412",
                "Yopougon Niangon", "0709112233", "Ibrahim", "TRAORÉ", 0);
        t1 = factory.getTransporteurService().ajouter(t1);

        Transporteur t2 = new Transporteur(true, Transporteur.StatutDisponibilite.DISPONIBLE,
                "Spécialiste déménagements bureaux & entreprises", "CI-ABJ-55190",
                "Abobo Dokui", "0504778899", "Serge", "N'GUESSAN", 0);
        t2 = factory.getTransporteurService().ajouter(t2);

        Transporteur t3 = new Transporteur(true, Transporteur.StatutDisponibilite.INDISPONIBLE,
                "Transport urbain et interurbain", "CI-ABJ-66201",
                "Koumassi Remblais", "0102334455", "Adama", "COULIBALY", 0);
        t3 = factory.getTransporteurService().ajouter(t3);

        // 3. Véhicules
        Vehicule v1 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "AA-452-CI", "Isuzu", "NPR 75", Vehicule.TypeVehicule.CAMION,
                22.0, t1.getId(), Vehicule.EtatVehicule.BON, true));
        Vehicule v2 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "BB-819-CI", "Renault", "Master L3H2", Vehicule.TypeVehicule.FOURGON,
                14.0, t2.getId(), Vehicule.EtatVehicule.BON, true));
        Vehicule v3 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "CC-104-CI", "Mercedes", "Atego 1218", Vehicule.TypeVehicule.POIDS_LOURD,
                35.0, t1.getId(), Vehicule.EtatVehicule.BON, true));
        Vehicule v4 = factory.getVehiculeService().ajouter(new Vehicule(
                0, "DD-309-CI", "Toyota", "Dyna 150", Vehicule.TypeVehicule.CAMIONNETTE,
                9.5, t3.getId(), Vehicule.EtatVehicule.A_REVISER, false));

        // 4. Manutentionnaires
        Manutentionnaire m1 = factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "OUATTARA", "Lassina", "0701122334", "Abobo",
                "Emballage fragile, montage meubles", true, Manutentionnaire.StatutManutentionnaire.ACTIF));
        factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "GBA", "Franck", "0502233445", "Yopougon",
                "Port charges lourdes, électroménager", true, Manutentionnaire.StatutManutentionnaire.ACTIF));
        factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "KOFFI", "Arnaud", "0103344556", "Koumassi",
                "Démontage bureaux & matériel IT", false, Manutentionnaire.StatutManutentionnaire.ACTIF));

        // 5. Demandes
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

        // 6. Devis + Lignes détaillées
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

        // 7. Réservations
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

        // 8. Affectations
        factory.getAffectationService().affecterVehicule(res1.getId(), v1.getId());
        factory.getAffectationService().affecterTransporteur(res1.getId(), t1.getId());
        factory.getAffectationService().affecterManutentionnaire(res1.getId(), m1.getId());

        // 9. Prestations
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

        // Mettre v3 indisponible comme dans la démo (après création de p2)
        factory.getVehiculeService().declarerIndisponible(v3.getId());

        // 10. Paiements
        Paiement pay1 = factory.getPaiementService().enregistrer(new Paiement(
                0, null, c1.getId(), res1.getId(), p1.getId(), 140000,
                LocalDate.now().minusDays(1), Paiement.ModePaiement.MOBILE_MONEY, null));
        factory.getPaiementService().enregistrer(new Paiement(
                0, null, c4.getId(), res3.getId(), p2.getId(), 450000,
                LocalDate.now().minusDays(3), Paiement.ModePaiement.VIREMENT, null));

        // 11. Dépenses
        factory.getDepenseService().ajouter(new Depense(
                0, "Carburant Diesel Camion AA-452-CI", 45000,
                LocalDate.now().minusDays(1), "Carburant", p1.getId(), uFin.getId()));
        factory.getDepenseService().ajouter(new Depense(
                0, "Cartons renforcés & film bulle", 32000,
                LocalDate.now().minusDays(2), "Matériel emballage", p1.getId(), uFin.getId()));

        // 12. Réclamation
        Reclamation rec1 = factory.getReclamationService().ajouter(new Reclamation(
                0, null, c4.getId(), p2.getId(),
                "Légère rayure constatée sur un bureau lors du déchargement.",
                LocalDate.now().minusDays(2), null, null));
        factory.getReclamationService().traiter(rec1.getId(), Reclamation.StatutReclamation.EN_COURS,
                "Prise de contact avec le client effectuée.");

        // 13. Historique d'audit
        factory.getHistoriqueService().enregistrer(uAdmin.getId(), "CONNEXION", "Utilisateur", uAdmin.getId(),
                "Initialisation du compte administrateur Christ EZOUA");
        factory.getHistoriqueService().enregistrer(uGestion.getId(), "CREATION", "DemandeDemenagement", d3.getId(),
                "Création de la demande " + d3.getReference() + " (BAMBA Fatoumata)");
        factory.getHistoriqueService().enregistrer(uGestion.getId(), "VALIDATION", "Devis", dev1.getId(),
                "Devis " + dev1.getReference() + " accepté (280 000 FCFA)");
        factory.getHistoriqueService().enregistrer(uLog.getId(), "AFFECTATION", "Affectation", res1.getId(),
                "Camion AA-452-CI affecté à " + res1.getReference());
        factory.getHistoriqueService().enregistrer(uFin.getId(), "ENCAISSEMENT", "Paiement", pay1.getId(),
                "Paiement partiel " + pay1.getReference() + " (140 000 FCFA - Mobile Money)");
        factory.getHistoriqueService().enregistrer(uLog.getId(), "MAINTENANCE", "Vehicule", v4.getId(),
                "Mise en révision du véhicule DD-309-CI (Toyota Dyna 150)");

        // 14. Notifications
        factory.getNotificationService().envoyer(uAdmin.getId(),
                "Nouvelle demande " + d3.getReference(),
                "BAMBA Fatoumata souhaite un déménagement Marcory -> Bingerville (26 m3).");
        factory.getNotificationService().envoyer(uAdmin.getId(),
                "Véhicule DD-309-CI à réviser",
                "Toyota Dyna 150 en révision chez Garage Ivoire Auto (indisponible).");
        factory.getNotificationService().envoyer(uAdmin.getId(),
                "Paiement partiel " + pay1.getReference(),
                "140 000 FCFA encaissés sur 280 000 FCFA - solde en attente.");
        Notification n4 = factory.getNotificationService().envoyer(uAdmin.getId(),
                "Réclamation " + rec1.getReference() + " en cours",
                "GROUPE LAGUNE - suivi qualité actif sur la prestation #" + p2.getId() + ".");
        factory.getNotificationService().marquerCommeLue(n4.getId());
        Notification n5 = factory.getNotificationService().envoyer(uAdmin.getId(),
                "Devis " + dev1.getReference() + " accepté",
                "Le client YAO Kouadio Jean a validé son devis de 280 000 FCFA.");
        factory.getNotificationService().marquerCommeLue(n5.getId());
    }

    private void seedUiHelpers() {
        tarifsCatalogue.setAll(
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

    private void alignMaintenancesWithVehicles() {
        if (!maintenances.isEmpty() || vehicules.isEmpty()) return;
        int idReviser = vehicules.stream()
                .filter(v -> v.getEtat() != Vehicule.EtatVehicule.BON)
                .map(Vehicule::getId).findFirst().orElse(vehicules.get(0).getId());
        int idFirst = vehicules.get(0).getId();
        int idThird = vehicules.size() >= 3 ? vehicules.get(2).getId() : idFirst;

        maintenances.setAll(
                new MaintenanceVehicule(1, idReviser, "Révision freins & vidange",
                        "Contrôle plaquettes avant, vidange 10W40 et filtres",
                        LocalDate.now().plusDays(1), 115000, "EN_COURS", "Garage Ivoire Auto - Marcory"),
                new MaintenanceVehicule(2, idFirst, "Visite technique annuelle",
                        "Contrôle SICTA validé sans anomalie",
                        LocalDate.now().minusDays(18), 45000, "TERMINEE", "Centre SICTA Vridi"),
                new MaintenanceVehicule(3, idThird, "Remplacement pneumatiques arrière",
                        "Pose de 2 pneus poids lourd renforcés",
                        LocalDate.now().minusDays(9), 280000, "TERMINEE", "Abidjan Pneus Pro - Treichville")
        );
    }

    // ==================== SYNCHRONISATION COMPLÈTE ====================

    public void refreshAll() {
        if (!postgresConnected) return;
        roles.setAll(factory.getRoleService().listerTous());
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        clients.setAll(factory.getClientService().lister(0, 1000));
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        vehicules.setAll(factory.getVehiculeService().listerTous());
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        demandes.setAll(factory.getDemandeService().listerTous());
        devisList.setAll(factory.getDevisService().listerTous());
        refreshDetailsDevis();
        reservations.setAll(factory.getReservationService().listerTous());
        affectations.setAll(factory.getAffectationService().lister(0, 1000));
        prestations.setAll(factory.getPrestationService().listerTous());
        paiements.setAll(factory.getPaiementService().listerTous());
        depenses.setAll(factory.getDepenseService().listerTous());
        reclamations.setAll(factory.getReclamationService().listerTous());
        parametres.setAll(factory.getParametreService().listerTous());
        historiqueActions.setAll(factory.getHistoriqueService().trouverRecents(200));
        notifications.setAll(factory.getNotificationService().lister(0, 500));
    }

    private void refreshDetailsDevis() {
        List<DetailDevis> all = new ArrayList<>();
        for (Devis d : devisList) {
            all.addAll(factory.getDevisService().trouverDetails(d.getId()));
        }
        detailsDevis.setAll(all);
    }

    // ==================== AUTHENTIFICATION & SESSION ====================

    public Optional<Utilisateur> authenticate(String login, String password) {
        if (!postgresConnected) {
            return Optional.empty();
        }
        try {
            Utilisateur connecte = factory.getAuthService()
                    .connecter(login, password, factory.getSessionService());
            utilisateurs.setAll(factory.getUtilisateurService().listerTous());
            // Recharger l'utilisateur mis à jour (avec derniere_connexion)
            Utilisateur fresh = utilisateurs.stream()
                    .filter(u -> u.getId() == connecte.getId())
                    .findFirst().orElse(connecte);
            try {
                factory.getHistoriqueService().enregistrer(
                        fresh.getId(), "CONNEXION", "Utilisateur", fresh.getId(),
                        "Connexion de " + fresh.getPrenom() + " " + fresh.getNom());
                historiqueActions.setAll(factory.getHistoriqueService().trouverRecents(200));
            } catch (Exception ignored) {
                // Ne pas bloquer la connexion si l'audit échoue
            }
            return Optional.of(fresh);
        } catch (ValidationException | AccesRefuseException ex) {
            return Optional.empty();
        }
    }

    public void logout() {
        factory.getAuthService().deconnecter(factory.getSessionService());
    }

    // ==================== CRUD PERSISTÉ : CLIENTS ====================

    public Client ajouterClient(Client c) {
        Client saved = factory.getClientService().ajouter(c);
        clients.setAll(factory.getClientService().lister(0, 1000));
        logAction("CREATION", "Client", saved.getId(), "Nouveau client : " + saved.getNom());
        return saved;
    }

    public void modifierClient(Client c) {
        factory.getClientService().modifier(c);
        clients.setAll(factory.getClientService().lister(0, 1000));
        logAction("MODIFICATION", "Client", c.getId(), "Modification client : " + c.getNom());
    }

    public void supprimerClient(Client c) {
        factory.getClientService().supprimer(c.getId());
        clients.setAll(factory.getClientService().lister(0, 1000));
        logAction("SUPPRESSION", "Client", c.getId(), "Suppression client : " + c.getNom());
    }

    // ==================== CRUD PERSISTÉ : TRANSPORTEURS ====================

    public Transporteur ajouterTransporteur(Transporteur t) {
        Transporteur saved = factory.getTransporteurService().ajouter(t);
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("CREATION", "Transporteur", saved.getId(), "Nouveau transporteur : " + saved.getNom());
        return saved;
    }

    public void modifierTransporteur(Transporteur t) {
        factory.getTransporteurService().modifier(t);
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("MODIFICATION", "Transporteur", t.getId(), "Modification transporteur : " + t.getNom());
    }

    public void toggleTransporteurActif(Transporteur t) {
        if (t.isActif()) {
            factory.getTransporteurService().desactiver(t.getId());
            t.setActif(false);
        } else {
            factory.getTransporteurService().activer(t.getId());
            t.setActif(true);
        }
        transporteurs.setAll(factory.getTransporteurService().listerTous());
    }

    public void supprimerTransporteur(Transporteur t) {
        factory.getTransporteurService().supprimer(t.getId());
        transporteurs.setAll(factory.getTransporteurService().listerTous());
        logAction("SUPPRESSION", "Transporteur", t.getId(), "Suppression transporteur : " + t.getNom());
    }

    // ==================== CRUD PERSISTÉ : VÉHICULES ====================

    public Vehicule ajouterVehicule(Vehicule v) {
        Vehicule saved = factory.getVehiculeService().ajouter(v);
        vehicules.setAll(factory.getVehiculeService().listerTous());
        logAction("CREATION", "Vehicule", saved.getId(), "Nouveau véhicule : " + saved.getImmatriculation());
        return saved;
    }

    public void modifierVehicule(Vehicule v) {
        factory.getVehiculeService().modifier(v);
        vehicules.setAll(factory.getVehiculeService().listerTous());
    }

    public void toggleVehiculeDisponible(Vehicule v) {
        if (v.isDisponible()) {
            factory.getVehiculeService().declarerIndisponible(v.getId());
            v.setDisponible(false);
        } else {
            factory.getVehiculeService().declarerDisponible(v.getId());
            v.setDisponible(true);
        }
        vehicules.setAll(factory.getVehiculeService().listerTous());
    }

    public void supprimerVehicule(Vehicule v) {
        factory.getVehiculeService().supprimer(v.getId());
        vehicules.setAll(factory.getVehiculeService().listerTous());
        logAction("SUPPRESSION", "Vehicule", v.getId(), "Suppression véhicule : " + v.getImmatriculation());
    }

    // ==================== CRUD PERSISTÉ : MANUTENTIONNAIRES ====================

    public Manutentionnaire ajouterManutentionnaire(Manutentionnaire m) {
        Manutentionnaire saved = factory.getManutentionnaireService().ajouter(m);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
        logAction("CREATION", "Manutentionnaire", saved.getId(), "Nouvel agent : " + saved.getNom());
        return saved;
    }

    public void modifierManutentionnaire(Manutentionnaire m) {
        factory.getManutentionnaireService().modifier(m);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
    }

    public void toggleManutentionnaireDisponible(Manutentionnaire m) {
        boolean next = !m.isDisponible();
        factory.getManutentionnaireService().changerDisponibilite(m.getId(), next);
        m.setDisponible(next);
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
    }

    public void toggleManutentionnaireStatut(Manutentionnaire m) {
        Manutentionnaire.StatutManutentionnaire next =
                m.getStatut() == Manutentionnaire.StatutManutentionnaire.ACTIF
                        ? Manutentionnaire.StatutManutentionnaire.INACTIF
                        : Manutentionnaire.StatutManutentionnaire.ACTIF;
        factory.getManutentionnaireService().changerStatut(m.getId(), next);
        if (next == Manutentionnaire.StatutManutentionnaire.INACTIF && m.isDisponible()) {
            factory.getManutentionnaireService().changerDisponibilite(m.getId(), false);
        }
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
    }

    public void supprimerManutentionnaire(Manutentionnaire m) {
        factory.getManutentionnaireService().supprimer(m.getId());
        manutentionnaires.setAll(factory.getManutentionnaireService().listerTous());
    }

    // ==================== CRUD PERSISTÉ : DEMANDES ====================

    public DemandeDemenagement ajouterDemande(DemandeDemenagement d) {
        DemandeDemenagement saved = factory.getDemandeService().ajouter(d);
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("CREATION", "DemandeDemenagement", saved.getId(),
                "Demande " + saved.getReference() + " (" + getClientNameById(saved.getIdClient()) + ")");
        return saved;
    }

    public void changerStatutDemande(DemandeDemenagement d, DemandeDemenagement.StatutDemande statut) {
        factory.getDemandeService().changerStatut(d.getId(), statut);
        d.setStatut(statut);
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("STATUT", "DemandeDemenagement", d.getId(),
                "Demande " + d.getReference() + " -> " + statut.name());
    }

    public void supprimerDemande(DemandeDemenagement d) {
        factory.getDemandeService().supprimer(d.getId());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("SUPPRESSION", "DemandeDemenagement", d.getId(), "Suppression demande " + d.getReference());
    }

    // ==================== CRUD PERSISTÉ : DEVIS & DÉTAILS ====================

    public Devis ajouterDevis(Devis d) {
        Devis saved = factory.getDevisService().ajouter(d);
        devisList.setAll(factory.getDevisService().listerTous());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("CREATION", "Devis", saved.getId(),
                "Devis " + saved.getReference() + " (" + saved.getMontantTotal() + " FCFA)");
        return saved;
    }

    public void accepterDevis(Devis d) {
        factory.getDevisService().accepter(d.getId());
        d.setStatut(Devis.StatutDevis.ACCEPTE);
        devisList.setAll(factory.getDevisService().listerTous());
        demandes.setAll(factory.getDemandeService().listerTous());
        logAction("VALIDATION", "Devis", d.getId(), "Devis " + d.getReference() + " accepté");
    }

    public DetailDevis ajouterDetailDevis(DetailDevis detail) {
        DetailDevis saved = factory.getDevisService().ajouterDetail(detail);
        refreshDetailsDevis();
        return saved;
    }

    public void supprimerDetailDevis(DetailDevis detail) {
        factory.getDevisService().supprimerDetail(detail.getId());
        refreshDetailsDevis();
    }

    // ==================== CRUD PERSISTÉ : RÉSERVATIONS ====================

    public Reservation ajouterReservation(Reservation r) {
        Reservation saved = factory.getReservationService().ajouter(r);
        reservations.setAll(factory.getReservationService().listerTous());
        logAction("CREATION", "Reservation", saved.getId(), "Réservation " + saved.getReference());
        return saved;
    }

    public void confirmerReservation(Reservation r) {
        factory.getReservationService().confirmer(r.getId());
        r.setStatut(Reservation.StatutReservation.CONFIRMEE);
        reservations.setAll(factory.getReservationService().listerTous());
        logAction("VALIDATION", "Reservation", r.getId(), "Réservation " + r.getReference() + " confirmée");
    }

    public void supprimerReservation(Reservation r) {
        factory.getReservationService().supprimer(r.getId());
        reservations.setAll(factory.getReservationService().listerTous());
        affectations.setAll(factory.getAffectationService().lister(0, 1000));
        logAction("SUPPRESSION", "Reservation", r.getId(), "Suppression réservation " + r.getReference());
    }

    // ==================== CRUD PERSISTÉ : AFFECTATIONS ====================

    public Affectation ajouterAffectation(int idReservation, Affectation.TypeRessource type, int idRessource) {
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
        return saved;
    }

    public void supprimerAffectation(Affectation a) {
        factory.getAffectationService().supprimer(a.getId());
        affectations.setAll(factory.getAffectationService().lister(0, 1000));
        logAction("SUPPRESSION", "Affectation", a.getId(),
                "Retrait affectation sur " + getReservationRefById(a.getIdReservation()));
    }

    // ==================== CRUD PERSISTÉ : PRESTATIONS ====================

    public Prestation ajouterPrestation(Prestation p) {
        Prestation saved = factory.getPrestationService().ajouter(p);
        prestations.setAll(factory.getPrestationService().listerTous());
        logAction("CREATION", "Prestation", saved.getId(),
                "Prestation PRE-" + String.format("%04d", saved.getId()) + " créée");
        return saved;
    }

    public void changerEtatPrestation(Prestation p, Prestation.EtatPrestation etat) {
        factory.getPrestationService().changerEtat(p.getId(), etat);
        prestations.setAll(factory.getPrestationService().listerTous());
        logAction("STATUT", "Prestation", p.getId(),
                "Prestation PRE-" + String.format("%04d", p.getId()) + " -> " + etat.name());
    }

    // ==================== CRUD PERSISTÉ : PAIEMENTS ====================

    public Paiement enregistrerPaiement(Paiement p) {
        Paiement saved = factory.getPaiementService().enregistrer(p);
        paiements.setAll(factory.getPaiementService().listerTous());
        logAction("ENCAISSEMENT", "Paiement", saved.getId(),
                "Paiement " + saved.getReference() + " (" + saved.getMontantPaye() + " FCFA)");
        return saved;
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
        Depense saved = factory.getDepenseService().ajouter(d);
        depenses.setAll(factory.getDepenseService().listerTous());
        logAction("DEPENSE", "Depense", saved.getId(),
                saved.getLibelle() + " (" + saved.getMontant() + " FCFA)");
        return saved;
    }

    public void supprimerDepense(Depense d) {
        factory.getDepenseService().supprimer(d.getId());
        depenses.setAll(factory.getDepenseService().listerTous());
        logAction("SUPPRESSION", "Depense", d.getId(), "Suppression dépense : " + d.getLibelle());
    }

    // ==================== CRUD PERSISTÉ : RÉCLAMATIONS ====================

    public Reclamation ajouterReclamation(Reclamation r) {
        Reclamation saved = factory.getReclamationService().ajouter(r);
        reclamations.setAll(factory.getReclamationService().listerTous());
        logAction("CREATION", "Reclamation", saved.getId(), "Réclamation " + saved.getReference());
        return saved;
    }

    public void traiterReclamation(Reclamation r, Reclamation.StatutReclamation statut, String commentaire) {
        factory.getReclamationService().traiter(r.getId(), statut, commentaire);
        reclamations.setAll(factory.getReclamationService().listerTous());
        logAction("TRAITEMENT", "Reclamation", r.getId(),
                "Réclamation " + r.getReference() + " -> " + statut.name());
    }

    public void supprimerReclamation(Reclamation r) {
        factory.getReclamationService().supprimer(r.getId());
        reclamations.setAll(factory.getReclamationService().listerTous());
        logAction("SUPPRESSION", "Reclamation", r.getId(), "Suppression réclamation " + r.getReference());
    }

    // ==================== CRUD PERSISTÉ : UTILISATEURS ====================

    public Utilisateur ajouterUtilisateur(Utilisateur u) {
        Utilisateur saved = factory.getUtilisateurService().ajouter(u);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("CREATION", "Utilisateur", saved.getId(), "Nouvel utilisateur : @" + saved.getLogin());
        return saved;
    }

    public void modifierUtilisateur(Utilisateur u) {
        factory.getUtilisateurService().modifier(u);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
    }

    public void setUtilisateurActif(Utilisateur u, boolean actif) {
        if (actif) {
            factory.getUtilisateurService().activer(u.getId());
        } else {
            factory.getUtilisateurService().desactiver(u.getId());
        }
        u.setActif(actif);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("SECURITE", "Utilisateur", u.getId(),
                "Compte @" + u.getLogin() + (actif ? " activé" : " désactivé"));
    }

    public void supprimerUtilisateur(Utilisateur u) {
        factory.getUtilisateurService().supprimer(u.getId());
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("SUPPRESSION", "Utilisateur", u.getId(), "Suppression utilisateur : @" + u.getLogin());
    }

    public void changerMotDePasse(int idUtilisateur, String ancien, String nouveau) {
        factory.getAuthService().changerMotDePasse(idUtilisateur, ancien, nouveau);
        utilisateurs.setAll(factory.getUtilisateurService().listerTous());
        logAction("SECURITE", "Utilisateur", idUtilisateur, "Changement de mot de passe réussi");
    }

    // ==================== CRUD PERSISTÉ : PARAMÈTRES ====================

    public void saveOrUpdateParametre(String cle, String valeur, String description) {
        try {
            factory.getParametreService().trouverParCle(cle);
            factory.getParametreService().modifierValeur(cle, valeur);
        } catch (Exception ignored) {
            factory.getParametreService().ajouter(new Parametre(0, cle, valeur, description));
        }
        parametres.setAll(factory.getParametreService().listerTous());
    }

    // ==================== CRUD PERSISTÉ : NOTIFICATIONS ====================

    public Notification envoyerNotification(int idUtilisateur, String titre, String message) {
        Notification saved = factory.getNotificationService().envoyer(idUtilisateur, titre, message);
        notifications.setAll(factory.getNotificationService().lister(0, 500));
        logAction("NOTIFICATION", "Notification", saved.getId(), "Diffusion alerte : " + titre);
        return saved;
    }

    public void toggleNotificationLue(Notification n) {
        boolean next = !n.isLue();
        factory.getNotificationService().changerEtatLecture(n.getId(), next);
        n.setLue(next);
        notifications.setAll(factory.getNotificationService().lister(0, 500));
    }

    public void marquerToutesNotificationsLues() {
        for (Notification n : new ArrayList<>(notifications)) {
            if (!n.isLue()) {
                factory.getNotificationService().marquerCommeLue(n.getId());
            }
        }
        notifications.setAll(factory.getNotificationService().lister(0, 500));
    }

    public void supprimerNotification(Notification n) {
        factory.getNotificationService().supprimer(n.getId());
        notifications.setAll(factory.getNotificationService().lister(0, 500));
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
