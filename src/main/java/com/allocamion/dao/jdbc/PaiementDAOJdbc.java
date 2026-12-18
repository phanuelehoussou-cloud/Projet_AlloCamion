package com.allocamion.dao.jdbc;

import com.allocamion.dao.PaiementDAO;
import com.allocamion.model.Paiement;
import com.allocamion.model.Paiement.ModePaiement;
import com.allocamion.model.Paiement.StatutPaiement;
import com.allocamion.util.ReferenceUtil;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class PaiementDAOJdbc extends BaseDAOJdbc<Paiement> implements PaiementDAO {

    private Paiement mapRow(ResultSet rs) throws SQLException {
        return new Paiement(
                rs.getInt("id"),
                rs.getString("reference"),
                rs.getInt("id_client"),
                rs.getInt("id_reservation"),
                lireEntierNullable(rs, "id_prestation"),
                rs.getDouble("montant_paye"),
                lireLocalDate(rs, "date_paiement"),
                ModePaiement.valueOf(rs.getString("mode_paiement")),
                StatutPaiement.valueOf(rs.getString("statut"))
        );
    }

    @Override
    public Paiement ajouter(Paiement p) {
        String sql = "INSERT INTO paiement (reference, id_client, id_reservation, id_prestation, "
                + "montant_paye, date_paiement, mode_paiement, statut) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                p.getReference(), p.getIdClient(), p.getIdReservation(),
                paramInt(p.getIdPrestation()), p.getMontantPaye(),
                paramDate(p.getDatePaiement()), p.getModePaiement(), p.getStatut());
        p.setId(id);
        return p;
    }

    @Override
    public void modifier(Paiement p) {
        String sql = "UPDATE paiement SET reference = ?, id_client = ?, id_reservation = ?, "
                + "id_prestation = ?, montant_paye = ?, date_paiement = ?, mode_paiement = ?, statut = ? WHERE id = ?";
        executerMiseAJour(sql,
                p.getReference(), p.getIdClient(), p.getIdReservation(),
                paramInt(p.getIdPrestation()), p.getMontantPaye(),
                paramDate(p.getDatePaiement()), p.getModePaiement(), p.getStatut(), p.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM paiement WHERE id = ?", id);
    }

    @Override
    public Optional<Paiement> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM paiement WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Paiement> trouverTous() {
        return executerRequeteListe("SELECT * FROM paiement ORDER BY date_paiement DESC, id DESC",
                this::mapRow);
    }

    @Override
    public List<Paiement> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM paiement ORDER BY date_paiement DESC, id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM paiement");
    }

    @Override
    public List<Paiement> trouverParReservation(int idReservation) {
        return executerRequeteListe("SELECT * FROM paiement WHERE id_reservation = ? ORDER BY date_paiement DESC",
                this::mapRow, idReservation);
    }

    @Override
    public List<Paiement> trouverParClient(int idClient) {
        return executerRequeteListe("SELECT * FROM paiement WHERE id_client = ? ORDER BY date_paiement DESC",
                this::mapRow, idClient);
    }

    @Override
    public double totalPayeParReservation(int idReservation) {
        return executerSomme("SELECT COALESCE(SUM(montant_paye), 0) FROM paiement WHERE id_reservation = ? AND statut <> 'NON_PAYE'",
                idReservation);
    }

    @Override
    public int dernierNumeroReference(int annee) {
        return executerDernierNumeroReference("paiement",
                ReferenceUtil.prefixeAnnee(ReferenceUtil.PAIEMENT, annee));
    }
}
