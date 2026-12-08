package com.feixin.client;

import it.azienda.mail.common.Allegato;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;

public final class SessionContext {

    public record EmailItem(
            int id,
            String sender,
            String recipient,
            String subject,
            String body,
            String date,
            boolean read,
            List<Allegato> attachments
    ) {
        public EmailItem(int id, String sender, String recipient, String subject, String body, String date, boolean read) {
            this(id, sender, recipient, subject, body, date, read, List.of());
        }

        @Override
        public String toString() {
            String badge = read ? "" : "[NUOVO] ";
            String attIcon = (attachments != null && !attachments.isEmpty()) ? " [Allegato]" : "";
            return badge + subject + attIcon + "\n" + sender + "  •  " + date;
        }
    }

    private static String currentUserEmail = "";
    private static String currentUserFullName = "";
    private static String authToken = "";
    private static String replyToRecipient = "";
    private static String replyToSubject = "";

    private static final ObservableList<EmailItem> inbox = FXCollections.observableArrayList();
    private static final ObservableList<EmailItem> sent = FXCollections.observableArrayList();

    private SessionContext() {}

    public static String getCurrentUserEmail() { return currentUserEmail; }
    public static void setCurrentUserEmail(String email) { currentUserEmail = email; }

    public static String getCurrentUserFullName() { return currentUserFullName; }
    public static void setCurrentUserFullName(String fullName) { currentUserFullName = fullName; }

    public static String getAuthToken() { return authToken; }
    public static void setAuthToken(String token) { authToken = token; }

    public static ObservableList<EmailItem> getInbox() { return inbox; }
    public static ObservableList<EmailItem> getSent() { return sent; }

    public static void clear() {
        currentUserEmail = "";
        currentUserFullName = "";
        authToken = "";
        replyToRecipient = "";
        replyToSubject = "";
        inbox.clear();
        sent.clear();
    }

    public static void setReplyDraft(String recipient, String subject) {
        replyToRecipient = recipient;
        replyToSubject = subject;
    }

    public static String consumeReplyRecipient() {
        String r = replyToRecipient;
        replyToRecipient = "";
        return r;
    }

    public static String consumeReplySubject() {
        String s = replyToSubject;
        replyToSubject = "";
        return s;
    }
}