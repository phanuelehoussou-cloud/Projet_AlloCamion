package org.example;

import com.allocamion.database.DatabaseConnection;
import com.allocamion.database.ServiceFactory;
import com.allocamion.model.Affectation;
import com.allocamion.model.Client;
import com.allocamion.model.Client.TypeClient;
import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.model.Depense;
import com.allocamion.model.DetailDevis;
import com.allocamion.model.Devis;
import com.allocamion.model.Devis.StatutDevis;
import com.allocamion.model.Manutentionnaire;
import com.allocamion.model.Manutentionnaire.StatutManutentionnaire;
import com.allocamion.model.Notification;
import com.allocamion.model.Paiement;
import com.allocamion.model.Paiement.ModePaiement;
import com.allocamion.model.Paiement.StatutPaiement;
import com.allocamion.model.Parametre;
import com.allocamion.model.Prestation;
import com.allocamion.model.Prestation.EtatPrestation;
import com.allocamion.model.Reclamation;
import com.allocamion.model.Reclamation.StatutReclamation;
import com.allocamion.model.Reservation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.model.Role;
import com.allocamion.model.Transporteur;
import com.allocamion.model.Transporteur.StatutDisponibilite;
import com.allocamion.model.Utilisateur;
import com.allocamion.model.Vehicule;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.model.Vehicule.TypeVehicule;
import com.allocamion.service.AuthService;
import com.allocamion.service.SessionService;
import com.allocamion.service.SessionService.Fonctionnalite;
import com.allocamion.service.StatistiqueService;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.DaoException;
import com.allocamion.util.RapportExportUtil;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Point d'entrée de test du backend AlloCamion.
 *
 * <p>Exécute un parcours métier complet (utilisateur → client → demande → devis →
 * réservation → affectation → prestation → paiement → statistiques) sur la base
 * PostgreSQL réelle, en passant par les services et les DAO JDBC, et vérifie les
 * règles de gestion RG01 à RG14 au passage.</p>
 *
 * <p>Particularités :</p>
 * <ul>
 *   <li>une étape qui échoue n'arrête pas les suivantes (celles qui en dépendent sont « IGNORÉES ») ;</li>
 *   <li>toutes les données créées sont supprimées à la fin (sauf avec {@code --keep}) ;</li>
 *   <li>code de sortie 0 si tout est vert, 1 s'il y a des échecs, 2 si la base est inaccessible.</li>
 * </ul>
 *
 * <p>Usage : {@code Main [--keep] [--help]}</p>
 * <p>La connexion se configure dans {@code database.properties} ou via les variables
 * d'environnement {@code ALLOCAMION_DB_URL}, {@code ALLOCAMION_DB_USER}, {@code ALLOCAMION_DB_PASSWORD}.</p>
 */
public class Main {

    // ------------------------------------------------------------------
    // Suivi des résultats
    // ------------------------------------------------------------------

    private static int reussis = 0;
    private static int echoues = 0;
    private static int ignores = 0;
    private static String etapeCourante = "";
    private static final List<String> anomalies = new ArrayList<>();

    // ------------------------------------------------------------------
    // Données créées pendant le test (pour s'en resservir d'une étape à l'autre)
    // ------------------------------------------------------------------

    private static final class Donnees {
        Role roleAdmin, roleFinancier;
        Integer idAdmin, idFinancier;
        Integer idClient, idTransporteur, idVehicule, idVehiculePanne, idManut;
        Integer idDemandeA, idDemandeB, idDemandeC;
        Integer idDevis;
        Integer idResA, idResB, idResC;
        Integer idPrestationA;
        LocalDateTime debutA, finA;
    }

    private static final Donnees d = new Donnees();
    private static String tag;

    /** Pile des suppressions à jouer à la fin, dans l'ordre inverse de la création. */
    private static final Deque<Object[]> aNettoyer = new ArrayDeque<>();

    // ------------------------------------------------------------------
    // main
    // ------------------------------------------------------------------

