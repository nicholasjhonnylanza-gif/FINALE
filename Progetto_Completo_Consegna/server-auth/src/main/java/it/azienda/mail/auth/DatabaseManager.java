package it.azienda.mail.auth;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import it.azienda.mail.common.ConfigLoader;

/**
 * Classe di supporto che apre le connessioni verso il database MySQL
 * usando le credenziali configurate per il servizio di autenticazione.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class DatabaseManager{

    private DatabaseManager(){}

    /** Apre e restituisce una connessione attiva al database MySQL. */
    public static Connection getConnection()throws SQLException{
        String indirizzoDb = ConfigLoader.get("db.url", "jdbc:mysql://100.64.0.14:3306/posta_aziendale?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome");
        String utenteDb = ConfigLoader.get("db.user", "auth_service");
        String passwordDb = ConfigLoader.get("db.password", "AuthPass2026!");
        return DriverManager.getConnection(indirizzoDb, utenteDb, passwordDb);
    }
}