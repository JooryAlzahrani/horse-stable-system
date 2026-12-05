package com.mycompany.welcomecard.horsestablesystem;

import com.mycompany.welcomecard.horsestablesystem.data.DataStore;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * JavaFX App
 */
public class App extends Application {

    private static Scene scene;

    @Override
    public void start(Stage stage) throws IOException {
        // Load saved data from file before showing any screen
        DataStore.getInstance();

        scene = new Scene(loadFXML("login"), 1000, 620);
        stage.setTitle("Royal Stable - Horse Stable System");
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        // Make sure everything is written to file when the app closes
        DataStore.getInstance().save();
    }

    public static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    private static Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(App.class.getResource("view/" + fxml + ".fxml"));
        return fxmlLoader.load();
    }

    public static void main(String[] args) {
        launch();
    }

}