package com.feixin.client;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;

import com.feixin.client.MailClientService.MailResult;
import com.feixin.client.SessionContext.EmailItem;

import it.azienda.mail.common.Allegato;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;

/**
 * Controller JavaFX della schermata principale del client email.
 * Gestisce cartelle, ricerca, lettura dei messaggi, allegati,
 * eliminazione/ripristino e sincronizzazione automatica.
 */
public class MainController{

    /** Cartelle disponibili nel client. */
    private enum Cartella{INBOX, SENT, TRASH}

    @FXML private Label userEmailLabel;
    @FXML private Label folderTitleLabel;
    @FXML private TextField searchField;
    @FXML private ListView<EmailItem> emailListView;

    @FXML private Button inboxNavButton;
    @FXML private Button sentNavButton;
    @FXML private Button trashNavButton;
    @FXML private Button refreshButton;
    @FXML private ProgressIndicator loadingSpinner;

    @FXML private VBox emptyStateBox;
    @FXML private VBox detailContainer;
    @FXML private Label detailSubjectLabel;
    @FXML private Label detailSenderLabel;
    @FXML private Label detailDateLabel;
    @FXML private TextArea detailBodyArea;

    @FXML private Button replyButton;
    @FXML private Button restoreButton;
    @FXML private Button deleteButton;

    @FXML private HBox attachmentsBox;
    @FXML private Label attachmentNameLabel;

    private final MailClientService servizioEmail = new MailClientService();
    private final AuthClientService servizioAccesso = new AuthClientService();
    private final ObservableList<EmailItem> cestino = FXCollections.observableArrayList();

    private FilteredList<EmailItem> listaFiltrata;
    private Cartella cartellaCorrente = Cartella.INBOX;
    private Timeline timerAggiornamento;

    private static final String STILE_ATTIVO = "-fx-background-color: #E0E7FF; -fx-text-fill: #0056D2; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;";
    private static final String STILE_NORMALE = "-fx-background-color: transparent; -fx-text-fill: #334155; -fx-background-radius: 6; -fx-cursor: hand;";

    /** Inizializza la vista, i controlli e l'aggiornamento automatico. */
    @FXML
    public void initialize(){
        userEmailLabel.setText(SessionContext.getCurrentUserEmail());
        mostraDettagli(false);
        impostaGraficaLista();
        attivaSelezioneEmail();
        attivaRicerca();
        avviaAggiornamentoAutomatico();
        showInbox();
    }

    /** Mostra i dettagli dell'email cliccata e la segna come letta. */
    private void attivaSelezioneEmail(){
        emailListView.getSelectionModel().selectedItemProperty().addListener((osservatore, vecchia, email)->{
            if(email == null){
                mostraDettagli(false);
                return;
            }
            riempiDettagli(email);
            segnaComeLetta(email);
        });
    }

    /** Compila i campi del pannello di lettura con i dati dell'email. */
    private void riempiDettagli(EmailItem email){
        mostraDettagli(true);
        detailSubjectLabel.setText(email.subject());
        detailSenderLabel.setText(cartellaCorrente == Cartella.SENT ? "A: " + email.recipient(): "Da: " + email.sender());
        detailDateLabel.setText(email.date());
        detailBodyArea.setText(pulisciHtml(email.body()));

        List<Allegato> allegati = email.attachments();
        boolean ciSonoAllegati = allegati != null && !allegati.isEmpty();
        if(ciSonoAllegati){
            String altri = allegati.size()> 1 ? " (+" +(allegati.size()- 1)+ " altri)" : "";
            attachmentNameLabel.setText("📎 " + allegati.get(0).getNomeFile()+ altri);
        }
        impostaVisibile(attachmentsBox, ciSonoAllegati);
    }

