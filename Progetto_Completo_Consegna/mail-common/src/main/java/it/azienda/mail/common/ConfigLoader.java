package it.azienda.mail.common;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class ConfigLoader {

    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = openConfigStream()) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (IOException e) {
            System.err.println("[ConfigLoader] Impossibile caricare config.properties: " + e.getMessage());
        }
    }

    private ConfigLoader() {}

    private static InputStream openConfigStream() throws IOException {
        File externalFile = new File("config.properties");
        if (externalFile.exists()) {
            return new FileInputStream(externalFile);
        }
        return ConfigLoader.class.getResourceAsStream("/config.properties");
    }

    public static String get(String key, String defaultValue) {
        String val = PROPS.getProperty(key);
        return (val == null || val.isBlank()) ? defaultValue : val.trim();
    }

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

    public static boolean getBoolean(String key, boolean defaultValue) {
        String value = PROPS.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }
}