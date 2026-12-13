package it.azienda.mail.auth;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import it.azienda.mail.common.ConfigLoader;

//Gestisce l'apertura delle connessioni JDBC verso il database MySQL per il servizio Auth
public final class DatabaseManager{

    //Costruttore privato: contiene solo metodi statici quindi non va istanziata
    private DatabaseManager(){}

    //Apre e restituisce una nuova connessione attiva al database MySQL usando config.properties
    public static Connection getConnection()throws SQLException{
        //Legge indirizzo JDBC, utente e password dal file di configurazione (con valori predefiniti)
        String indirizzoDb = ConfigLoader.get("db.url", "jdbc:mysql://100.64.0.14:3306/posta_aziendale?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome");
        String utenteDb = ConfigLoader.get("db.user", "auth_service");
        String passwordDb = ConfigLoader.get("db.password", "AuthPass2026!");

        //Stabilisce e restituisce la connessione al server MySQL
        return DriverManager.getConnection(indirizzoDb, utenteDb, passwordDb);
    }
}