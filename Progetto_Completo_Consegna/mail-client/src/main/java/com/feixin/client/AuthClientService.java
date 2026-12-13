package com.feixin.client;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import it.azienda.mail.common.XMLHelper;

//Servizio di rete del client che dialoga con server-auth (porta TCP 5001)
//tramite socket cifrati TLSv1.3 e messaggi XML per login, registrazione e logout
public class AuthClientService{

    //Parametri di connessione al server di autenticazione letti da config.properties
    private static final String AUTH_HOST = ClientConfig.get("auth.host", "100.64.0.11");
    private static final int AUTH_PORT = ClientConfig.getInt("auth.port", 5001);
    private static final int TIMEOUT_MS = ClientConfig.getInt("auth.timeout", 5000);

    //Risultato restituito dopo un tentativo di accesso o registrazione
    public record AuthResponse(boolean success, String message, String fullName, String email, String token){}

    //Invia le credenziali al server di autenticazione per effettuare l'accesso
    public AuthResponse login(String email, String password){
        try{
            //Costruisce e spedisce la richiesta XML LOGIN su socket cifrato
            Document doc = XMLHelper.creaRichiesta("LOGIN", "username", email, "password", password);
            Element respcontenuto = XMLHelper.inviaRichiestaXml(AUTH_HOST, AUTH_PORT, TIMEOUT_MS, doc);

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

    //Invia i dati anagrafici e le credenziali al server per creare un nuovo account aziendale
    public AuthResponse register(String nome, String cognome, String email, String password){
        try{
            //Unisce nome e cognome in un'unica stringa
            String nomeCompleto = (nome + " " + cognome).trim();

            //Prepara e invia la richiesta XML REGISTER al server
            Document doc = XMLHelper.creaRichiesta("REGISTER",
                    "nomeCompleto", nomeCompleto, "username", email, "password", password);
            Element respcontenuto = XMLHelper.inviaRichiestaXml(AUTH_HOST, AUTH_PORT, TIMEOUT_MS, doc);

            boolean ok = "OK".equalsIgnoreCase(respcontenuto.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respcontenuto, "messaggio");
            return new AuthResponse(ok, msg, nomeCompleto, email, "");
        }catch(Exception e){
            return new AuthResponse(false, "Errore registrazione: " + e.getMessage(), "", email, "");
        }
    }

    //Comunica ad AuthServer di invalidare subito il token di sessione al momento dell'uscita
    public void logout(String token){
        if(token == null || token.isBlank())return;
        try{
            Document doc = XMLHelper.creaRichiesta("LOGOUT", "token", token);
            XMLHelper.inviaRichiestaXml(AUTH_HOST, AUTH_PORT, TIMEOUT_MS, doc);
        }catch(Exception ignored){}
    }
}