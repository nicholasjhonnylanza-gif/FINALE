package it.azienda.mail.common;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Classe di utilita' per salvare, elencare, caricare ed eliminare
 * le bozze email in formato XML nella cartella locale dell'utente.
 */
public final class GestoreBozze{

    private GestoreBozze(){}

    /** Restituisce il percorso della cartella locale ~/.feixin/bozze. */
    public static Path getCartella(){
        return Paths.get(System.getProperty("user.home"), ".feixin", "bozze");
    }

    /** Salva o sovrascrive una bozza XML su disco e restituisce il percorso del file. */
    public static Path salva(Path bozzaEsistente, String destinatario, String oggetto, String corpo)throws Exception{
        Path cartella = getCartella();
        Files.createDirectories(cartella);

        //Determina il percorso di destinazione (sovrascrittura o nuovo file con timestamp)
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path targetFile = (bozzaEsistente != null && Files.exists(bozzaEsistente))
                ? bozzaEsistente
                : cartella.resolve("bozza_" + timestamp + ".xml");

        //Costruisce il documento XML della bozza
        Document doc = XMLHelper.newDocument();
        Element root = doc.createElement("bozza");
        root.setAttribute("salvataIl", LocalDateTime.now().toString());
        doc.appendChild(root);

        XMLHelper.appendTextElement(doc, root, "destinatario", destinatario);
        XMLHelper.appendTextElement(doc, root, "oggetto", oggetto);
        XMLHelper.appendTextElement(doc, root, "corpo", corpo);

        Files.writeString(targetFile, XMLHelper.singolaLinea(doc), StandardCharsets.UTF_8);
        return targetFile;
    }

    /** Restituisce i file XML delle bozze ordinati dal piu' recente al meno recente. */
    public static List<Path> elenca(){
        List<Path> files = new ArrayList<>();
        Path cartella = getCartella();
        if(!Files.isDirectory(cartella))return files;

        File[] rawFiles = cartella.toFile().listFiles();
        //Filtra i soli file XML tramite un ciclo for
        if(rawFiles != null){
            for(File f : rawFiles){
                if(f.isFile() && f.getName().endsWith(".xml")){
                    files.add(f.toPath());
                }
            }
        }
        files.sort(Comparator.reverseOrder());
        return files;
    }

    /** Estrae oggetto e destinatario da una bozza XML per il menu a tendina. */
    public static String leggiTitolo(Path file){
        try{
            String[] dati = carica(file);
            String title = dati[1].isBlank() ? "(Senza oggetto)" : dati[1];
            return dati[0].isBlank() ? title : title + " → " + dati[0];
        }catch(Exception e){
            return file.getFileName().toString();
        }
    }

    /** Legge destinatario, oggetto e corpo da un file bozza XML. */
    public static String[] carica(Path file)throws Exception{
        String xml = Files.readString(file, StandardCharsets.UTF_8);
        Document doc = XMLHelper.parseSecure(xml);
        Element root = doc.getDocumentElement();
        return new String[]{
            XMLHelper.getTagText(root, "destinatario"),
            XMLHelper.getTagText(root, "oggetto"),
            XMLHelper.getTagText(root, "corpo")
        };
    }

    /** Elimina il file della bozza se esiste. */
    public static void elimina(Path file)throws Exception{
        if(file != null)Files.deleteIfExists(file);
    }
}