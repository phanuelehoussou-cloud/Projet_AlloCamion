package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.ReservationDAO;
import com.allocamion.dao.VehiculeDAO;
import com.allocamion.model.Prestation;
import com.allocamion.model.Prestation.EtatPrestation;
import com.allocamion.model.Reservation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.model.Vehicule;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class PrestationService {

    private final PrestationDAO prestationDAO;
    private final ClientDAO clientDAO;
    private final ReservationDAO reservationDAO;
    private final VehiculeDAO vehiculeDAO;

    public PrestationService(PrestationDAO prestationDAO, ClientDAO clientDAO,
                             ReservationDAO reservationDAO, VehiculeDAO vehiculeDAO) {
        this.prestationDAO = prestationDAO;
        this.clientDAO = clientDAO;
        this.reservationDAO = reservationDAO;
        this.vehiculeDAO = vehiculeDAO;
    }

    private void validerChamps(Prestation prestation) {
        ValidationUtil.exigerNonNull(prestation, "prestation");
        ValidationUtil.exigerIdValide(prestation.getIdClient(), "idClient");
        ValidationUtil.exigerIdValide(prestation.getIdReservation(), "idReservation");
        ValidationUtil.exigerIdValide(prestation.getIdVehicule(), "idVehicule");
        ValidationUtil.exigerNonNull(prestation.getDateDebut(), "dateDebut");

        if (prestation.getDateFin() != null) {
            ValidationUtil.exigerDateApres(prestation.getDateDebut(), prestation.getDateFin());
        }

        if (clientDAO.trouverParId(prestation.getIdClient()).isEmpty()) {
            throw new ValidationException("idClient", "Client introuvable.");
        }

        Optional<Reservation> reservationOpt = reservationDAO.trouverParId(prestation.getIdReservation());
        if (reservationOpt.isEmpty()) {
            throw new ValidationException("idReservation", "Réservation introuvable.");
        }
        Reservation reservation = reservationOpt.get();
        if (reservation.getStatut() != StatutReservation.CONFIRMEE) {
            throw new RegleGestionException(CodeRegle.RG04,
                    "Une prestation ne peut être créée qu'à partir d'une réservation confirmée.");
        }

        Optional<Vehicule> vehiculeOpt = vehiculeDAO.trouverParId(prestation.getIdVehicule());
        if (vehiculeOpt.isEmpty()) {
            throw new ValidationException("idVehicule", "Véhicule introuvable.");
        }
        Vehicule vehicule = vehiculeOpt.get();
        if (!vehicule.isDisponible() || vehicule.getEtat() == EtatVehicule.EN_PANNE) {
            throw new RegleGestionException(CodeRegle.RG05);
        }
    }

    public Prestation ajouter(Prestation prestation) {
        validerChamps(prestation);

        if (prestationDAO.trouverParReservation(prestation.getIdReservation()).isPresent()) {
            throw new ValidationException("idReservation", "Une prestation existe déjà pour cette réservation.");
        }

        if (prestation.getEtat() == null) {
            prestation.setEtat(EtatPrestation.PLANIFIEE);
        }
        if (prestation.getObservations() != null) {
            prestation.setObservations(prestation.getObservations().trim());
        }

        return prestationDAO.ajouter(prestation);
    }

    public void modifier(Prestation prestation) {
        ValidationUtil.exigerNonNull(prestation, "prestation");
        ValidationUtil.exigerIdValide(prestation.getId(), "id");

        Prestation actuelle = trouverParId(prestation.getId());
        if (actuelle.getEtat() == EtatPrestation.TERMINEE
                && prestation.getEtat() == EtatPrestation.EN_COURS) {
            throw new RegleGestionException(CodeRegle.RG11);
        }

        validerChamps(prestation);
        if (prestation.getObservations() != null) {
            prestation.setObservations(prestation.getObservations().trim());
        }

        prestationDAO.modifier(prestation);
    }

    public void changerEtat(int id, EtatPrestation nouvelEtat) {
        ValidationUtil.exigerNonNull(nouvelEtat, "etat");
        Prestation actuelle = trouverParId(id);

        // RG11 : une prestation terminée ne peut pas repasser en cours
        if (actuelle.getEtat() == EtatPrestation.TERMINEE && nouvelEtat != EtatPrestation.TERMINEE) {
            throw new RegleGestionException(CodeRegle.RG11);
        }
        if (actuelle.getEtat() == EtatPrestation.ANNULEE && nouvelEtat != EtatPrestation.ANNULEE) {
            throw new ValidationException("Une prestation annulée ne peut pas changer d'état.");
        }

        if (nouvelEtat == EtatPrestation.TERMINEE && actuelle.getDateFin() == null) {
            actuelle.setEtat(EtatPrestation.TERMINEE);
            LocalDateTime maintenant = LocalDateTime.now();
            if (actuelle.getDateDebut() != null && maintenant.isBefore(actuelle.getDateDebut())) {
                actuelle.setDateFin(actuelle.getDateDebut());
            } else {
                actuelle.setDateFin(maintenant);
            }
            prestationDAO.modifier(actuelle);
        } else {
            prestationDAO.modifierEtat(id, nouvelEtat);
        }
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Prestation actuelle = trouverParId(id);

        if (actuelle.getEtat() == EtatPrestation.EN_COURS || actuelle.getEtat() == EtatPrestation.TERMINEE) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer une prestation en cours ou terminée.");
        }
        prestationDAO.supprimer(id);
    }

    public Prestation trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Prestation> resultat = prestationDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Prestation introuvable.");
        }
        return resultat.get();
    }

    public Optional<Prestation> trouverParReservation(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        return prestationDAO.trouverParReservation(idReservation);
    }

    public List<Prestation> trouverParClient(int idClient) {
        ValidationUtil.exigerIdValide(idClient, "idClient");
        return prestationDAO.trouverParClient(idClient);
    }

    public List<Prestation> trouverParVehicule(int idVehicule) {
        ValidationUtil.exigerIdValide(idVehicule, "idVehicule");
        return prestationDAO.trouverParVehicule(idVehicule);
    }

    public List<Prestation> trouverParEtat(EtatPrestation etat) {
        ValidationUtil.exigerNonNull(etat, "etat");
        return prestationDAO.trouverParEtat(etat);
    }

    public int compterParEtat(EtatPrestation etat) {
        ValidationUtil.exigerNonNull(etat, "etat");
        return prestationDAO.compterParEtat(etat);
    }

    public List<Prestation> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return prestationDAO.trouverPage(page, taille);
    }

    public List<Prestation> listerTous() {
        return prestationDAO.trouverTous();
    }
}
