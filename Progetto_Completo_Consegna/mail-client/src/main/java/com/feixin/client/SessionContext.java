package com.feixin.client;

import it.azienda.mail.common.Allegato;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;

/**
 * Contenitore centrale dello stato della sessione utente attiva sul client.
 * Conserva in memoria email, nome completo, token di sicurezza UUID rilasciato dal server
 * e le liste reattive dei messaggi ricevuti e inviati mostrati nell'interfaccia grafica.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public final class SessionContext{

    /**
     * Struttura dati immutabile che rappresenta una singola email nella lista dell'interfaccia.
     *
     * @param id identificativo univoco del messaggio sul database
     * @param sender indirizzo email del mittente
     * @param recipient indirizzo email del destinatario
     * @param subject oggetto dell'email
     * @param body testo del messaggio
     * @param date data e ora di invio formattate
     * @param read true se il messaggio e' gia' stato letto, false altrimenti
     * @param attachments lista dei file allegati al messaggio
     */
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
        /**
         * Costruttore rapido per creare un messaggio privo di allegati.
         */
        public EmailItem(int id, String sender, String recipient, String subject, String body, String date, boolean read){
            this(id, sender, recipient, subject, body, date, read, List.of());
}

        /**
         * Restituisce una rappresentazione testuale sintetica del messaggio (stato, oggetto, mittente e data).
         */
        @Override
        public String toString(){
            String badge = read ? "" : "[NUOVO] ";
            String attIcon =(attachments != null && !attachments.isEmpty()) ? " [Allegato]" : "";
            return badge + subject + attIcon + "\n" + sender + "  •  " + date;
}
}

    //Dati dell'utente attualmente autenticato nella sessione
    private static String currentUserEmail = "";
    private static String currentUserFullName = "";
    private static String authToken = "";

    //Campi temporanei usati per precompilare destinatario e oggetto quando si clicca su "Rispondi"
    private static String replyToRecipient = "";
    private static String replyToSubject = "";

    //Liste osservabili: ogni modifica aggiorna in automatico la ListView di JavaFX
    private static final ObservableList<EmailItem> inbox = FXCollections.observableArrayList();
    private static final ObservableList<EmailItem> sent = FXCollections.observableArrayList();

    //Costruttore privato per impedire l'istanziazione della classe
    private SessionContext(){}

    /**
     * Restituisce l'indirizzo email aziendale dell'utente loggato.
     */
    public static String getCurrentUserEmail(){return currentUserEmail;}

    /**
     * Memorizza l'indirizzo email aziendale dell'utente loggato.
     */
    public static void setCurrentUserEmail(String email){currentUserEmail = email;}

    /**
     * Restituisce il nome e cognome dell'utente loggato.
     */
    public static String getCurrentUserFullName(){return currentUserFullName;}

    /**
     * Memorizza il nome e cognome dell'utente loggato.
     */
    public static void setCurrentUserFullName(String fullName){currentUserFullName = fullName;}

    /**
     * Restituisce il codice di sessione (token UUID) usato per autorizzare le richieste ai server.
     */
    public static String getAuthToken(){return authToken;}

    /**
     * Memorizza il token di sessione ricevuto da AuthServer dopo il login.
     */
    public static void setAuthToken(String token){authToken = token;}

    /**
     * Restituisce la lista osservabile dei messaggi nella cartella Posta in arrivo.
     */
    public static ObservableList<EmailItem> getInbox(){return inbox;}

    /**
     * Restituisce la lista osservabile dei messaggi nella cartella Posta inviata.
     */
    public static ObservableList<EmailItem> getSent(){return sent;}

    /**
     * Azzera tutti i dati della sessione e svuota le cartelle in memoria al momento del logout.
     */
    public static void clear(){
        currentUserEmail = "";
        currentUserFullName = "";
        authToken = "";
        replyToRecipient = "";
        replyToSubject = "";
        inbox.clear();
        sent.clear();
}

    /**
     * Salva temporaneamente destinatario e oggetto per preparare una risposta rapida.
     *
     * @param recipient indirizzo o username a cui rispondere
     * @param subject oggetto precompilato con prefisso "Re: "
     */
    public static void setReplyDraft(String recipient, String subject){
        replyToRecipient = recipient;
        replyToSubject = subject;
}

    /**
     * Legge e azzera subito il destinatario salvato per la risposta rapida.
     *
     * @return destinatario precompilato oppure stringa vuota
     */
    public static String consumeReplyRecipient(){
        String r = replyToRecipient;
        replyToRecipient = "";
        return r;
}

    /**
     * Legge e azzera subito l'oggetto salvato per la risposta rapida.
     *
     * @return oggetto precompilato oppure stringa vuota
     */
    public static String consumeReplySubject(){
        String s = replyToSubject;
        replyToSubject = "";
        return s;
}
}
