package com.feixin.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.common.XMLHelper;

/**
 * Servizio di rete del client che dialoga con server-auth (porta TCP 5001)
 * tramite socket cifrati TLSv1.3 e messaggi XML per login, registrazione e logout.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class AuthClientService{

    //Parametri di connessione al server di autenticazione letti da config.properties
    private static final String AUTH_HOST = ClientConfig.get("auth.host", "100.64.0.11");
    private static final int AUTH_PORT = ClientConfig.getInt("auth.port", 5001);
    private static final int TIMEOUT_MS = ClientConfig.getInt("auth.timeout", 5000);

    /**
     * Risultato strutturato restituito dopo un tentativo di accesso o registrazione.
     */
    public record AuthResponse(boolean success, String message, String fullName, String email, String token){}

    /**
     * Invia le credenziali al server di autenticazione per effettuare l'accesso.
     */
    public AuthResponse login(String email, String password){
        try{
            //Costruisce il documento XML di richiesta con azione LOGIN
            Document doc = XMLHelper.newDocument();
            Element contenuto = doc.createElement("richiesta");
            contenuto.setAttribute("azione", "LOGIN");
            doc.appendChild(contenuto);

            XMLHelper.appendTextElement(doc, contenuto, "username", email);
            XMLHelper.appendTextElement(doc, contenuto, "password", password);

            //Spedisce l'XML su socket cifrato e analizza in sicurezza la risposta del server
            String risposta = sendXml(XMLHelper.documentToSingleLineString(doc));
            Document rispostaDoc = XMLHelper.parseSecure(risposta);
            Element respcontenuto = rispostaDoc.getDocumentElement();

            boolean ok = "OK".equalsIgnoreCase(respcontenuto.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respcontenuto, "messaggio");
            if(ok){
                String fullName = XMLHelper.getTagText(respcontenuto, "nomeCompleto");
                String username = XMLHelper.getTagText(respcontenuto, "username");
                String token = XMLHelper.getTagText(respcontenuto, "token");
                return new AuthResponse(true, msg, fullName, username.isBlank() ? email : username, token);
}
            return new AuthResponse(false, msg.isBlank() ? "Accesso negato." : msg, "", email, "");
        }catch(Exception e){
                    return new AuthResponse(false, "Errore connessione AuthServer: " + e.getMessage(), "", email, "");
        }
    }

    /**
     * Invia i dati anagrafici e le credenziali al server per creare un nuovo account aziendale.
     */
    public AuthResponse register(String nome, String cognome, String email, String password){
        try{
            //Unisce nome e cognome in un'unica stringa pulita
            String nomeCompleto =(nome + " " + cognome).trim();

            //Prepara la richiesta XML
            Document doc = XMLHelper.newDocument();
            Element contenuto = doc.createElement("richiesta");
            contenuto.setAttribute("azione", "REGISTER");
            doc.appendChild(contenuto);

            XMLHelper.appendTextElement(doc, contenuto, "nomeCompleto", nomeCompleto);
            XMLHelper.appendTextElement(doc, contenuto, "username", email);
            XMLHelper.appendTextElement(doc, contenuto, "password", password);

            //Invia la richiesta al server e messaggio di risposta
            String risposta = sendXml(XMLHelper.documentToSingleLineString(doc));
            Document rispostaDoc = XMLHelper.parseSecure(risposta);
            Element respcontenuto = rispostaDoc.getDocumentElement();

            boolean ok = "OK".equalsIgnoreCase(respcontenuto.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respcontenuto, "messaggio");
            return new AuthResponse(ok, msg, nomeCompleto, email, "");
        }catch(Exception e){
                    return new AuthResponse(false, "Errore registrazione: " + e.getMessage(), "", email, "");
        }
}

    /**
     * Comunica ad AuthServer di invalidare subito il token di sessione al momento dell'uscita.
     *
     * @param token codice di sessione attivo da revocare
     */
    public void logout(String token){
        if(token == null || token.isBlank()) return;
            try{
                Document doc = XMLHelper.newDocument();
                Element contenuto = doc.createElement("richiesta");
                contenuto.setAttribute("azione", "LOGOUT");
                doc.appendChild(contenuto);
                XMLHelper.appendTextElement(doc, contenuto, "token", token);
                sendXml(XMLHelper.documentToSingleLineString(doc));
            }catch(Exception ignored){}
        }

    /**
     * Apre una connessione TCP/TLSv1.3 verso server-auth, invia una riga XML
     * e restituisce la risposta ricevuta dal server.
     */
    private String sendXml(String contenutoXml) throws Exception{
        try(Socket socket = SocketFactoryHelper.connectSocket(AUTH_HOST, AUTH_PORT, TIMEOUT_MS);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))){

            //Spedisce il comando XML al server e attende la risposta sulla stessa connessione
            out.println(contenutoXml);
            String response = in.readLine();
            if(response == null || response.isBlank()){
                return XMLHelper.buildResponseXml(false, "Nessuna risposta dal server Auth.");
            }
            return response;
        }
    }
}
