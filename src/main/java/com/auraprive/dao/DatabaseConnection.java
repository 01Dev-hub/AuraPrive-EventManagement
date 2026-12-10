package com.auraprive.dao;
import java.util.logging.Logger;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Thread-safe Singleton JDBC Connection Manager backed by {@link DBConfig}.
 * <p>
 * Lazily initializes and reuses a shared {@link Connection} to MariaDB/MySQL,
 * automatically reconnecting if the underlying socket closes.
 * </p>
 */
public class DatabaseConnection {
private static final Logger LOGGER = Logger.getLogger(DatabaseConnection.class.getName());
    private static DatabaseConnection instance;
    private static Connection connection;

    private DatabaseConnection() {
    }

    /**
     * Returns the singleton manager instance.
     *
     * @return shared {@link DatabaseConnection} instance
     */
    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    /**
     * Opens or returns an active JDBC {@link Connection} configured via {@link DBConfig}.
     *
     * @return open {@link Connection} to {@code auraprive_db}
     * @throws SQLException if the JDBC driver is missing or MariaDB is unreachable
     */
    public static synchronized Connection getConnection() throws SQLException {
        String password = DBConfig.getPassword();
        if (password == null) {
            password = "";
        }

        if (connection == null || connection.isClosed()) {
            try {
                Class.forName(DBConfig.getDriver());
                DriverManager.setLoginTimeout(3);
                connection = DriverManager.getConnection(
                        DBConfig.getUrl(),
                        DBConfig.getUser(),
                        password
                );
               LOGGER.info("[DatabaseConnection] Connection established successfully.");
            } catch (ClassNotFoundException e) {
                throw new SQLException("MySQL/MariaDB JDBC Driver not found in classpath.", e);
            }
        }
        return connection;
    }
}