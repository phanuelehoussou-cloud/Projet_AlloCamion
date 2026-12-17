package com.allocamion.dao;

import com.allocamion.model.Reclamation;
import com.allocamion.model.Reclamation.StatutReclamation;

import java.util.List;

public interface ReclamationDAO extends GenericDAO<Reclamation> {

    List<Reclamation> trouverParClient(int idClient);

    List<Reclamation> trouverParStatut(StatutReclamation statut);

    int dernierNumeroReference(int annee);
}