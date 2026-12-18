package com.allocamion.dao.jdbc;

import com.allocamion.dao.RoleDAO;
import com.allocamion.model.Role;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class RoleDAOJdbc extends BaseDAOJdbc<Role> implements RoleDAO {

    private Role mapRow(ResultSet rs) throws SQLException {
        return new Role(
                rs.getInt("id"),
                rs.getString("nom"),
                rs.getString("description")
        );
    }

    @Override
    public Role ajouter(Role role) {
        String sql = "INSERT INTO role (nom, description) VALUES (?, ?)";
        int id = executerInsertionAvecId(sql, role.getNom(), role.getDescription());
        role.setId(id);
        return role;
    }

    @Override
    public void modifier(Role role) {
        String sql = "UPDATE role SET nom = ?, description = ? WHERE id = ?";
        executerMiseAJour(sql, role.getNom(), role.getDescription(), role.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM role WHERE id = ?", id);
    }

    @Override
    public Optional<Role> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM role WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Role> trouverTous() {
        return executerRequeteListe("SELECT * FROM role ORDER BY id", this::mapRow);
    }

    @Override
    public List<Role> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM role ORDER BY id LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM role");
    }

    @Override
    public Optional<Role> trouverParNom(String nom) {
        return executerRequeteUnique("SELECT * FROM role WHERE LOWER(nom) = LOWER(?)",
                this::mapRow, nom);
    }
}
