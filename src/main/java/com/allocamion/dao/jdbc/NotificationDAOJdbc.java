package com.allocamion.dao.jdbc;

import com.allocamion.dao.NotificationDAO;
import com.allocamion.model.Notification;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class NotificationDAOJdbc extends BaseDAOJdbc<Notification> implements NotificationDAO {

    private Notification mapRow(ResultSet rs) throws SQLException {
        return new Notification(
                rs.getInt("id"),
                rs.getInt("id_utilisateur"),
                rs.getString("titre"),
                rs.getString("message"),
                rs.getBoolean("lue"),
                lireLocalDateTime(rs, "date_creation")
        );
    }

    @Override
    public Notification ajouter(Notification n) {
        String sql = "INSERT INTO notification (id_utilisateur, titre, message, lue, date_creation) "
                + "VALUES (?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                n.getIdUtilisateur(), n.getTitre(), n.getMessage(),
                n.isLue(), paramTimestamp(n.getDateCreation()));
        n.setId(id);
        return n;
    }

    @Override
    public void modifier(Notification n) {
        String sql = "UPDATE notification SET id_utilisateur = ?, titre = ?, message = ?, lue = ? WHERE id = ?";
        executerMiseAJour(sql, n.getIdUtilisateur(), n.getTitre(), n.getMessage(), n.isLue(), n.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM notification WHERE id = ?", id);
    }

    @Override
    public Optional<Notification> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM notification WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Notification> trouverTous() {
        return executerRequeteListe("SELECT * FROM notification ORDER BY date_creation DESC, id DESC",
                this::mapRow);
    }

    @Override
    public List<Notification> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM notification ORDER BY date_creation DESC, id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM notification");
    }

    @Override
    public List<Notification> trouverParUtilisateur(int idUtilisateur) {
        return executerRequeteListe(
                "SELECT * FROM notification WHERE id_utilisateur = ? ORDER BY date_creation DESC, id DESC",
                this::mapRow, idUtilisateur);
    }

    @Override
    public List<Notification> trouverNonLues(int idUtilisateur) {
        return executerRequeteListe(
                "SELECT * FROM notification WHERE id_utilisateur = ? AND lue = FALSE ORDER BY date_creation DESC",
                this::mapRow, idUtilisateur);
    }

    @Override
    public int compterNonLues(int idUtilisateur) {
        return executerComptage(
                "SELECT COUNT(*) FROM notification WHERE id_utilisateur = ? AND lue = FALSE",
                idUtilisateur);
    }

    @Override
    public void marquerCommeLue(int id) {
        executerMiseAJour("UPDATE notification SET lue = TRUE WHERE id = ?", id);
    }
}
