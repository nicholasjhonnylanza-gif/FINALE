package it.azienda.mail.common;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.KeyStore;

public final class SocketFactoryHelper {

    private static final String TLS_PROTOCOL = "TLSv1.3";

    private SocketFactoryHelper() {}

    public static ServerSocket createServerSocket(int port) throws IOException {
        boolean sslEnabled = ConfigLoader.getBoolean("ssl.enabled", false);
        if (!sslEnabled) {
            return new ServerSocket(port);
        }
        try {
            SSLContext ctx = buildSslContext();
            SSLServerSocketFactory ssf = ctx.getServerSocketFactory();
            SSLServerSocket serverSocket = (SSLServerSocket) ssf.createServerSocket(port);
            serverSocket.setEnabledProtocols(new String[]{TLS_PROTOCOL});
            return serverSocket;
        } catch (Exception e) {
            throw new IOException("Errore inizializzazione SSLServerSocket TLSv1.3: " + e.getMessage(), e);
        }
    }

    public static Socket connectSocket(String host, int port, int timeoutMs) throws IOException {
        boolean sslEnabled = ConfigLoader.getBoolean("ssl.enabled", false);
        if (!sslEnabled) {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            return socket;
        }
        try {
            SSLContext ctx = buildSslContext();
            SSLSocketFactory sf = ctx.getSocketFactory();
            SSLSocket socket = (SSLSocket) sf.createSocket();
            socket.setEnabledProtocols(new String[]{TLS_PROTOCOL});
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            socket.startHandshake();
            return socket;
        } catch (Exception e) {
            throw new IOException("Errore connessione SSLSocket TLSv1.3: " + e.getMessage(), e);
        }
    }

    private static SSLContext buildSslContext() throws Exception {
        String ksPath = ConfigLoader.get("ssl.keystore.path", "server-keystore.jks");
        char[] ksPass = ConfigLoader.get("ssl.keystore.password", "ChangeIt2026!").toCharArray();
        String tsPath = ConfigLoader.get("ssl.truststore.path", "client-truststore.jks");
        char[] tsPass = ConfigLoader.get("ssl.truststore.password", "ChangeIt2026!").toCharArray();

        KeyManagerFactory kmf = null;
        java.io.File ksFile = new java.io.File(ksPath);
        if (ksFile.exists()) {
            KeyStore ks = KeyStore.getInstance("JKS");
            try (FileInputStream fis = new FileInputStream(ksFile)) {
                ks.load(fis, ksPass);
            }
            kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(ks, ksPass);
        }

        TrustManagerFactory tmf = null;
        java.io.File tsFile = new java.io.File(tsPath); java.io.InputStream tsStream = tsFile.exists() ? new FileInputStream(tsFile) : SocketFactoryHelper.class.getResourceAsStream("/" + tsPath); if (tsStream != null) { KeyStore ts = KeyStore.getInstance("JKS"); try (tsStream) { ts.load(tsStream, tsPass); }
            tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ts);
        }

        SSLContext ctx = SSLContext.getInstance(TLS_PROTOCOL);
        ctx.init(
                kmf != null ? kmf.getKeyManagers() : null,
                tmf != null ? tmf.getTrustManagers() : null,
                null
        );
        return ctx;
    }
}