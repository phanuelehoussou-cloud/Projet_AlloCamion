package com.allocamion.dao.jdbc;

import com.allocamion.dao.UtilisateurDAO;
import com.allocamion.model.Utilisateur;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class UtilisateurDAOJdbc extends BaseDAOJdbc<Utilisateur> implements UtilisateurDAO {

    private Utilisateur mapRow(ResultSet rs) throws SQLException {
        return new Utilisateur(
                rs.getInt("id"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("login"),
                rs.getString("mot_de_passe"),
                rs.getString("email"),
                rs.getString("telephone"),
                rs.getInt("id_role"),
                rs.getBoolean("actif"),
                lireLocalDateTime(rs, "date_creation"),
                lireLocalDateTime(rs, "derniere_connexion")
        );
    }

    @Override
    public Utilisateur ajouter(Utilisateur u) {
        String sql = "INSERT INTO utilisateur (nom, prenom, login, mot_de_passe, email, telephone, "
                + "id_role, actif, date_creation, derniere_connexion) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                u.getNom(), u.getPrenom(), u.getLogin(), u.getMotDePasse(),
                u.getEmail(), u.getTelephone(), u.getIdRole(), u.isActif(),
                paramTimestamp(u.getDateCreation()), paramTimestamp(u.getDerniereConnexion()));
        u.setId(id);
        return u;
    }

    @Override
    public void modifier(Utilisateur u) {
        String sql = "UPDATE utilisateur SET nom = ?, prenom = ?, login = ?, mot_de_passe = ?, "
                + "email = ?, telephone = ?, id_role = ?, actif = ?, derniere_connexion = ? WHERE id = ?";
        executerMiseAJour(sql,
                u.getNom(), u.getPrenom(), u.getLogin(), u.getMotDePasse(),
                u.getEmail(), u.getTelephone(), u.getIdRole(), u.isActif(),
                paramTimestamp(u.getDerniereConnexion()), u.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM utilisateur WHERE id = ?", id);
    }

    @Override
    public Optional<Utilisateur> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM utilisateur WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Utilisateur> trouverTous() {
        return executerRequeteListe("SELECT * FROM utilisateur ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Utilisateur> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM utilisateur ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM utilisateur");
    }

    @Override
    public Optional<Utilisateur> trouverParLogin(String login) {
        return executerRequeteUnique("SELECT * FROM utilisateur WHERE login = ?", this::mapRow, login);
    }

    @Override
    public boolean loginExiste(String login) {
        return executerExistence("SELECT COUNT(*) FROM utilisateur WHERE login = ?", login);
    }

    @Override
    public void modifierMotDePasse(int id, String nouveauHash) {
        executerMiseAJour("UPDATE utilisateur SET mot_de_passe = ? WHERE id = ?", nouveauHash, id);
    }

    @Override
    public void mettreAJourDerniereConnexion(int id) {
        executerMiseAJour("UPDATE utilisateur SET derniere_connexion = CURRENT_TIMESTAMP WHERE id = ?", id);
    }
}
