package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.DemandeDAO;
import com.allocamion.dao.DevisDAO;
import com.allocamion.dao.ReservationDAO;
import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.util.ReferenceUtil;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class DemandeService {

    private final DemandeDAO demandeDAO;
    private final ClientDAO clientDAO;
    private final DevisDAO devisDAO;
    private final ReservationDAO reservationDAO;

    public DemandeService(DemandeDAO demandeDAO, ClientDAO clientDAO) {
        this(demandeDAO, clientDAO, null, null);
    }

    public DemandeService(DemandeDAO demandeDAO, ClientDAO clientDAO,
                          DevisDAO devisDAO, ReservationDAO reservationDAO) {
        this.demandeDAO = demandeDAO;
        this.clientDAO = clientDAO;
        this.devisDAO = devisDAO;
        this.reservationDAO = reservationDAO;
    }

    private void validerChamps(DemandeDemenagement demande) {
        ValidationUtil.exigerNonNull(demande, "demande");
        ValidationUtil.exigerIdValide(demande.getIdClient(), "idClient");

        // RG02 : chaque demande doit être associée à un client existant
        if (clientDAO.trouverParId(demande.getIdClient()).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG02);
        }

        // RG03 : adresse de départ et adresse d'arrivée obligatoires
        if (demande.getAdresseDepart() == null || demande.getAdresseDepart().trim().isEmpty()
                || demande.getAdresseArrivee() == null || demande.getAdresseArrivee().trim().isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG03);
        }

        ValidationUtil.exigerNonNull(demande.getDateSouhaitee(), "dateSouhaitee");
        ValidationUtil.exigerMontantNonNegatif(demande.getVolumeEstimatif(), "volumeEstimatif");
    }

    public DemandeDemenagement ajouter(DemandeDemenagement demande) {
        validerChamps(demande);

        if (demande.getDateSouhaitee().isBefore(LocalDate.now())) {
            throw new ValidationException("dateSouhaitee", "La date souhaitée ne peut pas être dans le passé.");
        }

        int annee = LocalDate.now().getYear();
        int suivant = demandeDAO.dernierNumeroReference(annee) + 1;

        demande.setReference(ReferenceUtil.generer(ReferenceUtil.DEMANDE, annee, suivant));
        demande.setAdresseDepart(demande.getAdresseDepart().trim());
        demande.setAdresseArrivee(demande.getAdresseArrivee().trim());
        if (demande.getTypeLogement() != null) {
            demande.setTypeLogement(demande.getTypeLogement().trim());
        }
        if (demande.getDescriptionBiens() != null) {
            demande.setDescriptionBiens(demande.getDescriptionBiens().trim());
        }
        if (demande.getServicesComplementaires() != null) {
            demande.setServicesComplementaires(demande.getServicesComplementaires().trim());
        }
        if (demande.getObservations() != null) {
            demande.setObservations(demande.getObservations().trim());
        }
        demande.setStatut(StatutDemande.NOUVELLE);
        demande.setDateCreation(LocalDateTime.now());

        return demandeDAO.ajouter(demande);
    }

    public void modifier(DemandeDemenagement demande) {
        validerChamps(demande);
        ValidationUtil.exigerIdValide(demande.getId(), "id");

        DemandeDemenagement actuelle = trouverParId(demande.getId());
        if (actuelle.getStatut() == StatutDemande.ANNULEE || actuelle.getStatut() == StatutDemande.REFUSEE) {
            throw new ValidationException("Impossible de modifier une demande refusée ou annulée.");
        }

        demande.setReference(actuelle.getReference());
        demande.setStatut(actuelle.getStatut());
        demande.setDateCreation(actuelle.getDateCreation());
        demande.setAdresseDepart(demande.getAdresseDepart().trim());
        demande.setAdresseArrivee(demande.getAdresseArrivee().trim());

        demandeDAO.modifier(demande);
    }

    public void changerStatut(int id, StatutDemande nouveauStatut) {
        ValidationUtil.exigerNonNull(nouveauStatut, "statut");
        DemandeDemenagement actuelle = trouverParId(id);

        if (actuelle.getStatut() == StatutDemande.ANNULEE || actuelle.getStatut() == StatutDemande.REFUSEE) {
            throw new ValidationException("Le statut d'une demande refusée ou annulée ne peut plus être modifié.");
        }
        if (nouveauStatut == StatutDemande.NOUVELLE && actuelle.getStatut() != StatutDemande.NOUVELLE) {
            throw new ValidationException("Une demande ne peut pas revenir au statut NOUVELLE.");
        }

        demandeDAO.modifierStatut(id, nouveauStatut);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);

        if (reservationDAO != null && reservationDAO.trouverParDemande(id).isPresent()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer une demande liée à une réservation.");
        }
        if (devisDAO != null && !devisDAO.trouverParDemande(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer une demande liée à un devis.");
        }

        demandeDAO.supprimer(id);
    }

    public DemandeDemenagement trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<DemandeDemenagement> resultat = demandeDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Demande de déménagement introuvable.");
        }
        return resultat.get();
    }

    public List<DemandeDemenagement> trouverParClient(int idClient) {
        ValidationUtil.exigerIdValide(idClient, "idClient");
        return demandeDAO.trouverParClient(idClient);
    }

    public List<DemandeDemenagement> trouverParStatut(StatutDemande statut) {
        ValidationUtil.exigerNonNull(statut, "statut");
        return demandeDAO.trouverParStatut(statut);
    }

    public int compterParStatut(StatutDemande statut) {
        ValidationUtil.exigerNonNull(statut, "statut");
        return demandeDAO.compterParStatut(statut);
    }

    public List<DemandeDemenagement> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return demandeDAO.trouverPage(page, taille);
    }

    public List<DemandeDemenagement> listerTous() {
        return demandeDAO.trouverTous();
    }
}
