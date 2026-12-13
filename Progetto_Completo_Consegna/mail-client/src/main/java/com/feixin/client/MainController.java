package com.feixin.client;

import java.io.File;
import com.feixin.client.MailClientService.MailResult;
import com.feixin.client.SessionContext.EmailItem;
import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.AllegatoHelper;
import it.azienda.mail.common.XMLHelper;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.util.Duration;

//Schermata principale per leggere, cercare, rispondere ed eliminare le email
public class MainController{

    //Elenco delle tre cartelle disponibili nel menu a sinistra
    private enum Cartella{INBOX, SENT, TRASH}

    //Elementi grafici di intestazione, ricerca, lista e pannello di lettura
    @FXML private Label userEmailLabel, folderTitleLabel, detailSubjectLabel, detailSenderLabel, detailDateLabel, attachmentNameLabel;
    @FXML private TextField searchField;
    @FXML private ListView<EmailItem> emailListView;
    @FXML private TextArea detailBodyArea;
    @FXML private VBox emptyStateBox, detailContainer;
    @FXML private HBox attachmentsBox;

    //Pulsanti del menu, pulsanti azione sull'email e rotella di caricamento
    @FXML private Button inboxNavButton, sentNavButton, trashNavButton, refreshButton, replyButton, restoreButton, deleteButton;
    @FXML private ProgressIndicator loadingSpinner;

    //Servizi per comunicare con i server e lista locale del cestino
    private final MailClientService servizioEmail = new MailClientService();
    private final AuthClientService servizioAccesso = new AuthClientService();
    private final ObservableList<EmailItem> cestino = FXCollections.observableArrayList();

    //Lista filtrata per la ricerca, cartella aperta e timer di aggiornamento
    private FilteredList<EmailItem> listaFiltrata;
    private Cartella cartellaCorrente = Cartella.INBOX;
    private Timeline timerAggiornamento;

    //Stili CSS per evidenziare la cartella selezionata nel menu
    private static final String STILE_ATTIVO = "-fx-background-color: #E0E7FF; -fx-text-fill: #0056D2; -fx-font-weight: bold; -fx-background-radius: 6; -fx-cursor: hand;";
    private static final String STILE_NORMALE = "-fx-background-color: transparent; -fx-text-fill: #334155; -fx-background-radius: 6; -fx-cursor: hand;";

    //Prepara la schermata principale all'avvio
    @FXML public void initialize(){
        userEmailLabel.setText(SessionContext.getCurrentUserEmail());
        mostraDettagli(false);
        impostaGraficaLista();

        //Quando l'utente clicca un'email nella lista, mostra il testo e la segna come letta
        emailListView.getSelectionModel().selectedItemProperty().addListener((obs, vecchia, email)->{
            if(email == null){mostraDettagli(false); return;}
            riempiDettagli(email);
            segnaComeLetta(email);
        });

        //Filtra le email in tempo reale mentre l'utente scrive nella barra di ricerca
        searchField.textProperty().addListener((obs, vecchio, testo)->{
            if(listaFiltrata == null)return;
            String filtro = testo == null ? "" : testo.trim().toLowerCase();
            listaFiltrata.setPredicate(email->filtro.isEmpty()
                    || email.subject().toLowerCase().contains(filtro)
                    || email.sender().toLowerCase().contains(filtro)
                    || email.recipient().toLowerCase().contains(filtro));
        });

        //Controlla se ci sono nuove email ogni 20 secondi senza mostrare la rotella
        timerAggiornamento = new Timeline(new KeyFrame(Duration.seconds(20), e->aggiornaCartella(true)));
        timerAggiornamento.setCycleCount(Timeline.INDEFINITE);
        timerAggiornamento.play();
        showInbox();
    }

    //Riempie il pannello di destra con oggetto, mittente, data, testo e allegati
    private void riempiDettagli(EmailItem email){
        mostraDettagli(true);
        detailSubjectLabel.setText(email.subject());
        detailSenderLabel.setText(cartellaCorrente == Cartella.SENT ? "A: " + email.recipient() : "Da: " + email.sender());
        detailDateLabel.setText(email.date());
        detailBodyArea.setText(XMLHelper.pulisciHtml(email.body()));

        //Mostra la barra degli allegati solo se il messaggio contiene almeno un file
        String riassunto = AllegatoHelper.riassuntoAllegati(email.attachments());
        attachmentNameLabel.setText(riassunto);
        impostaVisibile(attachmentsBox, !riassunto.isEmpty());
    }

    //Segna un'email ricevuta come gia' letta sia sul client che sul server
    private void segnaComeLetta(EmailItem email){
        if(cartellaCorrente != Cartella.INBOX || email.read() || email.id() <= 0)return;
        int posizione = SessionContext.getInbox().indexOf(email);
        if(posizione >= 0){
            EmailItem emailLetta = new EmailItem(email.id(), email.sender(), email.recipient(),
                    email.subject(), email.body(), email.date(), true, email.attachments());
            SessionContext.getInbox().set(posizione, emailLetta);
            emailListView.getSelectionModel().select(emailLetta);
            aggiornaContatoreNonLette();
        }
        //Avvisa il server in background che l'email e' stata letta
        new Thread(()->servizioEmail.markAsRead(SessionContext.getAuthToken(), email.id())).start();
    }

