package com.feixin.client;

import com.feixin.client.AuthClientService.AuthResponse;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;

/**
 * Controller della schermata di login.
 * Valida i dati inseriti, esegue l'accesso e apre la casella email.
 */
public class LoginController{

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label feedbackLabel;

    private final AuthClientService authService = new AuthClientService();
    private boolean inCorso = false;

    /** Gestisce il clic sul pulsante Accedi. */
    @FXML
    private void handleLogin(){
        if(inCorso)return;

        String utente = usernameField.getText().trim().toLowerCase();
        String password = passwordField.getText();

        if(utente.isEmpty()|| password.isEmpty()){
            mostraMessaggio("#DC2626", "Inserisci username e password.");
            return;
        }

        String email = completaEmail(utente);
        inCorso = true;
        mostraMessaggio("#0056D2", "Verifica credenziali...");

        new Thread(()->{
            AuthResponse risposta = authService.login(email, password);
            Platform.runLater(()->{
                inCorso = false;
                if(risposta.success()){
                    avviaSessione(risposta);
                }else{
                    mostraMessaggio("#DC2626", risposta.message());
                }
            });
        }).start();
    }

    /** Salva i dati utente nella sessione e apre la schermata principale. */
    private void avviaSessione(AuthResponse risposta){
        SessionContext.clear();
        SessionContext.setCurrentUserEmail(risposta.email());
        SessionContext.setCurrentUserFullName(risposta.fullName());
        SessionContext.setAuthToken(risposta.token());
        try{
            App.setRoot("main");
        }catch(Exception errore){
            mostraMessaggio("#DC2626", "Errore apertura casella: " + errore.getMessage());
        }
    }

    /** Mostra l'avviso per il recupero della password. */
    @FXML
    private void handlePasswordDimenticata(){
        String utente = usernameField.getText().trim().toLowerCase();
        if(utente.isEmpty()){
            mostraMessaggio("#DC2626", "Scrivi prima il tuo username per recuperare la password.");
        }else{
            mostraMessaggio("#0056D2", "Contatta l'amministratore di sistema per il reset di " + completaEmail(utente)+ ".");
        }
    }

    /** Passa alla schermata di registrazione. */
    @FXML
    private void goToRegister()throws Exception{
        App.setRoot("register");
    }

    /** Aggiunge il dominio aziendale se lo username non contiene gia' @. */
    private String completaEmail(String utente){
        String dominio = ClientConfig.get("mail.domain", "azienda.local");
        return utente.contains("@")? utente : utente + "@" + dominio;
    }

    /** Aggiorna testo e colore dell'etichetta di stato. */
    private void mostraMessaggio(String coloreHex, String testo){
        feedbackLabel.setTextFill(Color.web(coloreHex));
        feedbackLabel.setText(testo);
    }
}