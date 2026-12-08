package it.azienda.mail.outbox;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.dao.MessaggioDAO;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OutboxServer {

    public static void main(String[] args) {
        int port = ConfigLoader.getInt("outbox.port", 5002);
        MessaggioDAO messaggioDAO = new MessaggioDAO();
        SessionDAO sessionDAO = new SessionDAO();
        UtenteDAO utenteDAO = new UtenteDAO();
        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = SocketFactoryHelper.createServerSocket(port)) {
            System.out.println("[OutboxServer] In ascolto sulla porta " + port + " (SSL=" + ConfigLoader.get("ssl.enabled", "false") + ")");
            while (!Thread.currentThread().isInterrupted()) {
                Socket clientSocket = serverSocket.accept();
                pool.execute(new OutboxClientHandler(clientSocket, sessionDAO, messaggioDAO));
            }
        } catch (Exception e) {
            System.err.println("[OutboxServer] Errore fatale: " + e.getMessage());
            e.printStackTrace();
        } finally {
            pool.shutdown();
        }
    }
}