    //Disegna ogni riga della lista con pallino, contatto, oggetto e data
    private void impostaGraficaLista(){
        emailListView.setCellFactory(lista->new ListCell<>(){
            @Override
            protected void updateItem(EmailItem email, boolean vuota){
                super.updateItem(email, vuota);
                if(vuota || email == null){setText(null); setStyle(""); return;}

                //Evidenzia in grassetto azzurro le email ricevute non ancora lette
                boolean nonLetta = (cartellaCorrente == Cartella.INBOX && !email.read());
                String graffetta = (email.attachments() != null && !email.attachments().isEmpty()) ? " 📎" : "";
                String contatto = (cartellaCorrente == Cartella.SENT) ? email.recipient() : email.sender();
                setText((nonLetta ? "● " : "✓ ") + contatto + " — " + email.subject() + graffetta + "\n    " + email.date());
                setStyle(nonLetta
                        ? "-fx-font-weight: bold; -fx-text-fill: #0F172A; -fx-background-color: #F0F7FF; -fx-padding: 8;"
                        : "-fx-font-weight: normal; -fx-text-fill: #475569; -fx-padding: 8;");
            }
        });
    }

    //Pulsanti del menu a sinistra per aprire le cartelle e aggiornare
    @FXML private void showInbox(){cambiaCartella(Cartella.INBOX, "Posta in arrivo");}
    @FXML private void showSent(){cambiaCartella(Cartella.SENT, "Posta inviata");}
    @FXML private void showTrash(){cambiaCartella(Cartella.TRASH, "");}
    @FXML private void handleRefresh(){aggiornaCartella(false);}

    //Cambia cartella attiva, evidenzia il pulsante nel menu e carica i messaggi
    private void cambiaCartella(Cartella cartella, String titolo){
        cartellaCorrente = cartella;
        folderTitleLabel.setText(titolo);
        inboxNavButton.setStyle(cartella == Cartella.INBOX ? STILE_ATTIVO : STILE_NORMALE);
        sentNavButton.setStyle(cartella == Cartella.SENT ? STILE_ATTIVO : STILE_NORMALE);
        trashNavButton.setStyle(cartella == Cartella.TRASH ? STILE_ATTIVO : STILE_NORMALE);
        pulisciSelezione();
        listaFiltrata = new FilteredList<>(getListaCorrente(), email->true);
        emailListView.setItems(listaFiltrata);
        aggiornaCartella(false);
    }

    //Scarica le email dal server in background oppure aggiorna il contatore del cestino
    private void aggiornaCartella(boolean silenziosa){
        if(cartellaCorrente == Cartella.TRASH){if(!silenziosa)aggiornaTitoloCestino(); return;}
        String codiceSessione = SessionContext.getAuthToken();
        if(codiceSessione == null || codiceSessione.isBlank())return;
        Cartella target = cartellaCorrente;
        if(!silenziosa)impostaCaricamento(true);

        //Scarica i messaggi su un thread separato per non bloccare la finestra
        new Thread(()->{
            MailResult risultato = (target == Cartella.INBOX)
                    ? servizioEmail.fetchInbox(codiceSessione)
                    : servizioEmail.fetchSent(codiceSessione);
            Platform.runLater(()->{
                if(!silenziosa)impostaCaricamento(false);
                if(risultato.success()){
                    if(target == Cartella.INBOX){SessionContext.getInbox().setAll(risultato.emails()); aggiornaContatoreNonLette();}
                    else SessionContext.getSent().setAll(risultato.emails());
                }else if(!silenziosa)mostraErrore("Errore aggiornamento", risultato.message());
            });
        }).start();
    }

    //Apre la finestra per scrivere un nuovo messaggio
    @FXML private void handleNewMessage(){
        try{
            App.openModal("compose", "FeiXin - Nuovo Messaggio");
            aggiornaCartella(false);
        }catch(Exception errore){
            mostraErrore("Errore apertura finestra", errore.getMessage());
        }
    }

