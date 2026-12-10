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
 * Gestisce ogni client collegato al server di autenticazione.
 * Legge la richiesta XML, esegue login, registrazione, logout o verifica utente
 * e invia la risposta XML al client.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class AuthClientHandler implements Runnable{

    private final Socket connessione;
    private final UtenteDAO archivioUtenti;
    private final SessionDAO archivioSessioni;

    /** Inizializza il gestore con il canale di rete e gli oggetti di accesso ai dati. */
    public AuthClientHandler(Socket socket, UtenteDAO utenteDAO, SessionDAO sessionDAO){
        this.connessione = socket;
        this.archivioUtenti = utenteDAO;
        this.archivioSessioni = sessionDAO;
    }

    /** Legge la richiesta del client e smista l'operazione da eseguire. */
    @Override
    public void run(){
        try(Socket canale = connessione;
            BufferedReader lettore = new BufferedReader(new InputStreamReader(canale.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter scrittore = new PrintWriter(canale.getOutputStream(), true, StandardCharsets.UTF_8)){

            canale.setSoTimeout(5000);

            String richiestaTesto = lettore.readLine();
            if(richiestaTesto == null || richiestaTesto.isBlank()){
                scrittore.println(XMLHelper.buildResponseXml(false, "Richiesta vuota."));
                return;
            }

            Document documento = XMLHelper.parseSecure(richiestaTesto);
            Element radice = documento.getDocumentElement();
            String azione = radice.getAttribute("azione").trim().toUpperCase();

            switch(azione){
                case "LOGIN" -> gestisciAccesso(radice, scrittore);
                case "REGISTER" -> gestisciRegistrazione(radice, scrittore);
                case "LOGOUT" -> gestisciUscita(radice, scrittore);
                case "CHECK_USER" -> gestisciControlloUtente(radice, scrittore);
                default -> scrittore.println(XMLHelper.buildResponseXml(false, "Azione non supportata: " + azione));
            }
        }catch(Exception errore){
            System.err.println("[AuthClientHandler] Errore: " + errore.getMessage());
        }
    }

    /** Controlla le credenziali e invia i dati dell'utente con il codice di sessione. */
    private void gestisciAccesso(Element radice, PrintWriter scrittore)throws Exception{
        String utente = XMLHelper.getTagText(radice, "username").toLowerCase();
        String password = XMLHelper.getTagText(radice, "password");

        if(utente.isBlank()|| password.isBlank()){
            scrittore.println(XMLHelper.buildResponseXml(false, "Username e password obbligatori."));
            return;
        }

        Utente datiUtente = archivioUtenti.autentica(utente, password);
        if(datiUtente == null){
            scrittore.println(XMLHelper.buildResponseXml(false, "Credenziali non valide o account disabilitato."));
            return;
        }

        String codiceSessione = archivioSessioni.creaSessione(datiUtente.getIdUtente());
        Document risposta = XMLHelper.newDocument();
        Element radiceRisposta = risposta.createElement("risposta");
        radiceRisposta.setAttribute("stato", "OK");
        risposta.appendChild(radiceRisposta);

        XMLHelper.appendTextElement(risposta, radiceRisposta, "messaggio", "Accesso effettuato");
        XMLHelper.appendTextElement(risposta, radiceRisposta, "nomeCompleto", datiUtente.getNomeCompleto());
        XMLHelper.appendTextElement(risposta, radiceRisposta, "username", datiUtente.getUsername());
        XMLHelper.appendTextElement(risposta, radiceRisposta, "token", codiceSessione);

        scrittore.println(XMLHelper.documentToSingleLineString(risposta));
    }

    /** Registra un nuovo utente nel database e restituisce l'esito. */
    private void gestisciRegistrazione(Element radice, PrintWriter scrittore){
        String nomeCompleto = XMLHelper.getTagText(radice, "nomeCompleto");
        String utente = XMLHelper.getTagText(radice, "username").toLowerCase();
        String password = XMLHelper.getTagText(radice, "password");

        String esito = archivioUtenti.registraUtente(nomeCompleto, utente, password);
        boolean riuscito = esito.startsWith("OK|");
        String messaggio = esito.contains("|")? esito.split("\\|", 2)[1] : esito;
        scrittore.println(XMLHelper.buildResponseXml(riuscito, messaggio));
    }

    /** Annulla il codice di sessione al momento della disconnessione. */
    private void gestisciUscita(Element radice, PrintWriter scrittore){
        String codiceSessione = XMLHelper.getTagText(radice, "token");
        archivioSessioni.invalidaToken(codiceSessione);
        scrittore.println(XMLHelper.buildResponseXml(true, "Sessione chiusa correttamente."));
    }

    /** Verifica se un indirizzo email aziendale esiste gia' nel database. */
    private void gestisciControlloUtente(Element radice, PrintWriter scrittore){
        String utente = XMLHelper.getTagText(radice, "username").toLowerCase();
        boolean esiste = archivioUtenti.esisteUsername(utente);
        scrittore.println(XMLHelper.buildResponseXml(esiste, esiste ? "Utente esistente" : "Utente inesistente"));
    }
}