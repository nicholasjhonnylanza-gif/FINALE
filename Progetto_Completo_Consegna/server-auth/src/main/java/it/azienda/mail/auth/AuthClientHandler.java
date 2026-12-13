package it.azienda.mail.auth;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.w3c.dom.Element;

import it.azienda.mail.common.Utente;
import it.azienda.mail.common.XMLHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

//Gestisce la singola connessione di un client verso il server di autenticazione.
//Legge il comando XML ricevuto, esegue l'operazione richiesta sul database e risponde in XML
public class AuthClientHandler implements Runnable{

    //Socket del client collegato e oggetti DAO per interrogare utenti e sessioni su MySQL
    private final Socket connessione;
    private final UtenteDAO archivioUtenti;
    private final SessionDAO archivioSessioni;

    //Salva il socket e i riferimenti agli archivi database passati dal server principale
    public AuthClientHandler(Socket socket, UtenteDAO utenteDAO, SessionDAO sessionDAO){
        this.connessione = socket;
        this.archivioUtenti = utenteDAO;
        this.archivioSessioni = sessionDAO;
    }

    //Metodo eseguito dal thread dedicato: legge la richiesta XML del client e smista l'azione
    @Override
    public void run(){
        //Apre gli stream di lettura/scrittura in UTF-8 chiudendo tutto in automatico a fine blocco
        try(Socket canale = connessione;
            BufferedReader lettore = new BufferedReader(new InputStreamReader(canale.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter scrittore = new PrintWriter(canale.getOutputStream(), true, StandardCharsets.UTF_8)){

            //Imposta un tempo massimo di attesa di 5 secondi per evitare connessioni bloccate
            canale.setSoTimeout(5000);

            //Legge la riga XML inviata dal client e controlla che non sia vuota
            String richiestaTesto = lettore.readLine();
            if(richiestaTesto == null || richiestaTesto.isBlank()){
                scrittore.println(XMLHelper.buildResponseXml(false, "Richiesta vuota."));
                return;
            }

            //Analizza in sicurezza l'XML e legge l'attributo "azione" del tag <richiesta>
            Element radice = XMLHelper.parseSecure(richiestaTesto).getDocumentElement();
            String azione = radice.getAttribute("azione").trim().toUpperCase();

            //Chiama il metodo corrispondente all'operazione richiesta dal client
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

    //Verifica email e password nel database; se corretti genera un token di sessione
    private void gestisciAccesso(Element radice, PrintWriter scrittore)throws Exception{
        String utente = XMLHelper.getTagText(radice, "username").toLowerCase();
        String password = XMLHelper.getTagText(radice, "password");

        //Blocca subito la richiesta se mancano username o password
        if(utente.isBlank() || password.isBlank()){
            scrittore.println(XMLHelper.buildResponseXml(false, "Username e password obbligatori."));
            return;
        }

        //Controlla le credenziali nel database tramite UtenteDAO
        Utente datiUtente = archivioUtenti.autentica(utente, password);
        if(datiUtente == null){
            scrittore.println(XMLHelper.buildResponseXml(false, "Credenziali non valide o account disabilitato."));
            return;
        }

        //Crea una nuova sessione attiva nel database e invia i dati dell'utente al client
        String codiceSessione = archivioSessioni.creaSessione(datiUtente.getIdUtente());
        scrittore.println(XMLHelper.buildResponseXml(true, "Accesso effettuato",
                "nomeCompleto", datiUtente.getNomeCompleto(),
                "username", datiUtente.getUsername(),
                "token", codiceSessione));
    }

    //Crea un nuovo account aziendale nel database e invia al client l'esito dell'operazione
    private void gestisciRegistrazione(Element radice, PrintWriter scrittore){
        String nomeCompleto = XMLHelper.getTagText(radice, "nomeCompleto");
        String utente = XMLHelper.getTagText(radice, "username").toLowerCase();
        String password = XMLHelper.getTagText(radice, "password");

        //Salva l'utente nel database: il DAO restituisce una stringa nel formato "OK|messaggio" o "ERR|messaggio"
        String esito = archivioUtenti.registraUtente(nomeCompleto, utente, password);
        boolean riuscito = esito.startsWith("OK|");
        String messaggio = esito.contains("|") ? esito.split("\\|", 2)[1] : esito;
        scrittore.println(XMLHelper.buildResponseXml(riuscito, messaggio));
    }

    //Invalida nel database il token di sessione quando l'utente fa logout dal client
    private void gestisciUscita(Element radice, PrintWriter scrittore){
        String codiceSessione = XMLHelper.getTagText(radice, "token");
        archivioSessioni.invalidaToken(codiceSessione);
        scrittore.println(XMLHelper.buildResponseXml(true, "Sessione chiusa correttamente."));
    }

    //Controlla nel database se un indirizzo email aziendale esiste gia'
    private void gestisciControlloUtente(Element radice, PrintWriter scrittore){
        String utente = XMLHelper.getTagText(radice, "username").toLowerCase();
        boolean esiste = archivioUtenti.esisteUsername(utente);
        scrittore.println(XMLHelper.buildResponseXml(esiste, esiste ? "Utente esistente" : "Utente inesistente"));
    }
}