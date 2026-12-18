package com.allocamion.service;

import com.allocamion.dao.ParametreDAO;
import com.allocamion.model.Parametre;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.util.List;
import java.util.Optional;

public class ParametreService {

    private final ParametreDAO parametreDAO;

    public ParametreService(ParametreDAO parametreDAO) {
        this.parametreDAO = parametreDAO;
    }

    private void validerChamps(Parametre parametre) {
        ValidationUtil.exigerNonNull(parametre, "parametre");
        ValidationUtil.exigerNonVide(parametre.getCle(), "cle");
        ValidationUtil.exigerLongueurMax(parametre.getCle().trim(), 100, "cle");
        ValidationUtil.exigerNonNull(parametre.getValeur(), "valeur");
        ValidationUtil.exigerLongueurMax(parametre.getDescription(), 255, "description");
    }

    public Parametre ajouter(Parametre parametre) {
        validerChamps(parametre);

        String cle = parametre.getCle().trim();
        if (parametreDAO.trouverParCle(cle).isPresent()) {
            throw new ValidationException("cle", "Un paramètre avec cette clé existe déjà.");
        }

        parametre.setCle(cle);
        parametre.setValeur(parametre.getValeur().trim());
        if (parametre.getDescription() != null) {
            parametre.setDescription(parametre.getDescription().trim());
        }

        return parametreDAO.ajouter(parametre);
    }

    public void modifier(Parametre parametre) {
        validerChamps(parametre);
        ValidationUtil.exigerIdValide(parametre.getId(), "id");

        Parametre actuel = trouverParId(parametre.getId());
        String nouvelleCle = parametre.getCle().trim();
        if (!nouvelleCle.equalsIgnoreCase(actuel.getCle())
                && parametreDAO.trouverParCle(nouvelleCle).isPresent()) {
            throw new ValidationException("cle", "Un paramètre avec cette clé existe déjà.");
        }

        parametre.setCle(nouvelleCle);
        parametre.setValeur(parametre.getValeur().trim());
        if (parametre.getDescription() != null) {
            parametre.setDescription(parametre.getDescription().trim());
        }

        parametreDAO.modifier(parametre);
    }

    public void modifierValeur(String cle, String valeur) {
        ValidationUtil.exigerNonVide(cle, "cle");
        ValidationUtil.exigerNonNull(valeur, "valeur");

        String clePropre = cle.trim();
        if (parametreDAO.trouverParCle(clePropre).isEmpty()) {
            throw new ValidationException("cle", "Paramètre introuvable : " + clePropre);
        }
        parametreDAO.modifierValeur(clePropre, valeur.trim());
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        parametreDAO.supprimer(id);
    }

    public Parametre trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Parametre> resultat = parametreDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Paramètre introuvable.");
        }
        return resultat.get();
    }

    public Parametre trouverParCle(String cle) {
        ValidationUtil.exigerNonVide(cle, "cle");
        Optional<Parametre> resultat = parametreDAO.trouverParCle(cle.trim());
        if (resultat.isEmpty()) {
            throw new ValidationException("Paramètre introuvable.");
        }
        return resultat.get();
    }

    public String getValeur(String cle, String valeurParDefaut) {
        ValidationUtil.exigerNonVide(cle, "cle");
        return parametreDAO.trouverParCle(cle.trim())
                .map(Parametre::getValeur)
                .orElse(valeurParDefaut);
    }

    public List<Parametre> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return parametreDAO.trouverPage(page, taille);
    }

    public List<Parametre> listerTous() {
        return parametreDAO.trouverTous();
    }
}
