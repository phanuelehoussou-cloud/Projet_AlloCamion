package com.allocamion.service;

import com.allocamion.dao.TransporteurDAO;
import com.allocamion.dao.VehiculeDAO;
import com.allocamion.model.Transporteur;
import com.allocamion.model.Transporteur.StatutDisponibilite;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.util.List;
import java.util.Optional;

public class TransporteurService {

    private final TransporteurDAO transporteurDAO;
    private final VehiculeDAO vehiculeDAO;

    public TransporteurService(TransporteurDAO transporteurDAO) {
        this(transporteurDAO, null);
    }

    public TransporteurService(TransporteurDAO transporteurDAO, VehiculeDAO vehiculeDAO) {
        this.transporteurDAO = transporteurDAO;
        this.vehiculeDAO = vehiculeDAO;
    }

    private void validerChamps(Transporteur transporteur) {
        ValidationUtil.exigerNonNull(transporteur, "transporteur");
        ValidationUtil.exigerNonVide(transporteur.getNom(), "nom");
        ValidationUtil.exigerTelephone(transporteur.getTelephone());
        ValidationUtil.exigerNonVide(transporteur.getAdresse(), "adresse");
        ValidationUtil.exigerNonVide(transporteur.getNumeroPermis(), "numeroPermis");
        ValidationUtil.exigerNonNull(transporteur.getDisponibilite(), "disponibilite");
    }

    public Transporteur ajouter(Transporteur transporteur) {
        if (transporteur != null && transporteur.getDisponibilite() == null) {
            transporteur.setDisponibilite(StatutDisponibilite.DISPONIBLE);
        }
        validerChamps(transporteur);

        transporteur.setNom(transporteur.getNom().trim());
        if (transporteur.getPrenom() != null) {
            transporteur.setPrenom(transporteur.getPrenom().trim());
        }
        transporteur.setAdresse(transporteur.getAdresse().trim());
        transporteur.setNumeroPermis(transporteur.getNumeroPermis().trim());
        if (transporteur.getInformationsProfessionnelles() != null) {
            transporteur.setInformationsProfessionnelles(transporteur.getInformationsProfessionnelles().trim());
        }
        transporteur.setActif(true);

        return transporteurDAO.ajouter(transporteur);
    }

    public void modifier(Transporteur transporteur) {
        validerChamps(transporteur);
        ValidationUtil.exigerIdValide(transporteur.getId(), "id");

        trouverParId(transporteur.getId());

        transporteur.setNom(transporteur.getNom().trim());
        if (transporteur.getPrenom() != null) {
            transporteur.setPrenom(transporteur.getPrenom().trim());
        }
        transporteur.setAdresse(transporteur.getAdresse().trim());
        transporteur.setNumeroPermis(transporteur.getNumeroPermis().trim());
        if (transporteur.getInformationsProfessionnelles() != null) {
            transporteur.setInformationsProfessionnelles(transporteur.getInformationsProfessionnelles().trim());
        }
        if (!transporteur.isActif()) {
            transporteur.setDisponibilite(StatutDisponibilite.INDISPONIBLE);
        }

        transporteurDAO.modifier(transporteur);
    }

    public void activer(int id) {
        Transporteur transporteur = trouverParId(id);
        transporteur.setActif(true);
        transporteurDAO.modifier(transporteur);
    }

    public void desactiver(int id) {
        Transporteur transporteur = trouverParId(id);
        transporteur.setActif(false);
        transporteur.setDisponibilite(StatutDisponibilite.INDISPONIBLE);
        transporteurDAO.modifier(transporteur);
    }

    public void changerDisponibilite(int id, StatutDisponibilite disponibilite) {
        ValidationUtil.exigerNonNull(disponibilite, "disponibilite");
        Transporteur transporteur = trouverParId(id);
        if (!transporteur.isActif() && disponibilite == StatutDisponibilite.DISPONIBLE) {
            throw new ValidationException("Un transporteur désactivé ne peut pas être déclaré disponible.");
        }
        transporteur.setDisponibilite(disponibilite);
        transporteurDAO.modifier(transporteur);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);

        if (vehiculeDAO != null && !vehiculeDAO.trouverParTransporteur(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un transporteur possédant des véhicules enregistrés.");
        }
        transporteurDAO.supprimer(id);
    }

    public Transporteur trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Transporteur> resultat = transporteurDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Transporteur introuvable.");
        }
        return resultat.get();
    }

    public List<Transporteur> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return transporteurDAO.trouverPage(page, taille);
    }

    public List<Transporteur> listerTous() {
        return transporteurDAO.trouverTous();
    }

    public List<Transporteur> listerActifs() {
        return transporteurDAO.trouverActifs();
    }

    public List<Transporteur> rechercher(String motCle) {
        if (motCle == null || motCle.trim().isEmpty()) {
            return transporteurDAO.trouverTous();
        }
        return transporteurDAO.rechercher(motCle.trim());
    }
}
