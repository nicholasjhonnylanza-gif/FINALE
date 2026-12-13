package it.azienda.mail.common;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

//Classe di supporto per leggere, convertire, riassumere e salvare gli allegati
public final class AllegatoHelper{

    //Costruttore privato: contiene solo metodi statici quindi non si crea con new
    private AllegatoHelper(){}

    //Legge un file dal computer, rileva il tipo di file (MIME) e lo converte in testo Base64
    public static Allegato daFile(File file)throws Exception{
        byte[] rawBytes = Files.readAllBytes(file.toPath());
        String mimeType = Files.probeContentType(file.toPath());
        if(mimeType == null || mimeType.isBlank()){
            mimeType = "application/octet-stream";
        }

        //Crea l'oggetto Allegato pronto per essere spedito dentro il messaggio XML
        Allegato allegato = new Allegato();
        allegato.setNomeFile(file.getName());
        allegato.setMimeType(mimeType);
        allegato.setDimensioneByte(file.length());
        allegato.setContenutoBase64(Base64.getEncoder().encodeToString(rawBytes));
        return allegato;
    }

    //Riconverte il testo Base64 dell'allegato in byte e lo salva sul computer
    public static void salvaSuFile(Allegato allegato, File destinazione)throws Exception{
        byte[] dati = Base64.getDecoder().decode(allegato.getContenutoBase64());
        Files.write(destinazione.toPath(), dati);
    }

    //Trasforma il peso in byte in una scritta leggibile (B, KB o MB)
    public static String formattaDimensione(long bytes){
        if(bytes < 1024)return bytes + " B";
        double kb = bytes / 1024.0;
        if(kb < 1024)return String.format("%.1f KB", kb);
        return String.format("%.2f MB", kb / 1024.0);
    }

    //Prepara la scritta da mostrare quando si apre un'email con allegati (es. "📎 file.pdf (+2 altri)")
    public static String riassuntoAllegati(List<Allegato> allegati){
        if(allegati == null || allegati.isEmpty())return "";
        String altri = allegati.size() > 1 ? " (+" + (allegati.size() - 1) + " altri)" : "";
        return "📎 " + allegati.get(0).getNomeFile() + altri;
    }

    //Somma il peso in byte di tutti gli allegati presenti nella lista
    public static long calcolaDimensioneTotale(List<Allegato> allegati){
        long totale = 0;
        if(allegati != null){
            for(Allegato a : allegati)totale += a.getDimensioneByte();
        }
        return totale;
    }

    //Crea la scritta con tutti i nomi dei file e il peso totale (es. "doc.pdf, foto.jpg (1.2 MB)")
    public static String descrizioneAllegati(List<Allegato> allegati){
        if(allegati == null || allegati.isEmpty())return "Nessun file allegato (max 20 MB)";
        long totalBytes = 0;
        StringBuilder names = new StringBuilder();
        for(int i = 0; i < allegati.size(); i++){
            Allegato a = allegati.get(i);
            totalBytes += a.getDimensioneByte();
            if(i > 0)names.append(", ");
            names.append(a.getNomeFile());
        }
        return names + " (" + formattaDimensione(totalBytes) + ")";
    }

    //Trasforma un oggetto Allegato in un tag XML <allegato> con metadati e contenuto Base64
    public static Element toXmlElement(Document doc, Allegato a){
        Element allegatoEl = doc.createElement("allegato");
        allegatoEl.setAttribute("nomeFile", a.getNomeFile());
        allegatoEl.setAttribute("mimeType", a.getMimeType());
        allegatoEl.setAttribute("dimensioneByte", String.valueOf(a.getDimensioneByte()));
        allegatoEl.setTextContent(a.getContenutoBase64());
        return allegatoEl;
    }

    //Ricostruisce un oggetto Allegato leggendo attributi e Base64 da un tag XML <allegato>
    public static Allegato fromXmlElement(Element allegatoEl, int idMessaggio){
        Allegato a = new Allegato();
        try{
            a.setIdAllegato(Integer.parseInt(allegatoEl.getAttribute("id")));
            a.setDimensioneByte(Long.parseLong(allegatoEl.getAttribute("dimensioneByte")));
        }catch(NumberFormatException ignored){}
        a.setIdMessaggio(idMessaggio);
        a.setNomeFile(allegatoEl.getAttribute("nomeFile"));
        a.setMimeType(allegatoEl.getAttribute("mimeType"));
        a.setContenutoBase64(allegatoEl.getTextContent().trim());
        return a;
    }
}