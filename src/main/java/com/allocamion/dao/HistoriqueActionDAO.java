package com.allocamion.dao;

import com.allocamion.model.HistoriqueAction;

import java.util.List;

public interface HistoriqueActionDAO {

    void enregistrer(HistoriqueAction action);

    List<HistoriqueAction> trouverParUtilisateur(int idUtilisateur);

    // Pour « dernières opérations » du tableau de bord
    List<HistoriqueAction> trouverRecents(int limite);
}