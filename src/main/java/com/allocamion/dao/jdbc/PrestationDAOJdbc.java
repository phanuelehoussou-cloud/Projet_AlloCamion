package com.allocamion.dao.jdbc;

import com.allocamion.dao.PrestationDAO;
import com.allocamion.model.Prestation;
import com.allocamion.model.Prestation.EtatPrestation;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class PrestationDAOJdbc extends BaseDAOJdbc<Prestation> implements PrestationDAO {

    private Prestation mapRow(ResultSet rs) throws SQLException {
        return new Prestation(
                rs.getInt("id"),
                rs.getInt("id_client"),
                rs.getInt("id_reservation"),
                rs.getInt("id_vehicule"),
                lireLocalDateTime(rs, "date_debut"),
                lireLocalDateTime(rs, "date_fin"),
                EtatPrestation.valueOf(rs.getString("etat")),
                rs.getString("observations")
        );
    }

    @Override
    public Prestation ajouter(Prestation p) {
        String sql = "INSERT INTO prestation (id_client, id_reservation, id_vehicule, "
                + "date_debut, date_fin, etat, observations) VALUES (?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                p.getIdClient(), p.getIdReservation(), p.getIdVehicule(),
                paramTimestamp(p.getDateDebut()), paramTimestamp(p.getDateFin()),
                p.getEtat(), p.getObservations());
        p.setId(id);
        return p;
    }

    @Override
    public void modifier(Prestation p) {
        String sql = "UPDATE prestation SET id_client = ?, id_reservation = ?, id_vehicule = ?, "
                + "date_debut = ?, date_fin = ?, etat = ?, observations = ? WHERE id = ?";
        executerMiseAJour(sql,
                p.getIdClient(), p.getIdReservation(), p.getIdVehicule(),
                paramTimestamp(p.getDateDebut()), paramTimestamp(p.getDateFin()),
                p.getEtat(), p.getObservations(), p.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM prestation WHERE id = ?", id);
    }

    @Override
    public Optional<Prestation> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM prestation WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Prestation> trouverTous() {
        return executerRequeteListe("SELECT * FROM prestation ORDER BY date_debut DESC", this::mapRow);
    }

    @Override
    public List<Prestation> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM prestation ORDER BY date_debut DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM prestation");
    }

    @Override
    public Optional<Prestation> trouverParReservation(int idReservation) {
        return executerRequeteUnique("SELECT * FROM prestation WHERE id_reservation = ?",
                this::mapRow, idReservation);
    }

    @Override
    public List<Prestation> trouverParClient(int idClient) {
        return executerRequeteListe("SELECT * FROM prestation WHERE id_client = ? ORDER BY date_debut DESC",
                this::mapRow, idClient);
    }

    @Override
    public List<Prestation> trouverParVehicule(int idVehicule) {
        return executerRequeteListe("SELECT * FROM prestation WHERE id_vehicule = ? ORDER BY date_debut DESC",
                this::mapRow, idVehicule);
    }

    @Override
    public List<Prestation> trouverParEtat(EtatPrestation etat) {
        return executerRequeteListe("SELECT * FROM prestation WHERE etat = ? ORDER BY date_debut DESC",
                this::mapRow, etat);
    }

    @Override
    public int compterParEtat(EtatPrestation etat) {
        return executerComptage("SELECT COUNT(*) FROM prestation WHERE etat = ?", etat);
    }

    @Override
    public void modifierEtat(int id, EtatPrestation etat) {
        executerMiseAJour("UPDATE prestation SET etat = ? WHERE id = ?", etat, id);
    }
}
