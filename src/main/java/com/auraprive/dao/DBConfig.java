package com.auraprive.dao;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Externalized JDBC configuration loader for Aura Privé.
 * <p>
 * Reads {@code db.url}, {@code db.user}, {@code db.password}, and {@code db.driver}
 * from root {@code db.properties} (or classpath resources) while allowing cloud/CI
 * environment variables ({@code DB_URL}, {@code DB_USERNAME}, {@code DB_PASSWORD})
 * to take precedence at runtime.
 * </p>
 */
public final class DBConfig {

    private static final Properties PROPS = new Properties();
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/auraprive_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_DRIVER = "com.mysql.cj.jdbc.Driver";

    static {
        try (InputStream fileIn = new FileInputStream("db.properties")) {
            PROPS.load(fileIn);
        } catch (IOException ignored) {
            try (InputStream classIn = DBConfig.class.getClassLoader().getResourceAsStream("db.properties")) {
                if (classIn != null) {
                    PROPS.load(classIn);
                }
            } catch (IOException ignoredToo) {
                // Fall back to defaults and environment variables
            }
        }
    }

    private DBConfig() {
    }

    /**
     * Resolves the JDBC connection URL from {@code DB_URL} or {@code db.properties}.
     *
     * @return JDBC connection string
     */
    public static String getUrl() {
        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.trim().isEmpty()) {
            return envUrl.trim();
        }
        return PROPS.getProperty("db.url", DEFAULT_URL).trim();
    }

    /**
     * Resolves the database username from {@code DB_USERNAME} or {@code db.properties}.
     *
     * @return database user name
     */
    public static String getUser() {
        String envUser = System.getenv("DB_USERNAME");
        if (envUser != null && !envUser.trim().isEmpty()) {
            return envUser.trim();
        }
        return PROPS.getProperty("db.user", DEFAULT_USER).trim();
    }

    /**
     * Resolves the database password from {@code DB_PASSWORD} or {@code db.properties}.
     *
     * @return database password (empty string if unset)
     */
    public static String getPassword() {
        String envPass = System.getenv("DB_PASSWORD");
        if (envPass != null && !envPass.isEmpty()) {
            return envPass;
        }
        return PROPS.getProperty("db.password", "");
    }

    /**
     * Resolves the fully qualified JDBC driver class name.
     *
     * @return JDBC driver class name
     */
    public static String getDriver() {
        return PROPS.getProperty("db.driver", DEFAULT_DRIVER).trim();
    }
}