    //Prepara destinatario e oggetto per rispondere all'email selezionata
    @FXML private void handleReply(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null)return;
        String destinatario = (cartellaCorrente == Cartella.SENT) ? email.recipient() : email.sender();
        String utente = XMLHelper.estraiUtente(destinatario, ClientConfig.get("mail.domain", "azienda.local"));
        SessionContext.setReplyDraft(utente, XMLHelper.preparaOggettoRisposta(email.subject()));
        handleNewMessage();
    }

    //Sposta l'email nel cestino oppure la cancella definitivamente
    @FXML private void handleDelete(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null)return;
        pulisciSelezione();
        boolean ricevuta = isEmailRicevuta(email);
        getListaCorrente().remove(email);
        if(cartellaCorrente == Cartella.TRASH){
            aggiornaTitoloCestino();
        }else{
            if(cartellaCorrente == Cartella.INBOX)aggiornaContatoreNonLette();
            if(!cestino.contains(email))cestino.add(0, email);
        }
        //Comunica al server l'eliminazione del messaggio
        if(email.id() > 0){
            String codiceSessione = SessionContext.getAuthToken();
            new Thread(()->servizioEmail.deleteMessage(codiceSessione, email.id(), ricevuta)).start();
        }
    }

    //Rimette un'email dal cestino nella sua cartella originale
    @FXML private void handleRestore(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null || cartellaCorrente != Cartella.TRASH)return;
        cestino.remove(email);
        if(isEmailRicevuta(email)){SessionContext.getInbox().add(0, email); aggiornaContatoreNonLette();}
        else SessionContext.getSent().add(0, email);
        aggiornaTitoloCestino();
        pulisciSelezione();
    }

    //Fa scegliere dove salvare sul computer l'allegato dell'email selezionata
    @FXML private void handleDownloadAttachment(){
        EmailItem email = emailListView.getSelectionModel().getSelectedItem();
        if(email == null || email.attachments() == null || email.attachments().isEmpty())return;
        Allegato allegato = email.attachments().get(0);
        FileChooser finestraFile = new FileChooser();
        finestraFile.setTitle("Salva allegato");
        finestraFile.setInitialFileName(allegato.getNomeFile());
        File destinazione = finestraFile.showSaveDialog(emailListView.getScene().getWindow());
        if(destinazione != null){
            try{AllegatoHelper.salvaSuFile(allegato, destinazione);}
            catch(Exception errore){detailBodyArea.setText("Errore salvataggio allegato: " + errore.getMessage());}
        }
    }

    //Ferma l'aggiornamento automatico, chiude la sessione e torna al login
    @FXML private void handleLogout()throws Exception{
        if(timerAggiornamento != null)timerAggiornamento.stop();
        String codiceSessione = SessionContext.getAuthToken();
        SessionContext.clear();
        new Thread(()->servizioAccesso.logout(codiceSessione)).start();
        App.setRoot("login");
    }

    //Restituisce la lista delle email della cartella aperta
    private ObservableList<EmailItem> getListaCorrente(){
        return switch(cartellaCorrente){
            case INBOX -> SessionContext.getInbox();
            case SENT -> SessionContext.getSent();
            case TRASH -> cestino;
        };
    }

    //Controlla se l'email era nella posta in arrivo dell'utente
    private boolean isEmailRicevuta(EmailItem email){
        if(cartellaCorrente == Cartella.INBOX)return true;
        if(cartellaCorrente == Cartella.SENT)return false;
        String miaEmail = SessionContext.getCurrentUserEmail();
        return miaEmail == null || !miaEmail.equalsIgnoreCase(email.sender());
    }

    //Mostra o nasconde il pannello di lettura e adatta i pulsanti in alto
    private void mostraDettagli(boolean visibile){
        impostaVisibile(detailContainer, visibile);
        impostaVisibile(emptyStateBox, !visibile);
        boolean nelCestino = (cartellaCorrente == Cartella.TRASH);
        impostaVisibile(replyButton, !nelCestino);
        impostaVisibile(restoreButton, nelCestino);
        deleteButton.setText(nelCestino ? "Elimina definitivamente" : "Elimina");
    }

    //Deseleziona l'email cliccata, pulisce i campi e nasconde il pannello di lettura
    private void pulisciSelezione(){
        emailListView.getSelectionModel().clearSelection();
        detailSubjectLabel.setText("");
        detailSenderLabel.setText("");
        detailDateLabel.setText("");
        detailBodyArea.clear();
        impostaVisibile(attachmentsBox, false);
        mostraDettagli(false);
    }

    //Mostra un messaggio di errore nel pannello di lettura
    private void mostraErrore(String titolo, String dettagli){
        pulisciSelezione();
        mostraDettagli(true);
        detailSubjectLabel.setText(titolo);
        detailBodyArea.setText(dettagli != null ? dettagli : "");
    }

    //Metodi di supporto per visibilita', caricamento, contatore non lette e titolo cestino
    private void impostaVisibile(Node elemento, boolean visibile){elemento.setVisible(visibile); elemento.setManaged(visibile);}
    private void impostaCaricamento(boolean attivo){impostaVisibile(loadingSpinner, attivo); refreshButton.setDisable(attivo);}
    private void aggiornaTitoloCestino(){folderTitleLabel.setText("Posta Eliminata (" + cestino.size() + ")");}
    private void aggiornaContatoreNonLette(){
        int nonLette = 0;
        for(EmailItem email : SessionContext.getInbox())if(!email.read())nonLette++;
        inboxNavButton.setText(nonLette > 0 ? "Posta in arrivo (" + nonLette + ")" : "Posta in arrivo");
    }
}