    /** Segna un'email ricevuta come letta in locale e sul server. */
    private void segnaComeLetta(EmailItem email){
        if(cartellaCorrente != Cartella.INBOX || email.read()|| email.id()<= 0)return;

        int posizione = SessionContext.getInbox().indexOf(email);
        if(posizione >= 0){
            EmailItem emailLetta = new EmailItem(
                    email.id(), email.sender(), email.recipient(),
                    email.subject(), email.body(), email.date(),
                    true, email.attachments()
            );
            SessionContext.getInbox().set(posizione, emailLetta);
            emailListView.getSelectionModel().select(emailLetta);
            aggiornaContatoreNonLette();
        }
        new Thread(()->servizioEmail.markAsRead(SessionContext.getAuthToken(), email.id())).start();
    }

    /** Filtra la lista email in tempo reale mentre l'utente scrive. */
    private void attivaRicerca(){
        searchField.textProperty().addListener((osservatore, vecchioTesto, testo)->{
            if(listaFiltrata == null)return;
            String filtro = testo == null ? "" : testo.trim().toLowerCase();
            listaFiltrata.setPredicate(email -> filtro.isEmpty()
                    || email.subject().toLowerCase().contains(filtro)
                    || email.sender().toLowerCase().contains(filtro)
                    || email.recipient().toLowerCase().contains(filtro));
        });
    }

    /** Aggiorna automaticamente inbox e posta inviata ogni 20 secondi. */
    private void avviaAggiornamentoAutomatico(){
        timerAggiornamento = new Timeline(new KeyFrame(Duration.seconds(20), evento ->{
            if(cartellaCorrente != Cartella.TRASH)aggiornaCartella(true);
        }));
        timerAggiornamento.setCycleCount(Timeline.INDEFINITE);
        timerAggiornamento.play();
    }

    /** Personalizza l'aspetto delle righe nella lista email. */
    private void impostaGraficaLista(){
        emailListView.setCellFactory(lista -> new ListCell<>(){
            @Override
            protected void updateItem(EmailItem email, boolean vuota){
                super.updateItem(email, vuota);
                if(vuota || email == null){
                    setText(null);
                    setStyle("");
                    return;
                }
                boolean nonLetta =(cartellaCorrente == Cartella.INBOX && !email.read());
                String pallino = nonLetta ? "● " : "✓ ";
                String graffetta =(email.attachments()!= null && !email.attachments().isEmpty())? " 📎" : "";
                String contatto =(cartellaCorrente == Cartella.SENT)? email.recipient(): email.sender();

                setText(pallino + contatto + " — " + email.subject()+ graffetta + "\n    " + email.date());
                setStyle(nonLetta
                        ? "-fx-font-weight: bold; -fx-text-fill: #0F172A; -fx-background-color: #F0F7FF; -fx-padding: 8;"
                        : "-fx-font-weight: normal; -fx-text-fill: #475569; -fx-padding: 8;");
            }
        });
    }

    /** Apre la Posta in arrivo. */
    @FXML
    private void showInbox(){
        cambiaCartella(Cartella.INBOX, "Posta in arrivo", SessionContext.getInbox(), true);
    }

    /** Apre la Posta inviata. */
    @FXML
    private void showSent(){
        cambiaCartella(Cartella.SENT, "Posta inviata", SessionContext.getSent(), true);
    }

    /** Apre la Posta eliminata. */
    @FXML
    private void showTrash(){
        cambiaCartella(Cartella.TRASH, "Posta Eliminata (" + cestino.size()+ ")", cestino, false);
    }

    /** Cambia cartella, aggiorna la grafica e scarica i dati se richiesto. */
    private void cambiaCartella(Cartella cartella, String titolo, ObservableList<EmailItem> messaggi, boolean scarica){
        cartellaCorrente = cartella;
        folderTitleLabel.setText(titolo);
        aggiornaStileMenu();
        pulisciSelezione();
        listaFiltrata = new FilteredList<>(messaggi, email -> true);
        emailListView.setItems(listaFiltrata);
        if(scarica)aggiornaCartella(false);
    }

    /** Aggiorna manualmente la cartella aperta. */
    @FXML
    private void handleRefresh(){
        if(cartellaCorrente == Cartella.TRASH){
            aggiornaTitoloCestino();
        }else{
            aggiornaCartella(false);
        }
    }

