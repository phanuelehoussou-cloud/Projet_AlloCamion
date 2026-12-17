package com.allocamion.service;

import com.allocamion.dao.DepenseDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.dao.UtilisateurDAO;
import com.allocamion.model.Depense;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class DepenseService {

    private final DepenseDAO depenseDAO;
    private final UtilisateurDAO utilisateurDAO;
    private final PrestationDAO prestationDAO;

    public DepenseService(DepenseDAO depenseDAO, UtilisateurDAO utilisateurDAO) {
        this(depenseDAO, utilisateurDAO, null);
    }

    public DepenseService(DepenseDAO depenseDAO, UtilisateurDAO utilisateurDAO,
                          PrestationDAO prestationDAO) {
        this.depenseDAO = depenseDAO;
        this.utilisateurDAO = utilisateurDAO;
        this.prestationDAO = prestationDAO;
    }

    private void validerChamps(Depense depense) {
        ValidationUtil.exigerNonNull(depense, "depense");
        ValidationUtil.exigerNonVide(depense.getLibelle(), "libelle");
        ValidationUtil.exigerMontantPositif(depense.getMontant(), "montant");
        ValidationUtil.exigerNonNull(depense.getDateDepense(), "dateDepense");
        ValidationUtil.exigerNonVide(depense.getCategorie(), "categorie");
        ValidationUtil.exigerIdValide(depense.getIdUtilisateur(), "idUtilisateur");

        if (utilisateurDAO.trouverParId(depense.getIdUtilisateur()).isEmpty()) {
            throw new ValidationException("idUtilisateur", "Utilisateur introuvable.");
        }

        if (depense.getIdPrestation() != null) {
            ValidationUtil.exigerIdValide(depense.getIdPrestation(), "idPrestation");
            if (prestationDAO != null
                    && prestationDAO.trouverParId(depense.getIdPrestation()).isEmpty()) {
                throw new ValidationException("idPrestation", "Prestation associée introuvable.");
            }
        }
    }

    public Depense ajouter(Depense depense) {
        if (depense != null && depense.getDateDepense() == null) {
            depense.setDateDepense(LocalDate.now());
        }
        validerChamps(depense);

        depense.setLibelle(depense.getLibelle().trim());
        depense.setCategorie(depense.getCategorie().trim());

        return depenseDAO.ajouter(depense);
    }

    public void modifier(Depense depense) {
        validerChamps(depense);
        ValidationUtil.exigerIdValide(depense.getId(), "id");

        trouverParId(depense.getId());

        depense.setLibelle(depense.getLibelle().trim());
        depense.setCategorie(depense.getCategorie().trim());

        depenseDAO.modifier(depense);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        depenseDAO.supprimer(id);
    }

    public Depense trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Depense> resultat = depenseDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Dépense introuvable.");
        }
        return resultat.get();
    }

    public List<Depense> trouverParPrestation(int idPrestation) {
        ValidationUtil.exigerIdValide(idPrestation, "idPrestation");
        return depenseDAO.trouverParPrestation(idPrestation);
    }

    public List<Depense> trouverEntre(LocalDate debut, LocalDate fin) {
        ValidationUtil.exigerNonNull(debut, "debut");
        ValidationUtil.exigerNonNull(fin, "fin");
        if (fin.isBefore(debut)) {
            throw new ValidationException("La date de fin doit être postérieure ou égale à la date de début.");
        }
        return depenseDAO.trouverEntre(debut, fin);
    }

    public double totalEntre(LocalDate debut, LocalDate fin) {
        ValidationUtil.exigerNonNull(debut, "debut");
        ValidationUtil.exigerNonNull(fin, "fin");
        if (fin.isBefore(debut)) {
            throw new ValidationException("La date de fin doit être postérieure ou égale à la date de début.");
        }
        return depenseDAO.totalEntre(debut, fin);
    }

    public List<Depense> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return depenseDAO.trouverPage(page, taille);
    }

    public List<Depense> listerTous() {
        return depenseDAO.trouverTous();
    }
}
