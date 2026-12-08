package it.azienda.mail.common;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.util.Base64;

public class Allegato implements Serializable {
    private static final long serialVersionUID = 1L;

    private int idAllegato;
    private int idMessaggio;
    private String nomeFile;
    private String mimeType;
    private String contenutoBase64;
    private long dimensioneByte;

    public Allegato() {}

    public Allegato(String nomeFile, String mimeType, String contenutoBase64, long dimensioneByte) {
        this.nomeFile = nomeFile;
        this.mimeType = mimeType;
        this.contenutoBase64 = contenutoBase64;
        this.dimensioneByte = dimensioneByte;
    }

    public static Allegato fromFile(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        String detectedMime = Files.probeContentType(file.toPath());
        if (detectedMime == null || detectedMime.isBlank()) {
            detectedMime = "application/octet-stream";
        }
        String b64 = Base64.getEncoder().encodeToString(bytes);
        return new Allegato(file.getName(), detectedMime, b64, bytes.length);
    }

    public void saveToFile(File destination) throws IOException {
        byte[] bytes = Base64.getDecoder().decode(contenutoBase64);
        Files.write(destination.toPath(), bytes);
    }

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