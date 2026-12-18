package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.DevisDAO;
import com.allocamion.dao.PaiementDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.ReservationDAO;
import com.allocamion.model.Devis;
import com.allocamion.model.Devis.StatutDevis;
import com.allocamion.model.Paiement;
import com.allocamion.model.Paiement.StatutPaiement;
import com.allocamion.model.Prestation;
import com.allocamion.model.Reservation;
import com.allocamion.util.ReferenceUtil;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class PaiementService {

    private final PaiementDAO paiementDAO;
    private final ClientDAO clientDAO;
    private final ReservationDAO reservationDAO;
    private final PrestationDAO prestationDAO;
    private final DevisDAO devisDAO;

    public PaiementService(PaiementDAO paiementDAO, ClientDAO clientDAO,
                           ReservationDAO reservationDAO, PrestationDAO prestationDAO) {
        this(paiementDAO, clientDAO, reservationDAO, prestationDAO, null);
    }

    public PaiementService(PaiementDAO paiementDAO, ClientDAO clientDAO,
                           ReservationDAO reservationDAO, PrestationDAO prestationDAO,
                           DevisDAO devisDAO) {
        this.paiementDAO = paiementDAO;
        this.clientDAO = clientDAO;
        this.reservationDAO = reservationDAO;
        this.prestationDAO = prestationDAO;
        this.devisDAO = devisDAO;
    }

    private Reservation validerChamps(Paiement paiement) {
        ValidationUtil.exigerNonNull(paiement, "paiement");
        ValidationUtil.exigerIdValide(paiement.getIdClient(), "idClient");
        ValidationUtil.exigerMontantPositif(paiement.getMontantPaye(), "montantPaye");
        ValidationUtil.exigerNonNull(paiement.getModePaiement(), "modePaiement");

        if (clientDAO.trouverParId(paiement.getIdClient()).isEmpty()) {
            throw new ValidationException("idClient", "Client introuvable.");
        }

        // RG10 : chaque paiement doit être associé à une réservation ou une prestation
        if (paiement.getIdReservation() <= 0 && paiement.getIdPrestation() == null) {
            throw new RegleGestionException(CodeRegle.RG10);
        }

        Optional<Reservation> reservationOpt = reservationDAO.trouverParId(paiement.getIdReservation());
        if (reservationOpt.isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG10,
                    "La réservation associée au paiement est introuvable.");
        }

        if (paiement.getIdPrestation() != null) {
            ValidationUtil.exigerIdValide(paiement.getIdPrestation(), "idPrestation");
            Optional<Prestation> prestationOpt = prestationDAO.trouverParId(paiement.getIdPrestation());
            if (prestationOpt.isEmpty()) {
                throw new RegleGestionException(CodeRegle.RG10,
                        "La prestation associée au paiement est introuvable.");
            }
        }

        return reservationOpt.get();
    }

    private Optional<Double> trouverMontantFacture(Reservation reservation) {
        if (devisDAO == null) {
            return Optional.empty();
        }
        List<Devis> listeDevis = devisDAO.trouverParDemande(reservation.getIdDemande());
        for (Devis d : listeDevis) {
            if (d.getStatut() == StatutDevis.ACCEPTE) {
                return Optional.of(d.getMontantTotal());
            }
        }
        for (Devis d : listeDevis) {
            if (d.getStatut() == StatutDevis.EMIS) {
                return Optional.of(d.getMontantTotal());
            }
        }
        return Optional.empty();
    }

    public Paiement enregistrer(Paiement paiement) {
        Reservation reservation = validerChamps(paiement);

        if (paiement.getDatePaiement() == null) {
            paiement.setDatePaiement(LocalDate.now());
        }

        double totalDejaPaye = paiementDAO.totalPayeParReservation(paiement.getIdReservation());
        double nouveauTotal = totalDejaPaye + paiement.getMontantPaye();

        Optional<Double> montantFactureOpt = trouverMontantFacture(reservation);
        if (paiement.getStatut() == StatutPaiement.NON_PAYE) {
            if (montantFactureOpt.isPresent() && nouveauTotal > montantFactureOpt.get()) {
                throw new ValidationException("montantPaye",
                        "Le montant déclaré dépasse le solde restant du devis.");
            }
        } else if (montantFactureOpt.isPresent()) {
            double montantFacture = montantFactureOpt.get();
            if (nouveauTotal > montantFacture) {
                throw new ValidationException("montantPaye",
                        "Le cumul des paiements dépasse le montant total du devis.");
            }
            if (nouveauTotal >= montantFacture) {
                paiement.setStatut(StatutPaiement.PAYE);
            } else {
                paiement.setStatut(StatutPaiement.PARTIELLEMENT_PAYE);
            }
        } else if (paiement.getStatut() == null) {
            paiement.setStatut(StatutPaiement.PARTIELLEMENT_PAYE);
        }

        int annee = paiement.getDatePaiement().getYear();
        int suivant = paiementDAO.dernierNumeroReference(annee) + 1;
        paiement.setReference(ReferenceUtil.generer(ReferenceUtil.PAIEMENT, annee, suivant));

        return paiementDAO.ajouter(paiement);
    }

    public void modifier(Paiement paiement) {
        ValidationUtil.exigerNonNull(paiement, "paiement");
        ValidationUtil.exigerIdValide(paiement.getId(), "id");

        Paiement actuel = trouverParId(paiement.getId());
        // RG14 : protection des informations financières contre les modifications non autorisées
        if (actuel.getStatut() == StatutPaiement.PAYE) {
            throw new RegleGestionException(CodeRegle.RG14,
                    "Un paiement soldé ne peut pas être modifié.");
        }

        validerChamps(paiement);
        paiement.setReference(actuel.getReference());
        if (paiement.getDatePaiement() == null) {
            paiement.setDatePaiement(actuel.getDatePaiement());
        }
        if (paiement.getStatut() == null) {
            paiement.setStatut(actuel.getStatut());
        }

        paiementDAO.modifier(paiement);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        // RG13 & RG14 : contrôle de suppression des données financières sensibles
        throw new RegleGestionException(CodeRegle.RG14,
                "La suppression directe d'un paiement enregistré n'est pas autorisée.");
    }

    public double totalPayeParReservation(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        return paiementDAO.totalPayeParReservation(idReservation);
    }

    public double calculerSoldeRestant(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        Optional<Reservation> reservationOpt = reservationDAO.trouverParId(idReservation);
        if (reservationOpt.isEmpty()) {
            throw new ValidationException("idReservation", "Réservation introuvable.");
        }

        Optional<Double> montantFactureOpt = trouverMontantFacture(reservationOpt.get());
        if (montantFactureOpt.isEmpty()) {
            return 0.0;
        }
        double totalPaye = paiementDAO.totalPayeParReservation(idReservation);
        return Math.max(0.0, montantFactureOpt.get() - totalPaye);
    }

    public Paiement trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Paiement> resultat = paiementDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Paiement introuvable.");
        }
        return resultat.get();
    }

    public List<Paiement> trouverParReservation(int idReservation) {
        ValidationUtil.exigerIdValide(idReservation, "idReservation");
        return paiementDAO.trouverParReservation(idReservation);
    }

    public List<Paiement> trouverParClient(int idClient) {
        ValidationUtil.exigerIdValide(idClient, "idClient");
        return paiementDAO.trouverParClient(idClient);
    }

    public List<Paiement> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return paiementDAO.trouverPage(page, taille);
    }

    public List<Paiement> listerTous() {
        return paiementDAO.trouverTous();
    }
}
