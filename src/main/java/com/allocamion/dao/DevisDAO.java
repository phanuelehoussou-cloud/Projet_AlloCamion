package com.allocamion.dao;

import com.allocamion.model.Devis;

import java.util.List;

public interface DevisDAO extends GenericDAO<Devis> {

    List<Devis> trouverParDemande(int idDemande);

    List<Devis> trouverParClient(int idClient);

    // Unicité de la référence (RG08)
    boolean referenceExiste(String reference);

    int dernierNumeroReference(int annee);
}