package com.allocamion.dao.jdbc;

import com.allocamion.dao.VehiculeDAO;
import com.allocamion.model.Vehicule;
import com.allocamion.model.Vehicule.EtatVehicule;
import com.allocamion.model.Vehicule.TypeVehicule;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class VehiculeDAOJdbc extends BaseDAOJdbc<Vehicule> implements VehiculeDAO {

    private Vehicule mapRow(ResultSet rs) throws SQLException {
        return new Vehicule(
                rs.getInt("id"),
                rs.getString("immatriculation"),
                rs.getString("marque"),
                rs.getString("modele"),
                TypeVehicule.valueOf(rs.getString("type_vehicule")),
                rs.getDouble("capacite_chargement"),
                rs.getInt("id_transporteur"),
                EtatVehicule.valueOf(rs.getString("etat")),
                rs.getBoolean("disponible")
        );
    }

    @Override
    public Vehicule ajouter(Vehicule v) {
        String sql = "INSERT INTO vehicule (immatriculation, marque, modele, type_vehicule, "
                + "capacite_chargement, id_transporteur, etat, disponible) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                v.getImmatriculation(), v.getMarque(), v.getModele(), v.getTypeVehicule(),
                v.getCapaciteChargement(), v.getIdTransporteur(), v.getEtat(), v.isDisponible());
        v.setId(id);
        return v;
    }

    @Override
    public void modifier(Vehicule v) {
        String sql = "UPDATE vehicule SET immatriculation = ?, marque = ?, modele = ?, type_vehicule = ?, "
                + "capacite_chargement = ?, id_transporteur = ?, etat = ?, disponible = ? WHERE id = ?";
        executerMiseAJour(sql,
                v.getImmatriculation(), v.getMarque(), v.getModele(), v.getTypeVehicule(),
                v.getCapaciteChargement(), v.getIdTransporteur(), v.getEtat(), v.isDisponible(), v.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM vehicule WHERE id = ?", id);
    }

    @Override
    public Optional<Vehicule> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM vehicule WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Vehicule> trouverTous() {
        return executerRequeteListe("SELECT * FROM vehicule ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Vehicule> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM vehicule ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM vehicule");
    }

    @Override
    public List<Vehicule> trouverDisponibles(LocalDateTime debut, LocalDateTime fin) {
        String sql = "SELECT v.* FROM vehicule v "
                + "WHERE v.disponible = TRUE AND v.etat <> 'EN_PANNE' "
                + "AND v.id NOT IN ("
                + "    SELECT a.id_ressource FROM affectation a "
                + "    JOIN reservation r ON r.id = a.id_reservation "
                + "    WHERE a.type_ressource = 'VEHICULE' "
                + "      AND r.statut <> 'ANNULEE' "
                + "      AND a.date_heure_debut < ? AND a.date_heure_fin > ?"
                + ") ORDER BY v.marque, v.modele";
        return executerRequeteListe(sql, this::mapRow, fin, debut);
    }

    @Override
    public List<Vehicule> trouverParTransporteur(int idTransporteur) {
        return executerRequeteListe("SELECT * FROM vehicule WHERE id_transporteur = ? ORDER BY id DESC",
                this::mapRow, idTransporteur);
    }

    @Override
    public List<Vehicule> rechercher(String motCle) {
        String motif = "%" + motCle + "%";
        String sql = "SELECT * FROM vehicule WHERE immatriculation ILIKE ? "
                + "OR marque ILIKE ? OR modele ILIKE ? ORDER BY id DESC";
        return executerRequeteListe(sql, this::mapRow, motif, motif, motif);
    }

    @Override
    public boolean immatriculationExiste(String immatriculation) {
        return executerExistence("SELECT COUNT(*) FROM vehicule WHERE LOWER(immatriculation) = LOWER(?)",
                immatriculation);
    }
}
