package com.feixin.client;

import javafx.application.Application;

/**
 * Classe di avvio iniziale (entry-point) per il client desktop FeiXin.
 * Separa il metodo main dalla classe JavaFX Application per garantire
 * il corretto caricamento delle librerie grafiche anche dal file JAR compilato.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class Launcher{

    /**
     * Configura le impostazioni di rete della JVM e avvia l'interfaccia grafica JavaFX.
     *
     * @param args eventuali parametri passati da riga di comando (non utilizzati)
     */
    public static void main(String[] args){
        //Forza l'uso degli indirizzi IPv4 per evitare ritardi o blocchi con la rete VPN Tailscale
        System.setProperty("java.net.preferIPv4Stack", "true");
        //Avvia il ciclo di vita dell'applicazione grafica principale
        Application.launch(App.class, args);
}
}
