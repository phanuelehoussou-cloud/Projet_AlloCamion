package com.allocamion;

import com.allocamion.dao.*;
import com.allocamion.model.*;
import com.allocamion.model.Affectation.TypeRessource;
import com.allocamion.model.Client.TypeClient;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.model.Devis.StatutDevis;
import com.allocamion.model.Manutentionnaire.StatutManutentionnaire;
import com.allocamion.model.Paiement.ModePaiement;
import com.allocamion.model.Paiement.StatutPaiement;
import com.allocamion.model.Prestation.EtatPrestation;
import com.allocamion.model.Reclamation.StatutReclamation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.model.Transporteur.StatutDisponibilite;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.model.Vehicule.TypeVehicule;
import com.allocamion.service.*;
import com.allocamion.service.SessionService.Fonctionnalite;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.RapportExportUtil;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Suite de tests unitaires du backend Java SE ALLÔCAMION (hors base de données).
 * Couvre les 12 scénarios de validation et les règles de gestion RG01 à RG14.
 */
public class BackendTestSuite {

    private static int totalTests = 0;
    private static int testsReussis = 0;
    private static final List<String> echecs = new ArrayList<>();

    public static void main(String[] args) {
        System.out.println("=== EXÉCUTION DES TESTS BACKEND ALLÔCAMION ===");

        executerTest("1. Authentification, changement mot de passe et gestion des erreurs",
                BackendTestSuite::testerAuthentification);
        executerTest("2. Session et contrôle des droits d'accès (RG12)",
                BackendTestSuite::testerDroitsAcces);
        executerTest("3. Gestion des utilisateurs et rôles",
                BackendTestSuite::testerUtilisateursEtRoles);
        executerTest("4. Gestion des clients et suppression contrôlée (RG01, RG13)",
                BackendTestSuite::testerClients);
        executerTest("5. Gestion des transporteurs, véhicules et manutentionnaires",
                BackendTestSuite::testerRessources);
        executerTest("6. Gestion des demandes de déménagement (RG02, RG03)",
                BackendTestSuite::testerDemandes);
        executerTest("7. Calcul et gestion des devis (RG08, RG09, RG14)",
                BackendTestSuite::testerDevis);
        executerTest("8. Réservations et affectation des équipes sans conflit (RG04, RG05, RG06, RG07)",
                BackendTestSuite::testerReservationsEtAffectations);
        executerTest("9. Suivi des prestations et transition d'état (RG11)",
                BackendTestSuite::testerPrestations);
        executerTest("10. Paiements, solde et protection financière (RG10, RG14)",
                BackendTestSuite::testerPaiements);
        executerTest("11. Dépenses, réclamations, paramètres, historique et notifications",
                BackendTestSuite::testerModulesComplementaires);
        executerTest("12. Statistiques, tableau de bord et export de rapports",
                BackendTestSuite::testerStatistiquesEtExport);

        System.out.println("\n=== RÉSUMÉ DES TESTS ===");
        System.out.println("Total   : " + totalTests);
        System.out.println("Réussis : " + testsReussis);
        System.out.println("Échoués : " + echecs.size());

        if (!echecs.isEmpty()) {
            for (String echec : echecs) {
                System.err.println(" - " + echec);
            }
            System.exit(1);
        }
    }

    private static void executerTest(String nom, Runnable scenario) {
        totalTests++;
        try {
            scenario.run();
            testsReussis++;
            System.out.println("[OK] " + nom);
        } catch (Throwable t) {
            echecs.add(nom + " -> " + t.getClass().getSimpleName() + ": " + t.getMessage());
            System.err.println("[ÉCHEC] " + nom + " : " + t.getMessage());
        }
    }

    // --- Helpers d'assertion ---

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(Object attendu, Object reel, String message) {
        if (!Objects.equals(attendu, reel)) {
            throw new AssertionError(message + " (attendu=" + attendu + ", réel=" + reel + ")");
        }
    }

    private static void assertProche(double attendu, double reel, String message) {
        if (Math.abs(attendu - reel) > 0.001) {
            throw new AssertionError(message + " (attendu=" + attendu + ", réel=" + reel + ")");
        }
    }

