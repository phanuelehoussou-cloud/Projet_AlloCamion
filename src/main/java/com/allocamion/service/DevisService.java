package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.DemandeDAO;
import com.allocamion.dao.DetailDevisDAO;
import com.allocamion.dao.DevisDAO;
import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.model.DetailDevis;
import com.allocamion.model.Devis;
import com.allocamion.model.Devis.StatutDevis;
import com.allocamion.util.ReferenceUtil;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class DevisService {

    private final DevisDAO devisDAO;
    private final DetailDevisDAO detailDevisDAO;
    private final ClientDAO clientDAO;
    private final DemandeDAO demandeDAO;

    public DevisService(DevisDAO devisDAO, DetailDevisDAO detailDevisDAO,
                        ClientDAO clientDAO, DemandeDAO demandeDAO) {
        this.devisDAO = devisDAO;
        this.detailDevisDAO = detailDevisDAO;
        this.clientDAO = clientDAO;
        this.demandeDAO = demandeDAO;
    }

    private void validerChamps(Devis devis) {
        ValidationUtil.exigerNonNull(devis, "devis");
        ValidationUtil.exigerIdValide(devis.getIdClient(), "idClient");
        ValidationUtil.exigerIdValide(devis.getIdDemande(), "idDemande");

        if (clientDAO.trouverParId(devis.getIdClient()).isEmpty()) {
            throw new ValidationException("idClient", "Client introuvable.");
        }

        Optional<DemandeDemenagement> demandeOpt = demandeDAO.trouverParId(devis.getIdDemande());
        if (demandeOpt.isEmpty()) {
            throw new ValidationException("idDemande", "Demande introuvable.");
        }
        if (demandeOpt.get().getIdClient() != devis.getIdClient()) {
            throw new ValidationException("Le client du devis doit correspondre au client de la demande.");
        }

        ValidationUtil.exigerMontantNonNegatif(devis.getCoutTransport(), "coutTransport");
        ValidationUtil.exigerMontantNonNegatif(devis.getCoutManutention(), "coutManutention");
        ValidationUtil.exigerMontantNonNegatif(devis.getCoutEmballage(), "coutEmballage");
        ValidationUtil.exigerMontantNonNegatif(devis.getCoutInstallation(), "coutInstallation");
        ValidationUtil.exigerMontantNonNegatif(devis.getAutresFrais(), "autresFrais");

        ValidationUtil.exigerNonNull(devis.getDateEmission(), "dateEmission");
        ValidationUtil.exigerNonNull(devis.getDateValidite(), "dateValidite");
        if (devis.getDateValidite().isBefore(devis.getDateEmission())) {
            throw new ValidationException("dateValidite",
                    "La date de validité doit être postérieure ou égale à la date d'émission.");
        }
    }

    public Devis ajouter(Devis devis) {
        if (devis != null && devis.getDateEmission() == null) {
            devis.setDateEmission(LocalDate.now());
        }
        validerChamps(devis);

        int annee = devis.getDateEmission().getYear();
        int suivant = devisDAO.dernierNumeroReference(annee) + 1;
        String reference = ReferenceUtil.generer(ReferenceUtil.DEVIS, annee, suivant);

        // RG08 : unicité de la référence
        if (devisDAO.referenceExiste(reference)) {
            throw new RegleGestionException(CodeRegle.RG08);
        }

        devis.setReference(reference);
        // RG09 : calcul automatique du montant total
        devis.setMontantTotal(devis.calculerMontantTotal());
        if (devis.getStatut() == null) {
            devis.setStatut(StatutDevis.BROUILLON);
        }

        Devis enregistre = devisDAO.ajouter(devis);
        if (enregistre.getStatut() == StatutDevis.EMIS) {
            demandeDAO.modifierStatut(enregistre.getIdDemande(), StatutDemande.DEVIS_ETABLI);
        }
        return enregistre;
    }

    public void modifier(Devis devis) {
        validerChamps(devis);
        ValidationUtil.exigerIdValide(devis.getId(), "id");

        Devis actuel = trouverParId(devis.getId());
        // RG14 : protection des données financières validées
        if (actuel.getStatut() == StatutDevis.ACCEPTE) {
            throw new RegleGestionException(CodeRegle.RG14,
                    "Un devis accepté ne peut plus être modifié.");
        }

        devis.setReference(actuel.getReference());
        // RG09 : recalcul automatique du montant total
        devis.setMontantTotal(devis.calculerMontantTotal());
        if (devis.getStatut() == null) {
            devis.setStatut(actuel.getStatut());
        }

        devisDAO.modifier(devis);
    }

    public void emettre(int id) {
        Devis devis = trouverParId(id);
        if (devis.getStatut() != StatutDevis.BROUILLON) {
            throw new ValidationException("Seul un devis en brouillon peut être émis.");
        }
        devis.setMontantTotal(devis.calculerMontantTotal());
        devis.setStatut(StatutDevis.EMIS);
        devisDAO.modifier(devis);
        demandeDAO.modifierStatut(devis.getIdDemande(), StatutDemande.DEVIS_ETABLI);
    }

    public void accepter(int id) {
        Devis devis = trouverParId(id);
        if (devis.getStatut() == StatutDevis.REFUSE || devis.getStatut() == StatutDevis.EXPIRE) {
            throw new ValidationException("Impossible d'accepter un devis refusé ou expiré.");
        }
        if (devis.getDateValidite().isBefore(LocalDate.now())) {
            devis.setStatut(StatutDevis.EXPIRE);
            devisDAO.modifier(devis);
            throw new ValidationException("Ce devis est expiré.");
        }
        devis.setStatut(StatutDevis.ACCEPTE);
        devisDAO.modifier(devis);
        demandeDAO.modifierStatut(devis.getIdDemande(), StatutDemande.ACCEPTEE);
    }

    public void refuser(int id) {
        Devis devis = trouverParId(id);
        if (devis.getStatut() == StatutDevis.ACCEPTE) {
            throw new RegleGestionException(CodeRegle.RG14,
                    "Impossible de refuser un devis déjà accepté.");
        }
        devis.setStatut(StatutDevis.REFUSE);
        devisDAO.modifier(devis);
        demandeDAO.modifierStatut(devis.getIdDemande(), StatutDemande.REFUSEE);
    }

    public DetailDevis ajouterDetail(DetailDevis detail) {
        ValidationUtil.exigerNonNull(detail, "detailDevis");
        ValidationUtil.exigerIdValide(detail.getIdDevis(), "idDevis");
        ValidationUtil.exigerNonVide(detail.getDesignation(), "designation");
        if (detail.getQuantite() <= 0) {
            throw new ValidationException("quantite", "La quantité doit être strictement positive.");
        }
        ValidationUtil.exigerMontantNonNegatif(detail.getPrixUnitaire(), "prixUnitaire");

        Devis devis = trouverParId(detail.getIdDevis());
        if (devis.getStatut() == StatutDevis.ACCEPTE) {
            throw new RegleGestionException(CodeRegle.RG14,
                    "Impossible d'ajouter une ligne à un devis accepté.");
        }

        detail.setDesignation(detail.getDesignation().trim());
        detail.setMontant(detail.calculerMontant());
        return detailDevisDAO.ajouter(detail);
    }

    public void supprimerDetail(int idDetail) {
        ValidationUtil.exigerIdValide(idDetail, "idDetail");
        Optional<DetailDevis> detailOpt = detailDevisDAO.trouverParId(idDetail);
        if (detailOpt.isEmpty()) {
            throw new ValidationException("Ligne de devis introuvable.");
        }
        Devis devis = trouverParId(detailOpt.get().getIdDevis());
        if (devis.getStatut() == StatutDevis.ACCEPTE) {
            throw new RegleGestionException(CodeRegle.RG14,
                    "Impossible de modifier les lignes d'un devis accepté.");
        }
        detailDevisDAO.supprimer(idDetail);
    }

    public List<DetailDevis> trouverDetails(int idDevis) {
        ValidationUtil.exigerIdValide(idDevis, "idDevis");
        trouverParId(idDevis);
        return detailDevisDAO.trouverParDevis(idDevis);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Devis devis = trouverParId(id);

        if (devis.getStatut() == StatutDevis.ACCEPTE) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un devis accepté.");
        }
        detailDevisDAO.supprimerParDevis(id);
        devisDAO.supprimer(id);
    }

    public Devis trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Devis> resultat = devisDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Devis introuvable.");
        }
        return resultat.get();
    }

    public List<Devis> trouverParDemande(int idDemande) {
        ValidationUtil.exigerIdValide(idDemande, "idDemande");
        return devisDAO.trouverParDemande(idDemande);
    }

    public List<Devis> trouverParClient(int idClient) {
        ValidationUtil.exigerIdValide(idClient, "idClient");
        return devisDAO.trouverParClient(idClient);
    }

    public List<Devis> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return devisDAO.trouverPage(page, taille);
    }

    public List<Devis> listerTous() {
        return devisDAO.trouverTous();
    }
}
