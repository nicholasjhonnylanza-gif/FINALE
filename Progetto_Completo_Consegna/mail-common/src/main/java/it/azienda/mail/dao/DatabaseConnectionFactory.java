package it.azienda.mail.dao;

import it.azienda.mail.common.ConfigLoader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

// Classe di utilità per aprire la connessione verso il database MySQL
public final class DatabaseConnectionFactory {

    // Legge i parametri del DB da config.properties (se mancano usa questi valori di default)
    private static final String DB_URL = ConfigLoader.get(
            "db.url",
            "jdbc:mysql://100.64.0.14:3306/posta_aziendale?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome"
    );
    private static final String DB_USER = ConfigLoader.get("db.user", "feixin");
    private static final String DB_PASSWORD = ConfigLoader.get("db.password", "pass1.Temp");

    // Costruttore privato: la classe ha solo metodi statici quindi non va istanziata
    private DatabaseConnectionFactory() {}

    // Apre e restituisce una nuova connessione JDBC al database
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }
}