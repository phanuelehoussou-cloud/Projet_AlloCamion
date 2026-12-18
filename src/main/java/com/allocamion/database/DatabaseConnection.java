package com.allocamion.database;

import com.allocamion.util.DaoException;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gestionnaire de connexions PostgreSQL avec pool léger intégré (réutilisation des sockets TCP).
 *
 * <p>Les DAO continuent d'utiliser {@code try (Connection conn = DatabaseConnection.getConnection())}
 * de façon transparente : l'appel à {@code close()} restitue la connexion au pool au lieu de
 * fermer la session PostgreSQL.</p>
 */
public final class DatabaseConnection {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/allocamion";
    private static final String DEFAULT_USER = "postgres";
    private static final String DEFAULT_PASSWORD = "postgres";
    private static final int MAX_POOL_SIZE = 8;

    private static final String URL;
    private static final String USER;
    private static final String PASSWORD;
    private static final Properties JDBC_PROPS = new Properties();
    private static final BlockingQueue<PooledSlot> POOL = new ArrayBlockingQueue<>(MAX_POOL_SIZE);

    private static final class PooledSlot {
        final Connection physical;
        volatile long lastUsedMs;

        PooledSlot(Connection physical) {
            this.physical = physical;
            this.lastUsedMs = System.currentTimeMillis();
        }
    }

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

        JDBC_PROPS.setProperty("user", USER);
        JDBC_PROPS.setProperty("password", PASSWORD);
        JDBC_PROPS.setProperty("connectTimeout", "5");
        JDBC_PROPS.setProperty("socketTimeout", "15");
        JDBC_PROPS.setProperty("ApplicationName", "AlloCamion-Desktop");

        Runtime.getRuntime().addShutdownHook(new Thread(DatabaseConnection::closePool, "allocamion-db-pool-shutdown"));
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
        PooledSlot slot = emprunterConnexionSaine();
        if (slot == null) {
            slot = creerNouvelleConnexion();
        }
        return envelopperConnexion(slot);
    }

    private static PooledSlot emprunterConnexionSaine() {
        PooledSlot slot;
        while ((slot = POOL.poll()) != null) {
            try {
                if (slot.physical.isClosed()) {
                    continue;
                }
                // Vérifie la validité uniquement si inactive depuis plus de 20 secondes
                if (System.currentTimeMillis() - slot.lastUsedMs > 20_000L
                        && !slot.physical.isValid(2)) {
                    fermerPhysique(slot.physical);
                    continue;
                }
                return slot;
            } catch (SQLException ignored) {
                fermerPhysique(slot.physical);
            }
        }
        return null;
    }

    private static PooledSlot creerNouvelleConnexion() {
        try {
            Connection conn = DriverManager.getConnection(URL, JDBC_PROPS);
            return new PooledSlot(conn);
        } catch (SQLException e) {
            throw new DaoException("Impossible de se connecter à la base de données PostgreSQL.", e);
        }
    }

    private static Connection envelopperConnexion(PooledSlot slot) {
        AtomicBoolean closed = new AtomicBoolean(false);
        return (Connection) Proxy.newProxyInstance(
                DatabaseConnection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("close".equals(name)) {
                        if (closed.compareAndSet(false, true)) {
                            restituerConnexion(slot);
                        }
                        return null;
                    }
                    if ("isClosed".equals(name)) {
                        return closed.get() || slot.physical.isClosed();
                    }
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(name)) {
                        return "PooledConnection(" + URL + ")";
                    }
                    if (closed.get()) {
                        throw new SQLException("Cette connexion a déjà été restituée au pool.");
                    }
                    try {
                        return method.invoke(slot.physical, args);
                    } catch (InvocationTargetException ite) {
                        throw ite.getTargetException();
                    }
                }
        );
    }

    private static void restituerConnexion(PooledSlot slot) {
        try {
            if (slot.physical.isClosed()) {
                return;
            }
            if (!slot.physical.getAutoCommit()) {
                try {
                    slot.physical.rollback();
                } catch (SQLException ignored) {
                }
                slot.physical.setAutoCommit(true);
            }
            slot.lastUsedMs = System.currentTimeMillis();
            if (!POOL.offer(slot)) {
                fermerPhysique(slot.physical);
            }
        } catch (SQLException ignored) {
            fermerPhysique(slot.physical);
        }
    }

    private static void fermerPhysique(Connection conn) {
        if (conn == null) return;
        try {
            conn.close();
        } catch (SQLException ignored) {
        }
    }

    public static void closePool() {
        PooledSlot slot;
        while ((slot = POOL.poll()) != null) {
            fermerPhysique(slot.physical);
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
