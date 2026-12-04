package com.auraprive.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Thread-safe Singleton JDBC Connection Manager reading from DBConfig (db.properties / Env).
 */
public class DatabaseConnection {

    private static DatabaseConnection instance;
    private static Connection connection;

    private DatabaseConnection() {
    }

    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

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
                System.out.println("[DatabaseConnection] Connection established successfully.");
            } catch (ClassNotFoundException e) {
                throw new SQLException("MySQL/MariaDB JDBC Driver not found in classpath.", e);
            }
        }
        return connection;
    }
}