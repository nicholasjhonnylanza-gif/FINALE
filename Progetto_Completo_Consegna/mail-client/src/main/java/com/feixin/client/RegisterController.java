package com.feixin.client;

import com.feixin.client.AuthClientService.AuthResponse;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;

public class RegisterController {

    @FXML private TextField nomeField;
    @FXML private TextField cognomeField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confermaPasswordField;
    @FXML private Label feedbackLabel;

    private final AuthClientService authService = new AuthClientService();
    private boolean busy = false;

    @FXML
    private void handleRegistrati() {
        if (busy) return;

        String nome = nomeField.getText().trim();
        String cognome = cognomeField.getText().trim();
        String user = usernameField.getText().trim().toLowerCase();
        String pass = passwordField.getText();
        String confirm = confermaPasswordField.getText();

        if (nome.isEmpty() || cognome.isEmpty() || user.isEmpty()) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Compila nome, cognome e username.");
            return;
        }
        if (pass.length() < 6) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("La password deve contenere almeno 6 caratteri.");
            return;
        }
        if (!pass.equals(confirm)) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Le due password non coincidono.");
            return;
        }

        String defaultDomain = ClientConfig.get("mail.domain", "azienda.local");
        String email = user.contains("@") ? user : user + "@" + defaultDomain;

        busy = true;
        feedbackLabel.setTextFill(Color.web("#0056D2"));
        feedbackLabel.setText("Registrazione in corso...");

        new Thread(() -> {
            AuthResponse res = authService.register(nome, cognome, email, pass);
            Platform.runLater(() -> {
                busy = false;
                if (res.success()) {
                    feedbackLabel.setTextFill(Color.web("#16A34A"));
                    feedbackLabel.setText("Account " + email + " creato! Ora clicca su Accedi.");
                } else {
                    feedbackLabel.setTextFill(Color.web("#DC2626"));
                    feedbackLabel.setText(res.message());
                }
            });
        }).start();
    }

    @FXML
    private void goToLogin() throws Exception {
        App.setRoot("login");
    }
}