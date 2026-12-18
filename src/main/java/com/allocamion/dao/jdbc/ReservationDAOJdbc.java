package com.allocamion.dao.jdbc;

import com.allocamion.dao.ReservationDAO;
import com.allocamion.model.Reservation;
import com.allocamion.model.Reservation.StatutReservation;
import com.allocamion.util.ReferenceUtil;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class ReservationDAOJdbc extends BaseDAOJdbc<Reservation> implements ReservationDAO {

    private Reservation mapRow(ResultSet rs) throws SQLException {
        return new Reservation(
                rs.getInt("id"),
                rs.getString("reference"),
                rs.getInt("id_demande"),
                lireLocalDateTime(rs, "date_heure_debut"),
                lireLocalDateTime(rs, "date_heure_fin"),
                StatutReservation.valueOf(rs.getString("statut")),
                lireLocalDateTime(rs, "date_creation")
        );
    }

    @Override
    public Reservation ajouter(Reservation r) {
        String sql = "INSERT INTO reservation (reference, id_demande, date_heure_debut, date_heure_fin, "
                + "statut, date_creation) VALUES (?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                r.getReference(), r.getIdDemande(),
                paramTimestamp(r.getDateHeureDebut()), paramTimestamp(r.getDateHeureFin()),
                r.getStatut(), paramTimestamp(r.getDateCreation()));
        r.setId(id);
        return r;
    }

    @Override
    public void modifier(Reservation r) {
        String sql = "UPDATE reservation SET reference = ?, id_demande = ?, date_heure_debut = ?, "
                + "date_heure_fin = ?, statut = ? WHERE id = ?";
        executerMiseAJour(sql,
                r.getReference(), r.getIdDemande(),
                paramTimestamp(r.getDateHeureDebut()), paramTimestamp(r.getDateHeureFin()),
                r.getStatut(), r.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM reservation WHERE id = ?", id);
    }

    @Override
    public Optional<Reservation> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM reservation WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Reservation> trouverTous() {
        return executerRequeteListe("SELECT * FROM reservation ORDER BY date_heure_debut DESC", this::mapRow);
    }

    @Override
    public List<Reservation> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM reservation ORDER BY date_heure_debut DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM reservation");
    }

    @Override
    public Optional<Reservation> trouverParDemande(int idDemande) {
        return executerRequeteUnique("SELECT * FROM reservation WHERE id_demande = ? ORDER BY id DESC LIMIT 1",
                this::mapRow, idDemande);
    }

    @Override
    public List<Reservation> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
        String sql = "SELECT * FROM reservation WHERE date_heure_debut <= ? AND date_heure_fin >= ? "
                + "ORDER BY date_heure_debut";
        return executerRequeteListe(sql, this::mapRow, fin, debut);
    }

    @Override
    public int compterParStatut(StatutReservation statut) {
        return executerComptage("SELECT COUNT(*) FROM reservation WHERE statut = ?", statut);
    }

    @Override
    public void modifierStatut(int id, StatutReservation statut) {
        executerMiseAJour("UPDATE reservation SET statut = ? WHERE id = ?", statut, id);
    }

    @Override
    public int dernierNumeroReference(int annee) {
        return executerDernierNumeroReference("reservation",
                ReferenceUtil.prefixeAnnee(ReferenceUtil.RESERVATION, annee));
    }
}
