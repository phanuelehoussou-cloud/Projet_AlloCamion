package com.allocamion.dao.jdbc;

import com.allocamion.dao.DepenseDAO;
import com.allocamion.model.Depense;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class DepenseDAOJdbc extends BaseDAOJdbc<Depense> implements DepenseDAO {

    private Depense mapRow(ResultSet rs) throws SQLException {
        return new Depense(
                rs.getInt("id"),
                rs.getString("libelle"),
                rs.getDouble("montant"),
                lireLocalDate(rs, "date_depense"),
                rs.getString("categorie"),
                lireEntierNullable(rs, "id_prestation"),
                rs.getInt("id_utilisateur")
        );
    }

    @Override
    public Depense ajouter(Depense d) {
        String sql = "INSERT INTO depense (libelle, montant, date_depense, categorie, id_prestation, id_utilisateur) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                d.getLibelle(), d.getMontant(), paramDate(d.getDateDepense()),
                d.getCategorie(), paramInt(d.getIdPrestation()), d.getIdUtilisateur());
        d.setId(id);
        return d;
    }

    @Override
    public void modifier(Depense d) {
        String sql = "UPDATE depense SET libelle = ?, montant = ?, date_depense = ?, categorie = ?, "
                + "id_prestation = ?, id_utilisateur = ? WHERE id = ?";
        executerMiseAJour(sql,
                d.getLibelle(), d.getMontant(), paramDate(d.getDateDepense()),
                d.getCategorie(), paramInt(d.getIdPrestation()), d.getIdUtilisateur(), d.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM depense WHERE id = ?", id);
    }

    @Override
    public Optional<Depense> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM depense WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Depense> trouverTous() {
        return executerRequeteListe("SELECT * FROM depense ORDER BY date_depense DESC, id DESC",
                this::mapRow);
    }

    @Override
    public List<Depense> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM depense ORDER BY date_depense DESC, id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM depense");
    }

    @Override
    public List<Depense> trouverParPrestation(int idPrestation) {
        return executerRequeteListe("SELECT * FROM depense WHERE id_prestation = ? ORDER BY date_depense DESC",
                this::mapRow, idPrestation);
    }

    @Override
    public List<Depense> trouverEntre(LocalDate debut, LocalDate fin) {
        return executerRequeteListe(
                "SELECT * FROM depense WHERE date_depense BETWEEN ? AND ? ORDER BY date_depense DESC",
                this::mapRow, debut, fin);
    }

    @Override
    public double totalEntre(LocalDate debut, LocalDate fin) {
        return executerSomme(
                "SELECT COALESCE(SUM(montant), 0) FROM depense WHERE date_depense BETWEEN ? AND ?",
                debut, fin);
    }
}
