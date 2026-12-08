package it.azienda.mail.auth;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import it.azienda.mail.common.ConfigLoader;

public final class DatabaseManager {

    private DatabaseManager() {}

    public static Connection getConnection() throws SQLException {
        String url = ConfigLoader.get("db.url", "jdbc:mysql://100.64.0.14:3306/posta_aziendale?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome");
        String user = ConfigLoader.get("db.user", "auth_service");
        String password = ConfigLoader.get("db.password", "AuthPass2026!");
        return DriverManager.getConnection(url, user, password);
    }
}