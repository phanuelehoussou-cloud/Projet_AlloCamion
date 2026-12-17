package com.allocamion.database;

import com.allocamion.dao.*;
import com.allocamion.dao.jdbc.*;
import com.allocamion.service.*;

/**
 * Point d'assemblage centralisant les implémentations JDBC des DAO
 * et les services métier pour la couche présentation JavaFX.
 */
public class ServiceFactory {

    private final RoleDAO roleDAO = new RoleDAOJdbc();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAOJdbc();
    private final ParametreDAO parametreDAO = new ParametreDAOJdbc();
    private final ClientDAO clientDAO = new ClientDAOJdbc();
    private final TransporteurDAO transporteurDAO = new TransporteurDAOJdbc();
    private final VehiculeDAO vehiculeDAO = new VehiculeDAOJdbc();
    private final ManutentionnaireDAO manutentionnaireDAO = new ManutentionnaireDAOJdbc();
    private final DemandeDAO demandeDAO = new DemandeDAOJdbc();
    private final DevisDAO devisDAO = new DevisDAOJdbc();
    private final DetailDevisDAO detailDevisDAO = new DetailDevisDAOJdbc();
    private final ReservationDAO reservationDAO = new ReservationDAOJdbc();
    private final AffectationDAO affectationDAO = new AffectationDAOJdbc();
    private final PrestationDAO prestationDAO = new PrestationDAOJdbc();
    private final PaiementDAO paiementDAO = new PaiementDAOJdbc();
    private final DepenseDAO depenseDAO = new DepenseDAOJdbc();
    private final ReclamationDAO reclamationDAO = new ReclamationDAOJdbc();
    private final HistoriqueActionDAO historiqueActionDAO = new HistoriqueActionDAOJdbc();
    private final NotificationDAO notificationDAO = new NotificationDAOJdbc();

    private final SessionService sessionService = new SessionService();
    private final AuthService authService = new AuthService(utilisateurDAO, roleDAO);
    private final RoleService roleService = new RoleService(roleDAO);
    private final UtilisateurService utilisateurService = new UtilisateurService(utilisateurDAO, roleDAO);
    private final ParametreService parametreService = new ParametreService(parametreDAO);
    private final ClientService clientService = new ClientService(
            clientDAO, demandeDAO, devisDAO, prestationDAO, paiementDAO);
    private final TransporteurService transporteurService = new TransporteurService(transporteurDAO, vehiculeDAO);
    private final VehiculeService vehiculeService = new VehiculeService(
            vehiculeDAO, transporteurDAO, prestationDAO);
    private final ManutentionnaireService manutentionnaireService = new ManutentionnaireService(manutentionnaireDAO);
    private final DemandeService demandeService = new DemandeService(
            demandeDAO, clientDAO, devisDAO, reservationDAO);
    private final DevisService devisService = new DevisService(
            devisDAO, detailDevisDAO, clientDAO, demandeDAO);
    private final ReservationService reservationService = new ReservationService(
            reservationDAO, demandeDAO, affectationDAO, prestationDAO, paiementDAO);
    private final AffectationService affectationService = new AffectationService(
            affectationDAO, reservationDAO, vehiculeDAO, transporteurDAO, manutentionnaireDAO);
    private final PrestationService prestationService = new PrestationService(
            prestationDAO, clientDAO, reservationDAO, vehiculeDAO);
    private final PaiementService paiementService = new PaiementService(
            paiementDAO, clientDAO, reservationDAO, prestationDAO, devisDAO);
    private final DepenseService depenseService = new DepenseService(depenseDAO, utilisateurDAO, prestationDAO);
    private final ReclamationService reclamationService = new ReclamationService(
            reclamationDAO, clientDAO, prestationDAO);
    private final HistoriqueService historiqueService = new HistoriqueService(historiqueActionDAO, utilisateurDAO);
    private final NotificationService notificationService = new NotificationService(notificationDAO, utilisateurDAO);
    private final StatistiqueService statistiqueService = new StatistiqueService(
            clientDAO, demandeDAO, reservationDAO, prestationDAO, vehiculeDAO,
            transporteurDAO, devisDAO, paiementDAO, depenseDAO, historiqueActionDAO);

    public SessionService getSessionService() { return sessionService; }
    public AuthService getAuthService() { return authService; }
    public RoleService getRoleService() { return roleService; }
    public UtilisateurService getUtilisateurService() { return utilisateurService; }
    public ParametreService getParametreService() { return parametreService; }
    public ClientService getClientService() { return clientService; }
    public TransporteurService getTransporteurService() { return transporteurService; }
    public VehiculeService getVehiculeService() { return vehiculeService; }
    public ManutentionnaireService getManutentionnaireService() { return manutentionnaireService; }
    public DemandeService getDemandeService() { return demandeService; }
    public DevisService getDevisService() { return devisService; }
    public ReservationService getReservationService() { return reservationService; }
    public AffectationService getAffectationService() { return affectationService; }
    public PrestationService getPrestationService() { return prestationService; }
    public PaiementService getPaiementService() { return paiementService; }
    public DepenseService getDepenseService() { return depenseService; }
    public ReclamationService getReclamationService() { return reclamationService; }
    public HistoriqueService getHistoriqueService() { return historiqueService; }
    public NotificationService getNotificationService() { return notificationService; }
    public StatistiqueService getStatistiqueService() { return statistiqueService; }
}
