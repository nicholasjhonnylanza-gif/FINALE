package it.azienda.mail.common;

import java.io.StringReader;
import java.io.StringWriter;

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

// Classe di utilità per creare e leggere i messaggi XML scambiati tra client e server
public final class XMLHelper {

    // Costruttore privato: la classe ha solo metodi statici quindi non va istanziata
    private XMLHelper() {}

    // Crea un nuovo documento XML vuoto abilitando i controlli di sicurezza base
    public static Document newDocument() throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        DocumentBuilder builder = dbf.newDocumentBuilder();
        return builder.newDocument();
    }

    // Fa il parsing di una stringa XML disabilitando DOCTYPE ed entità esterne (previene attacchi XXE)
    public static Document parseSecure(String xml) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
        dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        dbf.setExpandEntityReferences(false);

        DocumentBuilder builder = dbf.newDocumentBuilder();
        return builder.parse(new InputSource(new StringReader(xml)));
    }

    // Converte il documento XML su una sola riga (comodo per inviarlo sui socket tramite println/readLine)
    public static String documentToSingleLineString(Document doc) throws Exception {
        TransformerFactory tf = TransformerFactory.newInstance();
        Transformer transformer = tf.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        transformer.setOutputProperty(OutputKeys.INDENT, "no");

        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(doc), new StreamResult(writer));
        return writer.toString().replace("\r", "").replace("\n", "&#10;");
    }

    // Crea un nuovo tag con un valore testuale e lo appende all'elemento padre
    public static void appendTextElement(Document doc, Element parent, String tagName, String value) {
        Element el = doc.createElement(tagName);
        el.setTextContent(value != null ? value : "");
        parent.appendChild(el);
    }

    // Estrae il testo dal primo tag trovato con il nome indicato (stringa vuota se manca)
    public static String getTagText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0 || nodes.item(0) == null) {
            return "";
        }
        return nodes.item(0).getTextContent().trim();
    }

    // Genera un XML standard di risposta (<risposta stato="OK|ERR">) con dentro il messaggio
    public static String buildResponseXml(boolean success, String message) {
        try {
            Document doc = newDocument();
            Element root = doc.createElement("risposta");
            root.setAttribute("stato", success ? "OK" : "ERR");
            doc.appendChild(root);
            appendTextElement(doc, root, "messaggio", message);
            return documentToSingleLineString(doc);
        } catch (Exception e) {
            // Fallback in formato testo semplice se la creazione dell'XML fallisce
            return (success ? "OK|" : "ERR|") + message;
        }
    }
}