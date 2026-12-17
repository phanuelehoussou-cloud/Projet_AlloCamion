package com.allocamion.service;

import com.allocamion.dao.RoleDAO;
import com.allocamion.dao.UtilisateurDAO;
import com.allocamion.model.Utilisateur;
import com.allocamion.util.PasswordUtil;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class UtilisateurService {

    private final UtilisateurDAO utilisateurDAO;
    private final RoleDAO roleDAO;

    public UtilisateurService(UtilisateurDAO utilisateurDAO, RoleDAO roleDAO) {
        this.utilisateurDAO = utilisateurDAO;
        this.roleDAO = roleDAO;
    }

    private void validerChamps(Utilisateur utilisateur, boolean motDePasseObligatoire) {
        ValidationUtil.exigerNonNull(utilisateur, "utilisateur");
        ValidationUtil.exigerNonVide(utilisateur.getNom(), "nom");
        ValidationUtil.exigerNonVide(utilisateur.getPrenom(), "prenom");
        ValidationUtil.exigerNonVide(utilisateur.getLogin(), "login");
        ValidationUtil.exigerIdValide(utilisateur.getIdRole(), "idRole");

        if (motDePasseObligatoire) {
            ValidationUtil.exigerMotDePasseValide(utilisateur.getMotDePasse());
        }

        String email = utilisateur.getEmail();
        if (email != null && !email.trim().isEmpty()) {
            ValidationUtil.exigerEmail(email);
            utilisateur.setEmail(email.trim());
        } else {
            utilisateur.setEmail(null);
        }

        String telephone = utilisateur.getTelephone();
        if (telephone != null && !telephone.trim().isEmpty()) {
            ValidationUtil.exigerTelephone(telephone);
            utilisateur.setTelephone(telephone.trim());
        } else {
            utilisateur.setTelephone(null);
        }
    }

    private void verifierRoleExiste(int idRole) {
        if (roleDAO.trouverParId(idRole).isEmpty()) {
            throw new ValidationException("idRole", "Le rôle attribué est introuvable.");
        }
    }

    public Utilisateur ajouter(Utilisateur utilisateur) {
        validerChamps(utilisateur, true);
        verifierRoleExiste(utilisateur.getIdRole());

        String login = utilisateur.getLogin().trim();
        if (utilisateurDAO.loginExiste(login)) {
            throw new ValidationException("login", "Ce login est déjà utilisé.");
        }

        utilisateur.setNom(utilisateur.getNom().trim());
        utilisateur.setPrenom(utilisateur.getPrenom().trim());
        utilisateur.setLogin(login);
        utilisateur.setMotDePasse(PasswordUtil.hasher(utilisateur.getMotDePasse()));
        utilisateur.setActif(true);
        utilisateur.setDateCreation(LocalDateTime.now());
        utilisateur.setDerniereConnexion(null);

        return utilisateurDAO.ajouter(utilisateur);
    }

    public void modifier(Utilisateur utilisateur) {
        validerChamps(utilisateur, false);
        ValidationUtil.exigerIdValide(utilisateur.getId(), "id");

        Utilisateur actuel = trouverParId(utilisateur.getId());
        verifierRoleExiste(utilisateur.getIdRole());

        String nouveauLogin = utilisateur.getLogin().trim();
        if (!nouveauLogin.equals(actuel.getLogin()) && utilisateurDAO.loginExiste(nouveauLogin)) {
            throw new ValidationException("login", "Ce login est déjà utilisé.");
        }

        utilisateur.setNom(utilisateur.getNom().trim());
        utilisateur.setPrenom(utilisateur.getPrenom().trim());
        utilisateur.setLogin(nouveauLogin);
        // Le mot de passe et les dates techniques ne passent pas par modifier()
        utilisateur.setMotDePasse(actuel.getMotDePasse());
        utilisateur.setDateCreation(actuel.getDateCreation());
        utilisateur.setDerniereConnexion(actuel.getDerniereConnexion());

        utilisateurDAO.modifier(utilisateur);
    }

    public void attribuerRole(int idUtilisateur, int idRole) {
        ValidationUtil.exigerIdValide(idRole, "idRole");
        Utilisateur utilisateur = trouverParId(idUtilisateur);
        verifierRoleExiste(idRole);
        utilisateur.setIdRole(idRole);
        utilisateurDAO.modifier(utilisateur);
    }

    public void activer(int id) {
        Utilisateur utilisateur = trouverParId(id);
        utilisateur.setActif(true);
        utilisateurDAO.modifier(utilisateur);
    }

    public void desactiver(int id) {
        Utilisateur utilisateur = trouverParId(id);
        utilisateur.setActif(false);
        utilisateurDAO.modifier(utilisateur);
    }

    public void reinitialiserMotDePasse(int id, String nouveauMotDePasse) {
        ValidationUtil.exigerIdValide(id, "id");
        ValidationUtil.exigerMotDePasseValide(nouveauMotDePasse);
        trouverParId(id);
        utilisateurDAO.modifierMotDePasse(id, PasswordUtil.hasher(nouveauMotDePasse));
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        utilisateurDAO.supprimer(id);
    }

    public Utilisateur trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Utilisateur> resultat = utilisateurDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Utilisateur introuvable.");
        }
        return resultat.get();
    }

    public Utilisateur trouverParLogin(String login) {
        ValidationUtil.exigerNonVide(login, "login");
        Optional<Utilisateur> resultat = utilisateurDAO.trouverParLogin(login.trim());
        if (resultat.isEmpty()) {
            throw new ValidationException("Utilisateur introuvable.");
        }
        return resultat.get();
    }

    public List<Utilisateur> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return utilisateurDAO.trouverPage(page, taille);
    }

    public List<Utilisateur> listerTous() {
        return utilisateurDAO.trouverTous();
    }
}