    private static <T extends Throwable> T assertThrows(Class<T> typeAttendu, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable t) {
            if (typeAttendu.isInstance(t)) {
                return typeAttendu.cast(t);
            }
            throw new AssertionError(message + " (exception reçue: " + t.getClass().getSimpleName() + ")", t);
        }
        throw new AssertionError(message + " (aucune exception lancée)");
    }

    private static void assertRegle(CodeRegle codeAttendu, Runnable action, String message) {
        RegleGestionException ex = assertThrows(RegleGestionException.class, action, message);
        assertEquals(codeAttendu, ex.getCodeRegle(), message + " (mauvais code RG)");
    }

    // --- Scénarios de test ---

    private static void testerAuthentification() {
        InMemoryRoleDAO roleDAO = new InMemoryRoleDAO();
        InMemoryUtilisateurDAO userDAO = new InMemoryUtilisateurDAO();
        Role adminRole = roleDAO.ajouter(new Role(0, "Administrateur", "Accès complet"));

        UtilisateurService userService = new UtilisateurService(userDAO, roleDAO);
        AuthService authService = new AuthService(userDAO, roleDAO);
        SessionService sessionService = new SessionService();

        Utilisateur u = new Utilisateur(0, "EHOUSSOU", "Phanuel", "phanuel",
                "MotDePasse123", "phanuel@allocamion.ci", "0701020304",
                adminRole.getId(), true, null, null);
        userService.ajouter(u);

        assertThrows(ValidationException.class,
                () -> authService.connecter("phanuel", "mauvais", sessionService),
                "Un mauvais mot de passe doit échouer");

        Utilisateur connecte = authService.connecter("phanuel", "MotDePasse123", sessionService);
        assertTrue(sessionService.estConnecte(), "La session doit être ouverte");
        assertTrue(connecte.getDerniereConnexion() != null, "La dernière connexion doit être enregistrée");

        authService.changerMotDePasse(connecte.getId(), "MotDePasse123", "NouveauPass456");
        authService.deconnecter(sessionService);
        assertTrue(!sessionService.estConnecte(), "La session doit être fermée après déconnexion");

        authService.connecter("phanuel", "NouveauPass456", sessionService);
        userService.desactiver(connecte.getId());
        assertThrows(AccesRefuseException.class,
                () -> authService.connecter("phanuel", "NouveauPass456"),
                "Un compte désactivé doit être refusé");
    }

    private static void testerDroitsAcces() {
        SessionService session = new SessionService();
        assertThrows(AccesRefuseException.class,
                () -> session.verifierAutorisation(Fonctionnalite.GESTION_CLIENTS),
                "Accès sans session doit être refusé");

        Role roleFinancier = new Role(4, "Agent financier", "Finances");
        Utilisateur user = new Utilisateur();
        user.setId(10);
        user.setIdRole(roleFinancier.getId());
        session.ouvrirSession(user, roleFinancier);

        assertTrue(session.aAutorisation(Fonctionnalite.GESTION_PAIEMENTS),
                "L'agent financier doit accéder aux paiements");
        assertTrue(!session.aAutorisation(Fonctionnalite.GESTION_UTILISATEURS),
                "L'agent financier ne doit pas gérer les utilisateurs");
        assertRegle(CodeRegle.RG12,
                () -> session.verifierAutorisation(Fonctionnalite.GESTION_VEHICULES),
                "RG12 doit bloquer un rôle non autorisé");
    }

    private static void testerUtilisateursEtRoles() {
        InMemoryRoleDAO roleDAO = new InMemoryRoleDAO();
        InMemoryUtilisateurDAO userDAO = new InMemoryUtilisateurDAO();
        RoleService roleService = new RoleService(roleDAO);
        UtilisateurService userService = new UtilisateurService(userDAO, roleDAO);

        Role r1 = roleService.ajouter(new Role(0, "Agent de gestion", "Opérations quotidiennes"));
        assertThrows(ValidationException.class,
                () -> roleService.ajouter(new Role(0, "Agent de gestion", "Doublon")),
                "Un doublon de nom de rôle doit être refusé");

        Utilisateur u = userService.ajouter(new Utilisateur(0, "KOUAME", "Aya", "aya.k",
                "Secret1234", "aya@allocamion.ci", "+225 01 02 03 04 05",
                r1.getId(), false, null, null));
        assertTrue(u.isActif(), "Un nouvel utilisateur doit être actif par défaut");
        assertThrows(ValidationException.class,
                () -> userService.ajouter(new Utilisateur(0, "Test", "User", "aya.k",
                        "Secret1234", null, null, r1.getId(), true, null, null)),
                "Un doublon de login doit être refusé");
    }

    private static void testerClients() {
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryDemandeDAO demandeDAO = new InMemoryDemandeDAO();
        ClientService clientService = new ClientService(clientDAO, demandeDAO, null, null, null);

        Client c = clientService.ajouter(new Client(0, "KONAN", "Kouassi", "0708091011",
                "konan@example.com", "Cocody Angré", TypeClient.PARTICULIER, null));
        assertTrue(c.getId() > 0, "Le client doit recevoir un ID unique (RG01)");

        assertThrows(ValidationException.class,
                () -> clientService.ajouter(new Client(0, "Autre", "Client", "0708091012",
                        "konan@example.com", "Plateau", TypeClient.PARTICULIER, null)),
                "Un email en doublon doit être refusé");

        c.setAdresse("Marcory Zone 4");
        clientService.modifier(c);
        assertEquals("Marcory Zone 4", clientService.trouverParId(c.getId()).getAdresse(),
                "La modification d'adresse doit être persistée");
        assertEquals(1, clientService.rechercher("KONAN").size(), "La recherche doit trouver le client");

        // Lien avec une demande => suppression bloquée par RG13
        DemandeDemenagement dem = new DemandeDemenagement();
        dem.setIdClient(c.getId());
        demandeDAO.ajouter(dem);
        assertRegle(CodeRegle.RG13,
                () -> clientService.supprimer(c.getId()),
                "RG13 doit empêcher la suppression d'un client lié à une demande");
    }

    private static void testerRessources() {
        InMemoryTransporteurDAO transporteurDAO = new InMemoryTransporteurDAO();
        InMemoryVehiculeDAO vehiculeDAO = new InMemoryVehiculeDAO();
        InMemoryManutentionnaireDAO manutDAO = new InMemoryManutentionnaireDAO();

        TransporteurService transporteurService = new TransporteurService(transporteurDAO, vehiculeDAO);
        VehiculeService vehiculeService = new VehiculeService(vehiculeDAO, transporteurDAO);
        ManutentionnaireService manutService = new ManutentionnaireService(manutDAO);

        Transporteur t = transporteurService.ajouter(new Transporteur(true, StatutDisponibilite.DISPONIBLE,
                "10 ans d'expérience", "CI-12345", "Yopougon", "0505050505", "Jean", "TRAORE", 0));

        Vehicule v = vehiculeService.ajouter(new Vehicule(0, "1234 AB 01", "Mercedes", "Sprinter",
                TypeVehicule.FOURGON, 15.0, t.getId(), EtatVehicule.BON, true));
        assertEquals("1234 AB 01", v.getImmatriculation(), "Immatriculation normalisée");

        assertThrows(ValidationException.class,
                () -> vehiculeService.ajouter(new Vehicule(0, "1234 ab 01", "Renault", "Master",
                        TypeVehicule.FOURGON, 12.0, t.getId(), EtatVehicule.BON, true)),
                "Une immatriculation en doublon doit être refusée");

        vehiculeService.changerEtat(v.getId(), EtatVehicule.EN_PANNE);
        assertTrue(!vehiculeService.trouverParId(v.getId()).isDisponible(),
                "Un véhicule en panne doit devenir indisponible");

        assertRegle(CodeRegle.RG13,
                () -> transporteurService.supprimer(t.getId()),
                "RG13 doit empêcher la suppression d'un transporteur possédant un véhicule");

        Manutentionnaire m = manutService.ajouter(new Manutentionnaire(0, "DIALLO", "Moussa",
                "0102030405", "Abobo", "Port charges lourdes", true, StatutManutentionnaire.ACTIF));
        manutService.changerStatut(m.getId(), StatutManutentionnaire.INACTIF);
        assertTrue(!manutService.trouverParId(m.getId()).isDisponible(),
                "Un manutentionnaire inactif devient indisponible");
    }

    private static void testerDemandes() {
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryDemandeDAO demandeDAO = new InMemoryDemandeDAO();
        DemandeService demandeService = new DemandeService(demandeDAO, clientDAO);

        Client c = clientDAO.ajouter(new Client(0, "BAMBA", "Salif", "0700000001",
                null, "Treichville", TypeClient.PARTICULIER, LocalDate.now()));

        DemandeDemenagement sansClient = new DemandeDemenagement();
        sansClient.setIdClient(999);
        sansClient.setAdresseDepart("A");
        sansClient.setAdresseArrivee("B");
        sansClient.setDateSouhaitee(LocalDate.now().plusDays(3));
        assertRegle(CodeRegle.RG02, () -> demandeService.ajouter(sansClient), "RG02 client inexistant");

        DemandeDemenagement sansAdresse = new DemandeDemenagement();
        sansAdresse.setIdClient(c.getId());
        sansAdresse.setAdresseDepart("Cocody");
        sansAdresse.setDateSouhaitee(LocalDate.now().plusDays(3));
        assertRegle(CodeRegle.RG03, () -> demandeService.ajouter(sansAdresse), "RG03 adresse manquante");

        DemandeDemenagement valide = new DemandeDemenagement(0, null, c.getId(), "Cocody", "Plateau",
                LocalDate.now().plusDays(5), "Appartement T4", "Meubles salon", 22.5,
                "Emballage", "Ascenseur disponible", null, null);
        DemandeDemenagement creee = demandeService.ajouter(valide);
        assertTrue(creee.getReference().startsWith("DEM-"), "Référence DEM générée");
        assertEquals(StatutDemande.NOUVELLE, creee.getStatut(), "Statut initial NOUVELLE");
    }

    private static void testerDevis() {
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryDemandeDAO demandeDAO = new InMemoryDemandeDAO();
        InMemoryDevisDAO devisDAO = new InMemoryDevisDAO();
        InMemoryDetailDevisDAO detailDAO = new InMemoryDetailDevisDAO();

        Client c = clientDAO.ajouter(new Client(0, "YAO", "Marie", "0700000002",
                null, "Riviera", TypeClient.PARTICULIER, LocalDate.now()));
        DemandeDemenagement d = demandeDAO.ajouter(new DemandeDemenagement(0, "DEM-2026-0001", c.getId(),
                "Riviera", "Marcory", LocalDate.now().plusDays(4), "Villa", "Biens", 30,
                null, null, StatutDemande.NOUVELLE, LocalDateTime.now()));

        DevisService devisService = new DevisService(devisDAO, detailDAO, clientDAO, demandeDAO);
        Devis devis = new Devis(0, null, c.getId(), d.getId(), 150000, 50000, 20000, 15000, 5000,
                0, LocalDate.now(), LocalDate.now().plusDays(15), StatutDevis.BROUILLON);
        Devis enregistre = devisService.ajouter(devis);

        assertProche(240000.0, enregistre.getMontantTotal(), "RG09 calcul automatique du total");
        assertTrue(enregistre.getReference().startsWith("DEV-"), "RG08 référence générée");

        DetailDevis ligne = devisService.ajouterDetail(
                new DetailDevis(0, enregistre.getId(), "Cartons renforcés", 10, 2000, 0));
        assertProche(20000.0, ligne.getMontant(), "Montant ligne calculé automatiquement");

        devisService.emettre(enregistre.getId());
        assertEquals(StatutDemande.DEVIS_ETABLI,
                demandeDAO.trouverParId(d.getId()).get().getStatut(),
                "La demande doit passer à DEVIS_ETABLI");

        devisService.accepter(enregistre.getId());
        assertEquals(StatutDemande.ACCEPTEE,
                demandeDAO.trouverParId(d.getId()).get().getStatut(),
                "La demande doit passer à ACCEPTEE");

        assertRegle(CodeRegle.RG14, () -> {
            enregistre.setCoutTransport(100000);
            devisService.modifier(enregistre);
        }, "RG14 interdit de modifier un devis accepté");
    }

    private static void testerReservationsEtAffectations() {
        InMemoryDemandeDAO demandeDAO = new InMemoryDemandeDAO();
        InMemoryReservationDAO reservationDAO = new InMemoryReservationDAO();
        InMemoryAffectationDAO affectationDAO = new InMemoryAffectationDAO();
        InMemoryVehiculeDAO vehiculeDAO = new InMemoryVehiculeDAO();
        InMemoryTransporteurDAO transporteurDAO = new InMemoryTransporteurDAO();
        InMemoryManutentionnaireDAO manutDAO = new InMemoryManutentionnaireDAO();

        DemandeDemenagement demandeEtude = demandeDAO.ajouter(new DemandeDemenagement(
                0, "DEM-2026-0001", 1, "A", "B", LocalDate.now().plusDays(2), "Studio",
                "Meubles", 10, null, null, StatutDemande.EN_ETUDE, LocalDateTime.now()));

        ReservationService resService = new ReservationService(reservationDAO, demandeDAO,
                affectationDAO, null, null);
        LocalDateTime debut = LocalDateTime.now().plusDays(2).withHour(8).withMinute(0);
        LocalDateTime fin = debut.plusHours(4);

        // RG04 : impossible de confirmer tant que la demande n'est pas ACCEPTEE
        assertRegle(CodeRegle.RG04,
                () -> resService.ajouter(new Reservation(0, null, demandeEtude.getId(),
                        debut, fin, StatutReservation.CONFIRMEE, null)),
                "RG04 bloque confirmation sans demande acceptée");

        demandeDAO.modifierStatut(demandeEtude.getId(), StatutDemande.ACCEPTEE);
        Reservation res1 = resService.ajouter(new Reservation(0, null, demandeEtude.getId(),
                debut, fin, StatutReservation.CONFIRMEE, null));

        DemandeDemenagement demande2 = demandeDAO.ajouter(new DemandeDemenagement(
                0, "DEM-2026-0002", 1, "C", "D", LocalDate.now().plusDays(2), "T3",
                "Meubles", 15, null, null, StatutDemande.ACCEPTEE, LocalDateTime.now()));
        Reservation res2 = resService.ajouter(new Reservation(0, null, demande2.getId(),
                debut.plusHours(1), fin.plusHours(1), StatutReservation.CONFIRMEE, null));

        Transporteur t = transporteurDAO.ajouter(new Transporteur(true, StatutDisponibilite.DISPONIBLE,
                "Pro", "P-1", "Abidjan", "0701010101", "Ali", "KONE", 0));
        Vehicule vIndispo = vehiculeDAO.ajouter(new Vehicule(0, "2222 CD 01", "Isuzu", "NPR",
                TypeVehicule.CAMION, 25, t.getId(), EtatVehicule.BON, false));
        Vehicule vDispo = vehiculeDAO.ajouter(new Vehicule(0, "3333 EF 01", "Isuzu", "NPR",
                TypeVehicule.CAMION, 25, t.getId(), EtatVehicule.BON, true));
        Manutentionnaire m = manutDAO.ajouter(new Manutentionnaire(0, "SANGARE", "Ibrahim",
                "0702020202", "Koumassi", "Montage", true, StatutManutentionnaire.ACTIF));

        AffectationService affService = new AffectationService(affectationDAO, reservationDAO,
                vehiculeDAO, transporteurDAO, manutDAO);

        assertRegle(CodeRegle.RG05,
                () -> affService.affecterVehicule(res1.getId(), vIndispo.getId()),
                "RG05 interdit d'affecter un véhicule indisponible");

        affService.affecterVehicule(res1.getId(), vDispo.getId());
        affService.affecterTransporteur(res1.getId(), t.getId());
        affService.affecterManutentionnaire(res1.getId(), m.getId());

        assertRegle(CodeRegle.RG06,
                () -> affService.affecterVehicule(res2.getId(), vDispo.getId()),
                "RG06 interdit le chevauchement horaire d'un véhicule");

        assertRegle(CodeRegle.RG07,
                () -> affService.affecterManutentionnaire(res2.getId(), m.getId()),
                "RG07 interdit le chevauchement horaire d'un manutentionnaire");
    }

    private static void testerPrestations() {
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryReservationDAO reservationDAO = new InMemoryReservationDAO();
        InMemoryVehiculeDAO vehiculeDAO = new InMemoryVehiculeDAO();
        InMemoryPrestationDAO prestationDAO = new InMemoryPrestationDAO();

        Client c = clientDAO.ajouter(new Client(0, "N'GUESSAN", "Paul", "0703030303",
                null, "Bingerville", TypeClient.PARTICULIER, LocalDate.now()));
        Reservation res = reservationDAO.ajouter(new Reservation(0, "RES-2026-0001", 1,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(1).plusHours(5),
                StatutReservation.CONFIRMEE, LocalDateTime.now()));
        Vehicule v = vehiculeDAO.ajouter(new Vehicule(0, "4444 GH 01", "Renault", "Midlum",
                TypeVehicule.CAMION, 30, 1, EtatVehicule.BON, true));

        PrestationService prestationService = new PrestationService(prestationDAO, clientDAO,
                reservationDAO, vehiculeDAO);
        Prestation p = prestationService.ajouter(new Prestation(0, c.getId(), res.getId(), v.getId(),
                res.getDateHeureDebut(), null, EtatPrestation.PLANIFIEE, "Ras"));

        prestationService.changerEtat(p.getId(), EtatPrestation.EN_COURS);
        prestationService.changerEtat(p.getId(), EtatPrestation.TERMINEE);
        assertTrue(prestationService.trouverParId(p.getId()).getDateFin() != null,
                "La date de fin doit être renseignée à la clôture");

        assertRegle(CodeRegle.RG11,
                () -> prestationService.changerEtat(p.getId(), EtatPrestation.EN_COURS),
                "RG11 interdit qu'une prestation terminée redevienne en cours");
    }

    private static void testerPaiements() {
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryReservationDAO reservationDAO = new InMemoryReservationDAO();
        InMemoryPrestationDAO prestationDAO = new InMemoryPrestationDAO();
        InMemoryDevisDAO devisDAO = new InMemoryDevisDAO();
        InMemoryPaiementDAO paiementDAO = new InMemoryPaiementDAO();

        Client c = clientDAO.ajouter(new Client(0, "OUATTARA", "Issa", "0704040404",
                null, "Port-Bouët", TypeClient.ENTREPRISE, LocalDate.now()));
        devisDAO.ajouter(new Devis(0, "DEV-2026-0001", c.getId(), 1, 200000, 0, 0, 0, 0,
                200000, LocalDate.now(), LocalDate.now().plusDays(10), StatutDevis.ACCEPTE));
        Reservation res = reservationDAO.ajouter(new Reservation(0, "RES-2026-0001", 1,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(1).plusHours(3),
                StatutReservation.CONFIRMEE, LocalDateTime.now()));

        PaiementService paiementService = new PaiementService(paiementDAO, clientDAO,
                reservationDAO, prestationDAO, devisDAO);

        assertRegle(CodeRegle.RG10,
                () -> paiementService.enregistrer(new Paiement(0, null, c.getId(), 0, null,
                        50000, LocalDate.now(), ModePaiement.ESPECES, null)),
                "RG10 exige une réservation associée");

        Paiement p1 = paiementService.enregistrer(new Paiement(0, null, c.getId(), res.getId(), null,
                100000, LocalDate.now(), ModePaiement.MOBILE_MONEY, null));
        assertEquals(StatutPaiement.PARTIELLEMENT_PAYE, p1.getStatut(), "Statut partiel attendu");
        assertProche(100000.0, paiementService.calculerSoldeRestant(res.getId()), "Solde restant = 100 000");

        Paiement p2 = paiementService.enregistrer(new Paiement(0, null, c.getId(), res.getId(), null,
                100000, LocalDate.now(), ModePaiement.VIREMENT, null));
        assertEquals(StatutPaiement.PAYE, p2.getStatut(), "Statut soldé attendu");
        assertProche(0.0, paiementService.calculerSoldeRestant(res.getId()), "Solde restant = 0");

        assertRegle(CodeRegle.RG14, () -> {
            p2.setMontantPaye(50000);
            paiementService.modifier(p2);
        }, "RG14 protège un paiement soldé contre la modification");
    }

    private static void testerModulesComplementaires() {
        InMemoryUtilisateurDAO userDAO = new InMemoryUtilisateurDAO();
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryPrestationDAO prestationDAO = new InMemoryPrestationDAO();
        InMemoryDepenseDAO depenseDAO = new InMemoryDepenseDAO();
        InMemoryReclamationDAO reclamationDAO = new InMemoryReclamationDAO();
        InMemoryParametreDAO parametreDAO = new InMemoryParametreDAO();
        InMemoryHistoriqueDAO historiqueDAO = new InMemoryHistoriqueDAO();
        InMemoryNotificationDAO notificationDAO = new InMemoryNotificationDAO();

        Utilisateur u = userDAO.ajouter(new Utilisateur(0, "FIN", "Agent", "fin", "h",
                null, null, 1, true, LocalDateTime.now(), null));
        Client c = clientDAO.ajouter(new Client(0, "DIOMANDE", "Luc", "0705050505",
                null, "Yopougon", TypeClient.PARTICULIER, LocalDate.now()));
        Prestation pr = prestationDAO.ajouter(new Prestation(0, c.getId(), 1, 1,
                LocalDateTime.now(), LocalDateTime.now().plusHours(4), EtatPrestation.TERMINEE, "OK"));

        DepenseService depService = new DepenseService(depenseDAO, userDAO, prestationDAO);
        depService.ajouter(new Depense(0, "Carburant camion", 35000, LocalDate.now(),
                "Carburant", pr.getId(), u.getId()));
        assertProche(35000.0, depService.totalEntre(LocalDate.now().minusDays(1), LocalDate.now()),
                "Total dépenses calculé");

        ReclamationService recService = new ReclamationService(reclamationDAO, clientDAO, prestationDAO);
        Reclamation rec = recService.ajouter(new Reclamation(0, null, c.getId(), pr.getId(),
                "Rayure légère sur table", null, null, null));
        recService.traiter(rec.getId(), StatutReclamation.RESOLUE, "Dédommagement accordé");
        assertEquals(StatutReclamation.RESOLUE, recService.trouverParId(rec.getId()).getStatut(),
                "Réclamation clôturée");

        ParametreService paramService = new ParametreService(parametreDAO);
        paramService.ajouter(new Parametre(0, "nom_entreprise", "ALLÔCAMION CI", "Nom officiel"));
        paramService.modifierValeur("nom_entreprise", "ALLÔCAMION Côte d'Ivoire");
        assertEquals("ALLÔCAMION Côte d'Ivoire", paramService.getValeur("nom_entreprise", ""),
                "Paramètre mis à jour");

        HistoriqueService histService = new HistoriqueService(historiqueDAO, userDAO);
        histService.enregistrer(u.getId(), "AJOUT", "DEPENSE", 1, "Carburant");
        assertEquals(1, histService.trouverRecents(5).size(), "Historique enregistré");

        NotificationService notifService = new NotificationService(notificationDAO, userDAO);
        Notification n = notifService.envoyer(u.getId(), "Nouvelle demande", "Demande DEM-2026-0001");
        assertEquals(1, notifService.compterNonLues(u.getId()), "1 notification non lue");
        notifService.marquerCommeLue(n.getId());
        assertEquals(0, notifService.compterNonLues(u.getId()), "Notification marquée lue");
    }

    private static void testerStatistiquesEtExport() {
        InMemoryClientDAO clientDAO = new InMemoryClientDAO();
        InMemoryDemandeDAO demandeDAO = new InMemoryDemandeDAO();
        InMemoryReservationDAO reservationDAO = new InMemoryReservationDAO();
        InMemoryPrestationDAO prestationDAO = new InMemoryPrestationDAO();
        InMemoryVehiculeDAO vehiculeDAO = new InMemoryVehiculeDAO();
        InMemoryTransporteurDAO transporteurDAO = new InMemoryTransporteurDAO();
        InMemoryDevisDAO devisDAO = new InMemoryDevisDAO();
        InMemoryPaiementDAO paiementDAO = new InMemoryPaiementDAO();
        InMemoryDepenseDAO depenseDAO = new InMemoryDepenseDAO();
        InMemoryHistoriqueDAO historiqueDAO = new InMemoryHistoriqueDAO();

        Client c = clientDAO.ajouter(new Client(0, "TOURE", "Amina", "0706060606",
                null, "Cocody", TypeClient.PARTICULIER, LocalDate.now()));
        Transporteur t = transporteurDAO.ajouter(new Transporteur(true, StatutDisponibilite.DISPONIBLE,
                "Pro", "P-2", "Cocody", "0706060607", "Moussa", "SYLLA", 0));
        Vehicule v = vehiculeDAO.ajouter(new Vehicule(0, "5555 JK 01", "Toyota", "Dyna",
                TypeVehicule.CAMION, 20, t.getId(), EtatVehicule.BON, true));
        devisDAO.ajouter(new Devis(0, "DEV-2026-0001", c.getId(), 1, 180000, 0, 0, 0, 0,
                180000, LocalDate.now(), LocalDate.now().plusDays(10), StatutDevis.ACCEPTE));
        paiementDAO.ajouter(new Paiement(0, "PAI-2026-0001", c.getId(), 1, null,
                120000, LocalDate.now(), ModePaiement.ESPECES, StatutPaiement.PARTIELLEMENT_PAYE));
        prestationDAO.ajouter(new Prestation(0, c.getId(), 1, v.getId(),
                LocalDateTime.now(), LocalDateTime.now().plusHours(3), EtatPrestation.TERMINEE, "OK"));

        StatistiqueService stats = new StatistiqueService(clientDAO, demandeDAO, reservationDAO,
                prestationDAO, vehiculeDAO, transporteurDAO, devisDAO, paiementDAO, depenseDAO, historiqueDAO);

        assertEquals(1, stats.nombreTotalClients(), "1 client");
        assertEquals(1, stats.nombreVehiculesDisponibles(), "1 véhicule disponible");
        assertEquals(1, stats.nombrePrestationsTerminees(), "1 prestation terminée");
        assertProche(180000.0, stats.chiffreAffairesFacture(), "CA facturé = 180 000");
        assertProche(120000.0, stats.totalPaiementsRecus(), "Paiements reçus = 120 000");
        assertProche(60000.0, stats.totalPaiementsRestants(), "Paiements restants = 60 000");
        assertEquals(1, stats.vehiculesLesPlusUtilises(5).size(), "Top véhicules renseigné");
        assertEquals(1, stats.activiteTransporteurs().size(), "Activité transporteurs renseignée");

        String rapport = RapportExportUtil.formaterRapportActiviteTexte(
                LocalDate.now().minusDays(7), LocalDate.now(),
                stats.nombreTotalClients(), 0, 0, stats.nombrePrestationsTerminees(),
                stats.chiffreAffairesFacture(), stats.totalPaiementsRecus(),
                stats.totalPaiementsRestants(), 0,
                stats.vehiculesLesPlusUtilises(5), stats.activiteTransporteurs());
        assertTrue(rapport.contains("ALLÔCAMION") && rapport.contains("180000"),
                "Le rapport texte doit contenir les montants formatés");
    }

    // --- Implémentations DAO en mémoire pour tests unitaires ---

    private abstract static class InMemoryBaseDAO<T> implements GenericDAO<T> {
        protected final Map<Integer, T> store = new LinkedHashMap<>();
        protected int seq = 1;
        private final Function<T, Integer> idGetter;
        private final BiConsumer<T, Integer> idSetter;

        protected InMemoryBaseDAO(Function<T, Integer> idGetter, BiConsumer<T, Integer> idSetter) {
            this.idGetter = idGetter;
            this.idSetter = idSetter;
        }

        @Override
        public T ajouter(T entite) {
            int id = seq++;
            idSetter.accept(entite, id);
            store.put(id, entite);
            return entite;
        }

        @Override
        public void modifier(T entite) {
            store.put(idGetter.apply(entite), entite);
        }

        @Override
        public void supprimer(int id) {
            store.remove(id);
        }

        @Override
        public Optional<T> trouverParId(int id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public List<T> trouverTous() {
            return new ArrayList<>(store.values());
        }

        @Override
        public List<T> trouverPage(int page, int taille) {
            List<T> all = trouverTous();
            int from = Math.min(page * taille, all.size());
            int to = Math.min(from + taille, all.size());
            return all.subList(from, to);
        }

        @Override
        public int compter() {
            return store.size();
        }
    }

    private static class InMemoryRoleDAO extends InMemoryBaseDAO<Role> implements RoleDAO {
        InMemoryRoleDAO() { super(Role::getId, Role::setId); }
        @Override
        public Optional<Role> trouverParNom(String nom) {
            return store.values().stream().filter(r -> r.getNom().equalsIgnoreCase(nom)).findFirst();
        }
    }

    private static class InMemoryUtilisateurDAO extends InMemoryBaseDAO<Utilisateur> implements UtilisateurDAO {
        InMemoryUtilisateurDAO() { super(Utilisateur::getId, Utilisateur::setId); }
        @Override
        public Optional<Utilisateur> trouverParLogin(String login) {
            return store.values().stream().filter(u -> u.getLogin().equals(login)).findFirst();
        }
        @Override
        public boolean loginExiste(String login) {
            return trouverParLogin(login).isPresent();
        }
        @Override
        public void modifierMotDePasse(int id, String nouveauHash) {
            trouverParId(id).ifPresent(u -> u.setMotDePasse(nouveauHash));
        }
        @Override
        public void mettreAJourDerniereConnexion(int id) {
            trouverParId(id).ifPresent(u -> u.setDerniereConnexion(LocalDateTime.now()));
        }
    }

    private static class InMemoryClientDAO extends InMemoryBaseDAO<Client> implements ClientDAO {
        InMemoryClientDAO() { super(Client::getId, Client::setId); }
        @Override
        public List<Client> rechercher(String motCle) {
            String mc = motCle.toLowerCase(Locale.ROOT);
            List<Client> res = new ArrayList<>();
            for (Client c : store.values()) {
                if ((c.getNom() != null && c.getNom().toLowerCase(Locale.ROOT).contains(mc))
                        || (c.getPrenom() != null && c.getPrenom().toLowerCase(Locale.ROOT).contains(mc))) {
                    res.add(c);
                }
            }
            return res;
        }
        @Override
        public boolean emailExiste(String email) {
            return store.values().stream().anyMatch(c -> email.equalsIgnoreCase(c.getEmail()));
        }
    }

    private static class InMemoryTransporteurDAO extends InMemoryBaseDAO<Transporteur> implements TransporteurDAO {
        InMemoryTransporteurDAO() { super(Transporteur::getId, Transporteur::setId); }
        @Override
        public List<Transporteur> trouverActifs() {
            List<Transporteur> res = new ArrayList<>();
            for (Transporteur t : store.values()) {
                if (t.isActif()) res.add(t);
            }
            return res;
        }
        @Override
        public List<Transporteur> rechercher(String motCle) {
            List<Transporteur> res = new ArrayList<>();
            for (Transporteur t : store.values()) {
                if (t.getNom().toLowerCase(Locale.ROOT).contains(motCle.toLowerCase(Locale.ROOT))) res.add(t);
            }
            return res;
        }
    }

    private static class InMemoryVehiculeDAO extends InMemoryBaseDAO<Vehicule> implements VehiculeDAO {
        InMemoryVehiculeDAO() { super(Vehicule::getId, Vehicule::setId); }
        @Override
        public List<Vehicule> trouverDisponibles(LocalDateTime debut, LocalDateTime fin) {
            List<Vehicule> res = new ArrayList<>();
            for (Vehicule v : store.values()) {
                if (v.isDisponible() && v.getEtat() != EtatVehicule.EN_PANNE) res.add(v);
            }
            return res;
        }
        @Override
        public List<Vehicule> trouverParTransporteur(int idTransporteur) {
            List<Vehicule> res = new ArrayList<>();
            for (Vehicule v : store.values()) {
                if (v.getIdTransporteur() == idTransporteur) res.add(v);
            }
            return res;
        }
        @Override
        public List<Vehicule> rechercher(String motCle) {
            return trouverTous();
        }
        @Override
        public boolean immatriculationExiste(String immatriculation) {
            return store.values().stream()
                    .anyMatch(v -> immatriculation.equalsIgnoreCase(v.getImmatriculation()));
        }
    }

    private static class InMemoryManutentionnaireDAO extends InMemoryBaseDAO<Manutentionnaire>
            implements ManutentionnaireDAO {
        InMemoryManutentionnaireDAO() { super(Manutentionnaire::getId, Manutentionnaire::setId); }
        @Override
        public List<Manutentionnaire> trouverDisponibles(LocalDateTime debut, LocalDateTime fin) {
            List<Manutentionnaire> res = new ArrayList<>();
            for (Manutentionnaire m : store.values()) {
                if (m.isDisponible() && m.getStatut() == StatutManutentionnaire.ACTIF) res.add(m);
            }
            return res;
        }
        @Override
        public List<Manutentionnaire> rechercher(String motCle) { return trouverTous(); }
    }

    private static class InMemoryDemandeDAO extends InMemoryBaseDAO<DemandeDemenagement> implements DemandeDAO {
        InMemoryDemandeDAO() { super(DemandeDemenagement::getId, DemandeDemenagement::setId); }
        @Override
        public List<DemandeDemenagement> trouverParClient(int idClient) {
            List<DemandeDemenagement> res = new ArrayList<>();
            for (DemandeDemenagement d : store.values()) if (d.getIdClient() == idClient) res.add(d);
            return res;
        }
        @Override
        public List<DemandeDemenagement> trouverParStatut(StatutDemande statut) {
            List<DemandeDemenagement> res = new ArrayList<>();
            for (DemandeDemenagement d : store.values()) if (d.getStatut() == statut) res.add(d);
            return res;
        }
        @Override
        public int compterParStatut(StatutDemande statut) { return trouverParStatut(statut).size(); }
        @Override
        public void modifierStatut(int id, StatutDemande statut) {
            trouverParId(id).ifPresent(d -> d.setStatut(statut));
        }
        @Override
        public int dernierNumeroReference(int annee) { return store.size(); }
    }

    private static class InMemoryDevisDAO extends InMemoryBaseDAO<Devis> implements DevisDAO {
        InMemoryDevisDAO() { super(Devis::getId, Devis::setId); }
        @Override
        public List<Devis> trouverParDemande(int idDemande) {
            List<Devis> res = new ArrayList<>();
            for (Devis d : store.values()) if (d.getIdDemande() == idDemande) res.add(d);
            return res;
        }
        @Override
        public List<Devis> trouverParClient(int idClient) {
            List<Devis> res = new ArrayList<>();
            for (Devis d : store.values()) if (d.getIdClient() == idClient) res.add(d);
            return res;
        }
        @Override
        public boolean referenceExiste(String reference) {
            return store.values().stream().anyMatch(d -> reference.equals(d.getReference()));
        }
        @Override
        public int dernierNumeroReference(int annee) { return store.size(); }
    }

    private static class InMemoryDetailDevisDAO extends InMemoryBaseDAO<DetailDevis> implements DetailDevisDAO {
        InMemoryDetailDevisDAO() { super(DetailDevis::getId, DetailDevis::setId); }
        @Override
        public List<DetailDevis> trouverParDevis(int idDevis) {
            List<DetailDevis> res = new ArrayList<>();
            for (DetailDevis d : store.values()) if (d.getIdDevis() == idDevis) res.add(d);
            return res;
        }
        @Override
        public void supprimerParDevis(int idDevis) {
            store.values().removeIf(d -> d.getIdDevis() == idDevis);
        }
    }

    private static class InMemoryReservationDAO extends InMemoryBaseDAO<Reservation> implements ReservationDAO {
        InMemoryReservationDAO() { super(Reservation::getId, Reservation::setId); }
        @Override
        public Optional<Reservation> trouverParDemande(int idDemande) {
            return store.values().stream().filter(r -> r.getIdDemande() == idDemande).findFirst();
        }
        @Override
        public List<Reservation> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
            List<Reservation> res = new ArrayList<>();
            for (Reservation r : store.values()) {
                if (!r.getDateHeureFin().isBefore(debut) && !r.getDateHeureDebut().isAfter(fin)) res.add(r);
            }
            return res;
        }
        @Override
        public int compterParStatut(StatutReservation statut) {
            return (int) store.values().stream().filter(r -> r.getStatut() == statut).count();
        }
        @Override
        public void modifierStatut(int id, StatutReservation statut) {
            trouverParId(id).ifPresent(r -> r.setStatut(statut));
        }
        @Override
        public int dernierNumeroReference(int annee) { return store.size(); }
    }

    private static class InMemoryAffectationDAO extends InMemoryBaseDAO<Affectation> implements AffectationDAO {
        InMemoryAffectationDAO() { super(Affectation::getId, Affectation::setId); }
        @Override
        public List<Affectation> trouverParReservation(int idReservation) {
            List<Affectation> res = new ArrayList<>();
            for (Affectation a : store.values()) if (a.getIdReservation() == idReservation) res.add(a);
            return res;
        }
        @Override
        public boolean existeConflit(TypeRessource type, int idRessource,
                                     LocalDateTime debut, LocalDateTime fin, int idReservationExclue) {
            for (Affectation a : store.values()) {
                if (a.getTypeRessource() == type && a.getIdRessource() == idRessource
                        && a.getIdReservation() != idReservationExclue
                        && a.getDateHeureDebut().isBefore(fin) && debut.isBefore(a.getDateHeureFin())) {
                    return true;
                }
            }
            return false;
        }
        @Override
        public void supprimerParReservation(int idReservation) {
            store.values().removeIf(a -> a.getIdReservation() == idReservation);
        }
    }

    private static class InMemoryPrestationDAO extends InMemoryBaseDAO<Prestation> implements PrestationDAO {
        InMemoryPrestationDAO() { super(Prestation::getId, Prestation::setId); }
        @Override
        public Optional<Prestation> trouverParReservation(int idReservation) {
            return store.values().stream().filter(p -> p.getIdReservation() == idReservation).findFirst();
        }
        @Override
        public List<Prestation> trouverParClient(int idClient) {
            List<Prestation> res = new ArrayList<>();
            for (Prestation p : store.values()) if (p.getIdClient() == idClient) res.add(p);
            return res;
        }
        @Override
        public List<Prestation> trouverParVehicule(int idVehicule) {
            List<Prestation> res = new ArrayList<>();
            for (Prestation p : store.values()) if (p.getIdVehicule() == idVehicule) res.add(p);
            return res;
        }
        @Override
        public List<Prestation> trouverParEtat(EtatPrestation etat) {
            List<Prestation> res = new ArrayList<>();
            for (Prestation p : store.values()) if (p.getEtat() == etat) res.add(p);
            return res;
        }
        @Override
        public int compterParEtat(EtatPrestation etat) { return trouverParEtat(etat).size(); }
        @Override
        public void modifierEtat(int id, EtatPrestation etat) {
            trouverParId(id).ifPresent(p -> p.setEtat(etat));
        }
    }

    private static class InMemoryPaiementDAO extends InMemoryBaseDAO<Paiement> implements PaiementDAO {
        InMemoryPaiementDAO() { super(Paiement::getId, Paiement::setId); }
        @Override
        public List<Paiement> trouverParReservation(int idReservation) {
            List<Paiement> res = new ArrayList<>();
            for (Paiement p : store.values()) if (p.getIdReservation() == idReservation) res.add(p);
            return res;
        }
        @Override
        public List<Paiement> trouverParClient(int idClient) {
            List<Paiement> res = new ArrayList<>();
            for (Paiement p : store.values()) if (p.getIdClient() == idClient) res.add(p);
            return res;
        }
        @Override
        public double totalPayeParReservation(int idReservation) {
            double total = 0;
            for (Paiement p : trouverParReservation(idReservation)) total += p.getMontantPaye();
            return total;
        }
        @Override
        public int dernierNumeroReference(int annee) { return store.size(); }
    }

    private static class InMemoryReclamationDAO extends InMemoryBaseDAO<Reclamation> implements ReclamationDAO {
        InMemoryReclamationDAO() { super(Reclamation::getId, Reclamation::setId); }
        @Override
        public List<Reclamation> trouverParClient(int idClient) {
            List<Reclamation> res = new ArrayList<>();
            for (Reclamation r : store.values()) if (r.getIdClient() == idClient) res.add(r);
            return res;
        }
        @Override
        public List<Reclamation> trouverParStatut(StatutReclamation statut) {
            List<Reclamation> res = new ArrayList<>();
            for (Reclamation r : store.values()) if (r.getStatut() == statut) res.add(r);
            return res;
        }
        @Override
        public int dernierNumeroReference(int annee) { return store.size(); }
    }

    private static class InMemoryDepenseDAO extends InMemoryBaseDAO<Depense> implements DepenseDAO {
        InMemoryDepenseDAO() { super(Depense::getId, Depense::setId); }
        @Override
        public List<Depense> trouverParPrestation(int idPrestation) {
            List<Depense> res = new ArrayList<>();
            for (Depense d : store.values()) {
                if (Objects.equals(d.getIdPrestation(), idPrestation)) res.add(d);
            }
            return res;
        }
        @Override
        public List<Depense> trouverEntre(LocalDate debut, LocalDate fin) {
            List<Depense> res = new ArrayList<>();
            for (Depense d : store.values()) {
                if (!d.getDateDepense().isBefore(debut) && !d.getDateDepense().isAfter(fin)) res.add(d);
            }
            return res;
        }
        @Override
        public double totalEntre(LocalDate debut, LocalDate fin) {
            double total = 0;
            for (Depense d : trouverEntre(debut, fin)) total += d.getMontant();
            return total;
        }
    }

    private static class InMemoryParametreDAO extends InMemoryBaseDAO<Parametre> implements ParametreDAO {
        InMemoryParametreDAO() { super(Parametre::getId, Parametre::setId); }
        @Override
        public Optional<Parametre> trouverParCle(String cle) {
            return store.values().stream().filter(p -> p.getCle().equalsIgnoreCase(cle)).findFirst();
        }
        @Override
        public void modifierValeur(String cle, String valeur) {
            trouverParCle(cle).ifPresent(p -> p.setValeur(valeur));
        }
    }

    private static class InMemoryHistoriqueDAO implements HistoriqueActionDAO {
        private final List<HistoriqueAction> actions = new ArrayList<>();
        @Override
        public void enregistrer(HistoriqueAction action) {
            action.setId(actions.size() + 1);
            actions.add(action);
        }
        @Override
        public List<HistoriqueAction> trouverParUtilisateur(int idUtilisateur) {
            List<HistoriqueAction> res = new ArrayList<>();
            for (HistoriqueAction h : actions) if (h.getIdUtilisateur() == idUtilisateur) res.add(h);
            return res;
        }
        @Override
        public List<HistoriqueAction> trouverRecents(int limite) {
            int start = Math.max(0, actions.size() - limite);
            return new ArrayList<>(actions.subList(start, actions.size()));
        }
    }

    private static class InMemoryNotificationDAO extends InMemoryBaseDAO<Notification> implements NotificationDAO {
        InMemoryNotificationDAO() { super(Notification::getId, Notification::setId); }
        @Override
        public List<Notification> trouverParUtilisateur(int idUtilisateur) {
            List<Notification> res = new ArrayList<>();
            for (Notification n : store.values()) if (n.getIdUtilisateur() == idUtilisateur) res.add(n);
            return res;
        }
        @Override
        public List<Notification> trouverNonLues(int idUtilisateur) {
            List<Notification> res = new ArrayList<>();
            for (Notification n : trouverParUtilisateur(idUtilisateur)) if (!n.isLue()) res.add(n);
            return res;
        }
        @Override
        public int compterNonLues(int idUtilisateur) { return trouverNonLues(idUtilisateur).size(); }
        @Override
        public void marquerCommeLue(int id) {
            trouverParId(id).ifPresent(n -> n.setLue(true));
        }
    }
}
