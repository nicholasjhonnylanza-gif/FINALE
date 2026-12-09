package it.azienda.mail.common;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
- Protezione end-to-end asimmetrica (RSA-2048 + chiave di sessione AES-256-GCM + firma digitale).
 */
public final class AsymmetricCryptoHelper {

    // Algoritmi e parametri per cifratura ibrida (RSA + AES-GCM) e firma digitale
    private static final String RSA_CIPHER = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding";
    private static final String AES_CIPHER = "AES/GCM/NoPadding";
    private static final String SIGN_ALG = "SHA256withRSA";
    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12; // dimensione standard del vettore di inizializzazione (IV) per AES-GCM

    // Costruttore privato: la classe ha solo metodi statici quindi non va istanziata
    private AsymmetricCryptoHelper() {}

    // Genera una coppia di chiavi RSA a 2048 bit (pubblica e privata)
    public static KeyPair generaCoppiaChiaviRsa() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048, new SecureRandom());
        return kpg.generateKeyPair();
    }

    /**
- Lato Mittente:
- 1) Firma il messaggio in chiaro con la propria chiave PRIVATA.
- 2) Genera una chiave di sessione AES-256 e cifra il messaggio.
- 3) Cifra la chiave di sessione con la chiave PUBBLICA del destinatario.
     */
    public static BustaCifrata cifraEFirma(String messaggioChiaro, PrivateKey privataMittente, PublicKey pubblicaDestinatario) throws Exception {
        byte[] plainBytes = messaggioChiaro.getBytes(StandardCharsets.UTF_8);

        // 1. Firma digitale con la chiave privata del mittente
        Signature sig = Signature.getInstance(SIGN_ALG);
        sig.initSign(privataMittente);
        sig.update(plainBytes);
        byte[] firma = sig.sign();

        // 2. Chiave di sessione AES-256 + cifratura messaggio
        KeyGenerator kg = KeyGenerator.getInstance("AES");
        kg.init(256, new SecureRandom());
        SecretKey sessionKey = kg.generateKey();

        // Crea un IV casuale diverso ogni volta, così due messaggi uguali non danno lo stesso testo cifrato
        byte[] iv = new byte[GCM_IV_BYTES];
        new SecureRandom().nextBytes(iv);

        Cipher aes = Cipher.getInstance(AES_CIPHER);
        aes.init(Cipher.ENCRYPT_MODE, sessionKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] cipherText = aes.doFinal(plainBytes);

        // 3. Cifratura della chiave di sessione con la chiave pubblica del destinatario
        // (usiamo RSA solo sulla chiave AES perché RSA non può cifrare testi lunghi direttamente)
        Cipher rsa = Cipher.getInstance(RSA_CIPHER);
        rsa.init(Cipher.ENCRYPT_MODE, pubblicaDestinatario);
        byte[] encryptedSessionKey = rsa.doFinal(sessionKey.getEncoded());

        // Converte tutto in Base64 per poter spedire i dati facilmente come testo
        return new BustaCifrata(
                Base64.getEncoder().encodeToString(encryptedSessionKey),
                Base64.getEncoder().encodeToString(iv),
                Base64.getEncoder().encodeToString(cipherText),
                Base64.getEncoder().encodeToString(firma)
        );
    }

    /**
- Lato Destinatario:
- 1) Apre la sessione decifrando la chiave AES con la propria chiave PRIVATA.
- 2) Decifra il messaggio con la chiave di sessione.
- 3) Verifica l'autenticità del mittente con la chiave PUBBLICA del mittente.
     */
    public static String decifraEVerifica(BustaCifrata busta, PrivateKey privataDestinatario, PublicKey pubblicaMittente) throws Exception {
        // 1. Apertura sessione con chiave privata del destinatario
        Cipher rsa = Cipher.getInstance(RSA_CIPHER);
        rsa.init(Cipher.DECRYPT_MODE, privataDestinatario);
        byte[] sessionKeyBytes = rsa.doFinal(Base64.getDecoder().decode(busta.chiaveSessioneCifrataB64));
        SecretKey sessionKey = new SecretKeySpec(sessionKeyBytes, "AES"); // ricostruisce la chiave AES dai byte decifrati

        // 2. Decifratura messaggio con chiave di sessione
        Cipher aes = Cipher.getInstance(AES_CIPHER);
        byte[] iv = Base64.getDecoder().decode(busta.ivB64);
        aes.init(Cipher.DECRYPT_MODE, sessionKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] plainBytes = aes.doFinal(Base64.getDecoder().decode(busta.messaggioCifratoB64));

        // 3. Verifica firma con chiave pubblica del mittente
        Signature sig = Signature.getInstance(SIGN_ALG);
        sig.initVerify(pubblicaMittente);
        sig.update(plainBytes);
        boolean firmaValida = sig.verify(Base64.getDecoder().decode(busta.firmaMittenteB64));
        // Se la firma non combacia blocca tutto segnalando che il messaggio non è sicuro
        if (!firmaValida) {
            throw new SecurityException("Firma digitale non valida: messaggio manomesso o mittente non autentico!");
        }

        return new String(plainBytes, StandardCharsets.UTF_8);
    }

    // Classe contenitore che raggruppa tutti i campi della busta cifrata in Base64
    public static final class BustaCifrata {
        public final String chiaveSessioneCifrataB64;
        public final String ivB64;
        public final String messaggioCifratoB64;
        public final String firmaMittenteB64;

        public BustaCifrata(String chiaveSessioneCifrataB64, String ivB64, String messaggioCifratoB64, String firmaMittenteB64) {
            this.chiaveSessioneCifrataB64 = chiaveSessioneCifrataB64;
            this.ivB64 = ivB64;
            this.messaggioCifratoB64 = messaggioCifratoB64;
            this.firmaMittenteB64 = firmaMittenteB64;
        }
    }
}