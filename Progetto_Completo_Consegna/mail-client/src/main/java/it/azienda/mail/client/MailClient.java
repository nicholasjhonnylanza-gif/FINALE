package it.azienda.mail.client;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.Messaggio;

public class MailClient {
    private static final String AUTH_HOST = ConfigLoader.get("auth.host", "100.64.0.11");
    private static final int AUTH_PORT = ConfigLoader.getInt("auth.port", 5001);

    public static void main(String[] args) {
        System.out.println("=== Intranet Mail Client Avviato ===");
        System.out.println("Server Auth configurato su: " + AUTH_HOST + ":" + AUTH_PORT);

        Messaggio bozza = new Messaggio(
                "m.rossi@azienda.local",
                "l.bianchi@azienda.local",
                "Test Connessione",
                "<p>Messaggio di prova dal client Java.</p>"
        );
        System.out.println("Bozza pronta per: " + bozza.getDestinatario() + " | Oggetto: " + bozza.getOggetto());
    }
}