package com.auraprive.dao;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads JDBC configuration from root db.properties with environment variable override.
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
                // Uses defaults and environment variables if db.properties is not found
            }
        }
    }

    private DBConfig() {
    }

    public static String getUrl() {
        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.trim().isEmpty()) {
            return envUrl.trim();
        }
        return PROPS.getProperty("db.url", DEFAULT_URL).trim();
    }

    public static String getUser() {
        String envUser = System.getenv("DB_USERNAME");
        if (envUser != null && !envUser.trim().isEmpty()) {
            return envUser.trim();
        }
        return PROPS.getProperty("db.user", DEFAULT_USER).trim();
    }

    public static String getPassword() {
        String envPass = System.getenv("DB_PASSWORD");
        if (envPass != null && !envPass.isEmpty()) {
            return envPass;
        }
        return PROPS.getProperty("db.password", "");
    }

    public static String getDriver() {
        return PROPS.getProperty("db.driver", DEFAULT_DRIVER).trim();
    }
}