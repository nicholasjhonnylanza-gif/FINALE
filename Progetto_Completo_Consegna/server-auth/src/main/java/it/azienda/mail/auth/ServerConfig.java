package it.azienda.mail.auth;

import it.azienda.mail.common.ConfigLoader;

//Classe di accesso rapido ai parametri del file config.properties per il modulo server-auth
public final class ServerConfig{

    //Costruttore privato: contiene solo metodi statici quindi non va istanziata
    private ServerConfig(){}

    //Legge un parametro testuale dal file config.properties, oppure usa il valore predefinito
    public static String get(String chiave, String valorePredefinito){
        return ConfigLoader.get(chiave, valorePredefinito);
    }

    //Legge un parametro numerico intero dal file config.properties, oppure usa il valore predefinito
    public static int getInt(String chiave, int valorePredefinito){
        return ConfigLoader.getInt(chiave, valorePredefinito);
    }
}