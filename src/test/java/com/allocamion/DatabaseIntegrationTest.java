package com.allocamion;

import com.allocamion.dao.*;
import com.allocamion.dao.jdbc.*;
import com.allocamion.database.DatabaseConnection;
import com.allocamion.database.ServiceFactory;
import com.allocamion.model.*;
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
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Test d'intégration bout-en-bout sur la base PostgreSQL réelle 'allocamion'.
 * Nettoie automatiquement toutes les données de test créées à la fin de l'exécution.
 */
public class DatabaseIntegrationTest {

    public static void main(String[] args) {
        System.out.println("=== TEST D'INTÉGRATION POSTGRESQL ALLÔCAMION ===");
        System.out.println("URL  : " + DatabaseConnection.getUrl());
        System.out.println("User : " + DatabaseConnection.getUser());

        // 1. Test de connexion
        try (Connection conn = DatabaseConnection.getConnection()) {
            assertTrue(conn != null && conn.isValid(3), "Connexion PostgreSQL invalide");
            System.out.println("[OK] 1. Connexion PostgreSQL établie");
        } catch (Exception e) {
            System.err.println("[ÉCHEC] Connexion PostgreSQL impossible : " + e.getMessage());
            if (e.getCause() != null) {
                System.err.println("        Détail : " + e.getCause().getMessage());
            }
            System.exit(1);
        }

        ServiceFactory factory = new ServiceFactory();
        String tag = String.valueOf(System.currentTimeMillis() % 100000);

        Integer idUser = null, idClient = null, idTransporteur = null, idVehicule = null, idManut = null;
        Integer idDemande = null, idDemandeConflit = null, idDevis = null;
        Integer idRes = null, idResConflit = null, idPrestation = null;
        Integer idPaiement1 = null, idPaiement2 = null, idDepense = null, idReclamation = null;
        Integer idNotification = null, idParametre = null;

        try {
            // 2. Vérification du référentiel seedé (rôles + paramètres)
            List<Role> roles = factory.getRoleService().listerTous();
            assertTrue(roles.size() >= 4, "Les 4 rôles de base doivent exister dans PostgreSQL");
            Role roleAdmin = factory.getRoleService().trouverParNom("ADMINISTRATEUR");
            assertTrue(factory.getParametreService().getValeur("DEVISE", "").equals("FCFA"),
                    "Le paramètre DEVISE doit être FCFA");
            System.out.println("[OK] 2. Référentiel rôles (4+) et paramètres vérifiés");

            // 3. Utilisateur + Auth + Session RG12
            Utilisateur u = factory.getUtilisateurService().ajouter(new Utilisateur(
                    0, "TEST_USER_" + tag, "Phanuel", "test_bdd_" + tag, "Secret1234",
                    "test" + tag + "@allocamion.ci", "0701020304", roleAdmin.getId(), true, null, null));
            idUser = u.getId();

            Utilisateur connecte = factory.getAuthService().connecter(
                    u.getLogin(), "Secret1234", factory.getSessionService());
            assertTrue(factory.getSessionService().estConnecte(), "Session doit être active");
            factory.getSessionService().verifierAutorisation(Fonctionnalite.GESTION_CLIENTS);
            assertTrue(connecte.getId() == idUser, "ID utilisateur connecté cohérent");
            System.out.println("[OK] 3. Utilisateur créé, authentifié (PBKDF2) et session RG12 vérifiée");

            // 4. Client + Transporteur + Véhicule + Manutentionnaire
            Client client = factory.getClientService().ajouter(new Client(
                    0, "TEST_CLIENT_" + tag, "Aya", "0708091011",
                    "client" + tag + "@example.com", "Cocody", TypeClient.PARTICULIER, null));
            idClient = client.getId();

            Transporteur transporteur = factory.getTransporteurService().ajouter(new Transporteur(
                    true, StatutDisponibilite.DISPONIBLE, "Test BDD", "PERM-" + tag,
                    "Yopougon", "0505050505", "Jean", "TEST_TRANSP_" + tag, 0));
            idTransporteur = transporteur.getId();

            Vehicule vehicule = factory.getVehiculeService().ajouter(new Vehicule(
                    0, "CI-" + tag, "Mercedes", "Sprinter", TypeVehicule.FOURGON,
                    18.0, idTransporteur, EtatVehicule.BON, true));
            idVehicule = vehicule.getId();

            Manutentionnaire manut = factory.getManutentionnaireService().ajouter(new Manutentionnaire(
                    0, "TEST_MANUT_" + tag, "Moussa", "0102030405", "Abobo",
                    "Montage", true, StatutManutentionnaire.ACTIF));
            idManut = manut.getId();
            System.out.println("[OK] 4. Client, Transporteur, Véhicule et Manutentionnaire persistés");

            // 5. Demande + Devis + DetailDevis
            DemandeDemenagement demande = factory.getDemandeService().ajouter(new DemandeDemenagement(
                    0, null, idClient, "Cocody Angré", "Plateau",
                    LocalDate.now().plusDays(3), "Appartement", "Meubles", 20.0,
                    "Emballage", "Test BDD", null, null));
            idDemande = demande.getId();

            Devis devis = factory.getDevisService().ajouter(new Devis(
                    0, null, idClient, idDemande, 150000, 50000, 20000, 10000, 0,
                    0, LocalDate.now(), LocalDate.now().plusDays(15), StatutDevis.BROUILLON));
            idDevis = devis.getId();
            assertProche(230000.0, devis.getMontantTotal(), "RG09 total devis");

            factory.getDevisService().ajouterDetail(
                    new DetailDevis(0, idDevis, "Cartons", 5, 2000, 0));
            factory.getDevisService().emettre(idDevis);
            factory.getDevisService().accepter(idDevis);
            assertEquals(StatutDemande.ACCEPTEE,
                    factory.getDemandeService().trouverParId(idDemande).getStatut(),
                    "Demande acceptée après acceptation devis");
            System.out.println("[OK] 5. Demande, Devis + DetailDevis et workflow d'acceptation persistés");

            // 6. Réservation + Affectations + Contrôle conflit RG06/RG07 en SQL
            LocalDateTime debut = LocalDateTime.now().plusDays(3).withHour(9).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime fin = debut.plusHours(4);

            Reservation res = factory.getReservationService().ajouter(new Reservation(
                    0, null, idDemande, debut, fin, StatutReservation.CONFIRMEE, null));
            idRes = res.getId();

            factory.getAffectationService().affecterVehicule(idRes, idVehicule);
            factory.getAffectationService().affecterTransporteur(idRes, idTransporteur);
            factory.getAffectationService().affecterManutentionnaire(idRes, idManut);

            DemandeDemenagement demande2 = factory.getDemandeService().ajouter(new DemandeDemenagement(
                    0, null, idClient, "Marcory", "Treichville",
                    LocalDate.now().plusDays(3), "Studio", "Cartons", 8.0,
                    null, null, null, null));
            idDemandeConflit = demande2.getId();
            factory.getDemandeService().changerStatut(idDemandeConflit, StatutDemande.ACCEPTEE);

            Reservation res2 = factory.getReservationService().ajouter(new Reservation(
                    0, null, idDemandeConflit, debut.plusHours(1), fin.plusHours(1),
                    StatutReservation.CONFIRMEE, null));
            idResConflit = res2.getId();

            boolean conflitVehiculeDetecte = false;
            try {
                factory.getAffectationService().affecterVehicule(idResConflit, idVehicule);
            } catch (RegleGestionException ex) {
                conflitVehiculeDetecte = (ex.getCodeRegle() == CodeRegle.RG06);
            }
            assertTrue(conflitVehiculeDetecte, "RG06 doit détecter le conflit SQL véhicule");

            boolean conflitManutDetecte = false;
            try {
                factory.getAffectationService().affecterManutentionnaire(idResConflit, idManut);
            } catch (RegleGestionException ex) {
                conflitManutDetecte = (ex.getCodeRegle() == CodeRegle.RG07);
            }
            assertTrue(conflitManutDetecte, "RG07 doit détecter le conflit SQL manutentionnaire");
            System.out.println("[OK] 6. Réservation, Affectations et détection SQL RG06/RG07 validées");

            // 7. Prestation + Paiements + Dépense + Réclamation
            Prestation prestation = factory.getPrestationService().ajouter(new Prestation(
                    0, idClient, idRes, idVehicule, debut, null, EtatPrestation.PLANIFIEE, "Test BDD"));
            idPrestation = prestation.getId();
            factory.getPrestationService().changerEtat(idPrestation, EtatPrestation.EN_COURS);
            factory.getPrestationService().changerEtat(idPrestation, EtatPrestation.TERMINEE);

            Paiement p1 = factory.getPaiementService().enregistrer(new Paiement(
                    0, null, idClient, idRes, idPrestation, 100000,
                    LocalDate.now(), ModePaiement.MOBILE_MONEY, null));
            idPaiement1 = p1.getId();
            assertEquals(StatutPaiement.PARTIELLEMENT_PAYE, p1.getStatut(), "Paiement partiel");
            assertProche(130000.0, factory.getPaiementService().calculerSoldeRestant(idRes), "Solde 130 000");

            Paiement p2 = factory.getPaiementService().enregistrer(new Paiement(
                    0, null, idClient, idRes, idPrestation, 130000,
                    LocalDate.now(), ModePaiement.ESPECES, null));
            idPaiement2 = p2.getId();
            assertEquals(StatutPaiement.PAYE, p2.getStatut(), "Paiement soldé");
            assertProche(0.0, factory.getPaiementService().calculerSoldeRestant(idRes), "Solde 0");

            Depense dep = factory.getDepenseService().ajouter(new Depense(
                    0, "Carburant test " + tag, 25000, LocalDate.now(), "Carburant", idPrestation, idUser));
            idDepense = dep.getId();

            Reclamation rec = factory.getReclamationService().ajouter(new Reclamation(
                    0, null, idClient, idPrestation, "Test réclamation " + tag, null, null, null));
            idReclamation = rec.getId();
            factory.getReclamationService().traiter(idReclamation, StatutReclamation.RESOLUE, "Traité OK");
            System.out.println("[OK] 7. Prestation, Paiements (solde), Dépense et Réclamation validés");

            // 8. Historique, Notification, Paramètre & Statistiques
            factory.getHistoriqueService().enregistrer(idUser, "TEST_BDD", "PRESTATION", idPrestation, "Test OK");
            assertTrue(!factory.getHistoriqueService().trouverRecents(5).isEmpty(), "Historique lu");

            Notification notif = factory.getNotificationService().envoyer(idUser, "Test", "Notification test");
            idNotification = notif.getId();
            factory.getNotificationService().marquerCommeLue(idNotification);

            Parametre param = factory.getParametreService().ajouter(
                    new Parametre(0, "TEST_KEY_" + tag, "VAL", "Temp"));
            idParametre = param.getId();

            assertTrue(factory.getStatistiqueService().nombreTotalClients() >= 1, "Stats clients >= 1");
            assertTrue(factory.getStatistiqueService().chiffreAffairesFacture() >= 230000.0, "Stats CA >= 230 000");
            assertTrue(factory.getStatistiqueService().totalPaiementsRecus() >= 230000.0, "Stats paiements >= 230 000");
            System.out.println("[OK] 8. Historique, Notification, Paramètre et StatistiqueService validés");

            System.out.println("\n=== INTÉGRATION POSTGRESQL RÉUSSIE (8/8 ÉTAPES) ===");
        } finally {
            nettoyerDonneesTest(idUser, idClient, idTransporteur, idVehicule, idManut,
                    idDemande, idDemandeConflit, idDevis, idRes, idResConflit, idPrestation,
                    idPaiement1, idPaiement2, idDepense, idReclamation, idNotification, idParametre);
        }
    }

