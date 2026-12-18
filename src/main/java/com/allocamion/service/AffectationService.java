package com.allocamion.service;

import com.allocamion.dao.AffectationDAO;
import com.allocamion.dao.ManutentionnaireDAO;
import com.allocamion.dao.ReservationDAO;
import com.allocamion.dao.TransporteurDAO;
import com.allocamion.dao.VehiculeDAO;
import com.allocamion.model.Affectation;
import com.allocamion.model.Affectation.TypeRessource;
import com.allocamion.model.Manutentionnaire;
import com.allocamion.model.Manutentionnaire.StatutManutentionnaire;
import com.allocamion.model.Reservation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.model.Transporteur;
import com.allocamion.model.Transporteur.StatutDisponibilite;
import com.allocamion.model.Vehicule;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class AffectationService {

    private final AffectationDAO affectationDAO;
    private final ReservationDAO reservationDAO;
    private final VehiculeDAO vehiculeDAO;
    private final TransporteurDAO transporteurDAO;
    private final ManutentionnaireDAO manutentionnaireDAO;

    public AffectationService(AffectationDAO affectationDAO, ReservationDAO reservationDAO,
                              VehiculeDAO vehiculeDAO, TransporteurDAO transporteurDAO,
                              ManutentionnaireDAO manutentionnaireDAO) {
        this.affectationDAO = affectationDAO;
        this.reservationDAO = reservationDAO;
        this.vehiculeDAO = vehiculeDAO;
        this.transporteurDAO = transporteurDAO;
        this.manutentionnaireDAO = manutentionnaireDAO;
    }

    private Reservation verifierReservation(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        Optional<Reservation> reservationOpt = reservationDAO.trouverParId(idReservation);
        if (reservationOpt.isEmpty()) {
            throw new ValidationException("idReservation", "Réservation introuvable.");
        }
        Reservation reservation = reservationOpt.get();
        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new ValidationException("Impossible d'affecter des ressources à une réservation annulée.");
        }
        return reservation;
    }

    private void verifierDisponibiliteRessource(Affectation affectation, int idReservationExclue) {
        TypeRessource type = affectation.getTypeRessource();
        int idRessource = affectation.getIdRessource();
        LocalDateTime debut = affectation.getDateHeureDebut();
        LocalDateTime fin = affectation.getDateHeureFin();

        switch (type) {
            case VEHICULE:
                Optional<Vehicule> vehiculeOpt = vehiculeDAO.trouverParId(idRessource);
                if (vehiculeOpt.isEmpty()) {
                    throw new ValidationException("idRessource", "Véhicule introuvable.");
                }
                Vehicule vehicule = vehiculeOpt.get();
                // RG05 : un véhicule indisponible ou en panne ne peut pas être affecté
                if (!vehicule.isDisponible() || vehicule.getEtat() == EtatVehicule.EN_PANNE) {
                    throw new RegleGestionException(CodeRegle.RG05);
                }
                // RG06 : pas de chevauchement horaire pour un véhicule
                if (affectationDAO.existeConflit(TypeRessource.VEHICULE, idRessource,
                        debut, fin, idReservationExclue)) {
                    throw new RegleGestionException(CodeRegle.RG06);
                }
                break;

            case TRANSPORTEUR:
                Optional<Transporteur> transporteurOpt = transporteurDAO.trouverParId(idRessource);
                if (transporteurOpt.isEmpty()) {
                    throw new ValidationException("idRessource", "Transporteur introuvable.");
                }
                Transporteur transporteur = transporteurOpt.get();
                if (!transporteur.isActif()
                        || transporteur.getDisponibilite() == StatutDisponibilite.INDISPONIBLE) {
                    throw new ValidationException("Ce transporteur est indisponible ou inactif.");
                }
                if (affectationDAO.existeConflit(TypeRessource.TRANSPORTEUR, idRessource,
                        debut, fin, idReservationExclue)) {
                    throw new ValidationException("Ce transporteur est déjà affecté sur cette plage horaire.");
                }
                break;

            case MANUTENTIONNAIRE:
                Optional<Manutentionnaire> manutOpt = manutentionnaireDAO.trouverParId(idRessource);
                if (manutOpt.isEmpty()) {
                    throw new ValidationException("idRessource", "Manutentionnaire introuvable.");
                }
                Manutentionnaire manutentionnaire = manutOpt.get();
                if (!manutentionnaire.isDisponible()
                        || manutentionnaire.getStatut() == StatutManutentionnaire.INACTIF) {
                    throw new ValidationException("Ce manutentionnaire est indisponible ou inactif.");
                }
                // RG07 : pas de chevauchement horaire pour un manutentionnaire
                if (affectationDAO.existeConflit(TypeRessource.MANUTENTIONNAIRE, idRessource,
                        debut, fin, idReservationExclue)) {
                    throw new RegleGestionException(CodeRegle.RG07);
                }
                break;
        }
    }

    public Affectation affecter(Affectation affectation) {
        ValidationUtil.exigerNonNull(affectation, "affectation");
        ValidationUtil.exigerNonNull(affectation.getTypeRessource(), "typeRessource");
        ValidationUtil.exigerIdValide(affectation.getIdRessource(), "idRessource");

        Reservation reservation = verifierReservation(affectation.getIdReservation());

        if (affectation.getDateHeureDebut() == null) {
            affectation.setDateHeureDebut(reservation.getDateHeureDebut());
        }
        if (affectation.getDateHeureFin() == null) {
            affectation.setDateHeureFin(reservation.getDateHeureFin());
        }
        ValidationUtil.exigerDateApres(affectation.getDateHeureDebut(), affectation.getDateHeureFin());

        verifierDisponibiliteRessource(affectation, 0);

        affectation.setDateAffectation(LocalDateTime.now());
        return affectationDAO.ajouter(affectation);
    }

    public Affectation affecterVehicule(int idReservation, int idVehicule) {
        Affectation affectation = new Affectation();
        affectation.setIdReservation(idReservation);
        affectation.setTypeRessource(TypeRessource.VEHICULE);
        affectation.setIdRessource(idVehicule);
        return affecter(affectation);
    }

    public Affectation affecterTransporteur(int idReservation, int idTransporteur) {
        Affectation affectation = new Affectation();
        affectation.setIdReservation(idReservation);
        affectation.setTypeRessource(TypeRessource.TRANSPORTEUR);
        affectation.setIdRessource(idTransporteur);
        return affecter(affectation);
    }

    public Affectation affecterManutentionnaire(int idReservation, int idManutentionnaire) {
        Affectation affectation = new Affectation();
        affectation.setIdReservation(idReservation);
        affectation.setTypeRessource(TypeRessource.MANUTENTIONNAIRE);
        affectation.setIdRessource(idManutentionnaire);
        return affecter(affectation);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        affectationDAO.supprimer(id);
    }

    public void supprimerParReservation(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        affectationDAO.supprimerParReservation(idReservation);
    }

    public Affectation trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Affectation> resultat = affectationDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Affectation introuvable.");
        }
        return resultat.get();
    }

    public List<Affectation> trouverParReservation(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        return affectationDAO.trouverParReservation(idReservation);
    }

    public List<Affectation> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return affectationDAO.trouverPage(page, taille);
    }
}
