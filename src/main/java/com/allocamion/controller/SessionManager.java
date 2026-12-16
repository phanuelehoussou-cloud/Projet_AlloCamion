package com.allocamion.controller;

import com.allocamion.model.Role;
import com.allocamion.model.Utilisateur;

/**
 * Gère la session de l'utilisateur connecté et le contrôle d'accès par rôle (RG12).
 */
public final class SessionManager {

    public static final String ROLE_ADMIN = "ADMINISTRATEUR";
    public static final String ROLE_GESTION = "AGENT_GESTION";
    public static final String ROLE_LOGISTIQUE = "RESPONSABLE_LOGISTIQUE";
    public static final String ROLE_FINANCIER = "AGENT_FINANCIER";

    private static Utilisateur currentUser;
    private static Role currentRole;

    private SessionManager() {
    }

    public static void login(Utilisateur user, Role role) {
        currentUser = user;
        currentRole = role;
    }

    public static void logout() {
        currentUser = null;
        currentRole = null;
    }

    public static Utilisateur getCurrentUser() {
        return currentUser;
    }

    public static Role getCurrentRole() {
        return currentRole;
    }

    public static String getRoleName() {
        return currentRole != null ? currentRole.getNom() : "";
    }

    public static boolean canAccessModule(String moduleKey) {
        if (currentRole == null) {
            return false;
        }
        String role = currentRole.getNom().toUpperCase();
        if (ROLE_ADMIN.equals(role)) {
            return true;
        }
        switch (moduleKey) {
            case "dashboard":
                return true;
            case "clients":
            case "demandes":
            case "devis":
            case "reclamations":
                return ROLE_GESTION.equals(role);
            case "transporteurs":
            case "vehicules":
            case "manutentionnaires":
                return ROLE_LOGISTIQUE.equals(role);
            case "reservations":
            case "calendrier":
            case "prestations":
                return ROLE_GESTION.equals(role) || ROLE_LOGISTIQUE.equals(role);
            case "paiements":
                return ROLE_FINANCIER.equals(role);
            case "stats":
                return ROLE_FINANCIER.equals(role) || ROLE_GESTION.equals(role) || ROLE_LOGISTIQUE.equals(role);
            case "utilisateurs":
            case "roles":
            case "parametres":
                return false;
            default:
                return false;
        }
    }
}
