package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.ReclamationDAO;
import com.allocamion.model.Prestation;
import com.allocamion.model.Reclamation;
import com.allocamion.model.Reclamation.StatutReclamation;
import com.allocamion.util.ReferenceUtil;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class ReclamationService {

    private final ReclamationDAO reclamationDAO;
    private final ClientDAO clientDAO;
    private final PrestationDAO prestationDAO;

    public ReclamationService(ReclamationDAO reclamationDAO, ClientDAO clientDAO,
                              PrestationDAO prestationDAO) {
        this.reclamationDAO = reclamationDAO;
        this.clientDAO = clientDAO;
        this.prestationDAO = prestationDAO;
    }

    private void validerChamps(Reclamation reclamation) {
        ValidationUtil.exigerNonNull(reclamation, "reclamation");
        ValidationUtil.exigerIdValide(reclamation.getIdClient(), "idClient");
        ValidationUtil.exigerIdValide(reclamation.getIdPrestation(), "idPrestation");
        ValidationUtil.exigerNonVide(reclamation.getDescription(), "description");

        if (clientDAO.trouverParId(reclamation.getIdClient()).isEmpty()) {
            throw new ValidationException("idClient", "Client introuvable.");
        }

        Optional<Prestation> prestationOpt = prestationDAO.trouverParId(reclamation.getIdPrestation());
        if (prestationOpt.isEmpty()) {
            throw new ValidationException("idPrestation", "Prestation introuvable.");
        }
        if (prestationOpt.get().getIdClient() != reclamation.getIdClient()) {
            throw new ValidationException("La prestation sélectionnée n'appartient pas à ce client.");
        }
    }

    public Reclamation ajouter(Reclamation reclamation) {
        validerChamps(reclamation);

        LocalDate aujourdhui = LocalDate.now();
        int annee = aujourdhui.getYear();
        int suivant = reclamationDAO.dernierNumeroReference(annee) + 1;

        reclamation.setReference(ReferenceUtil.generer(ReferenceUtil.RECLAMATION, annee, suivant));
        reclamation.setDescription(reclamation.getDescription().trim());
        reclamation.setDateEnregistrement(aujourdhui);
        reclamation.setStatut(StatutReclamation.OUVERTE);
        if (reclamation.getCommentaireTraitement() != null) {
            reclamation.setCommentaireTraitement(reclamation.getCommentaireTraitement().trim());
        }

        return reclamationDAO.ajouter(reclamation);
    }

    public void modifier(Reclamation reclamation) {
        validerChamps(reclamation);
        ValidationUtil.exigerIdValide(reclamation.getId(), "id");

        Reclamation actuelle = trouverParId(reclamation.getId());
        if (actuelle.getStatut() == StatutReclamation.RESOLUE
                || actuelle.getStatut() == StatutReclamation.REJETEE) {
            throw new ValidationException("Une réclamation clôturée ne peut plus être modifiée.");
        }

        reclamation.setReference(actuelle.getReference());
        reclamation.setDateEnregistrement(actuelle.getDateEnregistrement());
        reclamation.setDescription(reclamation.getDescription().trim());
        if (reclamation.getStatut() == null) {
            reclamation.setStatut(actuelle.getStatut());
        }
        if (reclamation.getCommentaireTraitement() != null) {
            reclamation.setCommentaireTraitement(reclamation.getCommentaireTraitement().trim());
        }

        reclamationDAO.modifier(reclamation);
    }

    public void traiter(int id, StatutReclamation nouveauStatut, String commentaire) {
        ValidationUtil.exigerNonNull(nouveauStatut, "statut");
        Reclamation reclamation = trouverParId(id);

        if (reclamation.getStatut() == StatutReclamation.RESOLUE
                || reclamation.getStatut() == StatutReclamation.REJETEE) {
            throw new ValidationException("Cette réclamation est déjà clôturée.");
        }
        if ((nouveauStatut == StatutReclamation.RESOLUE || nouveauStatut == StatutReclamation.REJETEE)
                && (commentaire == null || commentaire.trim().isEmpty())) {
            throw new ValidationException("commentaireTraitement",
                    "Un commentaire de traitement est obligatoire pour clôturer la réclamation.");
        }

        reclamation.setStatut(nouveauStatut);
        if (commentaire != null) {
            reclamation.setCommentaireTraitement(commentaire.trim());
        }
        reclamationDAO.modifier(reclamation);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        reclamationDAO.supprimer(id);
    }

    public Reclamation trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Reclamation> resultat = reclamationDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Réclamation introuvable.");
        }
        return resultat.get();
    }

    public List<Reclamation> trouverParClient(int idClient) {
        ValidationUtil.exigerIdValide(idClient, "idClient");
        return reclamationDAO.trouverParClient(idClient);
    }

    public List<Reclamation> trouverParStatut(StatutReclamation statut) {
        ValidationUtil.exigerNonNull(statut, "statut");
        return reclamationDAO.trouverParStatut(statut);
    }

    public List<Reclamation> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return reclamationDAO.trouverPage(page, taille);
    }

    public List<Reclamation> listerTous() {
        return reclamationDAO.trouverTous();
    }
}
