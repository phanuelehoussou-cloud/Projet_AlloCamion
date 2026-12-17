package com.allocamion.dao;

import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.DemandeDemenagement.StatutDemande;

import java.util.List;

public interface DemandeDAO extends GenericDAO<DemandeDemenagement> {

    List<DemandeDemenagement> trouverParClient(int idClient);

    List<DemandeDemenagement> trouverParStatut(StatutDemande statut);

    int compterParStatut(StatutDemande statut);

    void modifierStatut(int id, StatutDemande statut);

    // Renvoie 0 s'il n'existe encore aucune référence pour cette année
    int dernierNumeroReference(int annee);
}