package ma.emsi.dentagest.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Gestionnaire centralisé des connexions JDBC vers MySQL 8.
 * Charge les paramètres depuis {@code db.properties} et fournit des connexions
 * pour les DAO ainsi que pour les transactions atomiques de la couche Service.
 */
public final class DatabaseConnection {

    private static final String PROPERTIES_FILE = "/db.properties";
    private static String url = "jdbc:mysql://localhost:3306/dentagest?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Africa/Casablanca&characterEncoding=UTF-8";
    private static String user = "root";
    private static String password = "";
    private static String driver = "com.mysql.cj.jdbc.Driver";
    private static boolean fallbackInMemory = true;
    private static Boolean mysqlReachableCache = null;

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
                url = props.getProperty("db.url", url).trim();
                user = props.getProperty("db.user", user).trim();
                password = props.getProperty("db.password", password).trim();
                driver = props.getProperty("db.driver", driver).trim();
                fallbackInMemory = Boolean.parseBoolean(props.getProperty("db.fallback.inmemory", "true").trim());
            }
            Class.forName(driver);
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("[DentaGest] Avertissement chargement configuration JDBC : " + e.getMessage());
        }
    }

    /**
     * Ouvre et retourne une nouvelle connexion JDBC vers la base MySQL 8.
     *
     * @return Instance de {@link Connection}
     * @throws SQLException En cas d'échec de connexion au serveur MySQL
     */
    public static Connection getConnection() throws SQLException {
        DriverManager.setLoginTimeout(2);
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Vérifie si la base MySQL 8 est joignable.
     * Met en cache le résultat pour éviter des délais répétés si le serveur MySQL local est arrêté.
     */
    public static synchronized boolean isDatabaseAvailable() {
        if (mysqlReachableCache != null) {
            return mysqlReachableCache;
        }
        try (Connection conn = getConnection()) {
            mysqlReachableCache = (conn != null && !conn.isClosed());
        } catch (SQLException e) {
            mysqlReachableCache = false;
        }
        return mysqlReachableCache;
    }

    /**
     * Force une nouvelle vérification de la disponibilité du serveur MySQL.
     */
    public static synchronized boolean resetAndCheckConnection() {
        mysqlReachableCache = null;
        return isDatabaseAvailable();
    }

    public static boolean isFallbackInMemoryEnabled() {
        return fallbackInMemory;
    }

    public static String getUrl() {
        return url;
    }

    public static String getUser() {
        return user;
    }
}
