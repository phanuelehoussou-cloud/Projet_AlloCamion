package com.allocamion.dao;

import com.allocamion.model.Affectation;
import com.allocamion.model.Affectation.TypeRessource;

import java.time.LocalDateTime;
import java.util.List;

public interface AffectationDAO extends GenericDAO<Affectation> {

    List<Affectation> trouverParReservation(int idReservation);

    // Vrai si la ressource est déjà prise sur la période (RG06, RG07).
    // idReservationExclue : réservation à ignorer lors d'une modification (0 pour une nouvelle)
    boolean existeConflit(TypeRessource type, int idRessource,
                          LocalDateTime debut, LocalDateTime fin, int idReservationExclue);

    void supprimerParReservation(int idReservation);
}