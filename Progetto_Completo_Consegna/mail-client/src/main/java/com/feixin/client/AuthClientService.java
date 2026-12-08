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

public class AuthClientService {

    private static final String AUTH_HOST = ClientConfig.get("auth.host", "100.64.0.11");
    private static final int AUTH_PORT = ClientConfig.getInt("auth.port", 5001);
    private static final int TIMEOUT_MS = ClientConfig.getInt("auth.timeout", 5000);

    public record AuthResponse(boolean success, String message, String fullName, String email, String token) {}

    public AuthResponse login(String email, String password) {
        try {
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "LOGIN");
            doc.appendChild(root);

            XMLHelper.appendTextElement(doc, root, "username", email);
            XMLHelper.appendTextElement(doc, root, "password", password);

            String rawResp = sendXml(XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            Element respRoot = respDoc.getDocumentElement();

            boolean ok = "OK".equalsIgnoreCase(respRoot.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respRoot, "messaggio");
            if (ok) {
                String fullName = XMLHelper.getTagText(respRoot, "nomeCompleto");
                String username = XMLHelper.getTagText(respRoot, "username");
                String token = XMLHelper.getTagText(respRoot, "token");
                return new AuthResponse(true, msg, fullName, username.isBlank() ? email : username, token);
            }
            return new AuthResponse(false, msg.isBlank() ? "Accesso negato." : msg, "", email, "");
        } catch (Exception e) {
            return new AuthResponse(false, "Errore connessione AuthServer: " + e.getMessage(), "", email, "");
        }
    }

    public AuthResponse register(String nome, String cognome, String email, String password) {
        try {
            String nomeCompleto = (nome + " " + cognome).trim();
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "REGISTER");
            doc.appendChild(root);

            XMLHelper.appendTextElement(doc, root, "nomeCompleto", nomeCompleto);
            XMLHelper.appendTextElement(doc, root, "username", email);
            XMLHelper.appendTextElement(doc, root, "password", password);

            String rawResp = sendXml(XMLHelper.documentToSingleLineString(doc));
            Document respDoc = XMLHelper.parseSecure(rawResp);
            Element respRoot = respDoc.getDocumentElement();

            boolean ok = "OK".equalsIgnoreCase(respRoot.getAttribute("stato"));
            String msg = XMLHelper.getTagText(respRoot, "messaggio");
            return new AuthResponse(ok, msg, nomeCompleto, email, "");
        } catch (Exception e) {
            return new AuthResponse(false, "Errore registrazione: " + e.getMessage(), "", email, "");
        }
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) return;
        try {
            Document doc = XMLHelper.newDocument();
            Element root = doc.createElement("richiesta");
            root.setAttribute("azione", "LOGOUT");
            doc.appendChild(root);
            XMLHelper.appendTextElement(doc, root, "token", token);
            sendXml(XMLHelper.documentToSingleLineString(doc));
        } catch (Exception ignored) {}
    }

    private String sendXml(String xmlPayload) throws Exception {
        try (Socket socket = SocketFactoryHelper.connectSocket(AUTH_HOST, AUTH_PORT, TIMEOUT_MS);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            out.println(xmlPayload);
            String response = in.readLine();
            if (response == null || response.isBlank()) {
                return XMLHelper.buildResponseXml(false, "Nessuna risposta dal server Auth.");
            }
            return response;
        }
    }
}