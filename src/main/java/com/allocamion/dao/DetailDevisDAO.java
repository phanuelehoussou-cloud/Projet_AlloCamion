package com.allocamion.dao;

import com.allocamion.model.DetailDevis;

import java.util.List;

public interface DetailDevisDAO extends GenericDAO<DetailDevis> {

    List<DetailDevis> trouverParDevis(int idDevis);

    void supprimerParDevis(int idDevis);
}