package com.allocamion.controller;

import com.allocamion.model.Role;
import com.allocamion.model.Utilisateur;
import com.allocamion.service.MockDataStore;

/**
 * Gère la session de l'utilisateur connecté et le contrôle d'accès par rôle (RG12).
 * Synchronisé avec le {@code SessionService} du backend.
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
        if (user != null && role != null) {
            MockDataStore.getInstance().getServiceFactory().getSessionService().ouvrirSession(user, role);
        }
    }

    public static void logout() {
        currentUser = null;
        currentRole = null;
        MockDataStore.getInstance().logout();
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
            case "notifications":
            case "profil":
                return true;
            case "clients":
            case "demandes":
            case "devis":
            case "reclamations":
            case "simulateur":
                return ROLE_GESTION.equals(role);
            case "transporteurs":
            case "vehicules":
            case "manutentionnaires":
            case "affectations":
            case "maintenance":
                return ROLE_LOGISTIQUE.equals(role);
            case "reservations":
            case "calendrier":
            case "prestations":
                return ROLE_GESTION.equals(role) || ROLE_LOGISTIQUE.equals(role);
            case "tarifs":
                return ROLE_GESTION.equals(role) || ROLE_FINANCIER.equals(role);
            case "paiements":
            case "depenses":
                return ROLE_FINANCIER.equals(role);
            case "stats":
                return ROLE_FINANCIER.equals(role) || ROLE_GESTION.equals(role) || ROLE_LOGISTIQUE.equals(role);
            case "utilisateurs":
            case "audit":
            case "parametres":
                return false;
            default:
                return false;
        }
    }
}
