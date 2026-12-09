package com.feixin.client;

import it.azienda.mail.common.ConfigLoader;

/**
 * Classe di supporto per leggere le impostazioni di rete e di dominio del client
 * (indirizzi IP dei server, porte TCP, timeout e dominio @azienda.local) dal file config.properties.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class ClientConfig{

    //Costruttore privato: impedisce di creare istanze di questa classe di supporto
    private ClientConfig(){}

    /**
     * Legge un parametro testuale dal file di configurazione del client.
     *
     * @param key nome della proprieta' da cercare
     * @param defaultValue valore predefinito restituito se la chiave non e' presente
     * @return valore configurato oppure il valore predefinito
     */
    public static String get(String key, String defaultValue){
        //Delega a ConfigLoader (modulo mail-common) il recupero della stringa
        return ConfigLoader.get(key, defaultValue);
}

    /**
     * Legge un parametro numerico intero dal file di configurazione del client.
     *
     * @param key nome della proprieta' numerica da cercare
     * @param defaultValue numero predefinito restituito se la chiave manca o non e' valida
     * @return numero intero letto oppure il valore predefinito
     */
    public static int getInt(String key, int defaultValue){
        //Delega a ConfigLoader la lettura e conversione in intero
        return ConfigLoader.getInt(key, defaultValue);
}
}
