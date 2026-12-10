package it.azienda.mail.auth;

import it.azienda.mail.common.ConfigLoader;

/**
 * Classe di supporto per leggere le impostazioni del server di autenticazione
 * dal file config.properties.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class ServerConfig{

    private ServerConfig(){}

    /** Legge un parametro di testo dal file di configurazione. */
    public static String get(String chiave, String valorePredefinito){
        return ConfigLoader.get(chiave, valorePredefinito);
    }

    /** Legge un parametro numerico intero dal file di configurazione. */
    public static int getInt(String chiave, int valorePredefinito){
        return ConfigLoader.getInt(chiave, valorePredefinito);
    }
}