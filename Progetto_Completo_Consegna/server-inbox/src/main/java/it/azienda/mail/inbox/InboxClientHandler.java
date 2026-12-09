package it.azienda.mail.inbox;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.Messaggio;
import it.azienda.mail.common.Utente;
import it.azienda.mail.common.XMLHelper;
import it.azienda.mail.dao.MessaggioDAO;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

/**
 * Gestisce una singola connessione client verso il server Inbox.
 * Valida il token di sessione ed esegue le operazioni richieste tramite XML
 * (sincronizzazione posta, lettura, eliminazione messaggi e lista contatti).
 */
public class InboxClientHandler implements Runnable{

    // Formattatore standard per la data e l'ora di invio dei messaggi
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Socket socket;
    private final SessionDAO sessionDAO;
    private final MessaggioDAO messaggioDAO;
    private final UtenteDAO utenteDAO;

    /**
     * Costruttore dell'handler per le richieste Inbox.
     *
     * @param socket       socket della connessione client
     * @param sessionDAO   DAO per la validazione dei token di sessione
     * @param messaggioDAO DAO per l'accesso ai messaggi sul database
     * @param utenteDAO    DAO per il recupero dell'anagrafica utenti
     */
    public InboxClientHandler(Socket socket, SessionDAO sessionDAO, MessaggioDAO messaggioDAO, UtenteDAO utenteDAO){
        this.socket = socket;
        this.sessionDAO = sessionDAO;
        this.messaggioDAO = messaggioDAO;
        this.utenteDAO = utenteDAO;
    }

