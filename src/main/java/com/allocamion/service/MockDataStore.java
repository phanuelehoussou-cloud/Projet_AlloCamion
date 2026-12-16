package com.allocamion.service;

import com.allocamion.controller.SessionManager;
import com.allocamion.model.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Magasin de données en mémoire (mock) pour le développement Frontend JavaFX.
 * Utilise strictement les modèles de com.allocamion.model afin de faciliter
 * le branchement futur avec la couche service/DAO PostgreSQL du backend.
 */
public final class MockDataStore {

    private static MockDataStore instance;

    private final AtomicInteger seq = new AtomicInteger(100);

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

    private MockDataStore() {
        seedData();
    }

    public static synchronized MockDataStore getInstance() {
        if (instance == null) {
            instance = new MockDataStore();
        }
        return instance;
    }

    public int nextId() {
        return seq.incrementAndGet();
    }

    private void seedData() {
        // Rôles (Cahier des charges A.2)
        roles.addAll(
                new Role(1, SessionManager.ROLE_ADMIN, "Gestion globale de l'application, utilisateurs et paramètres"),
                new Role(2, SessionManager.ROLE_GESTION, "Clients, demandes, devis, réservations et dossiers"),
                new Role(3, SessionManager.ROLE_LOGISTIQUE, "Véhicules, transporteurs, manutentionnaires et interventions"),
                new Role(4, SessionManager.ROLE_FINANCIER, "Paiements, dépenses, soldes et rapports financiers")
        );

        // Utilisateurs de démonstration (mot de passe démo : allocamion2026)
        LocalDateTime now = LocalDateTime.now();
        utilisateurs.addAll(
                new Utilisateur(1, "EZOUA", "Christ", "admin", "allocamion2026", "admin@allocamion.ci", "0708112233", 1, true, now.minusDays(30), now),
                new Utilisateur(2, "KOUASSI", "Aya", "gestion", "allocamion2026", "gestion@allocamion.ci", "0708223344", 2, true, now.minusDays(20), now.minusHours(2)),
                new Utilisateur(3, "KONÉ", "Moussa", "logistique", "allocamion2026", "logistique@allocamion.ci", "0708334455", 3, true, now.minusDays(18), now.minusHours(5)),
                new Utilisateur(4, "DIALLO", "Mariam", "finance", "allocamion2026", "finance@allocamion.ci", "0708445566", 4, true, now.minusDays(15), now.minusDays(1))
        );

        // Clients (Abidjan / Côte d'Ivoire)
        clients.addAll(
                new Client(1, "YAO", "Kouadio Jean", "0707123456", "j.yao@email.ci", "Cocody Riviera 3, Abidjan", Client.TypeClient.PARTICULIER, LocalDate.now().minusDays(25)),
                new Client(2, "IVOIRE TECH SARL", "", "2722456789", "contact@ivoiretech.ci", "Plateau Avenue Chardy, Abidjan", Client.TypeClient.ENTREPRISE, LocalDate.now().minusDays(19)),
                new Client(3, "BAMBA", "Fatoumata", "0505987654", "f.bamba@email.ci", "Marcory Zone 4, Abidjan", Client.TypeClient.PARTICULIER, LocalDate.now().minusDays(12)),
                new Client(4, "GROUPE LAGUNE", "", "2721334455", "logistique@groupelagune.ci", "Treichville Boulevard VGE, Abidjan", Client.TypeClient.ENTREPRISE, LocalDate.now().minusDays(5))
        );

        // Transporteurs
        Transporteur t1 = new Transporteur();
        t1.setId(1); t1.setNom("TRAORÉ"); t1.setPrenom("Ibrahim"); t1.setTelephone("0709112233");
        t1.setAdresse("Yopougon Niangon"); t1.setNumeroPermis("CI-ABJ-88412");
        t1.setInformationsProfessionnelles("Chauffeur poids lourd 8 ans d'expérience");
        t1.setDisponibilite(Transporteur.StatutDisponibilite.DISPONIBLE); t1.setActif(true);

        Transporteur t2 = new Transporteur();
        t2.setId(2); t2.setNom("N'GUESSAN"); t2.setPrenom("Serge"); t2.setTelephone("0504778899");
        t2.setAdresse("Abobo Dokui"); t2.setNumeroPermis("CI-ABJ-55190");
        t2.setInformationsProfessionnelles("Spécialiste déménagements bureaux & entreprises");
        t2.setDisponibilite(Transporteur.StatutDisponibilite.DISPONIBLE); t2.setActif(true);

        Transporteur t3 = new Transporteur();
        t3.setId(3); t3.setNom("COULIBALY"); t3.setPrenom("Adama"); t3.setTelephone("0102334455");
        t3.setAdresse("Koumassi Remblais"); t3.setNumeroPermis("CI-ABJ-66201");
        t3.setInformationsProfessionnelles("Transport urbain et interurbain");
        t3.setDisponibilite(Transporteur.StatutDisponibilite.INDISPONIBLE); t3.setActif(true);
        transporteurs.addAll(t1, t2, t3);

        // Véhicules
        vehicules.addAll(
                new Vehicule(1, "AA-452-CI", "Isuzu", "NPR 75", Vehicule.TypeVehicule.CAMION, 22.0, 1, Vehicule.EtatVehicule.BON, true),
                new Vehicule(2, "BB-819-CI", "Renault", "Master L3H2", Vehicule.TypeVehicule.FOURGON, 14.0, 2, Vehicule.EtatVehicule.BON, true),
                new Vehicule(3, "CC-104-CI", "Mercedes", "Atego 1218", Vehicule.TypeVehicule.POIDS_LOURD, 35.0, 1, Vehicule.EtatVehicule.BON, false),
                new Vehicule(4, "DD-309-CI", "Toyota", "Dyna 150", Vehicule.TypeVehicule.CAMIONNETTE, 9.5, 3, Vehicule.EtatVehicule.A_REVISER, false)
        );

        // Manutentionnaires
        manutentionnaires.addAll(
                new Manutentionnaire(1, "OUATTARA", "Lassina", "0701122334", "Abobo", "Emballage fragile, montage meubles", true, Manutentionnaire.StatutManutentionnaire.ACTIF),
                new Manutentionnaire(2, "GBA", "Franck", "0502233445", "Yopougon", "Port charges lourdes, électroménager", true, Manutentionnaire.StatutManutentionnaire.ACTIF),
                new Manutentionnaire(3, "KOFFI", "Arnaud", "0103344556", "Koumassi", "Démontage bureaux & matériel IT", false, Manutentionnaire.StatutManutentionnaire.ACTIF)
        );

        // Demandes de déménagement
        demandes.addAll(
                new DemandeDemenagement(1, "DEM-2026-001", 1, "Cocody Riviera 3", "Cocody Angré 8e Tranche",
                        LocalDate.now().plusDays(2), "Appartement 4 pièces", "Salon complet, 3 chambres, électroménager",
                        18.5, "Emballage + Montage", "Accès ascenseur disponible",
                        DemandeDemenagement.StatutDemande.ACCEPTEE, now.minusDays(4)),
                new DemandeDemenagement(2, "DEM-2026-002", 2, "Plateau Avenue Chardy", "Marcory Zone 4",
                        LocalDate.now().plusDays(5), "Bureaux 150m²", "15 postes informatiques, armoires, tables de réunion",
                        30.0, "Emballage IT + Installation", "Intervention souhaitée le week-end",
                        DemandeDemenagement.StatutDemande.DEVIS_ETABLI, now.minusDays(2)),
                new DemandeDemenagement(3, "DEM-2026-003", 3, "Marcory Résidentiel", "Bingerville Cité Feh Kessé",
                        LocalDate.now().plusDays(7), "Villa duplex", "Mobilier complet et piano droit",
                        26.0, "Emballage fragile", "Prévoir couverture de protection",
                        DemandeDemenagement.StatutDemande.NOUVELLE, now.minusHours(6))
        );

        // Devis
        devisList.addAll(
                new Devis(1, "DEV-2026-001", 1, 1, 150000, 60000, 35000, 25000, 10000, 280000,
                        LocalDate.now().minusDays(3), LocalDate.now().plusDays(12), Devis.StatutDevis.ACCEPTE),
                new Devis(2, "DEV-2026-002", 2, 2, 320000, 140000, 80000, 60000, 25000, 625000,
                        LocalDate.now().minusDays(1), LocalDate.now().plusDays(14), Devis.StatutDevis.EMIS)
        );

        // Réservations
        reservations.addAll(
                new Reservation(1, "RES-2026-001", 1, now.plusDays(2).withHour(8).withMinute(0),
                        now.plusDays(2).withHour(16).withMinute(0), Reservation.StatutReservation.CONFIRMEE, now.minusDays(2)),
                new Reservation(2, "RES-2026-002", 2, now.plusDays(5).withHour(7).withMinute(30),
                        now.plusDays(5).withHour(18).withMinute(0), Reservation.StatutReservation.EN_ATTENTE, now.minusDays(1))
        );

        // Affectations
        affectations.addAll(
                new Affectation(1, 1, Affectation.TypeRessource.VEHICULE, 1,
                        now.plusDays(2).withHour(8).withMinute(0), now.plusDays(2).withHour(16).withMinute(0), now.minusDays(1)),
                new Affectation(2, 1, Affectation.TypeRessource.TRANSPORTEUR, 1,
                        now.plusDays(2).withHour(8).withMinute(0), now.plusDays(2).withHour(16).withMinute(0), now.minusDays(1)),
                new Affectation(3, 1, Affectation.TypeRessource.MANUTENTIONNAIRE, 1,
                        now.plusDays(2).withHour(8).withMinute(0), now.plusDays(2).withHour(16).withMinute(0), now.minusDays(1))
        );

        // Prestations
        prestations.addAll(
                new Prestation(1, 1, 1, 1, now.minusHours(3), now.plusHours(4),
                        Prestation.EtatPrestation.EN_COURS, "Chargement effectué à Riviera 3, en route vers Angré"),
                new Prestation(2, 4, 2, 3, now.minusDays(4), now.minusDays(3),
                        Prestation.EtatPrestation.TERMINEE, "Prestation clôturée avec signature client")
        );

        // Paiements
        paiements.addAll(
                new Paiement(1, "PAY-2026-001", 1, 1, 1, 140000, LocalDate.now().minusDays(1),
                        Paiement.ModePaiement.MOBILE_MONEY, Paiement.StatutPaiement.PARTIELLEMENT_PAYE),
                new Paiement(2, "PAY-2026-002", 4, 2, 2, 450000, LocalDate.now().minusDays(3),
                        Paiement.ModePaiement.VIREMENT, Paiement.StatutPaiement.PAYE)
        );

        // Dépenses
        depenses.addAll(
                new Depense(1, "Carburant Diesel Camion AA-452-CI", 45000, LocalDate.now().minusDays(1), "Carburant", 1, 4),
                new Depense(2, "Cartons renforcés & film bulle", 32000, LocalDate.now().minusDays(2), "Matériel emballage", 1, 4)
        );

        // Réclamations
        reclamations.addAll(
                new Reclamation(1, "REC-2026-001", 4, 2, "Légère rayure constatée sur un bureau lors du déchargement.",
                        LocalDate.now().minusDays(2), Reclamation.StatutReclamation.EN_COURS, "Prise de contact avec le client effectuée.")
        );

        // Paramètres
        parametres.addAll(
                new Parametre(1, "ENTREPRISE_NOM", "ALLÔCAMION CI", "Nom commercial affiché sur les documents"),
                new Parametre(2, "DEVISE", "FCFA", "Devise utilisée dans les devis et paiements"),
                new Parametre(3, "VALIDITE_DEVIS_JOURS", "15", "Durée de validité par défaut d'un devis (en jours)"),
                new Parametre(4, "TELEPHONE_SUPPORT", "+225 27 22 00 11 22", "Numéro du service client")
        );
    }

    // --- Authentification ---
    public Optional<Utilisateur> authenticate(String login, String password) {
        return utilisateurs.stream()
                .filter(u -> u.isActif()
                        && u.getLogin().equalsIgnoreCase(login.trim())
                        && u.getMotDePasse().equals(password))
                .findFirst();
    }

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

    // --- Getters des listes observables ---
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
}
