package com.allocamion.dao.jdbc;

import com.allocamion.dao.ReclamationDAO;
import com.allocamion.model.Reclamation;
import com.allocamion.model.Reclamation.StatutReclamation;
import com.allocamion.util.ReferenceUtil;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ReclamationDAOJdbc extends BaseDAOJdbc<Reclamation> implements ReclamationDAO {

    private Reclamation mapRow(ResultSet rs) throws SQLException {
        return new Reclamation(
                rs.getInt("id"),
                rs.getString("reference"),
                rs.getInt("id_client"),
                rs.getInt("id_prestation"),
                rs.getString("description"),
                lireLocalDate(rs, "date_enregistrement"),
                StatutReclamation.valueOf(rs.getString("statut")),
                rs.getString("commentaire_traitement")
        );
    }

    @Override
    public Reclamation ajouter(Reclamation r) {
        String sql = "INSERT INTO reclamation (reference, id_client, id_prestation, description, "
                + "date_enregistrement, statut, commentaire_traitement) VALUES (?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                r.getReference(), r.getIdClient(), r.getIdPrestation(), r.getDescription(),
                paramDate(r.getDateEnregistrement()), r.getStatut(), r.getCommentaireTraitement());
        r.setId(id);
        return r;
    }

    @Override
    public void modifier(Reclamation r) {
        String sql = "UPDATE reclamation SET reference = ?, id_client = ?, id_prestation = ?, "
                + "description = ?, date_enregistrement = ?, statut = ?, commentaire_traitement = ? WHERE id = ?";
        executerMiseAJour(sql,
                r.getReference(), r.getIdClient(), r.getIdPrestation(), r.getDescription(),
                paramDate(r.getDateEnregistrement()), r.getStatut(), r.getCommentaireTraitement(), r.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM reclamation WHERE id = ?", id);
    }

    @Override
    public Optional<Reclamation> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM reclamation WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Reclamation> trouverTous() {
        return executerRequeteListe("SELECT * FROM reclamation ORDER BY date_enregistrement DESC, id DESC",
                this::mapRow);
    }

    @Override
    public List<Reclamation> trouverPage(int page, int taille) {
        return executerRequeteListe(
                "SELECT * FROM reclamation ORDER BY date_enregistrement DESC, id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM reclamation");
    }

    @Override
    public List<Reclamation> trouverParClient(int idClient) {
        return executerRequeteListe("SELECT * FROM reclamation WHERE id_client = ? ORDER BY id DESC",
                this::mapRow, idClient);
    }

    @Override
    public List<Reclamation> trouverParStatut(StatutReclamation statut) {
        return executerRequeteListe("SELECT * FROM reclamation WHERE statut = ? ORDER BY id DESC",
                this::mapRow, statut);
    }

    @Override
    public int dernierNumeroReference(int annee) {
        return executerDernierNumeroReference("reclamation",
                ReferenceUtil.prefixeAnnee(ReferenceUtil.RECLAMATION, annee));
    }
}
