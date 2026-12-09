package it.azienda.mail.auth;

import it.azienda.mail.common.ConfigLoader;

/**
 * Classe di supporto per leggere le impostazioni del server di autenticazione
 * (come porta TCP, durata delle sessioni e parametri di cifratura) dal file config.properties.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class ServerConfig{

    //Costruttore privato: impedisce di creare istanze di questa classe di supporto
    private ServerConfig(){}

    /**
     * Legge un parametro di testo dal file di configurazione.
     *
     * @param key nome del parametro da cercare
     * @param defaultValue valore di riserva restituito se il parametro non e' presente
     * @return valore letto dal file oppure il valore di riserva
     */
    public static String get(String key, String defaultValue){
        //Delega a ConfigLoader la lettura del valore testuale associato alla chiave
        return ConfigLoader.get(key, defaultValue);
    }

    /**
     * Legge un parametro numerico intero dal file di configurazione.
     *
     * @param key nome del parametro numerico da cercare
     * @param defaultValue numero di riserva restituito se il parametro manca o non e' valido
     * @return numero intero letto dal file oppure il valore di riserva
     */
    public static int getInt(String key, int defaultValue){
        //Delega a ConfigLoader la lettura e conversione in numero intero della chiave
        return ConfigLoader.getInt(key, defaultValue);
    }
}
