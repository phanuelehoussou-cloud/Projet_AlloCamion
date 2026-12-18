package com.allocamion.dao;

import com.allocamion.model.Parametre;

import java.util.Optional;

public interface ParametreDAO extends GenericDAO<Parametre> {

    Optional<Parametre> trouverParCle(String cle);

    void modifierValeur(String cle, String valeur);
}