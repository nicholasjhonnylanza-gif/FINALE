package it.azienda.mail.auth;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import it.azienda.mail.common.ConfigLoader;

/**
 * Classe di supporto che apre le connessioni verso il database MySQL
 * usando le credenziali dedicate al servizio di autenticazione (auth_service).
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class DatabaseManager{

    //Costruttore privato: questa classe offre solo metodi statici e non va istanziata
    private DatabaseManager(){}

    /**
     * Apre e restituisce una connessione attiva al database MySQL leggendo indirizzo,
     * utente e password dal file config.properties.
     *
     * @return connessione SQL pronta per eseguire interrogazioni sul database posta_aziendale
     * @throws SQLException se il server MySQL non e' raggiungibile o le credenziali sono errate
     */
    public static Connection getConnection() throws SQLException{
        //Recupera indirizzo del server database, nome utente e password dalla configurazione
        String url = ConfigLoader.get("db.url", "jdbc:mysql://100.64.0.14:3306/posta_aziendale?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome");
        String user = ConfigLoader.get("db.user", "auth_service");
        String password = ConfigLoader.get("db.password", "AuthPass2026!");
        //Apre e restituisce il canale di comunicazione JDBC verso MySQL
        return DriverManager.getConnection(url, user, password);
    }
}
