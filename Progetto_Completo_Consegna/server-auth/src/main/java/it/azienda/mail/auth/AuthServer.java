package it.azienda.mail.auth;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

/**
 * Server principale per l'autenticazione degli utenti e la gestione delle sessioni.
 * Resta in ascolto sulla porta configurata e affida ogni client a un thread dedicato.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class AuthServer{

    /** Avvia il server e accetta le connessioni dei client in ingresso. */
    public static void main(String[] args){
        int porta = ConfigLoader.getInt("auth.port", 5001);

        UtenteDAO archivioUtenti = new UtenteDAO();
        SessionDAO archivioSessioni = new SessionDAO();
        ExecutorService gestoreThread = Executors.newCachedThreadPool();

        try(ServerSocket server = SocketFactoryHelper.createServerSocket(porta)){
            System.out.println("[AuthServer] In ascolto sulla porta " + porta + " (SSL=" + ConfigLoader.get("ssl.enabled", "false")+ ")");

            while(!Thread.currentThread().isInterrupted()){
                Socket connessioneClient = server.accept();
                gestoreThread.execute(new AuthClientHandler(connessioneClient, archivioUtenti, archivioSessioni));
            }
        }catch(Exception errore){
            System.err.println("[AuthServer] Errore fatale: " + errore.getMessage());
            errore.printStackTrace();
        }finally{
            gestoreThread.shutdown();
        }
    }
}