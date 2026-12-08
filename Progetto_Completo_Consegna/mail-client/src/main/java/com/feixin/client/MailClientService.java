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

public class MailClientService {

    private static final String OUTBOX_HOST = ClientConfig.get("outbox.host", "100.64.0.12");
    private static final int OUTBOX_PORT = ClientConfig.getInt("outbox.port", 5002);

    private static final String INBOX_HOST = ClientConfig.get("inbox.host", "100.64.0.13");
    private static final int INBOX_PORT = ClientConfig.getInt("inbox.port", 5003);

    private static final int TIMEOUT_MS = ClientConfig.getInt("mail.timeout", 30000);

    public record MailResult(boolean success, String message, List<EmailItem> emails) {}

    public MailResult sendEmail(String token, String sender, String recipient, String subject, String body) {
        return sendEmail(token, sender, recipient, subject, body, List.of());
    }

    public MailResult sendEmail(String token, String sender, String recipient, String subject, String body, List<Allegato> attachments) {
        try {
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "SEND");
            doc.appendChild(root);

            XMLHelper.appendTextElement(doc, root, "token", token);
            XMLHelper.appendTextElement(doc, root, "mittente", sender);
            XMLHelper.appendTextElement(doc, root, "destinatario", recipient);
            XMLHelper.appendTextElement(doc, root, "oggetto", subject);
            XMLHelper.appendTextElement(doc, root, "corpo", body);

            Element attListEl = doc.createElement("allegati");
            if (attachments != null) {
                for (Allegato a : attachments) {
                    Element attEl = doc.createElement("allegato");
                    attEl.setAttribute("nomeFile", a.getNomeFile());
                    attEl.setAttribute("mimeType", a.getMimeType());
                    attEl.setAttribute("dimensioneByte", String.valueOf(a.getDimensioneByte()));
                    attEl.setTextContent(a.getContenutoBase64());
                    attListEl.appendChild(attEl);
                }
            }
            root.appendChild(attListEl);

            String rawResp = sendXml(OUTBOX_HOST, OUTBOX_PORT, XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            Element respRoot = respDoc.getDocumentElement();

            boolean ok = "OK".equalsIgnoreCase(respRoot.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respRoot, "messaggio");
            return new MailResult(ok, msg, List.of());
        } catch (Exception e) {
            return new MailResult(false, "Errore invio messaggio: " + e.getMessage(), List.of());
        }
    }

    public MailResult fetchInbox(String token) {
        return fetchFolder("SYNC_INBOX", token);
    }

    public MailResult fetchSent(String token) {
        return fetchFolder("SYNC_SENT", token);
    }

    public boolean markAsRead(String token, int messageId) {
        try {
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "MARK_READ");
            doc.appendChild(root);
            XMLHelper.appendTextElement(doc, root, "token", token);
            XMLHelper.appendTextElement(doc, root, "idMessaggio", String.valueOf(messageId));

            String rawResp = sendXml(INBOX_HOST, INBOX_PORT, XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            return "OK".equalsIgnoreCase(respDoc.getDocumentElement().getAttribute("stato"));
        } catch (Exception e) {
            return false;
        }
    }

    public boolean deleteMessage(String token, int messageId, boolean isInbox) {
        try {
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
        } catch (Exception e) {
            return false;
        }
    }

    private MailResult fetchFolder(String action, String token) {
        try {
            Document reqDoc = XMLHelper.newDocument();
            Element reqRoot = reqDoc.createElement("richiesta");
            reqRoot.setAttribute("azione", action);
            reqDoc.appendChild(reqRoot);
            XMLHelper.appendTextElement(reqDoc, reqRoot, "token", token);

            String rawResp = sendXml(INBOX_HOST, INBOX_PORT, XMLHelper.documentToSingleLineString(reqDoc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            Element respRoot = respDoc.getDocumentElement();

            if (!"OK".equalsIgnoreCase(respRoot.getAttribute("stato"))) {
                String err = XMLHelper.getTagText(respRoot, "messaggio");
                return new MailResult(false, err.isBlank() ? "Errore sincronizzazione." : err, List.of());
            }

            NodeList msgNodes = respRoot.getElementsByTagName("messaggio");
            List<EmailItem> items = new ArrayList<>();

            for (int i = 0; i < msgNodes.getLength(); i++) {
                Element el = (Element) msgNodes.item(i);
                String idAttr = el.getAttribute("id");
                if (idAttr == null || idAttr.isBlank()) continue;

                int id = Integer.parseInt(idAttr);
                String mittente = XMLHelper.getTagText(el, "mittente");
                String destinatario = XMLHelper.getTagText(el, "destinatario");
                String oggetto = XMLHelper.getTagText(el, "oggetto");
                String corpo = XMLHelper.getTagText(el, "corpo");
                String dataInvio = XMLHelper.getTagText(el, "dataInvio");
                boolean letto = Boolean.parseBoolean(XMLHelper.getTagText(el, "letto"));

                List<Allegato> allegati = new ArrayList<>();
                NodeList attNodes = el.getElementsByTagName("allegato");
                for (int j = 0; j < attNodes.getLength(); j++) {
                    Element attEl = (Element) attNodes.item(j);
                    Allegato a = new Allegato();
                    try {
                        a.setIdAllegato(Integer.parseInt(attEl.getAttribute("id")));
                        a.setDimensioneByte(Long.parseLong(attEl.getAttribute("dimensioneByte")));
                    } catch (NumberFormatException ignored) {}
                    a.setIdMessaggio(id);
                    a.setNomeFile(attEl.getAttribute("nomeFile"));
                    a.setMimeType(attEl.getAttribute("mimeType"));
                    a.setContenutoBase64(attEl.getTextContent().trim());
                    allegati.add(a);
                }

                items.add(new EmailItem(id, mittente, destinatario, oggetto, corpo, dataInvio, letto, allegati));
            }
            return new MailResult(true, "Sincronizzazione completata", items);
        } catch (Exception e) {
            return new MailResult(false, "Errore sincronizzazione: " + e.getMessage(), List.of());
        }
    }

    private String sendXml(String host, int port, String xmlPayload) throws Exception {
        try (Socket socket = SocketFactoryHelper.connectSocket(host, port, TIMEOUT_MS);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            out.println(xmlPayload);
            String response = in.readLine();
            if (response == null || response.isBlank()) {
                return XMLHelper.buildResponseXml(false, "Nessuna risposta dal server (" + host + ":" + port + ").");
            }
            return response;
        }
    }
}