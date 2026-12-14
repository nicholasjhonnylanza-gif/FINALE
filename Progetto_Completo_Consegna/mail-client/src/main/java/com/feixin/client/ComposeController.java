package com.feixin.client;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.feixin.client.MailClientService.MailResult;

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.AllegatoHelper;
import it.azienda.mail.common.GestoreBozze;
import it.azienda.mail.common.XMLHelper;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

//Finestra per scrivere e inviare una nuova email con allegati e bozze
public class ComposeController{

    //Peso massimo totale per tutti gli allegati messi insieme (20 MB)
    private static final long Massimi_Bytes = 20L * 1024 * 1024;

    //Campi di testo per destinatario, oggetto e corpo del messaggio
    @FXML private TextField recipientField, subjectField;
    @FXML private TextArea bodyArea;

    //Scritte di stato, menu bozze e pulsanti per allegati, bozze e invio
    @FXML private Label feedbackLabel, attachmentInfoLabel;
    @FXML private MenuButton bozzeMenuButton;
    @FXML private Button attachButton, removeAttachmentButton, deleteBozzaButton, sendButton;

    //Servizio di rete, lista degli allegati scelti e stato della bozza/invio
    private final MailClientService mailService = new MailClientService();
    private final List<Allegato> selectedAttachments = new ArrayList<>();
    private Path bozzaCaricata = null;
    private boolean sending = false;

    //Prepara la finestra appena viene aperta
    @FXML public void initialize(){
        //Controlla se l'utente ha premuto "Rispondi" su un'email precedente e riempie i campi
        String prefillRecipient = SessionContext.recuperaReply();
        String prefillSubject = SessionContext.recuperaSubject();
        if(!prefillRecipient.isEmpty())recipientField.setText(prefillRecipient);
        if(!prefillSubject.isEmpty())subjectField.setText(prefillSubject);

        //Carica nel menu tutte le bozze salvate sul computer
        ripristinaBozza();
    }

    //Fa scegliere uno o piu' file dal computer e li aggiunge agli allegati
    @FXML private void handleAttachFile(){
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Seleziona uno o più file da allegare");
        List<File> files = chooser.showOpenMultipleDialog(recipientField.getScene().getWindow());
        if(files == null || files.isEmpty())return;

        //Calcola il peso dei file gia' allegati prima di aggiungere quelli nuovi
        long currentTotal = AllegatoHelper.calcolaDimensioneTotale(selectedAttachments);

        //Scorre i file scelti controllando che il totale non superi i 20 MB
        for(File file : files){
            if(!file.isFile())continue;
            if(currentTotal + file.length() > Massimi_Bytes){
                setFeedback("Limite massimo allegati superato (max 20 MB totali).", "#DC2626");
                break;
            }
            try{
                //Converte il file in allegato Base64 e lo aggiunge alla lista
                selectedAttachments.add(AllegatoHelper.daFile(file));
                currentTotal += file.length();
                feedbackLabel.setText("");
            }catch(Exception ex){
                setFeedback("Errore lettura file " + file.getName() + ": " + ex.getMessage(), "#DC2626");
            }
        }
        nuovaUI_Allegati();
    }

    //Toglie tutti gli allegati selezionati e aggiorna la scritta
    @FXML private void handleRemoveAttachment(){
        selectedAttachments.clear();
        nuovaUI_Allegati();
    }

    //Aggiorna la scritta con nomi e peso degli allegati e mostra/nasconde il tasto Rimuovi
    private void nuovaUI_Allegati(){
        setVisibile(removeAttachmentButton, !selectedAttachments.isEmpty());
        attachmentInfoLabel.setText(AllegatoHelper.descrizioneAllegati(selectedAttachments));
    }

    /*
 * Salva la bozza corrente in locale in formato XML nella directory ~/.feixin/drafts.
 *
 * Nota architetturale: inizialmente il salvataggio locale delle bozze era stato
 * realizzato tramite file di testo semplice (.txt). Tuttavia, mentre illustravo
 * questa soluzione al Prof. Rosario Villani, ho realizzato che adottare direttamente
 * il formato .xml sarebbe stato un approccio molto più semplice, pulito e coerente
 * con il resto del sistema, poiché consente di riutilizzare i tag e il parser XMLHelper
 * già presenti nel progetto anziché gestire separatori testuali personalizzati;
 * ho quindi deciso di passare direttamente al formato XML.
 */
    @FXML private void SalvaAllegati(){
        String recipient = recipientField.getText().trim();
        String subject = subjectField.getText().trim();
        String body = bodyArea.getText();

        //Impedisce di salvare una bozza completamente vuota
        if(recipient.isEmpty() && subject.isEmpty() && body.isBlank()){
            setFeedback("Scrivi almeno un campo prima di salvare la bozza.", "#DC2626");
            return;
        }
        try{
            //Salva o sovrascrive il file XML e aggiorna il menu delle bozze
            bozzaCaricata = GestoreBozze.salva(bozzaCaricata, recipient, subject, body);
            setVisibile(deleteBozzaButton, true);
            ripristinaBozza();
            setFeedback("Bozza XML salvata in locale (" + bozzaCaricata.getFileName() + ").", "#059669");
        }catch(Exception ex){
            setFeedback("Errore salvataggio bozza: " + ex.getMessage(), "#DC2626");
        }
    }

