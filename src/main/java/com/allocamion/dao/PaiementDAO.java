package com.allocamion.dao;

import com.allocamion.model.Paiement;

import java.util.List;

public interface PaiementDAO extends GenericDAO<Paiement> {

    List<Paiement> trouverParReservation(int idReservation);

    List<Paiement> trouverParClient(int idClient);

    // Somme déjà payée, pour calculer le solde et le statut du paiement
    double totalPayeParReservation(int idReservation);

    int dernierNumeroReference(int annee);
}