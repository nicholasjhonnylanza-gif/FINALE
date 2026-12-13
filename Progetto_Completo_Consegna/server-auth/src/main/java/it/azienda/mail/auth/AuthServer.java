package it.azienda.mail.auth;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.SocketFactoryHelper;
import it.azienda.mail.dao.SessionDAO;
import it.azienda.mail.dao.UtenteDAO;

//Classe principale che avvia il microservizio di autenticazione (porta TCP 5001).
//Accetta connessioni dai client e affida ciascuna richiesta a un thread separato
public class AuthServer{

    //Punto di ingresso del server: inizializza database, pool di thread e socket di ascolto
    public static void main(String[] args){
        //Legge la porta TCP da config.properties (predefinita 5001)
        int porta = ConfigLoader.getInt("auth.port", 5001);

        //Prepara gli oggetti DAO per accedere alle tabelle utenti e sessioni
        UtenteDAO archivioUtenti = new UtenteDAO();
        SessionDAO archivioSessioni = new SessionDAO();

        //Crea un pool dinamico di thread per gestire piu' client contemporaneamente
        ExecutorService gestoreThread = Executors.newCachedThreadPool();

        //Apre il ServerSocket (cifrato TLS se ssl.enabled=true) e resta in attesa dei client
        try(ServerSocket server = SocketFactoryHelper.createServerSocket(porta)){
            System.out.println("[AuthServer] In ascolto sulla porta " + porta + " (SSL=" + ConfigLoader.get("ssl.enabled", "false") + ")");

            //Ciclo continuo: accetta ogni nuova connessione in ingresso e la passa a un thread
            while(!Thread.currentThread().isInterrupted()){
                Socket connessioneClient = server.accept();
                gestoreThread.execute(new AuthClientHandler(connessioneClient, archivioUtenti, archivioSessioni));
            }
        }catch(Exception errore){
            //Stampa eventuali errori gravi di avvio o di rete (es. porta gia' occupata)
            System.err.println("[AuthServer] Errore fatale: " + errore.getMessage());
            errore.printStackTrace();
        }finally{
            //Chiude ordinatamente tutti i thread attivi quando il server viene arrestato
            gestoreThread.shutdown();
        }
    }
}