    //Elimina la bozza aperta al momento
    @FXML private void handleDeleteBozza(){
        if(bozzaCaricata != null)deleteBozzaFile(bozzaCaricata);
    }

    //Cancella il file XML della bozza e pulisce i campi se era aperta
    private void deleteBozzaFile(Path file){
        try{
            GestoreBozze.elimina(file);
            if(file.equals(bozzaCaricata)){
                bozzaCaricata = null;
                setVisibile(deleteBozzaButton, false);
                recipientField.clear();
                subjectField.clear();
                bodyArea.clear();
            }
            ripristinaBozza();
            setFeedback("Bozza eliminata.", "#059669");
        }catch(Exception ex){
            setFeedback("Errore eliminazione bozza: " + ex.getMessage(), "#DC2626");
        }
    }

    //Aggiorna il menu a tendina con tutte le bozze salvate nella cartella locale
    private void ripristinaBozza(){
        bozzeMenuButton.getItems().clear();
        List<Path> files = GestoreBozze.elenca();
        bozzeMenuButton.setText("Bozze (" + files.size() + ")");

        //Se non ci sono bozze mette una voce disattivata
        if(files.isEmpty()){
            MenuItem empty = new MenuItem("Nessuna bozza salvata");
            empty.setDisable(true);
            bozzeMenuButton.getItems().add(empty);
            return;
        }

        //Crea per ogni bozza un sottomenu con "Apri bozza" ed "Elimina bozza"
        for(Path file : files){
            Menu bozzaMenu = new Menu(GestoreBozze.leggiTitolo(file));
            MenuItem openItem = new MenuItem("Apri bozza");
            openItem.setOnAction(e->loadBozzaFromFile(file));
            MenuItem deleteItem = new MenuItem("Elimina bozza");
            deleteItem.setOnAction(e->deleteBozzaFile(file));
            bozzaMenu.getItems().addAll(openItem, deleteItem);
            bozzeMenuButton.getItems().add(bozzaMenu);
        }
    }

    //Apre una bozza salvata e riempie i campi della finestra
    private void loadBozzaFromFile(Path file){
        try{
            String[] dati = GestoreBozze.carica(file);
            recipientField.setText(dati[0]);
            subjectField.setText(dati[1]);
            bodyArea.setText(dati[2]);
            bozzaCaricata = file;
            setVisibile(deleteBozzaButton, true);
            setFeedback("Bozza caricata: " + file.getFileName(), "#0056D2");
        }catch(Exception ex){
            setFeedback("Impossibile leggere la bozza: " + ex.getMessage(), "#DC2626");
        }
    }

    //Controlla i campi e invia l'email al server su un thread separato
    @FXML private void handleSend(){
        if(sending)return;
        String Destinatario = recipientField.getText().trim().toLowerCase();
        String subject = subjectField.getText().trim();
        String body = bodyArea.getText().trim();

        //Verifica che ci siano destinatario, oggetto e almeno testo o un allegato
        if(Destinatario.isEmpty() || subject.isEmpty() || (body.isEmpty() && selectedAttachments.isEmpty())){
            setFeedback("Compila destinatario, oggetto e testo (oppure allega un file).", "#DC2626");
            return;
        }

        //Completa l'indirizzo con @azienda.local se manca e blocca il pulsante Invia
        String recipient = XMLHelper.completaIndirizzo(Destinatario, ClientConfig.get("mail.domain", "azienda.local"));
        sending = true;
        sendButton.setDisable(true);
        setFeedback("Invio messaggio in corso...", "#0056D2");
        List<Allegato> allegatiMessaggio = new ArrayList<>(selectedAttachments);

        //Spedisce l'email in background e aggiorna la finestra al termine
        new Thread(()->{
            MailResult result = mailService.sendEmail(
                    SessionContext.getAuthToken(), SessionContext.getCurrentUserEmail(),
                    recipient, subject, body, allegatiMessaggio);
            Platform.runLater(()->{
                sending = false;
                sendButton.setDisable(false);
                if(result.success()){
                    try{GestoreBozze.elimina(bozzaCaricata);}catch(Exception ignored){}
                    closeWindow();
                }else{
                    setFeedback(result.message(), "#DC2626");
                }
            });
        }).start();
    }

    //Chiude la finestra senza inviare
    @FXML private void handleCancel(){closeWindow();}

    //Mostra o nasconde un elemento grafico JavaFX
    private void setVisibile(Node elemento, boolean visibile){elemento.setVisible(visibile); elemento.setManaged(visibile);}

    //Mostra un messaggio colorato in basso (errore o conferma)
    private void setFeedback(String message, String hexColor){
        feedbackLabel.setTextFill(Color.web(hexColor));
        feedbackLabel.setText(message);
    }

    //Chiude questa finestra
    private void closeWindow(){((Stage)recipientField.getScene().getWindow()).close();}
}
