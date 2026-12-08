package it.azienda.mail.auth;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AuthServer {

    public static void main(String[] args) {
        int port = ConfigLoader.getInt("auth.port", 5001);
        UtenteDAO utenteDAO = new UtenteDAO();
        SessionDAO sessionDAO = new SessionDAO();
        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = SocketFactoryHelper.createServerSocket(port)) {
            System.out.println("[AuthServer] In ascolto sulla porta " + port + " (SSL=" + ConfigLoader.get("ssl.enabled", "false") + ")");
            while (!Thread.currentThread().isInterrupted()) {
                Socket clientSocket = serverSocket.accept();
                pool.execute(new AuthClientHandler(clientSocket, utenteDAO, sessionDAO));
            }
        } catch (Exception e) {
            System.err.println("[AuthServer] Errore fatale: " + e.getMessage());
            e.printStackTrace();
        } finally {
            pool.shutdown();
        }
    }
}