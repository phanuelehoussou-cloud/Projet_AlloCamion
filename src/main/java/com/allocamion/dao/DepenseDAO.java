package com.allocamion.dao;

import com.allocamion.model.Depense;

import java.time.LocalDate;
import java.util.List;

public interface DepenseDAO extends GenericDAO<Depense> {

    List<Depense> trouverParPrestation(int idPrestation);

    List<Depense> trouverEntre(LocalDate debut, LocalDate fin);

    double totalEntre(LocalDate debut, LocalDate fin);
}