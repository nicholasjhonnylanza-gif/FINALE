package com.feixin.client;

import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.feixin.client.SessionContext.EmailItem;

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.AllegatoHelper;
import it.azienda.mail.common.XMLHelper;

//Servizio di rete del client dedicato allo scambio e alla gestione delle email.
//Comunica con server-outbox (porta 5002) per spedire messaggi e allegati, e con
//server-inbox (porta 5003) per scaricare le cartelle, segnare messaggi letti o eliminarli
public class MailClientService{

    //Indirizzo e porta del microservizio Outbox (invio posta)
    private static final String OUTBOX_HOST = ClientConfig.get("outbox.host", "100.64.0.12");
    private static final int OUTBOX_PORT = ClientConfig.getInt("outbox.port", 5002);

    //Indirizzo e porta del microservizio Inbox (ricezione e gestione cartelle)
    private static final String INBOX_HOST = ClientConfig.get("inbox.host", "100.64.0.13");
    private static final int INBOX_PORT = ClientConfig.getInt("inbox.port", 5003);

    //Timeout di rete esteso (30 secondi) per supportare allegati fino a 20 MB
    private static final int TIMEOUT_MS = ClientConfig.getInt("mail.timeout", 30000);

    //Risultato restituito dalle operazioni di invio o sincronizzazione della posta
    public record MailResult(boolean success, String message, List<EmailItem> emails){}

    //Spedisce un messaggio di posta elettronica senza file allegati
    public MailResult sendEmail(String token, String sender, String recipient, String subject, String body){
        return sendEmail(token, sender, recipient, subject, body, List.of());
    }

    //Spedisce un messaggio di posta elettronica completo di eventuali file allegati codificati in Base64
    public MailResult sendEmail(String token, String sender, String recipient, String subject, String body, List<Allegato> attachments){
        try{
            //Crea il documento XML con azione SEND e inserisce intestazioni e testo
            Document doc = XMLHelper.creaRichiesta("SEND",
                    "token", token, "mittente", sender, "destinatario", recipient, "oggetto", subject, "corpo", body);

            //Trasforma ogni file allegato in tag XML con metadati e contenuto Base64
            Element attListEl = doc.createElement("allegati");
            if(attachments != null){
                for(Allegato a : attachments)attListEl.appendChild(AllegatoHelper.toXmlElement(doc, a));
            }
            doc.getDocumentElement().appendChild(attListEl);

            //Invia il pacchetto XML a server-outbox e verifica la risposta
            Element rispostaRoot = XMLHelper.inviaRichiestaXml(OUTBOX_HOST, OUTBOX_PORT, TIMEOUT_MS, doc);
            boolean ok = "OK".equalsIgnoreCase(rispostaRoot.getAttribute("stato"));
            String msg = XMLHelper.getTagText(rispostaRoot, "messaggio");
            return new MailResult(ok, msg, List.of());
        }catch(Exception e){
            return new MailResult(false, "Errore invio messaggio: " + e.getMessage(), List.of());
        }
    }

    //Scarica dal server l'elenco aggiornato dei messaggi ricevuti (Posta in arrivo)
    public MailResult fetchInbox(String token){
        return fetchFolder("SYNC_INBOX", token);
    }

    //Scarica dal server l'elenco aggiornato dei messaggi spediti (Posta inviata)
    public MailResult fetchSent(String token){
        return fetchFolder("SYNC_SENT", token);
    }

    //Segnala a server-inbox che un messaggio ricevuto e' stato aperto e letto dall'utente
    public boolean markAsRead(String token, int messageId){
        try{
            Document doc = XMLHelper.creaRichiesta("MARK_READ",
                    "token", token, "idMessaggio", String.valueOf(messageId));
            Element rispostaRoot = XMLHelper.inviaRichiestaXml(INBOX_HOST, INBOX_PORT, TIMEOUT_MS, doc);
            return "OK".equalsIgnoreCase(rispostaRoot.getAttribute("stato"));
        }catch(Exception e){
            return false;
        }
    }

    //Richiede a server-inbox l'eliminazione di un messaggio dalla cartella indicata
    public boolean deleteMessage(String token, int messageId, boolean isInbox){
        try{
            Document doc = XMLHelper.creaRichiesta("DELETE",
                    "token", token, "idMessaggio", String.valueOf(messageId), "cartella", isInbox ? "INBOX" : "SENT");
            Element rispostaRoot = XMLHelper.inviaRichiestaXml(INBOX_HOST, INBOX_PORT, TIMEOUT_MS, doc);
            return "OK".equalsIgnoreCase(rispostaRoot.getAttribute("stato"));
        }catch(Exception e){
            return false;
        }
    }

    //Interroga server-inbox (SYNC_INBOX o SYNC_SENT) e ricostruisce la lista completa con allegati
    private MailResult fetchFolder(String action, String token){
        try{
            //Contatta server-inbox e verifica che la risposta abbia stato OK
            Document doc = XMLHelper.creaRichiesta(action, "token", token);
            Element rispostaRoot = XMLHelper.inviaRichiestaXml(INBOX_HOST, INBOX_PORT, TIMEOUT_MS, doc);

            if(!"OK".equalsIgnoreCase(rispostaRoot.getAttribute("stato"))){
                String err = XMLHelper.getTagText(rispostaRoot, "messaggio");
                return new MailResult(false, err.isBlank() ? "Errore sincronizzazione." : err, List.of());
            }

            //Scorre tutti i <messaggio> presenti nella risposta XML
            NodeList msgNodes = rispostaRoot.getElementsByTagName("messaggio");
            List<EmailItem> items = new ArrayList<>();

            for(int i = 0; i < msgNodes.getLength(); i++){
                Element el = (Element)msgNodes.item(i);
                String idAttr = el.getAttribute("id");
                if(idAttr == null || idAttr.isBlank())continue;

                int id = Integer.parseInt(idAttr);
                String mittente = XMLHelper.getTagText(el, "mittente");
                String destinatario = XMLHelper.getTagText(el, "destinatario");
                String oggetto = XMLHelper.getTagText(el, "oggetto");
                String corpo = XMLHelper.getTagText(el, "corpo");
                String dataInvio = XMLHelper.getTagText(el, "dataInvio");
                boolean letto = Boolean.parseBoolean(XMLHelper.getTagText(el, "letto"));

                //Estrae eventuali allegati associati al singolo messaggio
                List<Allegato> allegati = new ArrayList<>();
                NodeList allegatoMessaggio = el.getElementsByTagName("allegato");
                for(int j = 0; j < allegatoMessaggio.getLength(); j++){
                    allegati.add(AllegatoHelper.fromXmlElement((Element)allegatoMessaggio.item(j), id));
                }

                items.add(new EmailItem(id, mittente, destinatario, oggetto, corpo, dataInvio, letto, allegati));
            }
            return new MailResult(true, "Sincronizzazione completata", items);
        }catch(Exception e){
            return new MailResult(false, "Errore sincronizzazione: " + e.getMessage(), List.of());
        }
    }
}