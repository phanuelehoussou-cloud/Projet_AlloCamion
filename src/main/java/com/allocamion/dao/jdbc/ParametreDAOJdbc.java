package com.allocamion.dao.jdbc;

import com.allocamion.dao.ParametreDAO;
import com.allocamion.model.Parametre;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ParametreDAOJdbc extends BaseDAOJdbc<Parametre> implements ParametreDAO {

    private Parametre mapRow(ResultSet rs) throws SQLException {
        return new Parametre(
                rs.getInt("id"),
                rs.getString("cle"),
                rs.getString("valeur"),
                rs.getString("description")
        );
    }

    @Override
    public Parametre ajouter(Parametre p) {
        String sql = "INSERT INTO parametre (cle, valeur, description) VALUES (?, ?, ?)";
        int id = executerInsertionAvecId(sql, p.getCle(), p.getValeur(), p.getDescription());
        p.setId(id);
        return p;
    }

    @Override
    public void modifier(Parametre p) {
        String sql = "UPDATE parametre SET cle = ?, valeur = ?, description = ? WHERE id = ?";
        executerMiseAJour(sql, p.getCle(), p.getValeur(), p.getDescription(), p.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM parametre WHERE id = ?", id);
    }

    @Override
    public Optional<Parametre> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM parametre WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Parametre> trouverTous() {
        return executerRequeteListe("SELECT * FROM parametre ORDER BY cle", this::mapRow);
    }

    @Override
    public List<Parametre> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM parametre ORDER BY cle LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM parametre");
    }

    @Override
    public Optional<Parametre> trouverParCle(String cle) {
        return executerRequeteUnique("SELECT * FROM parametre WHERE LOWER(cle) = LOWER(?)",
                this::mapRow, cle);
    }

    @Override
    public void modifierValeur(String cle, String valeur) {
        executerMiseAJour("UPDATE parametre SET valeur = ? WHERE LOWER(cle) = LOWER(?)", valeur, cle);
    }
}
