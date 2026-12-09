package it.azienda.mail.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

// Classe di utilità per fare l'hash e la verifica delle password in modo sicuro (PBKDF2 + salt)
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 65536; // numero di giri per rallentare eventuali attacchi brute-force
    private static final int KEY_LENGTH_BITS = 256;
    private static final int SALT_BYTES = 16;

    // Costruttore privato: la classe ha solo metodi statici quindi non va istanziata
    private PasswordHasher() {}

    // Genera un salt casuale di 16 byte e lo converte in stringa Base64
    public static String generateSalt() {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    // Calcola l'hash della password combinandola con il salt tramite PBKDF2
    public static String hashPassword(String plainPassword, String base64Salt) {
        try {
            byte[] salt = Base64.getDecoder().decode(base64Salt);
            PBEKeySpec spec = new PBEKeySpec(plainPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
            SecretKeyFactory skf = SecretKeyFactory.getInstance(ALGORITHM);
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Errore hashing PBKDF2WithHmacSHA256", e);
        }
    }

    // Controlla se la password inserita corrisponde all'hash salvato nel database
    public static boolean verifyPassword(String plainPassword, String base64Salt, String expectedHash) {
        if (plainPassword == null || expectedHash == null || expectedHash.isBlank()) {
            return false;
        }
        if (base64Salt != null && !base64Salt.isBlank()) {
            String computed = hashPassword(plainPassword, base64Salt);
            // Confronta i byte a tempo costante per evitare timing attack
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    expectedHash.getBytes(StandardCharsets.UTF_8)
            );
        }
        // Fallback per eventuali account vecchi senza salt (controlla SHA-256 semplice o testo in chiaro)
        return expectedHash.equals(sha256Hex(plainPassword)) || expectedHash.equals(plainPassword);
    }

    // Calcola un semplice hash SHA-256 in formato esadecimale
    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }
}