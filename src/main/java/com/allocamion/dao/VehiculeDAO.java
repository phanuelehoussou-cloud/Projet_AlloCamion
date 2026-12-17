package com.allocamion.dao;

import com.allocamion.model.Vehicule;

import java.time.LocalDateTime;
import java.util.List;

public interface VehiculeDAO extends GenericDAO<Vehicule> {

    // Véhicules disponibles et sans affectation sur la période (RG05, RG06)
    List<Vehicule> trouverDisponibles(LocalDateTime debut, LocalDateTime fin);

    List<Vehicule> trouverParTransporteur(int idTransporteur);

    List<Vehicule> rechercher(String motCle);

    boolean immatriculationExiste(String immatriculation);
}