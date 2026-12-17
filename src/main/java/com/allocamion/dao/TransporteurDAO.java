package com.allocamion.dao;

import com.allocamion.model.Transporteur;

import java.util.List;

public interface TransporteurDAO extends GenericDAO<Transporteur> {

    List<Transporteur> trouverActifs();

    List<Transporteur> rechercher(String motCle);
}