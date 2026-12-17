package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.DemandeDAO;
import com.allocamion.dao.DepenseDAO;
import com.allocamion.dao.DevisDAO;
import com.allocamion.dao.HistoriqueActionDAO;
import com.allocamion.dao.PaiementDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.ReservationDAO;
import com.allocamion.dao.TransporteurDAO;
import com.allocamion.dao.VehiculeDAO;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.model.Devis;
import com.allocamion.model.Devis.StatutDevis;
import com.allocamion.model.HistoriqueAction;
import com.allocamion.model.Paiement;
import com.allocamion.model.Prestation;
import com.allocamion.model.Prestation.EtatPrestation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.model.Transporteur;
import com.allocamion.model.Vehicule;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StatistiqueService {

    private final ClientDAO clientDAO;
    private final DemandeDAO demandeDAO;
    private final ReservationDAO reservationDAO;
    private final PrestationDAO prestationDAO;
    private final VehiculeDAO vehiculeDAO;
    private final TransporteurDAO transporteurDAO;
    private final DevisDAO devisDAO;
    private final PaiementDAO paiementDAO;
    private final DepenseDAO depenseDAO;
    private final HistoriqueActionDAO historiqueActionDAO;

    public StatistiqueService(ClientDAO clientDAO, DemandeDAO demandeDAO,
                              ReservationDAO reservationDAO, PrestationDAO prestationDAO,
                              VehiculeDAO vehiculeDAO, TransporteurDAO transporteurDAO,
                              DevisDAO devisDAO, PaiementDAO paiementDAO,
                              DepenseDAO depenseDAO, HistoriqueActionDAO historiqueActionDAO) {
        this.clientDAO = clientDAO;
        this.demandeDAO = demandeDAO;
        this.reservationDAO = reservationDAO;
        this.prestationDAO = prestationDAO;
        this.vehiculeDAO = vehiculeDAO;
        this.transporteurDAO = transporteurDAO;
        this.devisDAO = devisDAO;
        this.paiementDAO = paiementDAO;
        this.depenseDAO = depenseDAO;
        this.historiqueActionDAO = historiqueActionDAO;
    }

    public int nombreTotalClients() {
        return clientDAO.compter();
    }

    public int nombreDemandesEnregistrees() {
        return demandeDAO.compter();
    }

    public int nombreDemandesEnAttente() {
        return demandeDAO.compterParStatut(StatutDemande.NOUVELLE)
                + demandeDAO.compterParStatut(StatutDemande.EN_ETUDE);
    }

    public int nombreReservationsConfirmees() {
        return reservationDAO.compterParStatut(StatutReservation.CONFIRMEE);
    }

    public int nombreDemenagementsEnCours() {
        return prestationDAO.compterParEtat(EtatPrestation.EN_COURS);
    }

    public int nombrePrestationsTerminees() {
        return prestationDAO.compterParEtat(EtatPrestation.TERMINEE);
    }

    public int nombreVehiculesDisponibles() {
        int compteur = 0;
        for (Vehicule v : vehiculeDAO.trouverTous()) {
            if (v.isDisponible() && v.getEtat() != EtatVehicule.EN_PANNE) {
                compteur++;
            }
        }
        return compteur;
    }

    public double chiffreAffairesFacture() {
        double total = 0.0;
        for (Devis devis : devisDAO.trouverTous()) {
            if (devis.getStatut() == StatutDevis.ACCEPTE) {
                total += devis.getMontantTotal();
            }
        }
        return total;
    }

    public double totalPaiementsRecus() {
        double total = 0.0;
        for (Paiement paiement : paiementDAO.trouverTous()) {
            total += paiement.getMontantPaye();
        }
        return total;
    }

    public double totalPaiementsRestants() {
        double restant = chiffreAffairesFacture() - totalPaiementsRecus();
        return Math.max(0.0, restant);
    }

    public double totalDepenses(LocalDate debut, LocalDate fin) {
        ValidationUtil.exigerNonNull(debut, "debut");
        ValidationUtil.exigerNonNull(fin, "fin");
        if (fin.isBefore(debut)) {
            throw new ValidationException("La date de fin doit être postérieure ou égale à la date de début.");
        }
        return depenseDAO.totalEntre(debut, fin);
    }

    public List<Prestation> prestationsParPeriode(LocalDate debut, LocalDate fin) {
        ValidationUtil.exigerNonNull(debut, "debut");
        ValidationUtil.exigerNonNull(fin, "fin");
        if (fin.isBefore(debut)) {
            throw new ValidationException("La date de fin doit être postérieure ou égale à la date de début.");
        }

        List<Prestation> resultat = new ArrayList<>();
        for (Prestation prestation : prestationDAO.trouverTous()) {
            if (prestation.getDateDebut() != null) {
                LocalDate date = prestation.getDateDebut().toLocalDate();
                if (!date.isBefore(debut) && !date.isAfter(fin)) {
                    resultat.add(prestation);
                }
            }
        }
        return resultat;
    }

    public Map<Vehicule, Integer> vehiculesLesPlusUtilises(int limite) {
        if (limite <= 0) {
            throw new ValidationException("La limite doit être strictement positive.");
        }

        Map<Integer, Integer> compteurs = new HashMap<>();
        for (Prestation prestation : prestationDAO.trouverTous()) {
            compteurs.merge(prestation.getIdVehicule(), 1, Integer::sum);
        }

        List<Map.Entry<Integer, Integer>> tries = new ArrayList<>(compteurs.entrySet());
        tries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        Map<Vehicule, Integer> resultat = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> entry : tries) {
            if (resultat.size() >= limite) {
                break;
            }
            vehiculeDAO.trouverParId(entry.getKey())
                    .ifPresent(v -> resultat.put(v, entry.getValue()));
        }
        return resultat;
    }

    public Map<Transporteur, Integer> activiteTransporteurs() {
        Map<Integer, Integer> vehiculeVersTransporteur = new HashMap<>();
        for (Vehicule v : vehiculeDAO.trouverTous()) {
            vehiculeVersTransporteur.put(v.getId(), v.getIdTransporteur());
        }

        Map<Integer, Integer> compteurs = new HashMap<>();
        for (Prestation prestation : prestationDAO.trouverTous()) {
            Integer idTransporteur = vehiculeVersTransporteur.get(prestation.getIdVehicule());
            if (idTransporteur != null) {
                compteurs.merge(idTransporteur, 1, Integer::sum);
            }
        }

        List<Map.Entry<Integer, Integer>> tries = new ArrayList<>(compteurs.entrySet());
        tries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        Map<Transporteur, Integer> resultat = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> entry : tries) {
            transporteurDAO.trouverParId(entry.getKey())
                    .ifPresent(t -> resultat.put(t, entry.getValue()));
        }
        return resultat;
    }

    public List<HistoriqueAction> dernieresOperations(int limite) {
        if (limite <= 0) {
            throw new ValidationException("La limite doit être strictement positive.");
        }
        return historiqueActionDAO.trouverRecents(limite);
    }
}
