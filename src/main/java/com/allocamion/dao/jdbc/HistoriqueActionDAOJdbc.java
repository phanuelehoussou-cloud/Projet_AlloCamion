package com.allocamion.dao.jdbc;

import com.allocamion.dao.HistoriqueActionDAO;
import com.allocamion.model.HistoriqueAction;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class HistoriqueActionDAOJdbc extends BaseDAOJdbc<HistoriqueAction> implements HistoriqueActionDAO {

    private HistoriqueAction mapRow(ResultSet rs) throws SQLException {
        return new HistoriqueAction(
                rs.getInt("id"),
                rs.getInt("id_utilisateur"),
                rs.getString("action"),
                rs.getString("entite_concernee"),
                rs.getInt("id_entite"),
                rs.getString("details"),
                lireLocalDateTime(rs, "date_action")
        );
    }

    @Override
    public void enregistrer(HistoriqueAction action) {
        String sql = "INSERT INTO historique_action (id_utilisateur, action, entite_concernee, "
                + "id_entite, details, date_action) VALUES (?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                action.getIdUtilisateur(), action.getAction(), action.getEntiteConcernee(),
                action.getIdEntite(), action.getDetails(), paramTimestamp(action.getDateAction()));
        action.setId(id);
    }

    @Override
    public List<HistoriqueAction> trouverParUtilisateur(int idUtilisateur) {
        return executerRequeteListe(
                "SELECT * FROM historique_action WHERE id_utilisateur = ? ORDER BY date_action DESC, id DESC",
                this::mapRow, idUtilisateur);
    }

    @Override
    public List<HistoriqueAction> trouverRecents(int limite) {
        return executerRequeteListe(
                "SELECT * FROM historique_action ORDER BY date_action DESC, id DESC LIMIT ?",
                this::mapRow, limite);
    }
}
