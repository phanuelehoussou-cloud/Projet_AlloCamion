package com.allocamion.dao.jdbc;

import com.allocamion.dao.TransporteurDAO;
import com.allocamion.model.Transporteur;
import com.allocamion.model.Transporteur.StatutDisponibilite;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class TransporteurDAOJdbc extends BaseDAOJdbc<Transporteur> implements TransporteurDAO {

    private Transporteur mapRow(ResultSet rs) throws SQLException {
        return new Transporteur(
                rs.getBoolean("actif"),
                StatutDisponibilite.valueOf(rs.getString("disponibilite")),
                rs.getString("informations_professionnelles"),
                rs.getString("numero_permis"),
                rs.getString("adresse"),
                rs.getString("telephone"),
                rs.getString("prenom"),
                rs.getString("nom"),
                rs.getInt("id")
        );
    }

    @Override
    public Transporteur ajouter(Transporteur t) {
        String sql = "INSERT INTO transporteur (nom, prenom, telephone, adresse, numero_permis, "
                + "informations_professionnelles, disponibilite, actif) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                t.getNom(), t.getPrenom(), t.getTelephone(), t.getAdresse(),
                t.getNumeroPermis(), t.getInformationsProfessionnelles(),
                t.getDisponibilite(), t.isActif());
        t.setId(id);
        return t;
    }

    @Override
    public void modifier(Transporteur t) {
        String sql = "UPDATE transporteur SET nom = ?, prenom = ?, telephone = ?, adresse = ?, "
                + "numero_permis = ?, informations_professionnelles = ?, disponibilite = ?, actif = ? WHERE id = ?";
        executerMiseAJour(sql,
                t.getNom(), t.getPrenom(), t.getTelephone(), t.getAdresse(),
                t.getNumeroPermis(), t.getInformationsProfessionnelles(),
                t.getDisponibilite(), t.isActif(), t.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM transporteur WHERE id = ?", id);
    }

    @Override
    public Optional<Transporteur> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM transporteur WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Transporteur> trouverTous() {
        return executerRequeteListe("SELECT * FROM transporteur ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Transporteur> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM transporteur ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM transporteur");
    }

    @Override
    public List<Transporteur> trouverActifs() {
        return executerRequeteListe("SELECT * FROM transporteur WHERE actif = TRUE ORDER BY nom, prenom",
                this::mapRow);
    }

    @Override
    public List<Transporteur> rechercher(String motCle) {
        String motif = "%" + motCle + "%";
        String sql = "SELECT * FROM transporteur WHERE nom ILIKE ? OR prenom ILIKE ? "
                + "OR telephone ILIKE ? OR numero_permis ILIKE ? ORDER BY nom, prenom";
        return executerRequeteListe(sql, this::mapRow, motif, motif, motif, motif);
    }
}
