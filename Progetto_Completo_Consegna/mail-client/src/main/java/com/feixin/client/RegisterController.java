package com.feixin.client;

import com.feixin.client.AuthClientService.AuthResponse;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;

/**
 * Controller della schermata di registrazione.
 * Controlla i campi inseriti e crea un nuovo account sul server.
 */
public class RegisterController{

    @FXML private TextField nomeField;
    @FXML private TextField cognomeField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confermaPasswordField;
    @FXML private Label feedbackLabel;

    private final AuthClientService servizioAccesso = new AuthClientService();
    private boolean inCorso = false;

    /** Gestisce il clic sul pulsante Registrati. */
    @FXML
    private void handleRegistrati(){
        if(inCorso)return;

        String nome = nomeField.getText().trim();
        String cognome = cognomeField.getText().trim();
        String utente = usernameField.getText().trim().toLowerCase();
        String password = passwordField.getText();
        String conferma = confermaPasswordField.getText();

        if(!validaCampi(nome, cognome, utente, password, conferma))return;

        String dominio = ClientConfig.get("mail.domain", "azienda.local");
        String email = utente.contains("@")? utente : utente + "@" + dominio;

        inCorso = true;
        mostraMessaggio(Color.BLUE, "Registrazione in corso...");

        new Thread(()->{
            AuthResponse risposta = servizioAccesso.register(nome, cognome, email, password);
            Platform.runLater(()->{
                inCorso = false;
                if(risposta.success()){
                    mostraMessaggio(Color.GREEN, "Account " + email + " creato! Ora clicca su Accedi.");
                }else{
                    mostraMessaggio(Color.RED, "Errore: " + risposta.message());
                }
            });
        }).start();
    }

    /** Verifica che tutti i campi siano compilati correttamente. */
    private boolean validaCampi(String nome, String cognome, String utente, String password, String conferma){
        if(nome.isEmpty()|| cognome.isEmpty()|| utente.isEmpty()){
            mostraMessaggio(Color.RED, "Errore: compila nome, cognome e username.");
            return false;
        }
        if(password.length()< 6){
            mostraMessaggio(Color.RED, "Errore: la password deve avere almeno 6 caratteri.");
            return false;
        }
        if(!password.equals(conferma)){
            mostraMessaggio(Color.RED, "Errore: le due password non coincidono.");
            return false;
        }
        return true;
    }

    /** Torna alla schermata di login. */
    @FXML
    private void goToLogin()throws Exception{
        App.setRoot("login");
    }

    /** Aggiorna testo e colore dell'etichetta di stato. */
    private void mostraMessaggio(Color colore, String testo){
        feedbackLabel.setTextFill(colore);
        feedbackLabel.setText(testo);
    }
}