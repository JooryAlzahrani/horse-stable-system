package com.mycompany.welcomecard.horsestablesystem.controller;

import com.mycompany.welcomecard.horsestablesystem.App;
import com.mycompany.welcomecard.horsestablesystem.data.DataStore;
import com.mycompany.welcomecard.horsestablesystem.model.Horse;
import java.io.IOException;
import java.util.Comparator;
import java.util.stream.Collectors;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

public class DashboardController {

    @FXML
    private Label welcomeLabel;

    @FXML
    private Label horseCountLabel;

    @FXML
    private Label ownerCountLabel;

    @FXML
    private Label stallCountLabel;

    @FXML
    private Label freeStallLabel;

    @FXML
    private ListView<String> recentList;
// Initialize the dashboard and display stable statistics
    @FXML
    private void initialize() {
        welcomeLabel.setText("Welcome back!");

        DataStore store = DataStore.getInstance();

        horseCountLabel.setText(String.valueOf(store.getHorses().size()));
        ownerCountLabel.setText(String.valueOf(store.getOwners().size()));
        stallCountLabel.setText(String.valueOf(store.getStalls().size()));
        freeStallLabel.setText(String.valueOf(store.freeStallCount()));
        
        // Display the five horses with the highest IDs
        recentList.getItems().setAll(store.getHorses().stream()
                .sorted(Comparator.comparingInt(Horse::getHorseID).reversed())
                .limit(5)
                .map(h -> h.getName() + "  •  " + h.getBreed()
                        + "  •  Stall " + store.stallNumber(h.getStallID())
                        + "  •  Owner: " + store.ownerName(h.getOwnerID()))
                .collect(Collectors.toList()));
    }
// Handle sidebar navigation
    @FXML
    private void goDashboard() {
        navigateTo("dashboard");
    }

    @FXML
    private void goHorses() {
        navigateTo("horses");
    }

    @FXML
    private void goOwners() {
        navigateTo("owners");
    }

    @FXML
    private void goStalls() {
        navigateTo("stalls");
    }

    @FXML
    private void goReports() {
        navigateTo("reports");
    }

    @FXML
    private void logout() {
        navigateTo("login");
    }

    private void navigateTo(String page) {
        try {
            App.setRoot(page);

        } catch (IOException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Navigation Error");
            alert.setHeaderText(null);
            alert.setContentText("Unable to open " + page + ".");
            alert.showAndWait();

            e.printStackTrace();
        }
    }
}