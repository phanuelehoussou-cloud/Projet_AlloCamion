package com.allocamion.dao;

import com.allocamion.model.Manutentionnaire;

import java.time.LocalDateTime;
import java.util.List;

public interface ManutentionnaireDAO extends GenericDAO<Manutentionnaire> {

    // Manutentionnaires disponibles et sans affectation sur la période (RG07)
    List<Manutentionnaire> trouverDisponibles(LocalDateTime debut, LocalDateTime fin);

    List<Manutentionnaire> rechercher(String motCle);
}