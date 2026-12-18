package com.allocamion.service;

import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.TransporteurDAO;
import com.allocamion.dao.VehiculeDAO;
import com.allocamion.model.Vehicule;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class VehiculeService {

    private final VehiculeDAO vehiculeDAO;
    private final TransporteurDAO transporteurDAO;
    private final PrestationDAO prestationDAO;

    public VehiculeService(VehiculeDAO vehiculeDAO, TransporteurDAO transporteurDAO) {
        this(vehiculeDAO, transporteurDAO, null);
    }

    public VehiculeService(VehiculeDAO vehiculeDAO, TransporteurDAO transporteurDAO, PrestationDAO prestationDAO) {
        this.vehiculeDAO = vehiculeDAO;
        this.transporteurDAO = transporteurDAO;
        this.prestationDAO = prestationDAO;
    }

    private void validerChamps(Vehicule vehicule) {
        ValidationUtil.exigerNonNull(vehicule, "vehicule");
        ValidationUtil.exigerImmatriculation(vehicule.getImmatriculation());
        ValidationUtil.exigerNonVide(vehicule.getMarque(), "marque");
        ValidationUtil.exigerNonVide(vehicule.getModele(), "modele");
        ValidationUtil.exigerNonNull(vehicule.getTypeVehicule(), "typeVehicule");
        ValidationUtil.exigerMontantPositif(vehicule.getCapaciteChargement(), "capaciteChargement");
        ValidationUtil.exigerIdValide(vehicule.getIdTransporteur(), "idTransporteur");
        ValidationUtil.exigerNonNull(vehicule.getEtat(), "etat");
    }

    private void verifierTransporteurExiste(int idTransporteur) {
        if (transporteurDAO.trouverParId(idTransporteur).isEmpty()) {
            throw new ValidationException("idTransporteur", "Le transporteur associé est introuvable.");
        }
    }

    private String normaliserImmatriculation(String immatriculation) {
        return immatriculation.trim().toUpperCase();
    }

    public Vehicule ajouter(Vehicule vehicule) {
        validerChamps(vehicule);
        verifierTransporteurExiste(vehicule.getIdTransporteur());

        String immat = normaliserImmatriculation(vehicule.getImmatriculation());
        if (vehiculeDAO.immatriculationExiste(immat)) {
            throw new ValidationException("immatriculation", "Cette immatriculation existe déjà.");
        }

        vehicule.setImmatriculation(immat);
        vehicule.setMarque(vehicule.getMarque().trim());
        vehicule.setModele(vehicule.getModele().trim());
        if (vehicule.getEtat() == EtatVehicule.EN_PANNE) {
            vehicule.setDisponible(false);
        }

        return vehiculeDAO.ajouter(vehicule);
    }

    public void modifier(Vehicule vehicule) {
        validerChamps(vehicule);
        ValidationUtil.exigerIdValide(vehicule.getId(), "id");

        Vehicule actuel = trouverParId(vehicule.getId());
        verifierTransporteurExiste(vehicule.getIdTransporteur());

        String nouvelleImmat = normaliserImmatriculation(vehicule.getImmatriculation());
        if (!nouvelleImmat.equalsIgnoreCase(actuel.getImmatriculation())
                && vehiculeDAO.immatriculationExiste(nouvelleImmat)) {
            throw new ValidationException("immatriculation", "Cette immatriculation existe déjà.");
        }

        vehicule.setImmatriculation(nouvelleImmat);
        vehicule.setMarque(vehicule.getMarque().trim());
        vehicule.setModele(vehicule.getModele().trim());
        if (vehicule.getEtat() == EtatVehicule.EN_PANNE) {
            vehicule.setDisponible(false);
        }

        vehiculeDAO.modifier(vehicule);
    }

    public void declarerIndisponible(int id) {
        Vehicule vehicule = trouverParId(id);
        vehicule.setDisponible(false);
        vehiculeDAO.modifier(vehicule);
    }

    public void declarerDisponible(int id) {
        Vehicule vehicule = trouverParId(id);
        if (vehicule.getEtat() == EtatVehicule.EN_PANNE) {
            throw new ValidationException("Un véhicule en panne ne peut pas être déclaré disponible.");
        }
        vehicule.setDisponible(true);
        vehiculeDAO.modifier(vehicule);
    }

    public void changerEtat(int id, EtatVehicule nouvelEtat) {
        ValidationUtil.exigerNonNull(nouvelEtat, "etat");
        Vehicule vehicule = trouverParId(id);
        vehicule.setEtat(nouvelEtat);
        if (nouvelEtat == EtatVehicule.EN_PANNE) {
            vehicule.setDisponible(false);
        }
        vehiculeDAO.modifier(vehicule);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);

        if (prestationDAO != null && !prestationDAO.trouverParVehicule(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un véhicule déjà associé à des prestations.");
        }
        vehiculeDAO.supprimer(id);
    }

    public Vehicule trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Vehicule> resultat = vehiculeDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Véhicule introuvable.");
        }
        return resultat.get();
    }

    public List<Vehicule> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return vehiculeDAO.trouverPage(page, taille);
    }

    public List<Vehicule> listerTous() {
        return vehiculeDAO.trouverTous();
    }

    public List<Vehicule> rechercher(String motCle) {
        if (motCle == null || motCle.trim().isEmpty()) {
            return vehiculeDAO.trouverTous();
        }
        return vehiculeDAO.rechercher(motCle.trim());
    }

    public List<Vehicule> trouverParTransporteur(int idTransporteur) {
        ValidationUtil.exigerIdValide(idTransporteur, "idTransporteur");
        return vehiculeDAO.trouverParTransporteur(idTransporteur);
    }

    public List<Vehicule> trouverDisponibles(LocalDateTime debut, LocalDateTime fin) {
        ValidationUtil.exigerDateApres(debut, fin);
        return vehiculeDAO.trouverDisponibles(debut, fin);
    }

    public List<com.allocamion.model.Prestation> consulterHistorique(int idVehicule) {
        ValidationUtil.exigerIdValide(idVehicule, "idVehicule");
        trouverParId(idVehicule);
        if (prestationDAO == null) {
            throw new IllegalStateException("PrestationDAO n'est pas configuré dans VehiculeService.");
        }
        return prestationDAO.trouverParVehicule(idVehicule);
    }
}
