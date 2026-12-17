package com.allocamion.dao;

import com.allocamion.model.Reservation;
import com.allocamion.model.Reservation.StatutReservation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationDAO extends GenericDAO<Reservation> {

    Optional<Reservation> trouverParDemande(int idDemande);

    // Pour le calendrier des déménagements
    List<Reservation> trouverEntre(LocalDateTime debut, LocalDateTime fin);

    int compterParStatut(StatutReservation statut);

    void modifierStatut(int id, StatutReservation statut);

    int dernierNumeroReference(int annee);
}