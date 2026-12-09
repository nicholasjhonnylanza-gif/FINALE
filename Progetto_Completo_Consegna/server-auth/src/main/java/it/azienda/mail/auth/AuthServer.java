package it.azienda.mail.auth;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Server principale dedicato all'autenticazione degli utenti e alla gestione
 * delle sessioni di accesso (in ascolto sulla porta TCP 5001).
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class AuthServer{

    /**
     * Avvia il server di autenticazione, apre il socket di rete cifrato
     * e affida ogni client connesso a un thread indipendente.
     *
     * @param args eventuali parametri da riga di comando (non usati)
     */
    public static void main(String[] args){
        //Legge la porta di ascolto dal file di configurazione (predefinita: 5001)
        int port = ConfigLoader.getInt("auth.port", 5001);

        //Crea gli oggetti DAO che gestiscono le letture e scritture su MySQL per utenti e sessioni
        UtenteDAO utenteDAO = new UtenteDAO();
        SessionDAO sessionDAO = new SessionDAO();

        //Crea un gruppo dinamico di thread (pool) per servire piu' client in contemporanea
        ExecutorService pool = Executors.newCachedThreadPool();

        //Apre il socket server (cifrato con TLSv1.3 se ssl.enabled=true) e lo chiude in automatico all'uscita
        try(ServerSocket serverSocket = SocketFactoryHelper.createServerSocket(port)){
            System.out.println("[AuthServer] In ascolto sulla porta " + port + " (SSL=" + ConfigLoader.get("ssl.enabled", "false") + ")");

            //Resta in ascolto continuo finche' il processo server non viene interrotto
            while(!Thread.currentThread().isInterrupted()){
                Socket clientSocket = serverSocket.accept();
                //Affida la connessione appena arrivata a un lavoratore separato (AuthClientHandler)
                pool.execute(new AuthClientHandler(clientSocket, utenteDAO, sessionDAO));
            }
        }catch(Exception e){
            System.err.println("[AuthServer] Errore fatale: " + e.getMessage());
            e.printStackTrace();
        }finally{
            //Chiude in modo ordinato tutti i thread attivi prima di spegnere il server
            pool.shutdown();
        }
    }
}
