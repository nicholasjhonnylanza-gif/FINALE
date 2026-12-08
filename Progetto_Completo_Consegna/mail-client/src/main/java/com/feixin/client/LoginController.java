package com.feixin.client;

import com.feixin.client.AuthClientService.AuthResponse;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label feedbackLabel;

    private final AuthClientService authService = new AuthClientService();
    private boolean busy = false;

    @FXML
    private void handleLogin() {
        if (busy) return;

        String user = usernameField.getText().trim().toLowerCase();
        String pass = passwordField.getText();

        if (user.isEmpty() || pass.isEmpty()) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Inserisci username e password.");
            return;
        }

        String defaultDomain = ClientConfig.get("mail.domain", "azienda.local");
        String email = user.contains("@") ? user : user + "@" + defaultDomain;

        busy = true;
        feedbackLabel.setTextFill(Color.web("#0056D2"));
        feedbackLabel.setText("Verifica credenziali...");

        new Thread(() -> {
            AuthResponse res = authService.login(email, pass);
            Platform.runLater(() -> {
                busy = false;
                if (res.success()) {
                    SessionContext.clear();
                    SessionContext.setCurrentUserEmail(res.email());
                    SessionContext.setCurrentUserFullName(res.fullName());
                    SessionContext.setAuthToken(res.token());
                    try {
                        App.setRoot("main");
                    } catch (Exception ex) {
                        feedbackLabel.setTextFill(Color.web("#DC2626"));
                        feedbackLabel.setText("Errore apertura casella: " + ex.getMessage());
                    }
                } else {
                    feedbackLabel.setTextFill(Color.web("#DC2626"));
                    feedbackLabel.setText(res.message());
                }
            });
        }).start();
    }

    @FXML
    private void handlePasswordDimenticata() {
        String user = usernameField.getText().trim().toLowerCase();
        if (user.isEmpty()) {
            feedbackLabel.setTextFill(Color.web("#DC2626"));
            feedbackLabel.setText("Scrivi prima il tuo username per recuperare la password.");
        } else {
            String defaultDomain = ClientConfig.get("mail.domain", "azienda.local");
            String email = user.contains("@") ? user : user + "@" + defaultDomain;
            feedbackLabel.setTextFill(Color.web("#0056D2"));
            feedbackLabel.setText("Contatta l'amministratore di sistema per il reset di " + email + ".");
        }
    }

    @FXML
    private void goToRegister() throws Exception {
        App.setRoot("register");
    }
}