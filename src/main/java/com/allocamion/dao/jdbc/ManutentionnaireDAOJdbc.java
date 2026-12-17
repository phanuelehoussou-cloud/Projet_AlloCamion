package com.allocamion.dao.jdbc;

import com.allocamion.dao.ManutentionnaireDAO;
import com.allocamion.model.Manutentionnaire;
import com.allocamion.model.Manutentionnaire.StatutManutentionnaire;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class ManutentionnaireDAOJdbc extends BaseDAOJdbc<Manutentionnaire> implements ManutentionnaireDAO {

    private Manutentionnaire mapRow(ResultSet rs) throws SQLException {
        return new Manutentionnaire(
                rs.getInt("id"),
                rs.getString("nom"),
                rs.getString("prenom"),
                rs.getString("telephone"),
                rs.getString("adresse"),
                rs.getString("competences"),
                rs.getBoolean("disponible"),
                StatutManutentionnaire.valueOf(rs.getString("statut"))
        );
    }

    @Override
    public Manutentionnaire ajouter(Manutentionnaire m) {
        String sql = "INSERT INTO manutentionnaire (nom, prenom, telephone, adresse, competences, disponible, statut) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                m.getNom(), m.getPrenom(), m.getTelephone(), m.getAdresse(),
                m.getCompetences(), m.isDisponible(), m.getStatut());
        m.setId(id);
        return m;
    }

    @Override
    public void modifier(Manutentionnaire m) {
        String sql = "UPDATE manutentionnaire SET nom = ?, prenom = ?, telephone = ?, adresse = ?, "
                + "competences = ?, disponible = ?, statut = ? WHERE id = ?";
        executerMiseAJour(sql,
                m.getNom(), m.getPrenom(), m.getTelephone(), m.getAdresse(),
                m.getCompetences(), m.isDisponible(), m.getStatut(), m.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM manutentionnaire WHERE id = ?", id);
    }

    @Override
    public Optional<Manutentionnaire> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM manutentionnaire WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Manutentionnaire> trouverTous() {
        return executerRequeteListe("SELECT * FROM manutentionnaire ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Manutentionnaire> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM manutentionnaire ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM manutentionnaire");
    }

    @Override
    public List<Manutentionnaire> trouverDisponibles(LocalDateTime debut, LocalDateTime fin) {
        String sql = "SELECT m.* FROM manutentionnaire m "
                + "WHERE m.disponible = TRUE AND m.statut = 'ACTIF' "
                + "AND m.id NOT IN ("
                + "    SELECT a.id_ressource FROM affectation a "
                + "    JOIN reservation r ON r.id = a.id_reservation "
                + "    WHERE a.type_ressource = 'MANUTENTIONNAIRE' "
                + "      AND r.statut <> 'ANNULEE' "
                + "      AND a.date_heure_debut < ? AND a.date_heure_fin > ?"
                + ") ORDER BY m.nom, m.prenom";
        return executerRequeteListe(sql, this::mapRow, fin, debut);
    }

    @Override
    public List<Manutentionnaire> rechercher(String motCle) {
        String motif = "%" + motCle + "%";
        String sql = "SELECT * FROM manutentionnaire WHERE nom ILIKE ? OR prenom ILIKE ? "
                + "OR telephone ILIKE ? OR competences ILIKE ? ORDER BY nom, prenom";
        return executerRequeteListe(sql, this::mapRow, motif, motif, motif, motif);
    }
}
