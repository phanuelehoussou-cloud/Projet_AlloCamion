package com.allocamion.database;

import com.allocamion.util.DaoException;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DatabaseConnection {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/allocamion";
    private static final String DEFAULT_USER = "postgres";
    private static final String DEFAULT_PASSWORD = "postgres";

    private static final String URL;
    private static final String USER;
    private static final String PASSWORD;

    static {
        Properties props = new Properties();
        try (InputStream is = DatabaseConnection.class.getClassLoader()
                .getResourceAsStream("database.properties")) {
            if (is != null) {
                props.load(is);
            }
        } catch (IOException ignored) {
            // Utilise les valeurs par défaut ou variables d'environnement
        }

        URL = lireConfig("ALLOCAMION_DB_URL", props.getProperty("db.url"), DEFAULT_URL);
        USER = lireConfig("ALLOCAMION_DB_USER", props.getProperty("db.user"), DEFAULT_USER);
        PASSWORD = lireConfig("ALLOCAMION_DB_PASSWORD", props.getProperty("db.password"), DEFAULT_PASSWORD);
    }

    private DatabaseConnection() {
    }

    private static String lireConfig(String envKey, String propValue, String defaultValue) {
        String env = System.getenv(envKey);
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        if (propValue != null && !propValue.trim().isEmpty()) {
            return propValue.trim();
        }
        return defaultValue;
    }

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (SQLException e) {
            throw new DaoException("Impossible de se connecter à la base de données PostgreSQL.", e);
        }
    }

    public static boolean testerConnexion() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed() && conn.isValid(3);
        } catch (SQLException | DaoException e) {
            return false;
        }
    }

    public static String getUrl() {
        return URL;
    }

    public static String getUser() {
        return USER;
    }
}
