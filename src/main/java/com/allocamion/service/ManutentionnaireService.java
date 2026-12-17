package com.allocamion.service;

import com.allocamion.dao.ManutentionnaireDAO;
import com.allocamion.model.Manutentionnaire;
import com.allocamion.model.Manutentionnaire.StatutManutentionnaire;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class ManutentionnaireService {

    private final ManutentionnaireDAO manutentionnaireDAO;

    public ManutentionnaireService(ManutentionnaireDAO manutentionnaireDAO) {
        this.manutentionnaireDAO = manutentionnaireDAO;
    }

    private void validerChamps(Manutentionnaire manutentionnaire) {
        ValidationUtil.exigerNonNull(manutentionnaire, "manutentionnaire");
        ValidationUtil.exigerNonVide(manutentionnaire.getNom(), "nom");
        ValidationUtil.exigerNonVide(manutentionnaire.getPrenom(), "prenom");
        ValidationUtil.exigerTelephone(manutentionnaire.getTelephone());
        ValidationUtil.exigerNonVide(manutentionnaire.getAdresse(), "adresse");
        ValidationUtil.exigerNonNull(manutentionnaire.getStatut(), "statut");
    }

    public Manutentionnaire ajouter(Manutentionnaire manutentionnaire) {
        if (manutentionnaire != null && manutentionnaire.getStatut() == null) {
            manutentionnaire.setStatut(StatutManutentionnaire.ACTIF);
        }
        validerChamps(manutentionnaire);

        manutentionnaire.setNom(manutentionnaire.getNom().trim());
        manutentionnaire.setPrenom(manutentionnaire.getPrenom().trim());
        manutentionnaire.setAdresse(manutentionnaire.getAdresse().trim());
        if (manutentionnaire.getCompetences() != null) {
            manutentionnaire.setCompetences(manutentionnaire.getCompetences().trim());
        }
        if (manutentionnaire.getStatut() == StatutManutentionnaire.INACTIF) {
            manutentionnaire.setDisponible(false);
        }

        return manutentionnaireDAO.ajouter(manutentionnaire);
    }

    public void modifier(Manutentionnaire manutentionnaire) {
        validerChamps(manutentionnaire);
        ValidationUtil.exigerIdValide(manutentionnaire.getId(), "id");

        trouverParId(manutentionnaire.getId());

        manutentionnaire.setNom(manutentionnaire.getNom().trim());
        manutentionnaire.setPrenom(manutentionnaire.getPrenom().trim());
        manutentionnaire.setAdresse(manutentionnaire.getAdresse().trim());
        if (manutentionnaire.getCompetences() != null) {
            manutentionnaire.setCompetences(manutentionnaire.getCompetences().trim());
        }
        if (manutentionnaire.getStatut() == StatutManutentionnaire.INACTIF) {
            manutentionnaire.setDisponible(false);
        }

        manutentionnaireDAO.modifier(manutentionnaire);
    }

    public void changerDisponibilite(int id, boolean disponible) {
        Manutentionnaire manutentionnaire = trouverParId(id);
        if (disponible && manutentionnaire.getStatut() == StatutManutentionnaire.INACTIF) {
            throw new ValidationException("Un manutentionnaire inactif ne peut pas être déclaré disponible.");
        }
        manutentionnaire.setDisponible(disponible);
        manutentionnaireDAO.modifier(manutentionnaire);
    }

    public void changerStatut(int id, StatutManutentionnaire statut) {
        ValidationUtil.exigerNonNull(statut, "statut");
        Manutentionnaire manutentionnaire = trouverParId(id);
        manutentionnaire.setStatut(statut);
        if (statut == StatutManutentionnaire.INACTIF) {
            manutentionnaire.setDisponible(false);
        }
        manutentionnaireDAO.modifier(manutentionnaire);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        manutentionnaireDAO.supprimer(id);
    }

    public Manutentionnaire trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Manutentionnaire> resultat = manutentionnaireDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Manutentionnaire introuvable.");
        }
        return resultat.get();
    }

    public List<Manutentionnaire> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return manutentionnaireDAO.trouverPage(page, taille);
    }

    public List<Manutentionnaire> listerTous() {
        return manutentionnaireDAO.trouverTous();
    }

    public List<Manutentionnaire> rechercher(String motCle) {
        if (motCle == null || motCle.trim().isEmpty()) {
            return manutentionnaireDAO.trouverTous();
        }
        return manutentionnaireDAO.rechercher(motCle.trim());
    }

    public List<Manutentionnaire> trouverDisponibles(LocalDateTime debut, LocalDateTime fin) {
        ValidationUtil.exigerDateApres(debut, fin);
        return manutentionnaireDAO.trouverDisponibles(debut, fin);
    }
}
