package it.azienda.mail.auth;

import it.azienda.mail.common.Utente;
import it.azienda.mail.common.XMLHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class AuthClientHandler implements Runnable {

    private final Socket socket;
    private final UtenteDAO utenteDAO;
    private final SessionDAO sessionDAO;

    public AuthClientHandler(Socket socket, UtenteDAO utenteDAO, SessionDAO sessionDAO) {
        this.socket = socket;
        this.utenteDAO = utenteDAO;
        this.sessionDAO = sessionDAO;
    }

    @Override
    public void run() {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8)) {

            s.setSoTimeout(5000);
            String payload = in.readLine();
            if (payload == null || payload.isBlank()) {
                out.println(XMLHelper.buildResponseXml(false, "Richiesta vuota."));
                return;
            }

            Document doc = XMLHelper.parseSecure(payload);
            Element root = doc.getDocumentElement();
            String azione = root.getAttribute("azione").trim().toUpperCase();

            switch (azione) {
                case "LOGIN" -> {
                    String username = XMLHelper.getTagText(root, "username").toLowerCase();
                    String password = XMLHelper.getTagText(root, "password");

                    if (username.isBlank() || password.isBlank()) {
                        out.println(XMLHelper.buildResponseXml(false, "Username e password obbligatori."));
                        return;
                    }

                    Utente utente = utenteDAO.autentica(username, password);
                    if (utente == null) {
                        out.println(XMLHelper.buildResponseXml(false, "Credenziali non valide o account disabilitato."));
                        return;
                    }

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
                case "REGISTER" -> {
                    String nomeCompleto = XMLHelper.getTagText(root, "nomeCompleto");
                    String username = XMLHelper.getTagText(root, "username").toLowerCase();
                    String password = XMLHelper.getTagText(root, "password");

                    String esito = utenteDAO.registraUtente(nomeCompleto, username, password);
                    boolean ok = esito.startsWith("OK|");
                    String msg = esito.contains("|") ? esito.split("\\|", 2)[1] : esito;
                    out.println(XMLHelper.buildResponseXml(ok, msg));
                }
                case "LOGOUT" -> {
                    String token = XMLHelper.getTagText(root, "token");
                    sessionDAO.invalidaToken(token);
                    out.println(XMLHelper.buildResponseXml(true, "Sessione chiusa correttamente."));
                }
                case "CHECK_USER" -> {
                    String username = XMLHelper.getTagText(root, "username").toLowerCase();
                    boolean exists = utenteDAO.esisteUsername(username);
                    out.println(XMLHelper.buildResponseXml(exists, exists ? "Utente esistente" : "Utente inesistente"));
                }
                default -> out.println(XMLHelper.buildResponseXml(false, "Azione non supportata: " + azione));
            }
        } catch (Exception e) {
            System.err.println("[AuthClientHandler] Errore: " + e.getMessage());
        }
    }
}