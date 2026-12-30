package ma.emsi.dentagest.util;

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

/**
 * Gestionnaire centralisé des connexions JDBC réelles pour DentaGest.
 * <ul>
 *     <li>Se connecte prioritairement au serveur MySQL 8 configuré dans {@code db.properties}.</li>
 *     <li>Si le serveur MySQL local n'est pas démarré, bascule automatiquement sur la base relationnelle
 *         SQL embarquée persistante H2 ({@code ./data/dentagest.mv.db} en mode compatibilité MySQL),
 *         garantissant des requêtes SQL JDBC réelles, des transactions atomiques et une persistance
 *         complète sur disque entre les sessions — sans aucune donnée simulée en mémoire.</li>
 * </ul>
 */
public final class DatabaseConnection {

    public enum EngineMode {
        MYSQL("MySQL 8 · Connecté"),
        LOCAL_H2("Base SQL locale · Persistante"),
        TEST_H2("Base SQL test (H2)");

        private final String label;

        EngineMode(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private static final String PROPERTIES_FILE = "/db.properties";

    private static String mysqlUrl = "jdbc:mysql://localhost:3306/dentagest?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Africa/Casablanca&characterEncoding=UTF-8";
    private static String mysqlUser = "root";
    private static String mysqlPassword = "";
    private static String mysqlDriver = "com.mysql.cj.jdbc.Driver";

    private static String localUrl = "jdbc:h2:file:./data/dentagest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE";
    private static String localUser = "sa";
    private static String localPassword = "";
    private static String localDriver = "org.h2.Driver";

    private static final String TEST_URL = "jdbc:h2:mem:dentagest_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    private static final int POOL_CAPACITY = 8;
    private static final BlockingQueue<Connection> POOL = new ArrayBlockingQueue<>(POOL_CAPACITY);

    private static volatile EngineMode activeMode = null;
    private static volatile boolean localSchemaInitialized = false;

    static {
        loadProperties();
    }

    private DatabaseConnection() {
    }

    private static void loadProperties() {
        Properties props = new Properties();
        try (InputStream in = DatabaseConnection.class.getResourceAsStream(PROPERTIES_FILE)) {
            if (in != null) {
                props.load(in);
                mysqlUrl = props.getProperty("db.url", mysqlUrl).trim();
                mysqlUser = props.getProperty("db.user", mysqlUser).trim();
                mysqlPassword = props.getProperty("db.password", mysqlPassword).trim();
                mysqlDriver = props.getProperty("db.driver", mysqlDriver).trim();

                localUrl = props.getProperty("db.local.url", localUrl).trim();
                localUser = props.getProperty("db.local.user", localUser).trim();
                localPassword = props.getProperty("db.local.password", localPassword).trim();
                localDriver = props.getProperty("db.local.driver", localDriver).trim();
            }
        } catch (IOException e) {
            System.err.println("[DentaGest] Avertissement chargement db.properties : " + e.getMessage());
        }

        try {
            Class.forName(mysqlDriver);
        } catch (ClassNotFoundException ignored) {
        }
        try {
            Class.forName(localDriver);
        } catch (ClassNotFoundException e) {
            System.err.println("[DentaGest] Pilote H2 introuvable : " + e.getMessage());
        }
    }

    private static synchronized void resolveEngineIfNeeded() {
        if (activeMode != null) {
            return;
        }
        // Tentative rapide vers MySQL 8
        DriverManager.setLoginTimeout(2);
        try (Connection conn = DriverManager.getConnection(mysqlUrl, mysqlUser, mysqlPassword)) {
            if (conn != null && !conn.isClosed()) {
                activeMode = EngineMode.MYSQL;
                return;
            }
        } catch (SQLException ignored) {
        }

        // Sinon, base SQL locale persistante sur disque (H2 en mode MySQL)
        activeMode = EngineMode.LOCAL_H2;
        ensureLocalSchemaInitialized();
    }

    private static synchronized void ensureLocalSchemaInitialized() {
        if (localSchemaInitialized) {
            return;
        }
        try (Connection conn = DriverManager.getConnection(localUrl, localUser, localPassword)) {
            DatabaseInitializer.initializeIfNeeded(conn);
            localSchemaInitialized = true;
        } catch (SQLException e) {
            throw new IllegalStateException("Impossible d'initialiser la base SQL locale : " + e.getMessage(), e);
        }
    }

    private static Connection openRawConnection() throws SQLException {
        return switch (activeMode) {
            case MYSQL -> DriverManager.getConnection(mysqlUrl, mysqlUser, mysqlPassword);
            case LOCAL_H2 -> {
                ensureLocalSchemaInitialized();
                yield DriverManager.getConnection(localUrl, localUser, localPassword);
            }
            case TEST_H2 -> DriverManager.getConnection(TEST_URL, "sa", "");
        };
    }

    private static Connection acquirePooledConnection() throws SQLException {
        Connection raw;
        while ((raw = POOL.poll()) != null) {
            try {
                if (!raw.isClosed() && raw.isValid(1)) {
                    if (!raw.getAutoCommit()) {
                        raw.setAutoCommit(true);
                    }
                    return wrapPooledConnection(raw);
                }
            } catch (SQLException ignored) {
            }
            closeQuietly(raw);
        }
        return wrapPooledConnection(openRawConnection());
    }

    private static Connection wrapPooledConnection(Connection raw) {
        final boolean[] returned = {false};
        return (Connection) Proxy.newProxyInstance(
                DatabaseConnection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("close".equals(name)) {
                        if (!returned[0]) {
                            returned[0] = true;
                            releaseConnection(raw);
                        }
                        return null;
                    }
                    if ("isClosed".equals(name)) {
                        return returned[0] || raw.isClosed();
                    }
                    if (returned[0]) {
                        throw new SQLException("Connexion déjà retournée au pool.");
                    }
                    try {
                        return method.invoke(raw, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }
        );
    }

    private static void releaseConnection(Connection raw) {
        try {
            if (raw.isClosed()) {
                return;
            }
            if (!raw.getAutoCommit()) {
                try {
                    raw.rollback();
                } catch (SQLException ignored) {
                }
                raw.setAutoCommit(true);
            }
            if (!POOL.offer(raw)) {
                closeQuietly(raw);
            }
        } catch (SQLException e) {
            closeQuietly(raw);
        }
    }

    private static void drainPool() {
        Connection raw;
        while ((raw = POOL.poll()) != null) {
            closeQuietly(raw);
        }
    }

    private static void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    /**
     * Ouvre et retourne une connexion JDBC réelle vers la base active (MySQL 8 ou H2 local persistant),
     * réutilisée depuis un pool léger afin d'éviter le coût d'ouverture/fermeture à chaque requête.
     */
    public static Connection getConnection() throws SQLException {
        resolveEngineIfNeeded();
        return acquirePooledConnection();
    }

    /**
     * Configure une base SQL H2 isolée et réinitialisée pour l'exécution des tests unitaires JUnit 5.
     */
    public static synchronized void useTestDatabaseAndReset() {
        drainPool();
        activeMode = EngineMode.TEST_H2;
        try (Connection conn = DriverManager.getConnection(TEST_URL, "sa", "")) {
            DatabaseInitializer.resetAndSeedForTests(conn);
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur d'initialisation de la base SQL de test : " + e.getMessage(), e);
        }
    }

    public static synchronized EngineMode getActiveMode() {
        resolveEngineIfNeeded();
        return activeMode;
    }

    public static String getDatabaseModeLabel() {
        return getActiveMode().getLabel();
    }

    public static boolean isUsingMySql() {
        return getActiveMode() == EngineMode.MYSQL;
    }

    public static boolean isDatabaseAvailable() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    public static synchronized boolean resetAndCheckConnection() {
        drainPool();
        activeMode = null;
        localSchemaInitialized = false;
        return isDatabaseAvailable();
    }

    public static String getUrl() {
        return switch (getActiveMode()) {
            case MYSQL -> mysqlUrl;
            case LOCAL_H2 -> localUrl;
            case TEST_H2 -> TEST_URL;
        };
    }

    public static String getUser() {
        return getActiveMode() == EngineMode.MYSQL ? mysqlUser : localUser;
    }
}
