package com.allocamion.dao;

import java.util.Optional;
import com.allocamion.model.Utilisateur;

public interface UtilisateurDAO extends GenericDAO<Utilisateur> {

    Optional<Utilisateur> trouverParLogin(String login);

    boolean loginExiste(String login);

    void modifierMotDePasse(int id, String nouveauHash);

    void mettreAJourDerniereConnexion(int id);
}