package com.allocamion.dao.jdbc;

import com.allocamion.dao.ClientDAO;
import com.allocamion.model.Client;
import com.allocamion.model.Client.TypeClient;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ClientDAOJdbc extends BaseDAOJdbc<Client> implements ClientDAO {

    private Client mapRow(ResultSet rs) throws SQLException {
        return new Client(
                rs.getInt("id"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("telephone"),
                rs.getString("email"),
                rs.getString("adresse"),
                TypeClient.valueOf(rs.getString("type_client")),
                lireLocalDate(rs, "date_inscription")
        );
    }

    @Override
    public Client ajouter(Client c) {
        String sql = "INSERT INTO client (nom, prenom, telephone, email, adresse, type_client, date_inscription) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                c.getNom(), c.getPrenom(), c.getTelephone(), c.getEmail(),
                c.getAdresse(), c.getTypeClient(), paramDate(c.getDateInscription()));
        c.setId(id);
        return c;
    }

    @Override
    public void modifier(Client c) {
        String sql = "UPDATE client SET nom = ?, prenom = ?, telephone = ?, email = ?, "
                + "adresse = ?, type_client = ?, date_inscription = ? WHERE id = ?";
        executerMiseAJour(sql,
                c.getNom(), c.getPrenom(), c.getTelephone(), c.getEmail(),
                c.getAdresse(), c.getTypeClient(), paramDate(c.getDateInscription()), c.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM client WHERE id = ?", id);
    }

    @Override
    public Optional<Client> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM client WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Client> trouverTous() {
        return executerRequeteListe("SELECT * FROM client ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Client> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM client ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM client");
    }

    @Override
    public List<Client> rechercher(String motCle) {
        String motif = "%" + motCle + "%";
        String sql = "SELECT * FROM client WHERE nom ILIKE ? OR prenom ILIKE ? "
                + "OR telephone ILIKE ? OR email ILIKE ? OR adresse ILIKE ? ORDER BY nom, prenom";
        return executerRequeteListe(sql, this::mapRow, motif, motif, motif, motif, motif);
    }

    @Override
    public boolean emailExiste(String email) {
        return executerExistence("SELECT COUNT(*) FROM client WHERE LOWER(email) = LOWER(?)", email);
    }
}
