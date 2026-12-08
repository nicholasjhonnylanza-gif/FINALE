package com.feixin.client;

import it.azienda.mail.common.ConfigLoader;

public final class ClientConfig {
    private ClientConfig() {}

    public static String get(String key, String defaultValue) {
        return ConfigLoader.get(key, defaultValue);
    }

    public static int getInt(String key, int defaultValue) {
        return ConfigLoader.getInt(key, defaultValue);
    }
}