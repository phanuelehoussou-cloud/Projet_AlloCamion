package com.allocamion.service;

import com.allocamion.model.Role;
import com.allocamion.model.Utilisateur;
import com.allocamion.util.AccesRefuseException;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationUtil;

import java.text.Normalizer;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

public class SessionService {

    public enum ProfilRole {
        ADMINISTRATEUR,
        AGENT_GESTION,
        RESPONSABLE_LOGISTIQUE,
        AGENT_FINANCIER
    }

    public enum Fonctionnalite {
        TABLEAU_DE_BORD(EnumSet.allOf(ProfilRole.class)),
        STATISTIQUES_GENERALES(EnumSet.of(
                ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION,
                ProfilRole.RESPONSABLE_LOGISTIQUE, ProfilRole.AGENT_FINANCIER)),
        GESTION_UTILISATEURS(EnumSet.of(ProfilRole.ADMINISTRATEUR)),
        GESTION_ROLES(EnumSet.of(ProfilRole.ADMINISTRATEUR)),
        PARAMETRES(EnumSet.of(ProfilRole.ADMINISTRATEUR)),
        GESTION_CLIENTS(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION)),
        GESTION_DEMANDES(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION)),
        GESTION_DEVIS(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION)),
        GESTION_RESERVATIONS(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION)),
        GESTION_VEHICULES(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.RESPONSABLE_LOGISTIQUE)),
        GESTION_TRANSPORTEURS(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.RESPONSABLE_LOGISTIQUE)),
        GESTION_MANUTENTIONNAIRES(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.RESPONSABLE_LOGISTIQUE)),
        AFFECTATION_RESSOURCES(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.RESPONSABLE_LOGISTIQUE)),
        SUIVI_PRESTATIONS(EnumSet.of(
                ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION, ProfilRole.RESPONSABLE_LOGISTIQUE)),
        GESTION_RECLAMATIONS(EnumSet.of(
                ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_GESTION, ProfilRole.RESPONSABLE_LOGISTIQUE)),
        GESTION_PAIEMENTS(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_FINANCIER)),
        GESTION_DEPENSES(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_FINANCIER)),
        RAPPORTS_FINANCIERS(EnumSet.of(ProfilRole.ADMINISTRATEUR, ProfilRole.AGENT_FINANCIER));

        private final Set<ProfilRole> rolesAutorises;

        Fonctionnalite(Set<ProfilRole> rolesAutorises) {
            this.rolesAutorises = rolesAutorises;
        }

        public boolean estAutorisePour(ProfilRole profil) {
            return profil != null && rolesAutorises.contains(profil);
        }
    }

    private Utilisateur utilisateurConnecte;
    private Role roleConnecte;

    public void ouvrirSession(Utilisateur utilisateur, Role role) {
        ValidationUtil.exigerNonNull(utilisateur, "utilisateur");
        ValidationUtil.exigerNonNull(role, "role");
        this.utilisateurConnecte = utilisateur;
        this.roleConnecte = role;
    }

    public void fermerSession() {
        this.utilisateurConnecte = null;
        this.roleConnecte = null;
    }

    public boolean estConnecte() {
        return utilisateurConnecte != null && roleConnecte != null;
    }

    public Utilisateur getUtilisateurConnecte() {
        exigerConnecte();
        return utilisateurConnecte;
    }

    public Role getRoleConnecte() {
        exigerConnecte();
        return roleConnecte;
    }

    public void exigerConnecte() {
        if (!estConnecte()) {
            throw new AccesRefuseException("Aucun utilisateur n'est actuellement connecté.");
        }
    }

    public ProfilRole getProfilConnecte() {
        exigerConnecte();
        return resoudreProfil(roleConnecte.getNom());
    }

    public boolean aAutorisation(Fonctionnalite fonctionnalite) {
        ValidationUtil.exigerNonNull(fonctionnalite, "fonctionnalite");
        if (!estConnecte()) {
            return false;
        }
        ProfilRole profil = resoudreProfil(roleConnecte.getNom());
        return fonctionnalite.estAutorisePour(profil);
    }

    // RG12 : contrôle d'accès selon le rôle de l'utilisateur
    public void verifierAutorisation(Fonctionnalite fonctionnalite) {
        ValidationUtil.exigerNonNull(fonctionnalite, "fonctionnalite");
        exigerConnecte();
        ProfilRole profil = resoudreProfil(roleConnecte.getNom());
        if (!fonctionnalite.estAutorisePour(profil)) {
            throw new RegleGestionException(CodeRegle.RG12);
        }
    }

    public static ProfilRole resoudreProfil(String nomRole) {
        if (nomRole == null) {
            return null;
        }
        String normalise = Normalizer.normalize(nomRole, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_|_$", "");

        if (normalise.contains("ADMIN")) {
            return ProfilRole.ADMINISTRATEUR;
        }
        if (normalise.contains("GESTION")) {
            return ProfilRole.AGENT_GESTION;
        }
        if (normalise.contains("LOGISTIQUE")) {
            return ProfilRole.RESPONSABLE_LOGISTIQUE;
        }
        if (normalise.contains("FINANC")) {
            return ProfilRole.AGENT_FINANCIER;
        }
        return null;
    }
}
