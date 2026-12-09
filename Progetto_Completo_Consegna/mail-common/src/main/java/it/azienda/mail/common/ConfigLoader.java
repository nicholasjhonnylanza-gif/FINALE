package it.azienda.mail.common;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

// Classe di utilità per leggere le configurazioni dal file config.properties
public final class ConfigLoader {

    private static final Properties PROPS = new Properties();

    // Blocco statico: viene eseguito una sola volta all'avvio per caricare subito le proprietà in memoria
    static {
        try (InputStream in = openConfigStream()) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (IOException e) {
            System.err.println("[ConfigLoader] Impossibile caricare config.properties: " + e.getMessage());
        }
    }

    // Costruttore privato: la classe ha solo metodi statici quindi non va istanziata
    private ConfigLoader() {}

    // Cerca prima un config.properties esterno nella cartella del programma; se non c'è usa quello interno nelle risorse
    private static InputStream openConfigStream() throws IOException {
        File externalFile = new File("config.properties");
        if (externalFile.exists()) {
            return new FileInputStream(externalFile);
        }
        return ConfigLoader.class.getResourceAsStream("/config.properties");
    }

    // Legge una proprietà come stringa (se manca o è vuota restituisce il valore di default)
    public static String get(String key, String defaultValue) {
        String val = PROPS.getProperty(key);
        return (val == null || val.isBlank()) ? defaultValue : val.trim();
    }

    // Legge una proprietà come intero; se non è un numero valido gestisce l'errore e torna il default
    public static int getInt(String key, int defaultValue) {
        String value = PROPS.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    // Legge una proprietà booleana (true/false), oppure torna il default se non impostata
    public static boolean getBoolean(String key, boolean defaultValue) {
        String value = PROPS.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }
}