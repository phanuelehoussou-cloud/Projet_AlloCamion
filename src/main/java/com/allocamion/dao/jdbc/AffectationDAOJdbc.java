package com.allocamion.dao.jdbc;

import com.allocamion.dao.AffectationDAO;
import com.allocamion.model.Affectation;
import com.allocamion.model.Affectation.TypeRessource;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class AffectationDAOJdbc extends BaseDAOJdbc<Affectation> implements AffectationDAO {

    private Affectation mapRow(ResultSet rs) throws SQLException {
        return new Affectation(
                rs.getInt("id"),
                rs.getInt("id_reservation"),
                TypeRessource.valueOf(rs.getString("type_ressource")),
                rs.getInt("id_ressource"),
                lireLocalDateTime(rs, "date_heure_debut"),
                lireLocalDateTime(rs, "date_heure_fin"),
                lireLocalDateTime(rs, "date_affectation")
        );
    }

    @Override
    public Affectation ajouter(Affectation a) {
        String sql = "INSERT INTO affectation (id_reservation, type_ressource, id_ressource, "
                + "date_heure_debut, date_heure_fin, date_affectation) VALUES (?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                a.getIdReservation(), a.getTypeRessource(), a.getIdRessource(),
                paramTimestamp(a.getDateHeureDebut()), paramTimestamp(a.getDateHeureFin()),
                paramTimestamp(a.getDateAffectation()));
        a.setId(id);
        return a;
    }

    @Override
    public void modifier(Affectation a) {
        String sql = "UPDATE affectation SET id_reservation = ?, type_ressource = ?, id_ressource = ?, "
                + "date_heure_debut = ?, date_heure_fin = ? WHERE id = ?";
        executerMiseAJour(sql,
                a.getIdReservation(), a.getTypeRessource(), a.getIdRessource(),
                paramTimestamp(a.getDateHeureDebut()), paramTimestamp(a.getDateHeureFin()), a.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM affectation WHERE id = ?", id);
    }

    @Override
    public Optional<Affectation> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM affectation WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Affectation> trouverTous() {
        return executerRequeteListe("SELECT * FROM affectation ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Affectation> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM affectation ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM affectation");
    }

    @Override
    public List<Affectation> trouverParReservation(int idReservation) {
        return executerRequeteListe("SELECT * FROM affectation WHERE id_reservation = ? ORDER BY id",
                this::mapRow, idReservation);
    }

    @Override
    public boolean existeConflit(TypeRessource type, int idRessource,
                                 LocalDateTime debut, LocalDateTime fin, int idReservationExclue) {
        String sql = "SELECT COUNT(*) FROM affectation a "
                + "JOIN reservation r ON r.id = a.id_reservation "
                + "WHERE a.type_ressource = ? "
                + "  AND a.id_ressource = ? "
                + "  AND a.id_reservation <> ? "
                + "  AND r.statut <> 'ANNULEE' "
                + "  AND a.date_heure_debut < ? "
                + "  AND a.date_heure_fin > ?";
        return executerExistence(sql, type, idRessource, idReservationExclue, fin, debut);
    }

    @Override
    public void supprimerParReservation(int idReservation) {
        executerMiseAJour("DELETE FROM affectation WHERE id_reservation = ?", idReservation);
    }
}
