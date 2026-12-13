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

/**
 * Classe principale dell'applicazione grafica JavaFX.
 * Gestisce la finestra principale (Stage), il cambio rapido tra le schermate
 * (login, registrazione, casella mail) e l'apertura delle finestre.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class App extends Application{

    //Riferimento alla scena corrente per permettere il cambio schermata
    private static Scene scene;

    //Mappa di compatibilita' con nomi alternativi dei file FXML
    private static final Map<String, String> FXML_ALIASES = Map.of(
            "login", "LoginView",
            "register", "RegisterView",
            "main", "MainMailView",
            "compose", "ComposeView"
);

    /**
     * Inizializza e mostra la finestra principale dell'applicazione caricando la pagina di login.
     */
    @Override
    public void start(Stage stage) throws IOException{
        //Crea la scena iniziale
        scene = new Scene(loadFXML("login"), 960, 620);
        stage.setTitle("FeiXin - Posta Aziendale");
        //Applica il logo aziendale nella barra del titolo
        applyAppIcon(stage);
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Sostituisce il contenuto della finestra principale con una nuova schermata FXML.
     */
    public static void setRoot(String fxml) throws IOException{
        if(scene != null){
            scene.setRoot(loadFXML(fxml));
        }
    }

    /**
     * Carica il logo grafico dalle risorse e lo imposta come icona della finestra indicata.
     */
    private static void applyAppIcon(Stage targetStage){
        var iconStream = App.class.getResourceAsStream("/images/logo.png");
        if(iconStream != null){
            targetStage.getIcons().add(new Image(iconStream));
        }
    }

    /**
     * Apre una finestra secondaria e attende che l'utente la chiuda prima di proseguire.
     */
    public static void openModal(String fxml, String title) throws IOException{
        Stage modalStage = new Stage();
        //Imposta la modalita' bloccante rispetto alla finestra principale
        modalStage.initModality(Modality.APPLICATION_MODAL);
        if(scene != null && scene.getWindow() != null){
            modalStage.initOwner(scene.getWindow());
        }
        modalStage.setTitle(title);
        applyAppIcon(modalStage);
        modalStage.setScene(new Scene(loadFXML(fxml)));
        modalStage.showAndWait();
    }

    /**
     * Cerca e carica un file di interfaccia FXML controllando prima il nome diretto
     * e poi eventuali nomi-brevi configurati.
     */
    private static Parent loadFXML(String fxml) throws IOException{
        URL location = trovaFileFxml(fxml);
        if(location == null && FXML_ALIASES.containsKey(fxml)){
            location = trovaFileFxml(FXML_ALIASES.get(fxml));
        }
        if(location == null){
            throw new IOException("File FXML non trovato: " + fxml + ".fxml");
        }
        return FXMLLoader.load(location);
    }

    /**
     * Risolve il percorso interno (URL) di un file FXML nelle risorse del progetto.
     */
    private static URL trovaFileFxml(String name){
        URL url = App.class.getResource(name + ".fxml");
        if(url == null){
            url = App.class.getResource("/" + name + ".fxml");
        }
        return url;
    }

    /**
     * Metodo main alternativo per avviare direttamente l'applicazione JavaFX.
     */
    public static void main(String[] args){
        launch();
    }
}
