package com.allocamion.dao;

import com.allocamion.model.Prestation;
import com.allocamion.model.Prestation.EtatPrestation;

import java.util.List;
import java.util.Optional;

public interface PrestationDAO extends GenericDAO<Prestation> {

    Optional<Prestation> trouverParReservation(int idReservation);

    List<Prestation> trouverParClient(int idClient);

    // Historique d'utilisation d'un véhicule
    List<Prestation> trouverParVehicule(int idVehicule);

    List<Prestation> trouverParEtat(EtatPrestation etat);

    int compterParEtat(EtatPrestation etat);

    void modifierEtat(int id, EtatPrestation etat);
}