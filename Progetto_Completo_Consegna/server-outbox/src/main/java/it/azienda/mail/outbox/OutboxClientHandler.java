package it.azienda.mail.outbox;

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

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.Messaggio;
import it.azienda.mail.common.Utente;
import it.azienda.mail.common.XMLHelper;
import it.azienda.mail.dao.MessaggioDAO;
import it.azienda.mail.dao.SessionDAO;

/**
 * Gestisce l'invio di nuovi messaggi di posta elettronica lato server Outbox.
 * Verifica la validità della sessione, applica controlli anti-spoofing sul mittente,
 * estrae eventuali allegati Base64 e salva il messaggio sul database.
 */
public class OutboxClientHandler implements Runnable {

    private final Socket socket;
    private final SessionDAO sessionDAO;
    private final MessaggioDAO messaggioDAO;

    /**
     * Costruttore dell'handler per le richieste Outbox.
     *
     * @param socket       socket della connessione client
     * @param sessionDAO   DAO per la verifica dei token di sessione
     * @param messaggioDAO DAO per il salvataggio dei messaggi
     */
    public OutboxClientHandler(Socket socket, SessionDAO sessionDAO, MessaggioDAO messaggioDAO){
        this.socket = socket;
        this.sessionDAO = sessionDAO;
        this.messaggioDAO = messaggioDAO;
    }

    @Override
    public void run(){
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8)){

            // Imposta timeout di lettura a 30 secondi
            s.setSoTimeout(30000);

            // Lettura del payload XML inviato dal client
            String xmlPayload = in.readLine();
            if(xmlPayload == null || xmlPayload.isBlank()){
                out.println(XMLHelper.buildResponseXml(false, "Richiesta XML vuota."));
                return;
            }

            // Parsing sicuro del documento XML ed estrazione dei campi del messaggio
            Document doc = XMLHelper.parseSecure(xmlPayload);
            Element root = doc.getDocumentElement();

            String token = XMLHelper.getTagText(root, "token");
            String mittente = XMLHelper.getTagText(root, "mittente").toLowerCase();
            String destinatario = XMLHelper.getTagText(root, "destinatario").toLowerCase();
            String oggetto = XMLHelper.getTagText(root, "oggetto");
            String corpo = XMLHelper.getTagText(root, "corpo");

            // 1. Validazione token UUID
            Utente sessionUser = sessionDAO.validaToken(token);
            if(sessionUser == null){
                out.println(XMLHelper.buildResponseXml(false, "Sessione non valida o scaduta. Effettua nuovamente il login."));
                return;
            }

            // 2. Controllo anti-spoofing sul mittente
            if(!sessionUser.getUsername().equalsIgnoreCase(mittente)){
                out.println(XMLHelper.buildResponseXml(false, "Anti-spoofing: il mittente non corrisponde all'utente autenticato."));
                return;
            }

            // 3. Estrazione degli eventuali allegati codificati in Base64
            List<Allegato> allegati = new ArrayList<>();
            NodeList attNodes = root.getElementsByTagName("allegato");
            for(int i = 0; i < attNodes.getLength(); i++){
                Element attEl = (Element) attNodes.item(i);
                String nomeFile = attEl.getAttribute("nomeFile");
                String mimeType = attEl.getAttribute("mimeType");
                long dim = 0L;
                try{
                    dim = Long.parseLong(attEl.getAttribute("dimensioneByte"));
                }catch(NumberFormatException ignored){}
                String b64 = attEl.getTextContent().trim();
                if(!nomeFile.isBlank() && !b64.isBlank()){
                    allegati.add(new Allegato(
                            nomeFile,
                            mimeType.isBlank() ? "application/octet-stream" : mimeType,
                            b64,
                            dim > 0 ? dim : b64.length()
                    ));
                }
            }

            // Verifica dei campi obbligatori prima dell'invio
            if(destinatario.isBlank() || oggetto.isBlank() || (corpo.isBlank() && allegati.isEmpty())){
                out.println(XMLHelper.buildResponseXml(false, "Destinatario, oggetto e testo (o almeno un allegato) sono obbligatori."));
                return;
            }

            // 4. Salvataggio transazionale su MySQL
            Messaggio msg = new Messaggio(sessionUser.getUsername(), destinatario, oggetto, corpo);
            msg.setAllegati(allegati);

            String esito = messaggioDAO.salvaMessaggio(
                    sessionUser.getIdUtente(),
                    msg.getDestinatario(),
                    msg.getOggetto(),
                    msg.getCorpoHtml(),
                    msg.getAllegati()
            );

            // Invio dell'esito dell'operazione al client
            boolean ok = esito.startsWith("OK|");
            String respMsg = esito.contains("|") ? esito.split("\\|", 2)[1] : esito;
            out.println(XMLHelper.buildResponseXml(ok, respMsg));

        }catch(Exception e){
            System.err.println("[OutboxClientHandler] Errore: " + e.getMessage());
            try{
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
                out.println(XMLHelper.buildResponseXml(false, "Errore server Outbox: " + e.getMessage()));
            } catch (Exception ignored){}
        }
    }
}