    @Override
    public void run(){
        try(Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8)){

            // Imposta un timeout di 30 secondi per evitare connessioni appese
            s.setSoTimeout(30000);

            // Lettura della richiesta XML su singola riga
            String payload = in.readLine();
            if(payload == null || payload.isBlank()){
                out.println(XMLHelper.buildResponseXml(false, "Richiesta XML vuota."));
                return;
            }

            // Parsing sicuro del documento XML ed estrazione di azione e token
            Document doc = XMLHelper.parseSecure(payload);
            Element root = doc.getDocumentElement();
            String azione = root.getAttribute("azione").trim().toUpperCase();
            String token = XMLHelper.getTagText(root, "token");

            // Verifica della validità della sessione utente
            Utente sessionUser = sessionDAO.validaToken(token);
            if(sessionUser == null){
                out.println(XMLHelper.buildResponseXml(false, "Sessione non valida o scaduta."));
                return;
            }

            // Smistamento dell'operazione richiesta dal client
            switch(azione){
                case "SYNC_INBOX" -> {
                    // Recupera e restituisce i messaggi nella posta in arrivo
                    List<Messaggio> inbox = messaggioDAO.getPostaInArrivo(sessionUser.getIdUtente());
                    out.println(serializzaMessaggiXml(inbox));
                }
                case "SYNC_SENT" -> {
                    // Recupera e restituisce i messaggi nella posta inviata
                    List<Messaggio> sent = messaggioDAO.getPostaInviata(sessionUser.getIdUtente());
                    out.println(serializzaMessaggiXml(sent));
                }
                case "MARK_READ" -> {
                    // Segna uno specifico messaggio come già letto
                    int idMsg = Integer.parseInt(XMLHelper.getTagText(root, "idMessaggio"));
                    boolean ok = messaggioDAO.segnaComeLetto(sessionUser.getIdUtente(), idMsg);
                    out.println(XMLHelper.buildResponseXml(ok, ok ? "Messaggio segnato come letto" : "Messaggio non trovato"));
                }
                case "DELETE" -> {
                    // Elimina un messaggio dalla cartella indicata (INBOX o SENT)
                    int idMsg = Integer.parseInt(XMLHelper.getTagText(root, "idMessaggio"));
                    String cartella = XMLHelper.getTagText(root, "cartella");
                    boolean isInbox = "INBOX".equalsIgnoreCase(cartella);
                    boolean ok = messaggioDAO.eliminaMessaggio(sessionUser.getIdUtente(), idMsg, isInbox);
                    out.println(XMLHelper.buildResponseXml(ok, ok ? "Messaggio eliminato" : "Impossibile eliminare il messaggio"));
                }
                case "LIST_CONTACTS" -> {
                    // Restituisce l'elenco di tutti gli utenti attivi nel sistema
                    List<Utente> contatti = utenteDAO.listaUtentiAttivi();
                    out.println(serializzaContattiXml(contatti));
                }
                default -> out.println(XMLHelper.buildResponseXml(false, "Azione non supportata: " + azione));
            }
        }catch(Exception e){
            System.err.println("[InboxClientHandler] Errore: " + e.getMessage());
            try{
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
                out.println(XMLHelper.buildResponseXml(false, "Errore server Inbox: " + e.getMessage()));
            }catch(Exception ignored){}
        }
    }

    /**
     * Converte una lista di messaggi (inclusi gli eventuali allegati in Base64)
     * in una stringa XML su singola riga.
     *
     * @param messaggi lista dei messaggi da serializzare
     * @return risposta XML serializzata
     * @throws Exception in caso di errore nella creazione del documento XML
     */
    private String serializzaMessaggiXml(List<Messaggio> messaggi) throws Exception {
        Document doc = XMLHelper.newDocument();
        Element root = doc.createElement("risposta");
        root.setAttribute("stato", "OK");
        doc.appendChild(root);

        Element listEl = doc.createElement("messaggi");
        root.appendChild(listEl);

        for(Messaggio m : messaggi){
            Element msgEl = doc.createElement("messaggio");
            msgEl.setAttribute("id", String.valueOf(m.getIdMessaggio()));

            // Popolamento dei campi principali del messaggio
            XMLHelper.appendTextElement(doc, msgEl, "mittente", m.getMittente());
            XMLHelper.appendTextElement(doc, msgEl, "destinatario", m.getDestinatario());
            XMLHelper.appendTextElement(doc, msgEl, "oggetto", m.getOggetto());
            XMLHelper.appendTextElement(doc, msgEl, "corpo", m.getCorpoHtml() != null ? m.getCorpoHtml() : "");
            XMLHelper.appendTextElement(doc, msgEl, "dataInvio", m.getDataInvio().format(DATE_FMT));
            XMLHelper.appendTextElement(doc, msgEl, "letto", String.valueOf(m.isLetto()));

            // Serializzazione degli eventuali allegati associati al messaggio
            Element attListEl = doc.createElement("allegati");
            if(m.getAllegati() != null){
                for(Allegato a : m.getAllegati()){
                    Element attEl = doc.createElement("allegato");
                    attEl.setAttribute("id", String.valueOf(a.getIdAllegato()));
                    attEl.setAttribute("nomeFile", a.getNomeFile() != null ? a.getNomeFile() : "allegato");
                    attEl.setAttribute("mimeType", a.getMimeType() != null ? a.getMimeType() : "application/octet-stream");
                    attEl.setAttribute("dimensioneByte", String.valueOf(a.getDimensioneByte()));
                    attEl.setTextContent(a.getContenutoBase64() != null ? a.getContenutoBase64() : "");
                    attListEl.appendChild(attEl);
                }
            }
            msgEl.appendChild(attListEl);
            listEl.appendChild(msgEl);
        }
        return XMLHelper.documentToSingleLineString(doc);
    }

    /**
     * Converte la lista degli utenti attivi in una stringa XML su singola riga.
     *
     * @param contatti lista degli utenti da includere nella rubrica
     * @return risposta XML serializzata
     * @throws Exception in caso di errore nella creazione del documento XML
     */
    private String serializzaContattiXml(List<Utente> contatti) throws Exception {
        Document doc = XMLHelper.newDocument();
        Element root = doc.createElement("risposta");
        root.setAttribute("stato", "OK");
        doc.appendChild(root);

        Element listEl = doc.createElement("contatti");
        root.appendChild(listEl);

        for(Utente u : contatti){
            Element uEl = doc.createElement("utente");
            XMLHelper.appendTextElement(doc, uEl, "username", u.getUsername());
            XMLHelper.appendTextElement(doc, uEl, "nomeCompleto", u.getNomeCompleto());
            listEl.appendChild(uEl);
        }
        return XMLHelper.documentToSingleLineString(doc);
    }
}