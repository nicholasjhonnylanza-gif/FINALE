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
 * (login, registrazione, casella mail) e l'apertura delle finestre modali.
 *
 * @author Nicholas Jhonny Lanza
 * @version 2.0
 */
public class App extends Application{

    //Riferimento statico alla scena corrente per permettere il cambio schermata da qualsiasi controller
    private static Scene scene;

    //Mappa di compatibilita' tra nomi brevi delle viste e nomi alternativi dei file FXML
    private static final Map<String, String> FXML_ALIASES = Map.of(
            "login", "LoginView",
            "register", "RegisterView",
            "main", "MainMailView",
            "compose", "ComposeView"
);

    /**
     * Inizializza e mostra la finestra principale dell'applicazione caricando la vista di login.
     *
     * @param stage finestra principale creata automaticamente da JavaFX
     * @throws IOException se il file grafico login.fxml non viene trovato
     */
    @Override
    public void start(Stage stage) throws IOException{
        //Crea la scena iniziale con dimensioni predefinite 960x620 pixel
        scene = new Scene(loadFXML("login"), 960, 620);
        stage.setTitle("FeiXin - Posta Aziendale");
        //Applica il logo aziendale nella barra del titolo della finestra
        applyAppIcon(stage);
        stage.setScene(scene);
        stage.show();
}

    /**
     * Sostituisce il contenuto della finestra principale con una nuova schermata FXML.
     *
     * @param fxml nome del file FXML da caricare (senza estensione .fxml)
     * @throws IOException se il file richiesto non esiste o contiene errori di sintassi
     */
    public static void setRoot(String fxml) throws IOException{
        if(scene != null){
            scene.setRoot(loadFXML(fxml));
}
}

    /**
     * Carica il logo grafico dalle risorse e lo imposta come icona della finestra indicata.
     *
     * @param targetStage finestra a cui assegnare l'icona applicativa
     */
    private static void applyAppIcon(Stage targetStage){
        var iconStream = App.class.getResourceAsStream("/images/logo.png");
        if(iconStream != null){
            targetStage.getIcons().add(new Image(iconStream));
}
}

    /**
     * Apre una finestra secondaria modale (che blocca l'interazione con la finestra sotto)
     * e attende che l'utente la chiuda prima di proseguire.
     *
     * @param fxml nome della vista FXML da mostrare nella finestra modale
     * @param title titolo visualizzato nella barra superiore della finestra
     * @throws IOException se il file FXML non viene trovato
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
     * e poi eventuali alias configurati.
     *
     * @param fxml nome della schermata da caricare
     * @return nodo radice dell'interfaccia grafica pronta da mostrare
     * @throws IOException se nessuna risorsa corrispondente e' disponibile
     */
    private static Parent loadFXML(String fxml) throws IOException{
        URL location = resolveFxmlUrl(fxml);
        if(location == null && FXML_ALIASES.containsKey(fxml)){
            location = resolveFxmlUrl(FXML_ALIASES.get(fxml));
}
        if(location == null){
            throw new IOException("File FXML non trovato: " + fxml + ".fxml");
}
        return FXMLLoader.load(location);
}

    /**
     * Risolve il percorso interno (URL) di un file FXML nelle risorse del progetto.
     *
     * @param name nome base del file senza estensione
     * @return URL della risorsa trovata oppure null se assente
     */
    private static URL resolveFxmlUrl(String name){
        URL url = App.class.getResource(name + ".fxml");
        if(url == null){
            url = App.class.getResource("/" + name + ".fxml");
}
        return url;
}

    /**
     * Metodo main alternativo per avviare direttamente l'applicazione JavaFX.
     *
     * @param args argomenti da riga di comando
     */
    public static void main(String[] args){
        launch();
}
}
