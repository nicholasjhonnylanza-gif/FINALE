package it.azienda.mail.common;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

//Classe di utilita' per creare, inviare, leggere e pulire i testi e i messaggi XML
public final class XMLHelper{

    //Costruttore privato: la classe ha solo metodi statici quindi non va istanziata
    private XMLHelper(){}

    //Crea un nuovo documento XML vuoto abilitando i controlli di sicurezza base
    public static Document newDocument()throws Exception{
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        DocumentBuilder builder = dbf.newDocumentBuilder();
        return builder.newDocument();
    }

    //Crea un documento XML <richiesta azione="..."> aggiungendo tutte le coppie (tag, valore)
    public static Document creaRichiesta(String azione, String... campi)throws Exception{
        Document doc = newDocument();
        Element root = doc.createElement("richiesta");
        root.setAttribute("azione", azione);
        doc.appendChild(root);
        appendCoppie(doc, root, campi);
        return doc;
    }

    //Legge una stringa XML bloccando DOCTYPE ed entita' esterne per sicurezza
    public static Document parseSecure(String xml)throws Exception{
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
        dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        dbf.setExpandEntityReferences(false);

        DocumentBuilder builder = dbf.newDocumentBuilder();
        return builder.parse(new InputSource(new StringReader(xml)));
    }

    //Apre un socket cifrato TLS, spedisce il documento XML su una riga e restituisce il tag radice della risposta
    public static Element inviaRichiestaXml(String host, int port, int timeoutMs, Document doc)throws Exception{
        String xmlPayload = singolaLinea(doc);
        try(Socket socket = SocketFactoryHelper.connectSocket(host, port, timeoutMs);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))){

            out.println(xmlPayload);
            String response = in.readLine();
            if(response == null || response.isBlank()){
                response = buildResponseXml(false, "Nessuna risposta dal server (" + host + ":" + port + ").");
            }
            return parseSecure(response).getDocumentElement();
        }
    }

    //Mette tutto l'XML su una sola riga per poterlo inviare facilmente in rete
    public static String singolaLinea(Document doc)throws Exception{
        TransformerFactory tf = TransformerFactory.newInstance();
        Transformer transformer = tf.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        transformer.setOutputProperty(OutputKeys.INDENT, "no");

        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(doc), new StreamResult(writer));
        return writer.toString().replace("\r", "").replace("\n", "&#10;");
    }

    //Crea un nuovo tag con un testo dentro e lo aggiunge al tag padre
    public static void appendTextElement(Document doc, Element parent, String tagName, String value){
        Element el = doc.createElement(tagName);
        el.setTextContent(value != null ? value : "");
        parent.appendChild(el);
    }

    //Aggiunge una serie di coppie (nomeTag, valore) dentro un elemento XML padre
    private static void appendCoppie(Document doc, Element parent, String... campi){
        for(int i = 0; i < campi.length; i += 2){
            appendTextElement(doc, parent, campi[i], campi[i + 1]);
        }
    }

    //Legge il testo contenuto nel primo tag trovato con quel nome
    public static String getTagText(Element parent, String tagName){
        NodeList nodes = parent.getElementsByTagName(tagName);
        if(nodes.getLength() == 0 || nodes.item(0) == null){
            return "";
        }
        return nodes.item(0).getTextContent().trim();
    }

    //Crea un XML standard di risposta (<risposta stato="OK|ERR">) con messaggio ed eventuali tag extra
    public static String buildResponseXml(boolean success, String message, String... campi){
        try{
            Document doc = newDocument();
            Element root = doc.createElement("risposta");
            root.setAttribute("stato", success ? "OK" : "ERR");
            doc.appendChild(root);
            appendTextElement(doc, root, "messaggio", message);
            appendCoppie(doc, root, campi);
            return singolaLinea(doc);
        }catch(Exception e){
            //Se la creazione XML fallisce, restituisce una risposta testuale semplice
            return (success ? "OK|" : "ERR|") + message;
        }
    }

    //Toglie i tag HTML dal corpo dell'email per mostrarlo come testo semplice
    public static String pulisciHtml(String testo){
        if(testo == null)return "";
        return testo.replaceAll("(?i)<br\\s*/?>", "\n")
                    .replaceAll("(?i)</p>", "\n\n")
                    .replaceAll("<[^>]+>", "")
                    .trim();
    }

    //Toglie @dominio dall'indirizzo email se appartiene al dominio aziendale
    public static String estraiUtente(String email, String dominio){
        if(email == null)return "";
        String suffisso = "@" + dominio;
        if(email.endsWith(suffisso)){
            return email.substring(0, email.length() - suffisso.length());
        }
        return email;
    }

    //Aggiunge @dominio all'indirizzo email se l'utente ha scritto solo il nome utente
    public static String completaIndirizzo(String destinatario, String dominio){
        if(destinatario == null)return "";
        return destinatario.contains("@") ? destinatario : destinatario + "@" + dominio;
    }

    //Aggiunge "Re: " davanti all'oggetto dell'email se non c'e' gia'
    public static String preparaOggettoRisposta(String oggetto){
        if(oggetto == null || oggetto.isBlank())return "Re: ";
        return oggetto.startsWith("Re: ") ? oggetto : "Re: " + oggetto;
    }
}