    /** Scarica i messaggi dal server su un thread separato. */
    private void aggiornaCartella(boolean silenziosa){
        String codiceSessione = SessionContext.getAuthToken();
        if(codiceSessione == null || codiceSessione.isBlank()|| cartellaCorrente == Cartella.TRASH)return;

        Cartella cartellaDaAggiornare = cartellaCorrente;
        if(!silenziosa)impostaCaricamento(true);

        new Thread(()->{
            MailResult risultato =(cartellaDaAggiornare == Cartella.INBOX)
                    ? servizioEmail.fetchInbox(codiceSessione)
                    : servizioEmail.fetchSent(codiceSessione);
            Platform.runLater(()->{
                if(!silenziosa)impostaCaricamento(false);
                if(risultato.success()){
                    if(cartellaDaAggiornare == Cartella.INBOX){
                        SessionContext.getInbox().setAll(risultato.emails());
                        aggiornaContatoreNonLette();
                    }else if(cartellaDaAggiornare == Cartella.SENT){
                        SessionContext.getSent().setAll(risultato.emails());
                    }
                }else if(!silenziosa){
                    mostraDettagli(true);
                    detailSubjectLabel.setText("Errore aggiornamento");
                    detailBodyArea.setText(risultato.message());
                }
            });
        }).start();
    }

    /** Apre la finestra per scrivere un nuovo messaggio. */
    @FXML
    private void handleNewMessage(){
        try{
            App.openModal("compose", "FeiXin - Nuovo Messaggio");
            if(cartellaCorrente != Cartella.TRASH)aggiornaCartella(false);
        }catch(Exception errore){
            mostraDettagli(true);
            detailSubjectLabel.setText("Errore apertura finestra: " + errore.getMessage());
        }
    }

    /** Prepara la risposta al messaggio selezionato. */
    @FXML
    private void handleReply(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null)return;

        String destinatario =(cartellaCorrente == Cartella.SENT)? email.recipient(): email.sender();
        String dominio = "@" + ClientConfig.get("mail.domain", "azienda.local");
        String utente = destinatario.endsWith(dominio)
                ? destinatario.substring(0, destinatario.length()- dominio.length())
                : destinatario;
        String oggetto = email.subject().startsWith("Re: ")? email.subject(): "Re: " + email.subject();

