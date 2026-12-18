package com.allocamion.service;

import com.allocamion.dao.RoleDAO;
import com.allocamion.dao.UtilisateurDAO;
import com.allocamion.model.Role;
import com.allocamion.model.Utilisateur;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.PasswordUtil;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.util.Optional;

public class AuthService {

    // Même message pour "login inconnu" et "mauvais mot de passe",
    // afin de ne pas révéler quels logins existent
    private static final String MESSAGE_IDENTIFIANTS = "Identifiants incorrects.";

    private final UtilisateurDAO utilisateurDAO;
    private final RoleDAO roleDAO;

    public AuthService(UtilisateurDAO utilisateurDAO, RoleDAO roleDAO) {
        this.utilisateurDAO = utilisateurDAO;
        this.roleDAO = roleDAO;
    }

    public Utilisateur connecter(String login, String motDePasse) {
        // 1. Validation des entrées
        ValidationUtil.exigerNonVide(login, "login");
        ValidationUtil.exigerNonVide(motDePasse, "motDePasse");

        // 2. Recherche de l'utilisateur
        Optional<Utilisateur> resultat = utilisateurDAO.trouverParLogin(login.trim());

        // 3. Login inconnu
        if (resultat.isEmpty()) {
            throw new ValidationException(MESSAGE_IDENTIFIANTS);
        }
        Utilisateur utilisateur = resultat.get();

        // 4. Mauvais mot de passe (même message que ci-dessus)
        if (!PasswordUtil.verifier(motDePasse, utilisateur.getMotDePasse())) {
            throw new ValidationException(MESSAGE_IDENTIFIANTS);
        }

        // 5. Compte désactivé (testé après le mot de passe pour ne rien révéler)
        if (!utilisateur.isActif()) {
            throw new AccesRefuseException("Ce compte est désactivé.");
        }

        // 6. Enregistrement de la connexion
        utilisateurDAO.mettreAJourDerniereConnexion(utilisateur.getId());

        return utilisateur;
    }

    public void changerMotDePasse(int idUtilisateur, String ancien, String nouveau) {
        ValidationUtil.exigerIdValide(idUtilisateur, "idUtilisateur");
        ValidationUtil.exigerNonVide(ancien, "ancienMotDePasse");
        ValidationUtil.exigerMotDePasseValide(nouveau);

        Optional<Utilisateur> resultat = utilisateurDAO.trouverParId(idUtilisateur);
        if (resultat.isEmpty()) {
            throw new ValidationException("Utilisateur introuvable.");
        }
        Utilisateur utilisateur = resultat.get();

        if (!PasswordUtil.verifier(ancien, utilisateur.getMotDePasse())) {
            throw new ValidationException("ancienMotDePasse", "L'ancien mot de passe est incorrect.");
        }

        utilisateurDAO.modifierMotDePasse(idUtilisateur, PasswordUtil.hasher(nouveau));
    }

    public Role trouverRoleUtilisateur(Utilisateur utilisateur) {
        ValidationUtil.exigerNonNull(utilisateur, "utilisateur");
        Optional<Role> roleOpt = roleDAO.trouverParId(utilisateur.getIdRole());
        if (roleOpt.isEmpty()) {
            throw new AccesRefuseException("Le rôle associé à cet utilisateur est introuvable.");
        }
        return roleOpt.get();
    }

    public Utilisateur connecter(String login, String motDePasse, SessionService sessionService) {
        ValidationUtil.exigerNonNull(sessionService, "sessionService");
        Utilisateur utilisateur = connecter(login, motDePasse);
        Role role = trouverRoleUtilisateur(utilisateur);
        sessionService.ouvrirSession(utilisateur, role);
        return utilisateur;
    }

    public void deconnecter(SessionService sessionService) {
        ValidationUtil.exigerNonNull(sessionService, "sessionService");
        sessionService.fermerSession();
    }
}