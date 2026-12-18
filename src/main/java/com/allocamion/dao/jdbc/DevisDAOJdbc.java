package com.allocamion.dao.jdbc;

import com.allocamion.dao.DevisDAO;
import com.allocamion.model.Devis;
import com.allocamion.model.Devis.StatutDevis;
import com.allocamion.util.ReferenceUtil;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class DevisDAOJdbc extends BaseDAOJdbc<Devis> implements DevisDAO {

    private Devis mapRow(ResultSet rs) throws SQLException {
        return new Devis(
                rs.getInt("id"),
                rs.getString("reference"),
                rs.getInt("id_client"),
                rs.getInt("id_demande"),
                rs.getDouble("cout_transport"),
                rs.getDouble("cout_manutention"),
                rs.getDouble("cout_emballage"),
                rs.getDouble("cout_installation"),
                rs.getDouble("autres_frais"),
                rs.getDouble("montant_total"),
                lireLocalDate(rs, "date_emission"),
                lireLocalDate(rs, "date_validite"),
                StatutDevis.valueOf(rs.getString("statut"))
        );
    }

    @Override
    public Devis ajouter(Devis d) {
        String sql = "INSERT INTO devis (reference, id_client, id_demande, cout_transport, cout_manutention, "
                + "cout_emballage, cout_installation, autres_frais, montant_total, "
                + "date_emission, date_validite, statut) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        int id = executerInsertionAvecId(sql,
                d.getReference(), d.getIdClient(), d.getIdDemande(),
                d.getCoutTransport(), d.getCoutManutention(), d.getCoutEmballage(),
                d.getCoutInstallation(), d.getAutresFrais(), d.getMontantTotal(),
                paramDate(d.getDateEmission()), paramDate(d.getDateValidite()), d.getStatut());
        d.setId(id);
        return d;
    }

    @Override
    public void modifier(Devis d) {
        String sql = "UPDATE devis SET reference = ?, id_client = ?, id_demande = ?, cout_transport = ?, "
                + "cout_manutention = ?, cout_emballage = ?, cout_installation = ?, autres_frais = ?, "
                + "montant_total = ?, date_emission = ?, date_validite = ?, statut = ? WHERE id = ?";
        executerMiseAJour(sql,
                d.getReference(), d.getIdClient(), d.getIdDemande(),
                d.getCoutTransport(), d.getCoutManutention(), d.getCoutEmballage(),
                d.getCoutInstallation(), d.getAutresFrais(), d.getMontantTotal(),
                paramDate(d.getDateEmission()), paramDate(d.getDateValidite()), d.getStatut(), d.getId());
    }

    @Override
    public void supprimer(int id) {
        executerMiseAJour("DELETE FROM devis WHERE id = ?", id);
    }

    @Override
    public Optional<Devis> trouverParId(int id) {
        return executerRequeteUnique("SELECT * FROM devis WHERE id = ?", this::mapRow, id);
    }

    @Override
    public List<Devis> trouverTous() {
        return executerRequeteListe("SELECT * FROM devis ORDER BY id DESC", this::mapRow);
    }

    @Override
    public List<Devis> trouverPage(int page, int taille) {
        return executerRequeteListe("SELECT * FROM devis ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapRow, taille, page * taille);
    }

    @Override
    public int compter() {
        return executerComptage("SELECT COUNT(*) FROM devis");
    }

    @Override
    public List<Devis> trouverParDemande(int idDemande) {
        return executerRequeteListe("SELECT * FROM devis WHERE id_demande = ? ORDER BY id DESC",
                this::mapRow, idDemande);
    }

    @Override
    public List<Devis> trouverParClient(int idClient) {
        return executerRequeteListe("SELECT * FROM devis WHERE id_client = ? ORDER BY id DESC",
                this::mapRow, idClient);
    }

    @Override
    public boolean referenceExiste(String reference) {
        return executerExistence("SELECT COUNT(*) FROM devis WHERE reference = ?", reference);
    }

    @Override
    public int dernierNumeroReference(int annee) {
        return executerDernierNumeroReference("devis",
                ReferenceUtil.prefixeAnnee(ReferenceUtil.DEVIS, annee));
    }
}
