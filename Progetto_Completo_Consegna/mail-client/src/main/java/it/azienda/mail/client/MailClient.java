package it.azienda.mail.client;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.Messaggio;

/**
 * Classe di diagnostica da riga di comando per verificare rapidamente
 * i parametri di configurazione del server di autenticazione e la creazione
 * di un oggetto Messaggio condiviso dal modulo mail-common.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class MailClient{

    //Indirizzo e porta del server Auth letti dal file config.properties
    private static final String AUTH_HOST = ConfigLoader.get("auth.host", "100.64.0.11");
    private static final int AUTH_PORT = ConfigLoader.getInt("auth.port", 5001);

    /**
     * Stampa su console i parametri di rete configurati e simula la preparazione di un messaggio.
     *
     * @param args argomenti da riga di comando (non utilizzati)
     */
    public static void main(String[] args){
        System.out.println("=== Intranet Mail Client Avviato ===");
        System.out.println("Server Auth configurato su: " + AUTH_HOST + ":" + AUTH_PORT);

        //Crea un messaggio di test per verificare la corretta integrazione con mail-common
        Messaggio bozza = new Messaggio(
                "m.rossi@azienda.local",
                "l.bianchi@azienda.local",
                "Test Connessione",
                "<p>Messaggio di prova dal client Java.</p>"
);
        System.out.println("Bozza pronta per: " + bozza.getDestinatario() + " | Oggetto: " + bozza.getOggetto());
}
}