    public static void main(String[] args) {
        // Évite les « ? » à la place des accents dans la console (Windows notamment)
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));

        boolean conserver = false;
        for (String arg : args) {
            if (arg.equals("--keep") || arg.equals("-k")) {
                conserver = true;
            } else if (arg.equals("--help") || arg.equals("-h")) {
                afficherAide();
                return;
            }
        }

        System.out.println("==============================================================");
        System.out.println("  ALLOCAMION - TEST DU BACKEND (services + DAO JDBC + PostgreSQL)");
        System.out.println("==============================================================");
        System.out.println("URL  : " + DatabaseConnection.getUrl());
        System.out.println("User : " + DatabaseConnection.getUser());

        if (!DatabaseConnection.testerConnexion()) {
            System.err.println("\n[ECHEC] Impossible de se connecter à PostgreSQL.");
            System.err.println("  - PostgreSQL est-il démarré ?");
            System.err.println("  - La base 'allocamion' existe-t-elle ? (database/01_create_database.sql)");
            System.err.println("  - Identifiants corrects dans database.properties ou ALLOCAMION_DB_* ?");
            System.exit(2);
        }

        ServiceFactory f = new ServiceFactory();

        try {
            f.getRoleService().listerTous();
        } catch (DaoException e) {
            System.err.println("\n[ECHEC] La base est joignable mais le schéma semble absent : " + decrire(e));
            System.err.println("  Exécutez database/02_schema_allocamion.sql puis 03_seed_referentiel.sql.");
            System.exit(2);
        }

        tag = String.valueOf(System.currentTimeMillis() % 100000);
        System.out.println("Jeu de test : suffixe " + tag + (conserver ? "  (données CONSERVÉES : --keep)" : ""));

        try {
            etape("1. Référentiel (rôles et paramètres seedés)", () -> testerReferentiel(f));
            etape("2. Utilisateurs, authentification, session et droits (RG12)", () -> testerAuthentification(f));
            etape("3. Clients (RG01, unicité email, recherche, pagination)", () -> testerClients(f));
            etape("4. Transporteur, véhicule, manutentionnaire", () -> testerRessources(f));
            etape("5. Demandes de déménagement (RG02, RG03)", () -> testerDemandes(f));
            etape("6. Devis (RG08, RG09, RG14) et acceptation", () -> testerDevis(f));
            etape("7. Réservations et affectations (RG04 à RG07)", () -> testerReservations(f));
            etape("8. Prestations (RG04, RG05, RG11, RG13)", () -> testerPrestations(f));
            etape("9. Paiements (RG10, RG14, solde)", () -> testerPaiements(f));
            etape("10. Dépenses, réclamations, paramètres, notifications, historique", () -> testerAnnexes(f));
            etape("11. Statistiques et tableau de bord", () -> testerStatistiques(f));
            etape("12. Export (devis texte, prestations CSV)", () -> testerExports(f));
            etape("13. Suppressions contrôlées (RG13)", () -> testerSuppressions(f));
        } finally {
            if (conserver) {
                System.out.println("\n[INFO] --keep : les données de test restent en base (suffixe " + tag + ").");
            } else {
                nettoyer();
            }
        }

        afficherBilan();
        System.exit(echoues == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------
    // Étapes
    // ------------------------------------------------------------------

    private static void testerReferentiel(ServiceFactory f) {
        List<Role> roles = f.getRoleService().listerTous();
        verifier("au moins 4 rôles en base (trouvé : " + roles.size() + ")", roles.size() >= 4);

        for (String nom : new String[]{"ADMINISTRATEUR", "AGENT_GESTION", "RESPONSABLE_LOGISTIQUE", "AGENT_FINANCIER"}) {
            verifier("rôle " + nom + " présent", f.getRoleService().trouverParNom(nom) != null);
        }
        d.roleAdmin = f.getRoleService().trouverParNom("ADMINISTRATEUR");
        d.roleFinancier = f.getRoleService().trouverParNom("AGENT_FINANCIER");

        String devise = f.getParametreService().getValeur("DEVISE", "");
        verifier("paramètre DEVISE renseigné (valeur : " + devise + ")", !devise.isBlank());
        verifier("paramètres initiaux listables (" + f.getParametreService().listerTous().size() + ")",
                f.getParametreService().listerTous().size() >= 1);
    }

    private static void testerAuthentification(ServiceFactory f) {
        Role roleAdmin = requis(d.roleAdmin, "rôle ADMINISTRATEUR");
        Role roleFin = requis(d.roleFinancier, "rôle AGENT_FINANCIER");
        AuthService auth = f.getAuthService();
        SessionService session = f.getSessionService();

        String loginAdmin = "test_admin_" + tag;
        String loginFin = "test_fin_" + tag;

        Utilisateur admin = f.getUtilisateurService().ajouter(new Utilisateur(
                0, "TEST_ADMIN_" + tag, "Phanuel", loginAdmin, "Secret1234",
                "admin" + tag + "@allocamion.ci", "0701020304", roleAdmin.getId(), true, null, null));
        d.idAdmin = admin.getId();
        suivre("utilisateur", d.idAdmin);
        suivreSql("DELETE FROM historique_action WHERE id_utilisateur = ?", d.idAdmin);

        Utilisateur financier = f.getUtilisateurService().ajouter(new Utilisateur(
                0, "TEST_FIN_" + tag, "Awa", loginFin, "Secret1234",
                "fin" + tag + "@allocamion.ci", "0705060708", roleFin.getId(), true, null, null));
        d.idFinancier = financier.getId();
        suivre("utilisateur", d.idFinancier);
        suivreSql("DELETE FROM historique_action WHERE id_utilisateur = ?", d.idFinancier);

        verifier("utilisateurs créés avec des ids générés (" + d.idAdmin + ", " + d.idFinancier + ")",
                d.idAdmin > 0 && d.idFinancier > 0);

        Utilisateur relu = f.getUtilisateurService().trouverParId(d.idAdmin);
        verifier("mot de passe stocké haché (jamais en clair)", !"Secret1234".equals(relu.getMotDePasse()));

        exiger("login déjà utilisé refusé", ValidationException.class, () ->
                f.getUtilisateurService().ajouter(new Utilisateur(
                        0, "DOUBLON", "X", loginAdmin, "Secret1234",
                        "autre" + tag + "@allocamion.ci", "0701020305", roleAdmin.getId(), true, null, null)));

        // Connexion administrateur
        Utilisateur connecte = auth.connecter(loginAdmin, "Secret1234", session);
        verifierEgal("connexion administrateur", d.idAdmin, connecte.getId());
        verifier("session ouverte", session.estConnecte());
        verifier("dernière connexion enregistrée en base",
                f.getUtilisateurService().trouverParId(d.idAdmin).getDerniereConnexion() != null);
        verifier("admin autorisé : GESTION_UTILISATEURS", session.aAutorisation(Fonctionnalite.GESTION_UTILISATEURS));
        verifier("admin autorisé : GESTION_CLIENTS", session.aAutorisation(Fonctionnalite.GESTION_CLIENTS));
        auth.deconnecter(session);
        verifier("déconnexion effective", !session.estConnecte());
        exiger("accès refusé sans session", AccesRefuseException.class,
                () -> session.verifierAutorisation(Fonctionnalite.GESTION_CLIENTS));

        // Échecs d'authentification : même message pour ne pas révéler l'existence du login
        String msgMdp = messageDe(() -> auth.connecter(loginAdmin, "mauvais", session));
        String msgLogin = messageDe(() -> auth.connecter("inconnu_" + tag, "mauvais", session));
        verifier("mauvais mot de passe refusé", msgMdp != null);
        verifier("même message pour login inconnu et mauvais mot de passe",
                msgMdp != null && msgMdp.equals(msgLogin));

        // Droits de l'agent financier (RG12)
        auth.connecter(loginFin, "Secret1234", session);
        verifier("financier autorisé : GESTION_PAIEMENTS", session.aAutorisation(Fonctionnalite.GESTION_PAIEMENTS));
        verifier("financier non autorisé : GESTION_CLIENTS", !session.aAutorisation(Fonctionnalite.GESTION_CLIENTS));
        exigerRegle("financier bloqué sur GESTION_UTILISATEURS", CodeRegle.RG12,
                () -> session.verifierAutorisation(Fonctionnalite.GESTION_UTILISATEURS));
        auth.deconnecter(session);

        // Changement de mot de passe
        auth.changerMotDePasse(d.idFinancier, "Secret1234", "Nouveau5678");
        verifier("connexion avec le nouveau mot de passe", auth.connecter(loginFin, "Nouveau5678", session) != null);
        auth.deconnecter(session);
        exiger("ancien mot de passe refusé après changement", ValidationException.class,
                () -> auth.connecter(loginFin, "Secret1234", session));

        // Compte désactivé
        f.getUtilisateurService().desactiver(d.idFinancier);
        exiger("compte désactivé refusé", AccesRefuseException.class,
                () -> auth.connecter(loginFin, "Nouveau5678", session));
        f.getUtilisateurService().activer(d.idFinancier);
        verifier("compte réactivé : connexion de nouveau possible",
                auth.connecter(loginFin, "Nouveau5678", session) != null);
        auth.deconnecter(session);
    }

    private static void testerClients(ServiceFactory f) {
        Client c = f.getClientService().ajouter(new Client(
                0, "TEST_CLIENT_" + tag, "Aya", "0708091011",
                "client" + tag + "@example.com", "Cocody", TypeClient.PARTICULIER, null));
        d.idClient = c.getId();
        suivre("client", d.idClient);
        verifier("RG01 : identifiant unique généré (" + d.idClient + ")", d.idClient > 0);
        verifier("date d'inscription renseignée", c.getDateInscription() != null);

        Client entreprise = f.getClientService().ajouter(new Client(
                0, "TEST_ENTREPRISE_" + tag, null, "0101010101", null, "Zone 4", TypeClient.ENTREPRISE, null));
        suivre("client", entreprise.getId());
        verifier("entreprise sans prénom ni email acceptée", entreprise.getId() > 0);

        exiger("email déjà utilisé refusé", ValidationException.class, () ->
                f.getClientService().ajouter(new Client(0, "AUTRE", "Paul", "0707070707",
                        "client" + tag + "@example.com", "Plateau", TypeClient.PARTICULIER, null)));
        exiger("téléphone invalide refusé", ValidationException.class, () ->
                f.getClientService().ajouter(new Client(0, "AUTRE", "Paul", "12",
                        null, "Plateau", TypeClient.PARTICULIER, null)));
        exiger("particulier sans prénom refusé", ValidationException.class, () ->
                f.getClientService().ajouter(new Client(0, "AUTRE", "", "0707070707",
                        null, "Plateau", TypeClient.PARTICULIER, null)));

        verifierEgal("trouverParId", "TEST_CLIENT_" + tag, f.getClientService().trouverParId(d.idClient).getNom());
        exiger("client introuvable", ValidationException.class, () -> f.getClientService().trouverParId(999999999));
        verifierEgal("recherche par nom", 1, f.getClientService().rechercher("TEST_CLIENT_" + tag).size());

        List<Client> page = f.getClientService().lister(0, 5);
        verifier("pagination : page 0 taille 5 (" + page.size() + " résultat(s))", !page.isEmpty() && page.size() <= 5);
        exiger("page négative refusée", ValidationException.class, () -> f.getClientService().lister(-1, 10));

        Client aModifier = f.getClientService().trouverParId(d.idClient);
        aModifier.setAdresse("Riviera Palmeraie");
        f.getClientService().modifier(aModifier);
        verifierEgal("modification persistée", "Riviera Palmeraie", f.getClientService().trouverParId(d.idClient).getAdresse());
    }

    private static void testerRessources(ServiceFactory f) {
        Transporteur t = f.getTransporteurService().ajouter(new Transporteur(
                true, StatutDisponibilite.DISPONIBLE, "Test BDD", "PERM-" + tag,
                "Yopougon", "0505050505", "Jean", "TEST_TRANSP_" + tag, 0));
        d.idTransporteur = t.getId();
        suivre("transporteur", d.idTransporteur);
        verifier("transporteur créé (" + d.idTransporteur + ")", d.idTransporteur > 0);

        Vehicule v = f.getVehiculeService().ajouter(new Vehicule(
                0, "CI-" + tag, "Mercedes", "Sprinter", TypeVehicule.FOURGON,
                18.0, d.idTransporteur, EtatVehicule.BON, true));
        d.idVehicule = v.getId();
        suivre("vehicule", d.idVehicule);
        verifier("véhicule créé (" + d.idVehicule + ")", d.idVehicule > 0);

        exiger("immatriculation en doublon refusée", ValidationException.class, () ->
                f.getVehiculeService().ajouter(new Vehicule(
                        0, "CI-" + tag, "Renault", "Master", TypeVehicule.FOURGON,
                        15.0, d.idTransporteur, EtatVehicule.BON, true)));

        Vehicule panne = f.getVehiculeService().ajouter(new Vehicule(
                0, "PA-" + tag, "Iveco", "Daily", TypeVehicule.FOURGON,
                12.0, d.idTransporteur, EtatVehicule.BON, true));
        d.idVehiculePanne = panne.getId();
        suivre("vehicule", d.idVehiculePanne);
        f.getVehiculeService().changerEtat(d.idVehiculePanne, EtatVehicule.EN_PANNE);
        verifierEgal("changement d'état en base", EtatVehicule.EN_PANNE,
                f.getVehiculeService().trouverParId(d.idVehiculePanne).getEtat());

        Manutentionnaire m = f.getManutentionnaireService().ajouter(new Manutentionnaire(
                0, "TEST_MANUT_" + tag, "Moussa", "0102030405", "Abobo",
                "Montage", true, StatutManutentionnaire.ACTIF));
        d.idManut = m.getId();
        suivre("manutentionnaire", d.idManut);
        verifier("manutentionnaire créé (" + d.idManut + ")", d.idManut > 0);

        LocalDateTime debut = LocalDateTime.now().plusDays(30).withHour(8).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime fin = debut.plusHours(3);
        verifier("véhicule en bon état listé comme disponible",
                f.getVehiculeService().trouverDisponibles(debut, fin).stream().anyMatch(x -> x.getId() == d.idVehicule));
        verifier("véhicule EN_PANNE absent des disponibles",
                f.getVehiculeService().trouverDisponibles(debut, fin).stream().noneMatch(x -> x.getId() == d.idVehiculePanne));
        verifier("manutentionnaire listé comme disponible",
                f.getManutentionnaireService().trouverDisponibles(debut, fin).stream().anyMatch(x -> x.getId() == d.idManut));
        verifierEgal("recherche véhicule par immatriculation", 1, f.getVehiculeService().rechercher("CI-" + tag).size());
        verifierEgal("véhicules du transporteur", 2, f.getVehiculeService().trouverParTransporteur(d.idTransporteur).size());

        exigerRegle("suppression d'un transporteur avec véhicules refusée", CodeRegle.RG13,
                () -> f.getTransporteurService().supprimer(d.idTransporteur));
    }

    private static void testerDemandes(ServiceFactory f) {
        int idClient = requis(d.idClient, "client");

        DemandeDemenagement a = f.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, idClient, "Cocody Angré", "Plateau",
                LocalDate.now().plusDays(3), "Appartement", "Meubles", 20.0,
                "Emballage", "Test BDD", null, null));
        d.idDemandeA = a.getId();
        suivre("demande_demenagement", d.idDemandeA);
        verifier("référence au format DEM-AAAA-NNNN (" + a.getReference() + ")",
                a.getReference() != null && a.getReference().matches("DEM-\\d{4}-\\d{4}"));
        verifierEgal("statut initial", StatutDemande.NOUVELLE, f.getDemandeService().trouverParId(d.idDemandeA).getStatut());

        exiger("RG02 : client inexistant refusé", RuntimeException.class, () ->
                f.getDemandeService().ajouter(new DemandeDemenagement(
                        0, null, 999999999, "A", "B", LocalDate.now().plusDays(3),
                        "Studio", "x", 5.0, null, null, null, null)));
        exiger("RG03 : adresse d'arrivée manquante refusée", RuntimeException.class, () ->
                f.getDemandeService().ajouter(new DemandeDemenagement(
                        0, null, idClient, "Cocody", "  ", LocalDate.now().plusDays(3),
                        "Studio", "x", 5.0, null, null, null, null)));
        exiger("date souhaitée dans le passé refusée", ValidationException.class, () ->
                f.getDemandeService().ajouter(new DemandeDemenagement(
                        0, null, idClient, "Cocody", "Plateau", LocalDate.now().minusDays(1),
                        "Studio", "x", 5.0, null, null, null, null)));

        // Deux demandes supplémentaires pour les scénarios de réservation
        DemandeDemenagement b = f.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, idClient, "Marcory", "Treichville", LocalDate.now().plusDays(3),
                "Studio", "Cartons", 8.0, null, null, null, null));
        d.idDemandeB = b.getId();
        suivre("demande_demenagement", d.idDemandeB);

        DemandeDemenagement c = f.getDemandeService().ajouter(new DemandeDemenagement(
                0, null, idClient, "Bingerville", "Koumassi", LocalDate.now().plusDays(5),
                "Villa", "Mobilier", 40.0, null, null, null, null));
        d.idDemandeC = c.getId();
        suivre("demande_demenagement", d.idDemandeC);

        verifier("demandes du client : au moins 3", f.getDemandeService().trouverParClient(idClient).size() >= 3);
        verifier("comptage par statut NOUVELLE >= 3", f.getDemandeService().compterParStatut(StatutDemande.NOUVELLE) >= 3);
    }

    private static void testerDevis(ServiceFactory f) {
        int idClient = requis(d.idClient, "client");
        int idDemande = requis(d.idDemandeA, "demande A");

        Devis devis = f.getDevisService().ajouter(new Devis(
                0, null, idClient, idDemande, 150000, 50000, 20000, 10000, 0,
                0, LocalDate.now(), LocalDate.now().plusDays(15), StatutDevis.BROUILLON));
        d.idDevis = devis.getId();
        suivre("devis", d.idDevis);

        verifier("RG08 : référence au format DEV-AAAA-NNNN (" + devis.getReference() + ")",
                devis.getReference() != null && devis.getReference().matches("DEV-\\d{4}-\\d{4}"));
        verifierMontant("RG09 : total calculé automatiquement", 230000.0, devis.getMontantTotal());

        DetailDevis ligne = f.getDevisService().ajouterDetail(new DetailDevis(0, d.idDevis, "Cartons", 5, 2000, 0));
        verifierMontant("ligne de devis : quantité x prix unitaire", 10000.0, ligne.getMontant());
        verifierEgal("lignes du devis", 1, f.getDevisService().trouverDetails(d.idDevis).size());

        exiger("ligne avec quantité 0 refusée", ValidationException.class,
                () -> f.getDevisService().ajouterDetail(new DetailDevis(0, d.idDevis, "Vide", 0, 1000, 0)));

        f.getDevisService().emettre(d.idDevis);
        verifierEgal("devis émis", StatutDevis.EMIS, f.getDevisService().trouverParId(d.idDevis).getStatut());
        verifierEgal("demande passée à DEVIS_ETABLI", StatutDemande.DEVIS_ETABLI,
                f.getDemandeService().trouverParId(idDemande).getStatut());

        f.getDevisService().accepter(d.idDevis);
        verifierEgal("devis accepté", StatutDevis.ACCEPTE, f.getDevisService().trouverParId(d.idDevis).getStatut());
        verifierEgal("demande passée à ACCEPTEE", StatutDemande.ACCEPTEE,
                f.getDemandeService().trouverParId(idDemande).getStatut());

        // RG14 : un devis accepté est verrouillé
        Devis accepte = f.getDevisService().trouverParId(d.idDevis);
        accepte.setCoutTransport(1);
        exigerRegle("RG14 : modification d'un devis accepté refusée", CodeRegle.RG14,
                () -> f.getDevisService().modifier(accepte));
        exigerRegle("RG14 : ajout de ligne sur devis accepté refusé", CodeRegle.RG14,
                () -> f.getDevisService().ajouterDetail(new DetailDevis(0, d.idDevis, "Tardif", 1, 500, 0)));
        exigerRegle("RG13 : suppression d'un devis accepté refusée", CodeRegle.RG13,
                () -> f.getDevisService().supprimer(d.idDevis));

        verifierEgal("devis retrouvé par demande", 1, f.getDevisService().trouverParDemande(idDemande).size());
    }

    private static void testerReservations(ServiceFactory f) {
        int idDemandeA = requis(d.idDemandeA, "demande A");
        int idDemandeB = requis(d.idDemandeB, "demande B");
        int idDemandeC = requis(d.idDemandeC, "demande C");
        int idVehicule = requis(d.idVehicule, "véhicule");
        int idTransporteur = requis(d.idTransporteur, "transporteur");
        int idManut = requis(d.idManut, "manutentionnaire");
        int idVehiculePanne = requis(d.idVehiculePanne, "véhicule en panne");

        // Réservation A datée d'hier : la prestation associée pourra être clôturée de façon réaliste
        // (la base interdit date_fin < date_debut, voir étape 8).
        d.debutA = LocalDate.now().minusDays(1).atTime(9, 0);
        d.finA = d.debutA.plusHours(4);

        Reservation resA = f.getReservationService().ajouter(new Reservation(
                0, null, idDemandeA, d.debutA, d.finA, StatutReservation.CONFIRMEE, null));
        d.idResA = resA.getId();
        suivre("reservation", d.idResA);
        suivreSql("DELETE FROM affectation WHERE id_reservation = ?", d.idResA);
        verifier("référence au format RES-AAAA-NNNN (" + resA.getReference() + ")",
                resA.getReference() != null && resA.getReference().matches("RES-\\d{4}-\\d{4}"));

        exiger("RG04 : 2e réservation active sur la même demande refusée", ValidationException.class, () ->
                f.getReservationService().ajouter(new Reservation(
                        0, null, idDemandeA, d.debutA, d.finA, StatutReservation.CONFIRMEE, null)));
        exiger("fin avant début refusée", ValidationException.class, () ->
                f.getReservationService().ajouter(new Reservation(
                        0, null, idDemandeB, d.finA, d.debutA, StatutReservation.CONFIRMEE, null)));
        exigerRegle("RG04 : confirmation sans demande acceptée refusée", CodeRegle.RG04, () ->
                f.getReservationService().ajouter(new Reservation(
                        0, null, idDemandeC, d.debutA, d.finA, StatutReservation.CONFIRMEE, null)));

        // Affectations de la réservation A
        f.getAffectationService().affecterVehicule(d.idResA, idVehicule);
        f.getAffectationService().affecterTransporteur(d.idResA, idTransporteur);
        f.getAffectationService().affecterManutentionnaire(d.idResA, idManut);
        List<Affectation> affectations = f.getAffectationService().trouverParReservation(d.idResA);
        verifierEgal("3 affectations enregistrées (véhicule, transporteur, manutentionnaire)", 3, affectations.size());

        // Réservation B : chevauche A d'une heure
        f.getDemandeService().changerStatut(idDemandeB, StatutDemande.ACCEPTEE);
        Reservation resB = f.getReservationService().ajouter(new Reservation(
                0, null, idDemandeB, d.debutA.plusHours(1), d.finA.plusHours(1), StatutReservation.CONFIRMEE, null));
        d.idResB = resB.getId();
        suivre("reservation", d.idResB);
        suivreSql("DELETE FROM affectation WHERE id_reservation = ?", d.idResB);

        exigerRegle("RG06 : même véhicule sur deux créneaux qui se chevauchent refusé", CodeRegle.RG06,
                () -> f.getAffectationService().affecterVehicule(d.idResB, idVehicule));
        exigerRegle("RG07 : même manutentionnaire sur deux créneaux qui se chevauchent refusé", CodeRegle.RG07,
                () -> f.getAffectationService().affecterManutentionnaire(d.idResB, idManut));
        exigerRegle("RG05 : véhicule EN_PANNE refusé", CodeRegle.RG05,
                () -> f.getAffectationService().affecterVehicule(d.idResB, idVehiculePanne));

        // Calendrier
        List<Reservation> calendrier = f.getReservationService()
                .trouverCalendrier(d.debutA.minusDays(1), d.finA.plusDays(1));
        verifier("calendrier : la réservation A est listée",
                calendrier.stream().anyMatch(r -> r.getId() == d.idResA));

        // Annulation de B (libère ses affectations) puis confirmation impossible
        f.getReservationService().annuler(d.idResB);
        verifierEgal("réservation B annulée", StatutReservation.ANNULEE,
                f.getReservationService().trouverParId(d.idResB).getStatut());
        exiger("confirmation d'une réservation annulée refusée", ValidationException.class,
                () -> f.getReservationService().confirmer(d.idResB));

        // Réservation C : dans le futur, utilisée à l'étape 8
        f.getDemandeService().changerStatut(idDemandeC, StatutDemande.ACCEPTEE);
        LocalDateTime debutC = LocalDate.now().plusDays(5).atTime(14, 0);
        Reservation resC = f.getReservationService().ajouter(new Reservation(
                0, null, idDemandeC, debutC, debutC.plusHours(3), StatutReservation.CONFIRMEE, null));
        d.idResC = resC.getId();
        suivre("reservation", d.idResC);
        suivreSql("DELETE FROM affectation WHERE id_reservation = ?", d.idResC);
        verifier("réservation C (futur) créée (" + resC.getReference() + ")", d.idResC > 0);
    }

    private static void testerPrestations(ServiceFactory f) {
        int idClient = requis(d.idClient, "client");
        int idResA = requis(d.idResA, "réservation A");
        int idResB = requis(d.idResB, "réservation B");
        int idResC = requis(d.idResC, "réservation C");
        int idVehicule = requis(d.idVehicule, "véhicule");
        int idVehiculePanne = requis(d.idVehiculePanne, "véhicule en panne");
        LocalDateTime debutA = requis(d.debutA, "date de début A");

        exigerRegle("RG04 : prestation sur réservation annulée refusée", CodeRegle.RG04, () ->
                f.getPrestationService().ajouter(new Prestation(
                        0, idClient, idResB, idVehicule, debutA, null, EtatPrestation.PLANIFIEE, "x")));
        exigerRegle("RG05 : prestation avec véhicule EN_PANNE refusée", CodeRegle.RG05, () ->
                f.getPrestationService().ajouter(new Prestation(
                        0, idClient, idResC, idVehiculePanne, LocalDateTime.now().plusDays(5), null,
                        EtatPrestation.PLANIFIEE, "x")));

        Prestation p = f.getPrestationService().ajouter(new Prestation(
                0, idClient, idResA, idVehicule, debutA, null, EtatPrestation.PLANIFIEE, "Test BDD"));
        d.idPrestationA = p.getId();
        suivre("prestation", d.idPrestationA);
        verifierEgal("prestation créée à l'état PLANIFIEE", EtatPrestation.PLANIFIEE,
                f.getPrestationService().trouverParId(d.idPrestationA).getEtat());
        exiger("2e prestation sur la même réservation refusée", ValidationException.class, () ->
                f.getPrestationService().ajouter(new Prestation(
                        0, idClient, idResA, idVehicule, debutA, null, EtatPrestation.PLANIFIEE, "doublon")));

        // Cycle de vie complet
        f.getPrestationService().changerEtat(d.idPrestationA, EtatPrestation.EN_PREPARATION);
        f.getPrestationService().changerEtat(d.idPrestationA, EtatPrestation.EN_COURS);
        f.getPrestationService().changerEtat(d.idPrestationA, EtatPrestation.TERMINEE);
        Prestation terminee = f.getPrestationService().trouverParId(d.idPrestationA);
        verifierEgal("prestation terminée", EtatPrestation.TERMINEE, terminee.getEtat());
        verifier("date de fin renseignée et postérieure au début",
                terminee.getDateFin() != null && !terminee.getDateFin().isBefore(terminee.getDateDebut()));

        exigerRegle("RG11 : prestation terminée ne peut pas repasser EN_COURS", CodeRegle.RG11,
                () -> f.getPrestationService().changerEtat(d.idPrestationA, EtatPrestation.EN_COURS));
        exigerRegle("RG13 : suppression d'une prestation terminée refusée", CodeRegle.RG13,
                () -> f.getPrestationService().supprimer(d.idPrestationA));

        verifier("prestation retrouvée par réservation",
                f.getPrestationService().trouverParReservation(idResA).isPresent());
        verifier("historique d'utilisation du véhicule non vide",
                !f.getVehiculeService().consulterHistorique(idVehicule).isEmpty());
        verifier("comptage des prestations TERMINEE >= 1",
                f.getPrestationService().compterParEtat(EtatPrestation.TERMINEE) >= 1);

        // Cas limite : clôturer une prestation planifiée dans le futur.
        // La table prestation impose date_fin >= date_debut ; le service force date_fin = maintenant.
        // Résultat attendu : un refus métier propre, ou une date de fin cohérente - jamais une erreur SQL brute.
        LocalDateTime debutC = LocalDateTime.now().plusDays(5);
        Prestation pc = f.getPrestationService().ajouter(new Prestation(
                0, idClient, idResC, idVehicule, debutC, null, EtatPrestation.PLANIFIEE, "Prestation future"));
        suivre("prestation", pc.getId());
        try {
            f.getPrestationService().changerEtat(pc.getId(), EtatPrestation.TERMINEE);
            Prestation relue = f.getPrestationService().trouverParId(pc.getId());
            verifier("clôture d'une prestation future : dates restées cohérentes",
                    relue.getDateFin() == null || !relue.getDateFin().isBefore(relue.getDateDebut()));
        } catch (ValidationException | RegleGestionException e) {
            verifier("clôture d'une prestation future refusée proprement (" + e.getMessage() + ")", true);
        } catch (DaoException e) {
            verifier("clôture d'une prestation future : ANOMALIE, erreur SQL brute remontée au lieu d'une "
                    + "erreur métier -> " + decrire(e), false);
        }
    }

    private static void testerPaiements(ServiceFactory f) {
        int idClient = requis(d.idClient, "client");
        int idResA = requis(d.idResA, "réservation A");
        int idPrestation = requis(d.idPrestationA, "prestation A");

        exigerRegle("RG10 : paiement sans réservation ni prestation refusé", CodeRegle.RG10, () ->
                f.getPaiementService().enregistrer(new Paiement(
                        0, null, idClient, 0, null, 5000, LocalDate.now(), ModePaiement.ESPECES, null)));

        Paiement p1 = f.getPaiementService().enregistrer(new Paiement(
                0, null, idClient, idResA, idPrestation, 100000,
                LocalDate.now(), ModePaiement.MOBILE_MONEY, null));
        suivre("paiement", p1.getId());
        verifier("référence au format PAI-AAAA-NNNN (" + p1.getReference() + ")",
                p1.getReference() != null && p1.getReference().matches("PAI-\\d{4}-\\d{4}"));
        verifierEgal("1er paiement : partiellement payé", StatutPaiement.PARTIELLEMENT_PAYE, p1.getStatut());
        verifierMontant("solde restant après 100 000", 130000.0, f.getPaiementService().calculerSoldeRestant(idResA));

        exiger("paiement dépassant le montant du devis refusé", ValidationException.class, () ->
                f.getPaiementService().enregistrer(new Paiement(
                        0, null, idClient, idResA, idPrestation, 200000,
                        LocalDate.now(), ModePaiement.ESPECES, null)));
        exiger("montant nul refusé", ValidationException.class, () ->
                f.getPaiementService().enregistrer(new Paiement(
                        0, null, idClient, idResA, idPrestation, 0,
                        LocalDate.now(), ModePaiement.ESPECES, null)));

        Paiement p2 = f.getPaiementService().enregistrer(new Paiement(
                0, null, idClient, idResA, idPrestation, 130000,
                LocalDate.now(), ModePaiement.ESPECES, null));
        suivre("paiement", p2.getId());
        verifierEgal("2e paiement : soldé", StatutPaiement.PAYE, p2.getStatut());
        verifierMontant("solde restant après règlement complet", 0.0, f.getPaiementService().calculerSoldeRestant(idResA));
        verifierMontant("total payé sur la réservation", 230000.0, f.getPaiementService().totalPayeParReservation(idResA));
        verifierEgal("paiements du client", 2, f.getPaiementService().trouverParClient(idClient).size());

        Paiement soldé = f.getPaiementService().trouverParId(p2.getId());
        exigerRegle("RG14 : modification d'un paiement soldé refusée", CodeRegle.RG14,
                () -> f.getPaiementService().modifier(soldé));
        exigerRegle("RG14 : suppression d'un paiement refusée", CodeRegle.RG14,
                () -> f.getPaiementService().supprimer(p2.getId()));
    }

    private static void testerAnnexes(ServiceFactory f) {
        int idUser = requis(d.idAdmin, "utilisateur admin");
        int idPrestation = requis(d.idPrestationA, "prestation A");
        int idClient = requis(d.idClient, "client");

        // Dépenses
        Depense dep = f.getDepenseService().ajouter(new Depense(
                0, "Carburant test " + tag, 25000, LocalDate.now(), "Carburant", idPrestation, idUser));
        suivre("depense", dep.getId());
        verifierEgal("dépenses de la prestation", 1, f.getDepenseService().trouverParPrestation(idPrestation).size());
        verifier("total des dépenses du jour >= 25 000",
                f.getDepenseService().totalEntre(LocalDate.now(), LocalDate.now()) >= 25000.0);
        exiger("dépense de montant négatif refusée", ValidationException.class, () ->
                f.getDepenseService().ajouter(new Depense(
                        0, "Négatif", -10, LocalDate.now(), "Carburant", idPrestation, idUser)));

        // Réclamations
        Reclamation rec = f.getReclamationService().ajouter(new Reclamation(
                0, null, idClient, idPrestation, "Test réclamation " + tag, null, null, null));
        suivre("reclamation", rec.getId());
        verifier("référence au format REC-AAAA-NNNN (" + rec.getReference() + ")",
                rec.getReference() != null && rec.getReference().matches("REC-\\d{4}-\\d{4}"));
        exiger("clôture sans commentaire refusée", ValidationException.class,
                () -> f.getReclamationService().traiter(rec.getId(), StatutReclamation.RESOLUE, "  "));
        f.getReclamationService().traiter(rec.getId(), StatutReclamation.RESOLUE, "Traité OK");
        verifierEgal("réclamation résolue", StatutReclamation.RESOLUE,
                f.getReclamationService().trouverParId(rec.getId()).getStatut());
        exiger("réclamation déjà clôturée non retraitable", ValidationException.class,
                () -> f.getReclamationService().traiter(rec.getId(), StatutReclamation.EN_COURS, "x"));

        // Paramètres
        Parametre param = f.getParametreService().ajouter(new Parametre(0, "TEST_KEY_" + tag, "VAL1", "Temporaire"));
        suivre("parametre", param.getId());
        f.getParametreService().modifierValeur("TEST_KEY_" + tag, "VAL2");
        verifierEgal("paramètre modifié", "VAL2", f.getParametreService().getValeur("TEST_KEY_" + tag, ""));
        verifierEgal("valeur par défaut si clé absente", "defaut",
                f.getParametreService().getValeur("CLE_INEXISTANTE_" + tag, "defaut"));
        exiger("clé de paramètre en doublon refusée", RuntimeException.class,
                () -> f.getParametreService().ajouter(new Parametre(0, "TEST_KEY_" + tag, "X", "Doublon")));

        // Notifications
        int avant = f.getNotificationService().compterNonLues(idUser);
        Notification n = f.getNotificationService().envoyer(idUser, "Test", "Notification de test");
        suivre("notification", n.getId());
        verifierEgal("une notification non lue de plus", avant + 1, f.getNotificationService().compterNonLues(idUser));
        f.getNotificationService().marquerCommeLue(n.getId());
        verifierEgal("notification marquée comme lue", avant, f.getNotificationService().compterNonLues(idUser));

        // Historique
        f.getHistoriqueService().enregistrer(idUser, "TEST_MAIN", "PRESTATION", idPrestation, "Parcours de test");
        verifier("historique de l'utilisateur", !f.getHistoriqueService().trouverParUtilisateur(idUser).isEmpty());
        verifier("opérations récentes non vides", !f.getHistoriqueService().trouverRecents(5).isEmpty());
    }

    private static void testerStatistiques(ServiceFactory f) {
        requis(d.idPrestationA, "prestation A");
        StatistiqueService s = f.getStatistiqueService();

        System.out.println("   --- Tableau de bord ---");
        System.out.println("   Clients                 : " + s.nombreTotalClients());
        System.out.println("   Demandes enregistrées   : " + s.nombreDemandesEnregistrees());
        System.out.println("   Demandes en attente     : " + s.nombreDemandesEnAttente());
        System.out.println("   Réservations confirmées : " + s.nombreReservationsConfirmees());
        System.out.println("   Déménagements en cours  : " + s.nombreDemenagementsEnCours());
        System.out.println("   Prestations terminées   : " + s.nombrePrestationsTerminees());
        System.out.println("   Véhicules disponibles   : " + s.nombreVehiculesDisponibles());
        System.out.println("   CA facturé              : " + s.chiffreAffairesFacture());
        System.out.println("   Paiements reçus         : " + s.totalPaiementsRecus());
        System.out.println("   Paiements restants      : " + s.totalPaiementsRestants());
        System.out.println("   Dépenses du jour        : " + s.totalDepenses(LocalDate.now(), LocalDate.now()));
        System.out.println("   -----------------------");

        verifier("clients >= 1", s.nombreTotalClients() >= 1);
        verifier("demandes enregistrées >= 3", s.nombreDemandesEnregistrees() >= 3);
        verifier("prestations terminées >= 1", s.nombrePrestationsTerminees() >= 1);
        verifier("CA facturé >= 230 000", s.chiffreAffairesFacture() >= 230000.0);
        verifier("paiements reçus >= 230 000", s.totalPaiementsRecus() >= 230000.0);
        verifier("dépenses du jour >= 25 000", s.totalDepenses(LocalDate.now(), LocalDate.now()) >= 25000.0);
        verifier("prestations de la période non vides",
                !s.prestationsParPeriode(LocalDate.now().minusDays(7), LocalDate.now().plusDays(7)).isEmpty());

        Map<Vehicule, Integer> top = s.vehiculesLesPlusUtilises(3);
        verifier("véhicules les plus utilisés : calculés (" + top.size() + ")", top != null && top.size() <= 3);
        verifier("activité des transporteurs calculée", s.activiteTransporteurs() != null);
        verifier("dernières opérations : au plus 5", s.dernieresOperations(5).size() <= 5);
    }

    private static void testerExports(ServiceFactory f) throws Exception {
        int idDevis = requis(d.idDevis, "devis");
        int idClient = requis(d.idClient, "client");
        requis(d.idPrestationA, "prestation A");

        Devis devis = f.getDevisService().trouverParId(idDevis);
        Client client = f.getClientService().trouverParId(idClient);
        String texte = RapportExportUtil.formaterDevisTexte(devis, client, f.getDevisService().trouverDetails(idDevis));
        verifier("devis texte contient sa référence", texte.contains(devis.getReference()));

        List<Prestation> prestations = f.getPrestationService().trouverParClient(idClient);
        String csv = RapportExportUtil.exporterPrestationsCsv(prestations);
        verifier("export CSV : une ligne par prestation + en-tête", csv.lines().count() >= prestations.size() + 1);

        Path temp = Files.createTempFile("allocamion_devis_", ".txt");
        try {
            RapportExportUtil.sauvegarderFichier(temp, texte);
            verifier("fichier d'export écrit sur le disque", Files.size(temp) > 0);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void testerSuppressions(ServiceFactory f) {
        int idClient = requis(d.idClient, "client");
        requis(d.idPrestationA, "prestation A");

        exigerRegle("RG13 : suppression d'un client ayant des dépendances refusée", CodeRegle.RG13,
                () -> f.getClientService().supprimer(idClient));
        exigerRegle("RG13 : suppression d'une réservation liée à une prestation refusée", CodeRegle.RG13,
                () -> f.getReservationService().supprimer(d.idResA));
        exigerRegle("RG13 : suppression d'un véhicule avec historique refusée", CodeRegle.RG13,
                () -> f.getVehiculeService().supprimer(d.idVehicule));
    }

    // ------------------------------------------------------------------
    // Moteur de test
    // ------------------------------------------------------------------

    @FunctionalInterface
    private interface Etape {
        void executer() throws Exception;
    }

    /** Levée quand une étape ne peut pas s'exécuter parce qu'une étape précédente a échoué. */
    private static final class Prerequis extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Prerequis(String message) {
            super(message);
        }
    }

    private static void etape(String titre, Etape etape) {
        etapeCourante = titre;
        System.out.println("\n--- " + titre + " ---");
        try {
            etape.executer();
        } catch (Prerequis p) {
            ignores++;
            System.out.println("   [IGNORE] " + p.getMessage());
        } catch (Throwable t) {
            echoues++;
            anomalies.add(titre + " : exception inattendue -> " + decrire(t));
            System.out.println("   [ECHEC]  exception inattendue : " + decrire(t));
        }
    }

    private static <T> T requis(T valeur, String nom) {
        if (valeur == null) {
            throw new Prerequis(nom + " indisponible (une étape précédente a échoué)");
        }
        return valeur;
    }

    private static void verifier(String libelle, boolean condition) {
        if (condition) {
            reussis++;
            System.out.println("   [OK]     " + libelle);
        } else {
            echoues++;
            anomalies.add(etapeCourante + " : " + libelle);
            System.out.println("   [ECHEC]  " + libelle);
        }
    }

    private static void verifierEgal(String libelle, Object attendu, Object obtenu) {
        boolean ok = Objects.equals(attendu, obtenu);
        verifier(ok ? libelle + " : " + obtenu
                : libelle + " (attendu=" + attendu + ", obtenu=" + obtenu + ")", ok);
    }

    private static void verifierMontant(String libelle, double attendu, double obtenu) {
        boolean ok = Math.abs(attendu - obtenu) < 0.001;
        verifier(ok ? libelle + " : " + (long) obtenu
                : libelle + " (attendu=" + attendu + ", obtenu=" + obtenu + ")", ok);
    }

    /** Vérifie qu'une action lève une exception du type donné. */
    private static void exiger(String libelle, Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
            verifier(libelle + " (aucune exception levée)", false);
        } catch (RuntimeException e) {
            if (type.isInstance(e)) {
                verifier(libelle + " -> " + e.getMessage(), true);
            } else {
                verifier(libelle + " (exception inattendue : " + decrire(e) + ")", false);
            }
        }
    }

    /** Vérifie qu'une action est rejetée par une règle de gestion précise (RGxx). */
    private static void exigerRegle(String libelle, CodeRegle regle, Runnable action) {
        try {
            action.run();
            verifier(libelle + " (aucune exception levée)", false);
        } catch (RegleGestionException e) {
            verifier(e.getCodeRegle() == regle
                            ? libelle + " -> " + e.getCodeRegle()
                            : libelle + " (règle attendue " + regle + ", obtenue " + e.getCodeRegle() + ")",
                    e.getCodeRegle() == regle);
        } catch (RuntimeException e) {
            verifier(libelle + " (exception inattendue : " + decrire(e) + ")", false);
        }
    }

    private static String messageDe(Runnable action) {
        try {
            action.run();
            return null;
        } catch (RuntimeException e) {
            return e.getMessage();
        }
    }

    private static String decrire(Throwable t) {
        StringBuilder sb = new StringBuilder(t.getClass().getSimpleName());
        if (t.getMessage() != null) {
            sb.append(" : ").append(t.getMessage());
        }
        Throwable cause = t.getCause();
        if (cause != null && cause != t && cause.getMessage() != null) {
            sb.append(" | cause : ").append(cause.getMessage().split("\n")[0]);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Nettoyage
    // ------------------------------------------------------------------

    private static void suivre(String table, Integer id) {
        if (id != null) {
            suivreSql("DELETE FROM " + table + " WHERE id = ?", id);
        }
    }

    private static void suivreSql(String sql, Integer id) {
        if (id != null) {
            aNettoyer.push(new Object[]{sql, id});
        }
    }

    private static void nettoyer() {
        System.out.println("\n--- Nettoyage des données de test ---");
        int supprimes = 0;
        int erreurs = 0;
        try (Connection conn = DatabaseConnection.getConnection()) {
            while (!aNettoyer.isEmpty()) {
                Object[] item = aNettoyer.pop();
                try (PreparedStatement ps = conn.prepareStatement((String) item[0])) {
                    ps.setInt(1, (Integer) item[1]);
                    supprimes += ps.executeUpdate();
                } catch (Exception e) {
                    erreurs++;
                    System.out.println("   [AVERTISSEMENT] " + item[0] + " (id=" + item[1] + ") : "
                            + e.getMessage().split("\n")[0]);
                }
            }
        } catch (Exception e) {
            erreurs++;
            System.out.println("   [AVERTISSEMENT] connexion de nettoyage impossible : " + e.getMessage());
        }
        System.out.println("   " + supprimes + " ligne(s) supprimée(s)"
                + (erreurs > 0 ? ", " + erreurs + " erreur(s) : des données de test (suffixe " + tag
                + ") restent peut-être en base" : ", base remise dans son état initial"));
    }

    // ------------------------------------------------------------------
    // Affichage
    // ------------------------------------------------------------------

    private static void afficherBilan() {
        System.out.println("\n==============================================================");
        System.out.println("  BILAN : " + reussis + " réussi(s), " + echoues + " échoué(s), " + ignores + " étape(s) ignorée(s)");
        System.out.println("==============================================================");
        if (!anomalies.isEmpty()) {
            System.out.println("Anomalies détectées :");
            for (String a : anomalies) {
                System.out.println("  - " + a);
            }
        } else if (ignores == 0) {
            System.out.println("Tout est vert : le backend fonctionne de bout en bout sur PostgreSQL.");
        }
    }

    private static void afficherAide() {
        System.out.println("Usage : Main [--keep] [--help]");
        System.out.println("  --keep, -k   conserve les données de test en base (pour les inspecter dans pgAdmin)");
        System.out.println("  --help, -h   affiche cette aide");
        System.out.println();
        System.out.println("Connexion : database.properties ou variables d'environnement");
        System.out.println("  ALLOCAMION_DB_URL, ALLOCAMION_DB_USER, ALLOCAMION_DB_PASSWORD");
        System.out.println("Codes de sortie : 0 = tout est vert, 1 = au moins un échec, 2 = base inaccessible");
    }
}