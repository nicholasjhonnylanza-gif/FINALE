package com.feixin.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.feixin.client.SessionContext.EmailItem;

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.common.XMLHelper;

/**
 * Servizio di rete del client dedicato allo scambio e alla gestione delle email.
 * Comunica con server-outbox (porta 5002) per spedire messaggi e allegati, e con
 * server-inbox (porta 5003) per scaricare le cartelle, segnare messaggi letti o eliminarli.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class MailClientService{

    //Indirizzo e porta del microservizio Outbox (invio posta)
    private static final String OUTBOX_HOST = ClientConfig.get("outbox.host", "100.64.0.12");
    private static final int OUTBOX_PORT = ClientConfig.getInt("outbox.port", 5002);

    //Indirizzo e porta del microservizio Inbox (ricezione e gestione cartelle)
    private static final String INBOX_HOST = ClientConfig.get("inbox.host", "100.64.0.13");
    private static final int INBOX_PORT = ClientConfig.getInt("inbox.port", 5003);

    //Timeout di rete esteso (30 secondi) per supportare allegati fino a 20 MB
    private static final int TIMEOUT_MS = ClientConfig.getInt("mail.timeout", 30000);

    /**
     * Risultato restituito dalle operazioni di invio o sincronizzazione della posta.
     *
     * @param success true se l'operazione e' andata a buon fine
     * @param message descrizione dell'esito o eventuale messaggio di errore
     * @param emails elenco dei messaggi scaricati dal server (vuoto in caso di invio)
     */
    public record MailResult(boolean success, String message, List<EmailItem> emails){}

    /**
     * Spedisce un messaggio di posta elettronica senza file allegati.
     */
    public MailResult sendEmail(String token, String sender, String recipient, String subject, String body){
        return sendEmail(token, sender, recipient, subject, body, List.of());
}

    /**
     * Spedisce un messaggio di posta elettronica completo di eventuali file allegati
     * codificati in Base64 verso server-outbox.
     *
     * @param token codice di sessione dell'utente mittente
     * @param sender indirizzo email del mittente
     * @param recipient indirizzo email del destinatario
     * @param subject oggetto dell'email
     * @param body testo del messaggio
     * @param attachments lista di allegati da includere nel payload XML
     * @return risultato dell'operazione di invio
     */
    public MailResult sendEmail(String token, String sender, String recipient, String subject, String body, List<Allegato> attachments){
        try{
            //Crea il documento XML con azione SEND e inserisce intestazioni e testo
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "SEND");
            doc.appendChild(root);

            XMLHelper.appendTextElement(doc, root, "token", token);
            XMLHelper.appendTextElement(doc, root, "mittente", sender);
            XMLHelper.appendTextElement(doc, root, "destinatario", recipient);
            XMLHelper.appendTextElement(doc, root, "oggetto", subject);
            XMLHelper.appendTextElement(doc, root, "corpo", body);

            //Serializza ogni file allegato come nodo XML con metadati e contenuto Base64
            Element attListEl = doc.createElement("allegati");
            if(attachments != null){
                for(Allegato a : attachments){
                    Element attEl = doc.createElement("allegato");
                    attEl.setAttribute("nomeFile", a.getNomeFile());
                    attEl.setAttribute("mimeType", a.getMimeType());
                    attEl.setAttribute("dimensioneByte", String.valueOf(a.getDimensioneByte()));
                    attEl.setTextContent(a.getContenutoBase64());
                    attListEl.appendChild(attEl);
}
}
            root.appendChild(attListEl);

            //Invia il pacchetto XML a server-outbox e verifica la risposta
            String rawResp = sendXml(OUTBOX_HOST, OUTBOX_PORT, XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            Element respRoot = respDoc.getDocumentElement();

            boolean ok = "OK".equalsIgnoreCase(respRoot.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respRoot, "messaggio");
            return new MailResult(ok, msg, List.of());
}catch(Exception e){
            return new MailResult(false, "Errore invio messaggio: " + e.getMessage(), List.of());
}
}

    /**
     * Scarica dal server l'elenco aggiornato dei messaggi ricevuti (Posta in arrivo).
     *
     * @param token codice di sessione attivo
     * @return risultato contenente la lista dei messaggi ricevuti
     */
    public MailResult fetchInbox(String token){
        return fetchFolder("SYNC_INBOX", token);
}

    /**
     * Scarica dal server l'elenco aggiornato dei messaggi spediti (Posta inviata).
     *
     * @param token codice di sessione attivo
     * @return risultato contenente la lista dei messaggi inviati
     */
    public MailResult fetchSent(String token){
        return fetchFolder("SYNC_SENT", token);
}

    /**
     * Segnala a server-inbox che un messaggio ricevuto e' stato aperto e letto dall'utente.
     *
     * @param token codice di sessione attivo
     * @param messageId identificativo numerico del messaggio letto
     * @return true se il server ha aggiornato lo stato sul database
     */
    public boolean markAsRead(String token, int messageId){
        try{
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "MARK_READ");
            doc.appendChild(root);
            XMLHelper.appendTextElement(doc, root, "token", token);
            XMLHelper.appendTextElement(doc, root, "idMessaggio", String.valueOf(messageId));

            String rawResp = sendXml(INBOX_HOST, INBOX_PORT, XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            return "OK".equalsIgnoreCase(respDoc.getDocumentElement().getAttribute("stato"));
}catch(Exception e){
            return false;
}
}

    /**
     * Richiede a server-inbox l'eliminazione logica di un messaggio dalla cartella indicata.
     *
     * @param token codice di sessione attivo
     * @param messageId identificativo numerico del messaggio da eliminare
     * @param isInbox true se il messaggio appartiene a Posta in arrivo, false se a Posta inviata
     * @return true se il server conferma l'eliminazione
     */
    public boolean deleteMessage(String token, int messageId, boolean isInbox){
        try{
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "DELETE");
            doc.appendChild(root);
            XMLHelper.appendTextElement(doc, root, "token", token);
            XMLHelper.appendTextElement(doc, root, "idMessaggio", String.valueOf(messageId));
            XMLHelper.appendTextElement(doc, root, "cartella", isInbox ? "INBOX" : "SENT");

            String rawResp = sendXml(INBOX_HOST, INBOX_PORT, XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            return "OK".equalsIgnoreCase(respDoc.getDocumentElement().getAttribute("stato"));
}catch(Exception e){
            return false;
}
}

    /**
     * Metodo interno condiviso che interroga server-inbox (SYNC_INBOX o SYNC_SENT)
     * e ricostruisce la lista completa di EmailItem con i rispettivi allegati.
     *
     * @param action comando XML da inviare ("SYNC_INBOX" oppure "SYNC_SENT")
     * @param token codice di sessione attivo
     * @return risultato della sincronizzazione con la lista dei messaggi
     */
    private MailResult fetchFolder(String action, String token){
        try{
            Document reqDoc = XMLHelper.newDocument();
            Element reqRoot = reqDoc.createElement("richiesta");
            reqRoot.setAttribute("azione", action);
            reqDoc.appendChild(reqRoot);
            XMLHelper.appendTextElement(reqDoc, reqRoot, "token", token);

            //Contatta server-inbox e verifica che la risposta abbia stato OK
            String rawResp = sendXml(INBOX_HOST, INBOX_PORT, XMLHelper.documentToSingleLineString(reqDoc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            Element respRoot = respDoc.getDocumentElement();

            if(!"OK".equalsIgnoreCase(respRoot.getAttribute("stato"))){
                String err = XMLHelper.getTagText(respRoot, "messaggio");
                return new MailResult(false, err.isBlank() ? "Errore sincronizzazione." : err, List.of());
}

            //Scorre tutti i nodi <messaggio> presenti nella risposta XML
            NodeList msgNodes = respRoot.getElementsByTagName("messaggio");
            List<EmailItem> items = new ArrayList<>();

            for(int i = 0; i < msgNodes.getLength(); i++){
                Element el =(Element)msgNodes.item(i);
                String idAttr = el.getAttribute("id");
                if(idAttr == null || idAttr.isBlank()) continue;

                int id = Integer.parseInt(idAttr);
                String mittente = XMLHelper.getTagText(el, "mittente");
                String destinatario = XMLHelper.getTagText(el, "destinatario");
                String oggetto = XMLHelper.getTagText(el, "oggetto");
                String corpo = XMLHelper.getTagText(el, "corpo");
                String dataInvio = XMLHelper.getTagText(el, "dataInvio");
                boolean letto = Boolean.parseBoolean(XMLHelper.getTagText(el, "letto"));

                //Estrae eventuali allegati associati al singolo messaggio
                List<Allegato> allegati = new ArrayList<>();
                NodeList attNodes = el.getElementsByTagName("allegato");
                for(int j = 0; j < attNodes.getLength(); j++){
                    Element attEl =(Element)attNodes.item(j);
                    Allegato a = new Allegato();
                    try{
                        a.setIdAllegato(Integer.parseInt(attEl.getAttribute("id")));
                        a.setDimensioneByte(Long.parseLong(attEl.getAttribute("dimensioneByte")));
}catch(NumberFormatException ignored){}
                    a.setIdMessaggio(id);
                    a.setNomeFile(attEl.getAttribute("nomeFile"));
                    a.setMimeType(attEl.getAttribute("mimeType"));
                    a.setContenutoBase64(attEl.getTextContent().trim());
                    allegati.add(a);
}

                items.add(new EmailItem(id, mittente, destinatario, oggetto, corpo, dataInvio, letto, allegati));
}
            return new MailResult(true, "Sincronizzazione completata", items);
}catch(Exception e){
            return new MailResult(false, "Errore sincronizzazione: " + e.getMessage(), List.of());
}
}

    /**
     * Apre un socket TCP/TLSv1.3 verso l'host e la porta specificati, invia il payload XML
     * su una singola riga e legge la risposta del server.
     *
     * @param host indirizzo IP o hostname del server di destinazione
     * @param port porta TCP del servizio
     * @param xmlPayload richiesta XML serializzata su singola riga
     * @return stringa XML restituita dal server
     * @throws Exception se la connessione fallisce o scade il timeout
     */
    private String sendXml(String host, int port, String xmlPayload) throws Exception{
        try(Socket socket = SocketFactoryHelper.connectSocket(host, port, TIMEOUT_MS);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))){

            out.println(xmlPayload);
            String response = in.readLine();
            if(response == null || response.isBlank()){
                return XMLHelper.buildResponseXml(false, "Nessuna risposta dal server (" + host + ":" + port + ").");
}
            return response;
}
}
}
