package com.allocamion.service;

import com.allocamion.dao.HistoriqueActionDAO;
import com.allocamion.dao.UtilisateurDAO;
import com.allocamion.model.HistoriqueAction;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;

public class HistoriqueService {

    private final HistoriqueActionDAO historiqueActionDAO;
    private final UtilisateurDAO utilisateurDAO;

    public HistoriqueService(HistoriqueActionDAO historiqueActionDAO, UtilisateurDAO utilisateurDAO) {
        this.historiqueActionDAO = historiqueActionDAO;
        this.utilisateurDAO = utilisateurDAO;
    }

    public void enregistrer(HistoriqueAction historiqueAction) {
        ValidationUtil.exigerNonNull(historiqueAction, "historiqueAction");
        ValidationUtil.exigerIdValide(historiqueAction.getIdUtilisateur(), "idUtilisateur");
        ValidationUtil.exigerNonVide(historiqueAction.getAction(), "action");
        ValidationUtil.exigerNonVide(historiqueAction.getEntiteConcernee(), "entiteConcernee");
        if (historiqueAction.getIdEntite() < 0) {
            throw new ValidationException("idEntite", "L'identifiant d'entité ne peut pas être négatif.");
        }

        if (utilisateurDAO.trouverParId(historiqueAction.getIdUtilisateur()).isEmpty()) {
            throw new ValidationException("idUtilisateur", "Utilisateur introuvable.");
        }

        historiqueAction.setAction(historiqueAction.getAction().trim());
        historiqueAction.setEntiteConcernee(historiqueAction.getEntiteConcernee().trim());
        if (historiqueAction.getDetails() != null) {
            historiqueAction.setDetails(historiqueAction.getDetails().trim());
        }
        if (historiqueAction.getDateAction() == null) {
            historiqueAction.setDateAction(LocalDateTime.now());
        }

        historiqueActionDAO.enregistrer(historiqueAction);
    }

    public void enregistrer(int idUtilisateur, String action, String entiteConcernee,
                            int idEntite, String details) {
        HistoriqueAction historique = new HistoriqueAction();
        historique.setIdUtilisateur(idUtilisateur);
        historique.setAction(action);
        historique.setEntiteConcernee(entiteConcernee);
        historique.setIdEntite(idEntite);
        historique.setDetails(details);
        historique.setDateAction(LocalDateTime.now());
        enregistrer(historique);
    }

    public List<HistoriqueAction> trouverParUtilisateur(int idUtilisateur) {
        ValidationUtil.exigerIdValide(idUtilisateur, "idUtilisateur");
        return historiqueActionDAO.trouverParUtilisateur(idUtilisateur);
    }

    public List<HistoriqueAction> trouverRecents(int limite) {
        if (limite <= 0) {
            throw new ValidationException("limite", "La limite doit être strictement positive.");
        }
        return historiqueActionDAO.trouverRecents(limite);
    }
}
