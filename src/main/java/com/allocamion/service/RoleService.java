package com.allocamion.service;

import com.allocamion.dao.RoleDAO;
import com.allocamion.model.Role;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.util.List;
import java.util.Optional;

public class RoleService {

    private final RoleDAO roleDAO;

    public RoleService(RoleDAO roleDAO) {
        this.roleDAO = roleDAO;
    }

    private void validerChamps(Role role) {
        ValidationUtil.exigerNonNull(role, "role");
        ValidationUtil.exigerNonVide(role.getNom(), "nom");
        ValidationUtil.exigerLongueurMax(role.getNom().trim(), 50, "nom");
        ValidationUtil.exigerLongueurMax(role.getDescription(), 255, "description");
    }

    public Role ajouter(Role role) {
        validerChamps(role);

        String nom = role.getNom().trim();
        if (roleDAO.trouverParNom(nom).isPresent()) {
            throw new ValidationException("nom", "Ce rôle existe déjà.");
        }

        role.setNom(nom);
        if (role.getDescription() != null) {
            role.setDescription(role.getDescription().trim());
        }

        return roleDAO.ajouter(role);
    }

    public void modifier(Role role) {
        validerChamps(role);
        ValidationUtil.exigerIdValide(role.getId(), "id");

        Role actuel = trouverParId(role.getId());

        String nouveauNom = role.getNom().trim();
        if (!nouveauNom.equalsIgnoreCase(actuel.getNom())
                && roleDAO.trouverParNom(nouveauNom).isPresent()) {
            throw new ValidationException("nom", "Ce rôle existe déjà.");
        }

        role.setNom(nouveauNom);
        if (role.getDescription() != null) {
            role.setDescription(role.getDescription().trim());
        }

        roleDAO.modifier(role);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        roleDAO.supprimer(id);
    }

    public Role trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Role> resultat = roleDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Rôle introuvable.");
        }
        return resultat.get();
    }

    public Role trouverParNom(String nom) {
        ValidationUtil.exigerNonVide(nom, "nom");
        Optional<Role> resultat = roleDAO.trouverParNom(nom.trim());
        if (resultat.isEmpty()) {
            throw new ValidationException("Rôle introuvable.");
        }
        return resultat.get();
    }

    public List<Role> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return roleDAO.trouverPage(page, taille);
    }

    public List<Role> listerTous() {
        return roleDAO.trouverTous();
    }
}
