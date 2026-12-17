package com.allocamion.service;

import com.allocamion.dao.AffectationDAO;
import com.allocamion.dao.DemandeDAO;
import com.allocamion.dao.PaiementDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.ReservationDAO;
import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.model.Reservation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.util.ReferenceUtil;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class ReservationService {

    private final ReservationDAO reservationDAO;
    private final DemandeDAO demandeDAO;
    private final AffectationDAO affectationDAO;
    private final PrestationDAO prestationDAO;
    private final PaiementDAO paiementDAO;

    public ReservationService(ReservationDAO reservationDAO, DemandeDAO demandeDAO) {
        this(reservationDAO, demandeDAO, null, null, null);
    }

    public ReservationService(ReservationDAO reservationDAO, DemandeDAO demandeDAO,
                              AffectationDAO affectationDAO, PrestationDAO prestationDAO,
                              PaiementDAO paiementDAO) {
        this.reservationDAO = reservationDAO;
        this.demandeDAO = demandeDAO;
        this.affectationDAO = affectationDAO;
        this.prestationDAO = prestationDAO;
        this.paiementDAO = paiementDAO;
    }

    private DemandeDemenagement validerChamps(Reservation reservation) {
        ValidationUtil.exigerNonNull(reservation, "reservation");
        ValidationUtil.exigerIdValide(reservation.getIdDemande(), "idDemande");
        ValidationUtil.exigerDateApres(reservation.getDateHeureDebut(), reservation.getDateHeureFin());

        Optional<DemandeDemenagement> demandeOpt = demandeDAO.trouverParId(reservation.getIdDemande());
        if (demandeOpt.isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG04);
        }
        return demandeOpt.get();
    }

    public Reservation ajouter(Reservation reservation) {
        DemandeDemenagement demande = validerChamps(reservation);

        // RG04 : une réservation ne peut être confirmée sans demande acceptée
        if (demande.getStatut() == StatutDemande.REFUSEE || demande.getStatut() == StatutDemande.ANNULEE) {
            throw new RegleGestionException(CodeRegle.RG04,
                    "Impossible de créer une réservation pour une demande refusée ou annulée.");
        }
        if (reservation.getStatut() == StatutReservation.CONFIRMEE
                && demande.getStatut() != StatutDemande.ACCEPTEE) {
            throw new RegleGestionException(CodeRegle.RG04,
                    "La demande correspondante doit être acceptée pour confirmer la réservation.");
        }

        Optional<Reservation> existante = reservationDAO.trouverParDemande(reservation.getIdDemande());
        if (existante.isPresent() && existante.get().getStatut() != StatutReservation.ANNULEE) {
            throw new ValidationException("idDemande", "Une réservation active existe déjà pour cette demande.");
        }

        int annee = LocalDateTime.now().getYear();
        int suivant = reservationDAO.dernierNumeroReference(annee) + 1;

        reservation.setReference(ReferenceUtil.generer(ReferenceUtil.RESERVATION, annee, suivant));
        if (reservation.getStatut() == null) {
            reservation.setStatut(demande.getStatut() == StatutDemande.ACCEPTEE
                    ? StatutReservation.CONFIRMEE
                    : StatutReservation.EN_ATTENTE);
        }
        reservation.setDateCreation(LocalDateTime.now());

        return reservationDAO.ajouter(reservation);
    }

    public void modifierPlanification(int id, LocalDateTime debut, LocalDateTime fin) {
        ValidationUtil.exigerDateApres(debut, fin);
        Reservation reservation = trouverParId(id);

        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new ValidationException("Impossible de modifier une réservation annulée.");
        }

        reservation.setDateHeureDebut(debut);
        reservation.setDateHeureFin(fin);
        reservationDAO.modifier(reservation);
    }

    public void confirmer(int id) {
        Reservation reservation = trouverParId(id);
        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new ValidationException("Impossible de confirmer une réservation annulée.");
        }

        Optional<DemandeDemenagement> demandeOpt = demandeDAO.trouverParId(reservation.getIdDemande());
        if (demandeOpt.isEmpty() || demandeOpt.get().getStatut() != StatutDemande.ACCEPTEE) {
            throw new RegleGestionException(CodeRegle.RG04);
        }

        reservationDAO.modifierStatut(id, StatutReservation.CONFIRMEE);
    }

    public void annuler(int id) {
        Reservation reservation = trouverParId(id);
        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            return;
        }
        if (affectationDAO != null) {
            affectationDAO.supprimerParReservation(id);
        }
        reservationDAO.modifierStatut(id, StatutReservation.ANNULEE);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);

        if (prestationDAO != null && prestationDAO.trouverParReservation(id).isPresent()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer une réservation liée à une prestation.");
        }
        if (paiementDAO != null && !paiementDAO.trouverParReservation(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer une réservation associée à des paiements.");
        }
        if (affectationDAO != null) {
            affectationDAO.supprimerParReservation(id);
        }
        reservationDAO.supprimer(id);
    }

    public Reservation trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Reservation> resultat = reservationDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Réservation introuvable.");
        }
        return resultat.get();
    }

    public Optional<Reservation> trouverParDemande(int idDemande) {
        ValidationUtil.exigerIdValide(idDemande, "idDemande");
        return reservationDAO.trouverParDemande(idDemande);
    }

    public List<Reservation> trouverCalendrier(LocalDateTime debut, LocalDateTime fin) {
        ValidationUtil.exigerDateApres(debut, fin);
        return reservationDAO.trouverEntre(debut, fin);
    }

    public int compterParStatut(StatutReservation statut) {
        ValidationUtil.exigerNonNull(statut, "statut");
        return reservationDAO.compterParStatut(statut);
    }

    public List<Reservation> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return reservationDAO.trouverPage(page, taille);
    }

    public List<Reservation> listerTous() {
        return reservationDAO.trouverTous();
    }
}
