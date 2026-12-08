package it.azienda.mail.inbox;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.dao.MessaggioDAO;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InboxServer {

    public static void main(String[] args) {
        int port = ConfigLoader.getInt("inbox.port", 5003);
        MessaggioDAO messaggioDAO = new MessaggioDAO();
        SessionDAO sessionDAO = new SessionDAO();
        UtenteDAO utenteDAO = new UtenteDAO();
        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = SocketFactoryHelper.createServerSocket(port)) {
            System.out.println("[InboxServer] In ascolto sulla porta " + port + " (SSL=" + ConfigLoader.get("ssl.enabled", "false") + ")");
            while (!Thread.currentThread().isInterrupted()) {
                Socket clientSocket = serverSocket.accept();
                pool.execute(new InboxClientHandler(clientSocket, sessionDAO, messaggioDAO, utenteDAO));
            }
        } catch (Exception e) {
            System.err.println("[InboxServer] Errore fatale: " + e.getMessage());
            e.printStackTrace();
        } finally {
            pool.shutdown();
        }
    }
}