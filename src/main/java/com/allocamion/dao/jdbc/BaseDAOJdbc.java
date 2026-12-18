package com.allocamion.dao.jdbc;

import com.allocamion.database.DatabaseConnection;
import com.allocamion.util.DaoException;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public abstract class BaseDAOJdbc<T> {

    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    protected Connection ouvrirConnexion() {
        return DatabaseConnection.getConnection();
    }

    protected List<T> executerRequeteListe(String sql, RowMapper<T> mapper, Object... params) {
        List<T> resultats = new ArrayList<>();
        try (Connection conn = ouvrirConnexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            definirParametres(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultats.add(mapper.map(rs));
                }
            }
            return resultats;
        } catch (SQLException e) {
            throw new DaoException("Erreur lors de la lecture en base de données.", e);
        }
    }

    protected Optional<T> executerRequeteUnique(String sql, RowMapper<T> mapper, Object... params) {
        try (Connection conn = ouvrirConnexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            definirParametres(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapper.map(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erreur lors de la recherche en base de données.", e);
        }
    }

    protected int executerInsertionAvecId(String sql, Object... params) {
        try (Connection conn = ouvrirConnexion();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            definirParametres(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new DaoException("Aucun identifiant généré lors de l'insertion.");
        } catch (SQLException e) {
            throw new DaoException("Erreur lors de l'insertion en base de données.", e);
        }
    }

    protected int executerMiseAJour(String sql, Object... params) {
        try (Connection conn = ouvrirConnexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            definirParametres(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("Erreur lors de la mise à jour en base de données.", e);
        }
    }

    protected int executerComptage(String sql, Object... params) {
        try (Connection conn = ouvrirConnexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            definirParametres(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DaoException("Erreur lors du comptage en base de données.", e);
        }
    }

    protected double executerSomme(String sql, Object... params) {
        try (Connection conn = ouvrirConnexion();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            definirParametres(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        } catch (SQLException e) {
            throw new DaoException("Erreur lors du calcul en base de données.", e);
        }
    }

    protected boolean executerExistence(String sql, Object... params) {
        return executerComptage(sql, params) > 0;
    }

    protected int executerDernierNumeroReference(String table, String prefixeAnnee) {
        String sql = "SELECT COALESCE(MAX(CAST(SPLIT_PART(reference, '-', 3) AS INTEGER)), 0) "
                + "FROM " + table + " "
                + "WHERE reference LIKE ? AND SPLIT_PART(reference, '-', 3) ~ '^[0-9]+$'";
        return executerComptage(sql, prefixeAnnee + "%");
    }

    protected record NullSql(int sqlType) {
    }

    protected static Object paramInt(Integer valeur) {
        return valeur != null ? valeur : new NullSql(Types.INTEGER);
    }

    protected static Object paramDate(LocalDate valeur) {
        return valeur != null ? valeur : new NullSql(Types.DATE);
    }

    protected static Object paramTimestamp(LocalDateTime valeur) {
        return valeur != null ? valeur : new NullSql(Types.TIMESTAMP);
    }

    private void definirParametres(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            int idx = i + 1;
            if (p == null) {
                ps.setNull(idx, Types.VARCHAR);
            } else if (p instanceof NullSql ns) {
                ps.setNull(idx, ns.sqlType());
            } else if (p instanceof LocalDate ld) {
                ps.setDate(idx, Date.valueOf(ld));
            } else if (p instanceof LocalDateTime ldt) {
                ps.setTimestamp(idx, Timestamp.valueOf(ldt));
            } else if (p instanceof Enum<?> en) {
                ps.setString(idx, en.name());
            } else {
                ps.setObject(idx, p);
            }
        }
    }

    protected static void definirEntierNullable(PreparedStatement ps, int index, Integer valeur) throws SQLException {
        if (valeur == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, valeur);
        }
    }

    protected static LocalDate lireLocalDate(ResultSet rs, String colonne) throws SQLException {
        Date d = rs.getDate(colonne);
        return d != null ? d.toLocalDate() : null;
    }

    protected static LocalDateTime lireLocalDateTime(ResultSet rs, String colonne) throws SQLException {
        Timestamp ts = rs.getTimestamp(colonne);
        return ts != null ? ts.toLocalDateTime() : null;
    }

    protected static Integer lireEntierNullable(ResultSet rs, String colonne) throws SQLException {
        int val = rs.getInt(colonne);
        return rs.wasNull() ? null : val;
    }
}