        SessionContext.setReplyDraft(utente, oggetto);
        handleNewMessage();
    }

    /** Sposta l'email nel cestino oppure la elimina definitivamente. */
    @FXML
    private void handleDelete(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null)return;

        pulisciSelezione();
        boolean ricevuta = isEmailRicevuta(email);

        if(cartellaCorrente == Cartella.TRASH){
            cestino.remove(email);
            aggiornaTitoloCestino();
        }else{
            if(cartellaCorrente == Cartella.INBOX){
                SessionContext.getInbox().remove(email);
                aggiornaContatoreNonLette();
            }else{
                SessionContext.getSent().remove(email);
            }
            if(!cestino.contains(email))cestino.add(0, email);
        }

        if(email.id()> 0){
            String codiceSessione = SessionContext.getAuthToken();
            new Thread(()->servizioEmail.deleteMessage(codiceSessione, email.id(), ricevuta)).start();
        }
    }

    /** Ripristina un'email dal cestino nella cartella originale. */
    @FXML
    private void handleRestore(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null || cartellaCorrente != Cartella.TRASH)return;

        cestino.remove(email);
        if(isEmailRicevuta(email)){
            SessionContext.getInbox().add(0, email);
            aggiornaContatoreNonLette();
        }else{
            SessionContext.getSent().add(0, email);
        }
        aggiornaTitoloCestino();
        pulisciSelezione();
    }

    /** Salva su disco il primo allegato dell'email selezionata. */
    @FXML
    private void handleDownloadAttachment(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null || email.attachments()== null || email.attachments().isEmpty())return;

        Allegato allegato = email.attachments().get(0);
        FileChooser finestraFile = new FileChooser();
        finestraFile.setTitle("Salva allegato");
        finestraFile.setInitialFileName(allegato.getNomeFile());
        File destinazione = finestraFile.showSaveDialog(emailListView.getScene().getWindow());

        if(destinazione != null){
            try{
                Files.write(destinazione.toPath(), Base64.getDecoder().decode(allegato.getContenutoBase64()));
            }catch(Exception errore){
                detailBodyArea.setText("Errore salvataggio allegato: " + errore.getMessage());
            }
        }
    }

    /** Chiude la sessione e torna alla schermata di login. */
    @FXML
    private void handleLogout()throws Exception{
        if(timerAggiornamento != null)timerAggiornamento.stop();
        String codiceSessione = SessionContext.getAuthToken();
        SessionContext.clear();
        new Thread(()->servizioAccesso.logout(codiceSessione)).start();
        App.setRoot("login");
    }

    /** Controlla se l'email appartiene alla posta in arrivo dell'utente. */
    private boolean isEmailRicevuta(EmailItem email){
        if(cartellaCorrente == Cartella.INBOX)return true;
        if(cartellaCorrente == Cartella.SENT)return false;
        String miaEmail = SessionContext.getCurrentUserEmail();
        return miaEmail == null || !miaEmail.equalsIgnoreCase(email.sender());
    }

    /** Mostra o nasconde un elemento grafico JavaFX. */
    private void impostaVisibile(Node elemento, boolean visibile){
        elemento.setVisible(visibile);
        elemento.setManaged(visibile);
    }

    /** Mostra o nasconde il pannello di lettura e adatta i pulsanti. */
    private void mostraDettagli(boolean visibile){
        impostaVisibile(detailContainer, visibile);
        impostaVisibile(emptyStateBox, !visibile);

        boolean nelCestino =(cartellaCorrente == Cartella.TRASH);
        impostaVisibile(replyButton, !nelCestino);
        impostaVisibile(restoreButton, nelCestino);
        deleteButton.setText(nelCestino ? "Elimina definitivamente" : "Elimina");
    }

    /** Svuota la selezione e i campi del pannello di lettura. */
    private void pulisciSelezione(){
        emailListView.getSelectionModel().clearSelection();
        detailSubjectLabel.setText("");
        detailSenderLabel.setText("");
        detailDateLabel.setText("");
        detailBodyArea.clear();
        impostaVisibile(attachmentsBox, false);
        mostraDettagli(false);
    }

    /** Mostra o nasconde l'indicatore di caricamento. */
    private void impostaCaricamento(boolean attivo){
        impostaVisibile(loadingSpinner, attivo);
        refreshButton.setDisable(attivo);
    }

    /** Evidenzia nel menu laterale la cartella selezionata. */
    private void aggiornaStileMenu(){
        inboxNavButton.setStyle(cartellaCorrente == Cartella.INBOX ? STILE_ATTIVO : STILE_NORMALE);
        sentNavButton.setStyle(cartellaCorrente == Cartella.SENT ? STILE_ATTIVO : STILE_NORMALE);
        trashNavButton.setStyle(cartellaCorrente == Cartella.TRASH ? STILE_ATTIVO : STILE_NORMALE);
    }

    /** Aggiorna il numero di email non lette sul pulsante Posta in arrivo. */
    private void aggiornaContatoreNonLette(){
        long nonLette = SessionContext.getInbox().stream().filter(email -> !email.read()).count();
        inboxNavButton.setText(nonLette > 0 ? "Posta in arrivo (" + nonLette + ")" : "Posta in arrivo");
    }

    /** Aggiorna il titolo del cestino con il numero di messaggi presenti. */
    private void aggiornaTitoloCestino(){
        folderTitleLabel.setText("Posta Eliminata (" + cestino.size()+ ")");
    }

    /** Rimuove i tag HTML dal testo per renderlo leggibile nella TextArea. */
    private String pulisciHtml(String testo){
        if(testo == null)return "";
        return testo.replaceAll("(?i)<br\\s*/?>", "\n")
                    .replaceAll("(?i)</p>", "\n\n")
                    .replaceAll("<[^>]+>", "")
                    .trim();
    }
}