package com.auraprive.dao;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Externalized JDBC and runtime configuration loader for Aura Privé.
 * <p>
 * Reads database connection settings and evaluator defaults from {@code db.properties}
 * (or classpath resources) while allowing environment variables ({@code DB_URL},
 * {@code DB_USERNAME}, {@code DB_PASSWORD}, {@code AURAPRIVE_DEMO_PASSCODE}) to override them.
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

    /** Resolves the JDBC connection URL from {@code DB_URL} or {@code db.properties}. */
    public static String getUrl() {
        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.trim().isEmpty()) {
            return envUrl.trim();
        }
        return PROPS.getProperty("db.url", DEFAULT_URL).trim();
    }

    /** Resolves the database username from {@code DB_USERNAME} or {@code db.properties}. */
    public static String getUser() {
        String envUser = System.getenv("DB_USERNAME");
        if (envUser != null && !envUser.trim().isEmpty()) {
            return envUser.trim();
        }
        return PROPS.getProperty("db.user", DEFAULT_USER).trim();
    }

    /** Resolves the database password from {@code DB_PASSWORD} or {@code db.properties}. */
    public static String getPassword() {
        String envPass = System.getenv("DB_PASSWORD");
        if (envPass != null && !envPass.isEmpty()) {
            return envPass;
        }
        return PROPS.getProperty("db.password", "");
    }

    /** Resolves the fully qualified JDBC driver class name. */
    public static String getDriver() {
        return PROPS.getProperty("db.driver", DEFAULT_DRIVER).trim();
    }

    /**
     * Resolves the seeded evaluator passcode from {@code AURAPRIVE_DEMO_PASSCODE}
     * or {@code demo.passcode} in {@code db.properties}.
     */
    public static String getDemoPasscode() {
        String envDemo = System.getenv("AURAPRIVE_DEMO_PASSCODE");
        if (envDemo != null && !envDemo.trim().isEmpty()) {
            return envDemo.trim();
        }
        return PROPS.getProperty("demo.passcode", "123456").trim();
    }
}