    private static void nettoyerDonneesTest(
            Integer idUser, Integer idClient, Integer idTransporteur, Integer idVehicule, Integer idManut,
            Integer idDemande, Integer idDemandeConflit, Integer idDevis,
            Integer idRes, Integer idResConflit, Integer idPrestation,
            Integer idPaiement1, Integer idPaiement2, Integer idDepense, Integer idReclamation,
            Integer idNotification, Integer idParametre) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            supprimerParId(conn, "reclamation", idReclamation);
            supprimerParId(conn, "depense", idDepense);
            supprimerParId(conn, "paiement", idPaiement2);
            supprimerParId(conn, "paiement", idPaiement1);
            supprimerParId(conn, "prestation", idPrestation);
            if (idRes != null) {
                executerDelete(conn, "DELETE FROM affectation WHERE id_reservation = ?", idRes);
            }
            if (idResConflit != null) {
                executerDelete(conn, "DELETE FROM affectation WHERE id_reservation = ?", idResConflit);
            }
            supprimerParId(conn, "reservation", idResConflit);
            supprimerParId(conn, "reservation", idRes);
            supprimerParId(conn, "devis", idDevis); // cascade sur detail_devis
            supprimerParId(conn, "demande_demenagement", idDemandeConflit);
            supprimerParId(conn, "demande_demenagement", idDemande);
            supprimerParId(conn, "manutentionnaire", idManut);
            supprimerParId(conn, "vehicule", idVehicule);
            supprimerParId(conn, "transporteur", idTransporteur);
            supprimerParId(conn, "client", idClient);
            supprimerParId(conn, "notification", idNotification);
            if (idUser != null) {
                executerDelete(conn, "DELETE FROM historique_action WHERE id_utilisateur = ?", idUser);
            }
            supprimerParId(conn, "utilisateur", idUser);
            supprimerParId(conn, "parametre", idParametre);
            System.out.println("[OK] Nettoyage des données de test terminé");
        } catch (Exception e) {
            System.err.println("[AVERTISSEMENT] Nettoyage partiel : " + e.getMessage());
        }
    }

    private static void supprimerParId(Connection conn, String table, Integer id) throws SQLException {
        if (id != null) {
            executerDelete(conn, "DELETE FROM " + table + " WHERE id = ?", id);
        }
    }

    private static void executerDelete(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " (attendu=" + expected + ", réel=" + actual + ")");
        }
    }

    private static void assertProche(double expected, double actual, String msg) {
        if (Math.abs(expected - actual) > 0.001) {
            throw new AssertionError(msg + " (attendu=" + expected + ", réel=" + actual + ")");
        }
    }
}
