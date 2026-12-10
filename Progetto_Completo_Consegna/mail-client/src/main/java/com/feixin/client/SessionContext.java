package com.feixin.client;

import java.util.List;

import it.azienda.mail.common.Allegato;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Contenitore dello stato della sessione attiva sul client.
 * Salva email, nome, codice di sessione e liste dei messaggi in memoria.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class SessionContext{

    /** Rappresenta una singola email mostrata nell'interfaccia. */
    public record EmailItem(
            int id,
            String sender,
            String recipient,
            String subject,
            String body,
            String date,
            boolean read,
            List<Allegato> attachments
    ){
        /** Costruttore rapido per email senza allegati. */
        public EmailItem(int id, String sender, String recipient, String subject, String body, String date, boolean read){
            this(id, sender, recipient, subject, body, date, read, List.of());
        }

        /** Restituisce una descrizione sintetica dell'email. */
        @Override
        public String toString(){
            String stato = read ? "" : "[NUOVO] ";
            String allegato =(attachments != null && !attachments.isEmpty())? " [Allegato]" : "";
            return stato + subject + allegato + "\n" + sender + "  •  " + date;
        }
    }

    private static String emailUtente = "";
    private static String nomeCompleto = "";
    private static String codiceSessione = "";

    private static String destinatarioRisposta = "";
    private static String oggettoRisposta = "";

    private static final ObservableList<EmailItem> postaArrivo = FXCollections.observableArrayList();
    private static final ObservableList<EmailItem> postaInviata = FXCollections.observableArrayList();

    private SessionContext(){}

    /** Restituisce l'email dell'utente loggato. */
    public static String getCurrentUserEmail(){return emailUtente;}

    /** Salva l'email dell'utente loggato. */
    public static void setCurrentUserEmail(String email){emailUtente = email;}

    /** Restituisce il nome completo dell'utente loggato. */
    public static String getCurrentUserFullName(){return nomeCompleto;}

    /** Salva il nome completo dell'utente loggato. */
    public static void setCurrentUserFullName(String nome){nomeCompleto = nome;}

    /** Restituisce il codice di sessione rilasciato dal server. */
    public static String getAuthToken(){return codiceSessione;}

    /** Salva il codice di sessione ricevuto al login. */
    public static void setAuthToken(String codice){codiceSessione = codice;}

    /** Restituisce la lista dei messaggi ricevuti. */
    public static ObservableList<EmailItem> getInbox(){return postaArrivo;}

    /** Restituisce la lista dei messaggi inviati. */
    public static ObservableList<EmailItem> getSent(){return postaInviata;}

    /** Azzera tutti i dati salvati in sessione al logout. */
    public static void clear(){
        emailUtente = "";
        nomeCompleto = "";
        codiceSessione = "";
        destinatarioRisposta = "";
        oggettoRisposta = "";
        postaArrivo.clear();
        postaInviata.clear();
    }

    /** Salva destinatario e oggetto per precompilare una risposta. */
    public static void setReplyDraft(String destinatario, String oggetto){
        destinatarioRisposta = destinatario;
        oggettoRisposta = oggetto;
    }

    /** Legge e azzera il destinatario della risposta. */
    public static String consumeReplyRecipient(){
        String destinatario = destinatarioRisposta;
        destinatarioRisposta = "";
        return destinatario;
    }

    /** Legge e azzera l'oggetto della risposta. */
    public static String consumeReplySubject(){
        String oggetto = oggettoRisposta;
        oggettoRisposta = "";
        return oggetto;
    }
}