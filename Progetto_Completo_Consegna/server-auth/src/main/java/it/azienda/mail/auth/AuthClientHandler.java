package it.azienda.mail.auth;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import it.azienda.mail.common.Utente;
import it.azienda.mail.common.XMLHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

/**
 * Gestore eseguito su un thread dedicato per ogni singolo client che si collega ad AuthServer.
 * Legge la richiesta in formato XML, esegue l'operazione richiesta (login, registrazione,
 * logout o verifica utente) e restituisce la risposta XML al client.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class AuthClientHandler implements Runnable{

    private final Socket socket;
    private final UtenteDAO utenteDAO;
    private final SessionDAO sessionDAO;

    /**
     * Inizializza il gestore con il canale di rete del client e gli oggetti di accesso al database.
     *
     * @param socket connessione di rete accettata dal server
     * @param utenteDAO componente per verificare le password e registrare nuovi account
     * @param sessionDAO componente per creare e annullare i codici di sessione (token)
     */
    public AuthClientHandler(Socket socket, UtenteDAO utenteDAO, SessionDAO sessionDAO){
        this.socket = socket;
        this.utenteDAO = utenteDAO;
        this.sessionDAO = sessionDAO;
    }

    /**
     * Elabora la richiesta XML ricevuta dal client, esegue l'azione corrispondente
     * e invia l'esito prima di chiudere automaticamente la connessione.
     */
    @Override
    public void run(){
        try(Socket s = socket;
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8)){

            //Imposta un tempo massimo di attesa di 5 secondi per evitare connessioni bloccate
            s.setSoTimeout(5000);

            //Legge l'intera richiesta XML inviata dal client su una singola riga di testo UTF-8
            String payload = in.readLine();
            if(payload == null || payload.isBlank()){
                out.println(XMLHelper.buildResponseXml(false, "Richiesta vuota."));
                return;
            }

            //Analizza il testo XML in sicurezza (bloccando entita' esterne) e legge l'operazione richiesta
            Document doc = XMLHelper.parseSecure(payload);
            Element root = doc.getDocumentElement();
            String azione = root.getAttribute("azione").trim().toUpperCase();

            switch(azione){
                case "LOGIN" ->{
                    //Recupera username (normalizzato in minuscolo) e password dai tag XML
                    String username = XMLHelper.getTagText(root, "username").toLowerCase();
                    String password = XMLHelper.getTagText(root, "password");

                    if(username.isBlank() || password.isBlank()){
                        out.println(XMLHelper.buildResponseXml(false, "Username e password obbligatori."));
                        return;
                    }

                    //Controlla su MySQL che la password corrisponda all'impronta cifrata salvata (hash PBKDF2)
                    Utente utente = utenteDAO.autentica(username, password);
                    if(utente == null){
                        out.println(XMLHelper.buildResponseXml(false, "Credenziali non valide o account disabilitato."));
                        return;
                    }

                    //Genera un codice di sessione univoco (token UUID) valido 8 ore e prepara la risposta XML
                    String token = sessionDAO.creaSessione(utente.getIdUtente());
                    Document resp = XMLHelper.newDocument();
                    Element respRoot = resp.createElement("risposta");
                    respRoot.setAttribute("stato", "OK");
                    resp.appendChild(respRoot);

                    XMLHelper.appendTextElement(resp, respRoot, "messaggio", "Accesso effettuato");
                    XMLHelper.appendTextElement(resp, respRoot, "nomeCompleto", utente.getNomeCompleto());
                    XMLHelper.appendTextElement(resp, respRoot, "username", utente.getUsername());
                    XMLHelper.appendTextElement(resp, respRoot, "token", token);

                    out.println(XMLHelper.documentToSingleLineString(resp));
                }
                case "REGISTER" ->{
                    //Legge nome completo, indirizzo email aziendale e password scelti dal nuovo utente
                    String nomeCompleto = XMLHelper.getTagText(root, "nomeCompleto");
                    String username = XMLHelper.getTagText(root, "username").toLowerCase();
                    String password = XMLHelper.getTagText(root, "password");

                    //Valida i dati e salva il nuovo account su MySQL proteggendo la password con salt casuale
                    String esito = utenteDAO.registraUtente(nomeCompleto, username, password);
                    boolean ok = esito.startsWith("OK|");
                    String msg = esito.contains("|") ? esito.split("\\|", 2)[1] : esito;
                    out.println(XMLHelper.buildResponseXml(ok, msg));
                }
                case "LOGOUT" ->{
                    //Annulla subito sul database il token di sessione cosi' non puo' piu' essere riutilizzato
                    String token = XMLHelper.getTagText(root, "token");
                    sessionDAO.invalidaToken(token);
                    out.println(XMLHelper.buildResponseXml(true, "Sessione chiusa correttamente."));
                }
                case "CHECK_USER" ->{
                    //Controlla se l'indirizzo email aziendale risulta gia' registrato nel database
                    String username = XMLHelper.getTagText(root, "username").toLowerCase();
                    boolean exists = utenteDAO.esisteUsername(username);
                    out.println(XMLHelper.buildResponseXml(exists, exists ? "Utente esistente" : "Utente inesistente"));
                }
                default -> out.println(XMLHelper.buildResponseXml(false, "Azione non supportata: " + azione));
            }
        }catch(Exception e){
            System.err.println("[AuthClientHandler] Errore: " + e.getMessage());
        }
    }
}
