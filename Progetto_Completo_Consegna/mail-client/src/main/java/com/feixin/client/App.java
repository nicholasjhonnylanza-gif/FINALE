package com.feixin.client;

import java.io.IOException;
import java.net.URL;
import java.util.Map;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class App extends Application {

    private static Scene scene;

    private static final Map<String, String> FXML_ALIASES = Map.of(
            "login", "LoginView",
            "register", "RegisterView",
            "main", "MainMailView",
            "compose", "ComposeView"
    );

    @Override
    public void start(Stage stage) throws IOException {
        scene = new Scene(loadFXML("login"), 960, 620);
        stage.setTitle("FeiXin - Posta Aziendale");
        applyAppIcon(stage);
        stage.setScene(scene);
        stage.show();
    }

    public static void setRoot(String fxml) throws IOException {
        if (scene != null) {
            scene.setRoot(loadFXML(fxml));
        }
    }

    private static void applyAppIcon(Stage targetStage) {
        var iconStream = App.class.getResourceAsStream("/images/logo.png");
        if (iconStream != null) {
            targetStage.getIcons().add(new Image(iconStream));
        }
    }

    public static void openModal(String fxml, String title) throws IOException {
        Stage modalStage = new Stage();
        modalStage.initModality(Modality.APPLICATION_MODAL);
        if (scene != null && scene.getWindow() != null) {
            modalStage.initOwner(scene.getWindow());
        }
        modalStage.setTitle(title);
        applyAppIcon(modalStage);
        modalStage.setScene(new Scene(loadFXML(fxml)));
        modalStage.showAndWait();
    }

    private static Parent loadFXML(String fxml) throws IOException {
        URL location = resolveFxmlUrl(fxml);
        if (location == null && FXML_ALIASES.containsKey(fxml)) {
            location = resolveFxmlUrl(FXML_ALIASES.get(fxml));
        }
        if (location == null) {
            throw new IOException("File FXML non trovato: " + fxml + ".fxml");
        }
        return FXMLLoader.load(location);
    }

    private static URL resolveFxmlUrl(String name) {
        URL url = App.class.getResource(name + ".fxml");
        if (url == null) {
            url = App.class.getResource("/" + name + ".fxml");
        }
        return url;
    }

    public static void main(String[] args) {
        launch();
    }
}