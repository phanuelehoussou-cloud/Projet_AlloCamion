package com.allocamion.dao.jdbc;

import com.allocamion.dao.DemandeDAO;
import com.allocamion.model.DemandeDemenagement;
import com.allocamion.model.DemandeDemenagement.StatutDemande;
import com.allocamion.util.ReferenceUtil;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class DemandeDAOJdbc extends BaseDAOJdbc<DemandeDemenagement> implements DemandeDAO {

    private DemandeDemenagement mapRow(ResultSet rs) throws SQLException {
        return new DemandeDemenagement(
                rs.getInt("id"),
                rs.getString("reference"),
                rs.getInt("id_client"),
                rs.getString("adresse_depart"),
                rs.getString("adresse_arrivee"),
                lireLocalDate(rs, "date_souhaitee"),
                rs.getString("type_logement"),
                rs.getString("description_biens"),
                rs.getDouble("volume_estimatif"),
                rs.getString("services_complementaires"),
                rs.getString("observations"),
                StatutDemande.valueOf(rs.getString("statut")),
                lireLocalDateTime(rs, "date_creation")
        );
    }

    @Override
    public DemandeDemenagement ajouter(DemandeDemenagement d) {
        String sql = "INSERT INTO demande_demenagement (reference, id_client, adresse_depart, adresse_arrivee, "
                + "date_souhaitee, type_logement, description_biens, volume_estimatif, "
                + "services_complementaires, observations, statut, date_creation) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                d.getReference(), d.getIdClient(), d.getAdresseDepart(), d.getAdresseArrivee(),
                paramDate(d.getDateSouhaitee()), d.getTypeLogement(), d.getDescriptionBiens(),
                d.getVolumeEstimatif(), d.getServicesComplementaires(), d.getObservations(),
                d.getStatut(), paramTimestamp(d.getDateCreation()));
        d.setId(id);
        return d;
    }

    @Override
    public void modifier(DemandeDemenagement d) {
        String sql = "UPDATE demande_demenagement SET reference = ?, id_client = ?, adresse_depart = ?, "
                + "adresse_arrivee = ?, date_souhaitee = ?, type_logement = ?, description_biens = ?, "
                + "volume_estimatif = ?, services_complementaires = ?, observations = ?, statut = ? WHERE id = ?";
        executerMiseAJour(sql,
                d.getReference(), d.getIdClient(), d.getAdresseDepart(), d.getAdresseArrivee(),
                paramDate(d.getDateSouhaitee()), d.getTypeLogement(), d.getDescriptionBiens(),
                d.getVolumeEstimatif(), d.getServicesComplementaires(), d.getObservations(),
                d.getStatut(), d.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM demande_demenagement WHERE id = ?", id);
    }

    @Override
    public Optional<DemandeDemenagement> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM demande_demenagement WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<DemandeDemenagement> trouverTous() {
        return executerRequeteListe("SELECT * FROM demande_demenagement ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<DemandeDemenagement> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM demande_demenagement ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM demande_demenagement");
    }

    @Override
    public List<DemandeDemenagement> trouverParClient(int idClient) {
        return executerRequeteListe("SELECT * FROM demande_demenagement WHERE id_client = ? ORDER BY id DESC",
                this::mapRow, idClient);
    }

    @Override
    public List<DemandeDemenagement> trouverParStatut(StatutDemande statut) {
        return executerRequeteListe("SELECT * FROM demande_demenagement WHERE statut = ? ORDER BY id DESC",
                this::mapRow, statut);
    }

    @Override
    public int compterParStatut(StatutDemande statut) {
        return executerComptage("SELECT COUNT(*) FROM demande_demenagement WHERE statut = ?", statut);
    }

    @Override
    public void modifierStatut(int id, StatutDemande statut) {
        executerMiseAJour("UPDATE demande_demenagement SET statut = ? WHERE id = ?", statut, id);
    }

    @Override
    public int dernierNumeroReference(int annee) {
        return executerDernierNumeroReference("demande_demenagement",
                ReferenceUtil.prefixeAnnee(ReferenceUtil.DEMANDE, annee));
    }
}
