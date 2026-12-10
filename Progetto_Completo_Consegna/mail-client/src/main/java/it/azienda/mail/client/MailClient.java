package it.azienda.mail.client;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.Messaggio;

/**
 * Classe di prova da console per controllare i dati di connessione
 * al server e la creazione di un oggetto Messaggio.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class MailClient{

    private static final String INDIRIZZO_SERVER = ConfigLoader.get("auth.host", "100.64.0.11");
    private static final int PORTA_SERVER = ConfigLoader.getInt("auth.port", 5001);

    /** Avvia il test stampando i dati del server e creando un messaggio di prova. */
    public static void main(String[] args){
        System.out.println("=== Client Email Avviato ===");
        System.out.println("Server configurato su: " + INDIRIZZO_SERVER + ":" + PORTA_SERVER);

        Messaggio messaggioProva = new Messaggio(
                "m.rossi@azienda.local",
                "l.bianchi@azienda.local",
                "Test Connessione",
                "<p>Messaggio di prova dal client Java.</p>"
        );
        System.out.println("Messaggio pronto per: " + messaggioProva.getDestinatario()+ " | Oggetto: " + messaggioProva.getOggetto());
    }
}