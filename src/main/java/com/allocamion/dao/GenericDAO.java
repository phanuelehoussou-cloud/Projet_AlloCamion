package com.allocamion.dao;

import java.util.List;
import java.util.Optional;

/**
 * Opérations communes à tous les DAO.
 * T représente l'entité manipulée (Client, Vehicule, Devis...).
 */
public interface GenericDAO<T> {

    // Insère l'entité, recopie l'id généré par la base dans l'objet, puis le renvoie
    T ajouter(T entite);

    // Met à jour l'entité existante
    void modifier(T entite);

    // Supprime l'entité (le contrôle RG13 se fait dans le service)
    void supprimer(int id);

    // Renvoie un Optional vide si aucune ligne ne correspond
    Optional<T> trouverParId(int id);

    // Renvoie toutes les entités
    List<T> trouverTous();

    // Chargement progressif : page commence à 0, taille = nombre de lignes par page
    List<T> trouverPage(int page, int taille);

    int compter() ;
}