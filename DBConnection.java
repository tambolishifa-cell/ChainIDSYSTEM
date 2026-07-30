package com.enterprise.groupmanagement.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * DBConnection
 * ------------------------------------------------------------
 * Centralized factory for obtaining {@link Connection} objects.
 *
 * Design notes:
 *  - Reads db.properties once (static initializer) so the file is
 *    parsed a single time per JVM, not on every call.
 *  - Every DAO in this project calls DBConnection.getConnection()
 *    and is responsible for closing the connection (ideally via
 *    try-with-resources) when it is done - this class does NOT
 *    pool connections in Module 1. A real connection pool
 *    (HikariCP or Tomcat JDBC pool) will be introduced in Module 2
 *    without changing the DAO call sites, since they only depend
 *    on this one method's signature.
 *
 * Why a Properties file instead of hard-coded strings?
 *  - Swapping database host/credentials between local dev, CI,
 *    and production never requires touching or recompiling Java
 *    source.
 */
public final class DBConnection {

    private static final String CONFIG_FILE = "db.properties";

    private static String driver;
    private static String url;
    private static String username;
    private static String password;

    // Static initializer block: runs once when the class is first
    // loaded by the JVM classloader (i.e. on first use).
    static {
        Properties props = new Properties();
        try (InputStream input = DBConnection.class.getClassLoader()
                .getResourceAsStream(CONFIG_FILE)) {

            if (input == null) {
                throw new RuntimeException(
                        "Unable to find " + CONFIG_FILE + " on the classpath. " +
                        "Make sure it is placed under src/main/resources.");
            }

            props.load(input);
            driver = props.getProperty("db.driver");
            url = props.getProperty("db.url");
            username = props.getProperty("db.username");
            password = props.getProperty("db.password");

            // Explicitly loading the driver class is technically optional
            // on JDBC 4.0+ (drivers self-register via SPI), but doing it
            // explicitly gives a much clearer error message early if the
            // MySQL connector jar is missing from the classpath.
            Class.forName(driver);

        } catch (IOException e) {
            throw new RuntimeException("Failed to load " + CONFIG_FILE, e);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("JDBC driver class not found: " + driver, e);
        }
    }

    // Private constructor: this is a static utility class and should
    // never be instantiated.
    private DBConnection() {
    }

    /**
     * Opens and returns a brand-new JDBC connection using the
     * credentials loaded from db.properties.
     *
     * Caller is responsible for closing this connection, e.g.:
     * <pre>
     *     try (Connection conn = DBConnection.getConnection()) {
     *         // use conn
     *     }
     * </pre>
     *
     * @return a live java.sql.Connection
     * @throws SQLException if the database is unreachable or credentials are wrong
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }
}
