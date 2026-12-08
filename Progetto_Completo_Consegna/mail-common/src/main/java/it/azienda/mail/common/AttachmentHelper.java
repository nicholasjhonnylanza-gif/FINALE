package it.azienda.mail.common;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;

public final class AttachmentHelper {

    public static final long MAX_ATTACHMENT_BYTES = 20L * 1024L * 1024L; // 20 MB

    private AttachmentHelper() {}

    public static void verificaDimensione(long sizeBytes) {
        if (sizeBytes < 0 || sizeBytes > MAX_ATTACHMENT_BYTES) {
            throw new IllegalArgumentException(
                    "Allegato non valido: dimensione " + sizeBytes + " byte superiore al limite di 20 MB (" + MAX_ATTACHMENT_BYTES + " byte).");
        }
    }

    public static Allegato daFile(File file) throws IOException {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new IllegalArgumentException("File allegato non trovato.");
        }
        verificaDimensione(file.length());
        byte[] bytes = Files.readAllBytes(file.toPath());
        String mime = Files.probeContentType(file.toPath());
        if (mime == null || mime.isBlank()) {
            mime = "application/octet-stream";
        }
        String b64 = Base64.getEncoder().encodeToString(bytes);
        return new Allegato(file.getName(), mime, b64, bytes.length);
    }

    public static byte[] decodificaBase64(Allegato allegato) {
        byte[] raw = Base64.getDecoder().decode(allegato.getContenutoBase64());
        verificaDimensione(raw.length);
        return raw;
    }
}