package com.allocamion.dao.jdbc;

import com.allocamion.dao.DetailDevisDAO;
import com.allocamion.model.DetailDevis;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class DetailDevisDAOJdbc extends BaseDAOJdbc<DetailDevis> implements DetailDevisDAO {

    private DetailDevis mapRow(ResultSet rs) throws SQLException {
        return new DetailDevis(
                rs.getInt("id"),
                rs.getInt("id_devis"),
                rs.getString("designation"),
                rs.getInt("quantite"),
                rs.getDouble("prix_unitaire"),
                rs.getDouble("montant")
        );
    }

    @Override
    public DetailDevis ajouter(DetailDevis dd) {
        String sql = "INSERT INTO detail_devis (id_devis, designation, quantite, prix_unitaire, montant) "
                + "VALUES (?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                dd.getIdDevis(), dd.getDesignation(), dd.getQuantite(),
                dd.getPrixUnitaire(), dd.getMontant());
        dd.setId(id);
        return dd;
    }

    @Override
    public void modifier(DetailDevis dd) {
        String sql = "UPDATE detail_devis SET id_devis = ?, designation = ?, quantite = ?, "
                + "prix_unitaire = ?, montant = ? WHERE id = ?";
        executerMiseAJour(sql,
                dd.getIdDevis(), dd.getDesignation(), dd.getQuantite(),
                dd.getPrixUnitaire(), dd.getMontant(), dd.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM detail_devis WHERE id = ?", id);
    }

    @Override
    public Optional<DetailDevis> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM detail_devis WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<DetailDevis> trouverTous() {
        return executerRequeteListe("SELECT * FROM detail_devis ORDER BY id", this::mapRow);
    }

    @Override
    public List<DetailDevis> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM detail_devis ORDER BY id LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM detail_devis");
    }

    @Override
    public List<DetailDevis> trouverParDevis(int idDevis) {
        return executerRequeteListe("SELECT * FROM detail_devis WHERE id_devis = ? ORDER BY id",
                this::mapRow, idDevis);
    }

    @Override
    public void supprimerParDevis(int idDevis) {
        executerMiseAJour("DELETE FROM detail_devis WHERE id_devis = ?", idDevis);
    }
}
