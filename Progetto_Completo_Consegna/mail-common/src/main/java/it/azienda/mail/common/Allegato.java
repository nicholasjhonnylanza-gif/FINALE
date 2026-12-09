package it.azienda.mail.common;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.util.Base64;

// Rappresenta un file allegato a una mail (Serializable serve per spedirlo sui socket tra client e server)
public class Allegato implements Serializable {
    private static final long serialVersionUID = 1L;

    private int idAllegato;
    private int idMessaggio;
    private String nomeFile;
    private String mimeType; // formato del file (es. application/pdf, image/jpeg)
    private String contenutoBase64; // contenuto del file codificato in base64 per inviarlo come testo
    private long dimensioneByte;

    public Allegato() {}

    public Allegato(String nomeFile, String mimeType, String contenutoBase64, long dimensioneByte) {
        this.nomeFile = nomeFile;
        this.mimeType = mimeType;
        this.contenutoBase64 = contenutoBase64;
        this.dimensioneByte = dimensioneByte;
    }

    // Legge un file dal disco e crea l'oggetto Allegato pronto per essere inviato
    public static Allegato fromFile(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        String detectedMime = Files.probeContentType(file.toPath());
        // Se il sistema non riconosce l'estensione/formato mette un tipo generico
        if (detectedMime == null || detectedMime.isBlank()) {
            detectedMime = "application/octet-stream";
        }
        // Converte l'array di byte in stringa Base64
        String b64 = Base64.getEncoder().encodeToString(bytes);
        return new Allegato(file.getName(), detectedMime, b64, bytes.length);
    }

    // Decodifica la stringa Base64 e salva il file sul pc (usato quando si scarica l'allegato)
    public void saveToFile(File destination) throws IOException {
        byte[] bytes = Base64.getDecoder().decode(contenutoBase64);
        Files.write(destination.toPath(), bytes);
    }

    // Getter e setter
    public int getIdAllegato() { return idAllegato; }
    public void setIdAllegato(int idAllegato) { this.idAllegato = idAllegato; }

    public int getIdMessaggio() { return idMessaggio; }
    public void setIdMessaggio(int idMessaggio) { this.idMessaggio = idMessaggio; }

    public String getNomeFile() { return nomeFile; }
    public void setNomeFile(String nomeFile) { this.nomeFile = nomeFile; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public String getContenutoBase64() { return contenutoBase64; }
    public void setContenutoBase64(String contenutoBase64) { this.contenutoBase64 = contenutoBase64; }

    public long getDimensioneByte() { return dimensioneByte; }
    public void setDimensioneByte(long dimensioneByte) { this.dimensioneByte = dimensioneByte; }
}