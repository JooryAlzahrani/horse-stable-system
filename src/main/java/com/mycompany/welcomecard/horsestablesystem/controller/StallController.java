package com.mycompany.welcomecard.horsestablesystem.controller;

import com.mycompany.welcomecard.horsestablesystem.App;
import com.mycompany.welcomecard.horsestablesystem.data.DataStore;
import com.mycompany.welcomecard.horsestablesystem.model.Stall;

import java.io.IOException;
import java.util.Locale;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

public class StallController {

    // Form components
    @FXML
    private TextField numberField;

    @FXML
    private TextField capacityField;

    @FXML
    private ComboBox<String> locationCombo;

    @FXML
    private Button addButton;

    @FXML
    private Button updateButton;

    @FXML
    private Button deleteButton;

    @FXML
    private TextField searchField;

    @FXML
    private Label statusLabel;

    // Table components
    @FXML
    private TableView<Stall> stallTable;

    @FXML
    private TableColumn<Stall, Integer> idCol;

    @FXML
    private TableColumn<Stall, String> numberCol;

    @FXML
    private TableColumn<Stall, Integer> capacityCol;

    @FXML
    private TableColumn<Stall, String> locationCol;

    @FXML
    private TableColumn<Stall, String> horsesCol;

    // Shared data (kept between screens and saved to file)
    private final DataStore store = DataStore.getInstance();

    private final ObservableList<Stall> stalls = store.getStalls();

    // Initialize the interface
    @FXML
    private void initialize() {

        locationCombo.getItems().setAll(
                "Block A",
                "Block B",
                "Block C",
                "Block D"
        );

        idCol.setCellValueFactory(
                new PropertyValueFactory<>("stallID"));

        numberCol.setCellValueFactory(
                new PropertyValueFactory<>("stallNumber"));

        capacityCol.setCellValueFactory(
                new PropertyValueFactory<>("capacity"));

        locationCol.setCellValueFactory(
                new PropertyValueFactory<>("location"));

        // Horses assigned to the stall, e.g. "2 / 3"
        horsesCol.setCellValueFactory(cell -> new SimpleStringProperty(
                store.horsesInStall(cell.getValue().getStallID())
                + " / " + cell.getValue().getCapacity()));

        // Search functionality (Property Event on the search text)
        FilteredList<Stall> filteredStalls =
                new FilteredList<>(stalls, stall -> true);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

            String keyword = newValue.trim()
                    .toLowerCase(Locale.ROOT);

            filteredStalls.setPredicate(stall ->
                    stall.getStallNumber().toLowerCase(Locale.ROOT)
                            .contains(keyword)
                    ||
                    stall.getLocation().toLowerCase(Locale.ROOT)
                            .contains(keyword));
        });

        SortedList<Stall> sortedStalls =
                new SortedList<>(filteredStalls);

        sortedStalls.comparatorProperty()
                .bind(stallTable.comparatorProperty());

        stallTable.setItems(sortedStalls);

        // Property Event: fill the form when the selection changes
        // (works with the mouse and the keyboard arrows)
        stallTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldStall, newStall) -> {

            if (newStall != null) {
                showStall(newStall);
            }

            boolean selected = newStall != null;
            updateButton.setDisable(!selected);
            deleteButton.setDisable(!selected);
        });

        // Property Event: live check of the capacity field
        capacityField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

            boolean valid = newValue.isEmpty()
                    || newValue.trim().matches("[1-9][0-9]*");

            capacityField.setStyle(valid ? ""
                    : "-fx-border-color: #d9534f; -fx-border-width: 2;");
        });

        updateButton.setDisable(true);
        deleteButton.setDisable(true);

        updateStatus();
    }

    // CREATE: Add a stall
    @FXML
    private void handleAdd() {

        if (!validateInput(null)) {
            return;
        }

        Stall stall = new Stall(
                store.nextStallId(),
                numberField.getText().trim(),
                Integer.parseInt(capacityField.getText().trim()),
                locationCombo.getValue()
        );

        stalls.add(stall);

        handleClear();

        showAlert(Alert.AlertType.INFORMATION,
                "Success", "Stall added successfully.");
    }

    // Mouse Event: Select a stall
    @FXML
    private void handleRowClick() {

        Stall selected =
                stallTable.getSelectionModel().getSelectedItem();

        if (selected != null) {
            showStall(selected);
        }
    }

    // UPDATE: Modify a stall
    @FXML
    private void handleUpdate() {

        Stall selected =
                stallTable.getSelectionModel().getSelectedItem();

        if (selected == null) {

            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Please select a stall first.");

            return;
        }

        if (!validateInput(selected)) {
            return;
        }

        int newCapacity = Integer.parseInt(capacityField.getText().trim());
        long assigned = store.horsesInStall(selected.getStallID());

        // Capacity cannot be less than the horses already inside
        if (newCapacity < assigned) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "This stall already has " + assigned
                    + " horse(s). Capacity cannot be less than that.");

            return;
        }

        Stall updatedStall = new Stall(
                selected.getStallID(),
                numberField.getText().trim(),
                newCapacity,
                locationCombo.getValue()
        );

        int index = stalls.indexOf(selected);

        stalls.set(index, updatedStall);

        handleClear();

        showAlert(Alert.AlertType.INFORMATION,
                "Success", "Stall updated successfully.");
    }

    // DELETE: Remove a stall
    @FXML
    private void handleDelete() {

        Stall selected =
                stallTable.getSelectionModel().getSelectedItem();

        if (selected == null) {

            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Please select a stall first.");

            return;
        }

        // A stall with horses inside cannot be deleted
        long assigned = store.horsesInStall(selected.getStallID());
        if (assigned > 0) {

            showAlert(Alert.AlertType.WARNING,
                    "Cannot Delete",
                    "Stall " + selected.getStallNumber() + " has "
                    + assigned + " horse(s). Move them to another stall first.");

            return;
        }

        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);

        confirmation.setTitle("Confirm Delete");
        confirmation.setHeaderText(null);

        confirmation.setContentText(
                "Are you sure you want to delete stall "
                + selected.getStallNumber() + "?");

        if (confirmation.showAndWait()
                .orElse(ButtonType.CANCEL) == ButtonType.OK) {

            stalls.remove(selected);

            handleClear();

            showAlert(Alert.AlertType.INFORMATION,
                    "Success", "Stall deleted successfully.");
        }
    }

    // Clear the form
    @FXML
    private void handleClear() {

        numberField.clear();
        capacityField.clear();
        locationCombo.setValue(null);

        stallTable.getSelectionModel().clearSelection();
        stallTable.refresh();

        updateStatus();
    }

    // Fill the form with a stall's data
    private void showStall(Stall stall) {

        numberField.setText(stall.getStallNumber());
        capacityField.setText(String.valueOf(stall.getCapacity()));
        locationCombo.setValue(stall.getLocation());
    }

    // Input validation (current = the stall being edited, or null when adding)
    private boolean validateInput(Stall current) {

        String number = numberField.getText().trim();

        if (number.isEmpty()) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "Please enter the stall number.");

            return false;
        }

        // Stall numbers must be unique
        boolean duplicate = stalls.stream()
                .filter(s -> current == null
                        || s.getStallID() != current.getStallID())
                .anyMatch(s -> s.getStallNumber().equalsIgnoreCase(number));

        if (duplicate) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "Stall number " + number + " already exists.");

            return false;
        }

        try {

            int capacity = Integer.parseInt(
                    capacityField.getText().trim());

            if (capacity <= 0) {

                showAlert(Alert.AlertType.WARNING,
                        "Validation Error",
                        "Capacity must be at least 1.");

                return false;
            }

        } catch (NumberFormatException e) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "Please enter a valid capacity.");

            return false;
        }

        if (locationCombo.getValue() == null) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "Please select a location.");

            return false;
        }

        return true;
    }

    // Update the status label
    private void updateStatus() {

        statusLabel.setText(
                "Total stalls: " + stalls.size()
                + "   |   Free stalls: " + store.freeStallCount());
    }

    // Reusable alert method
    private void showAlert(Alert.AlertType type,
                           String title, String message) {

        Alert alert = new Alert(type);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // Navigation methods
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
        // Already on the Stalls page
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

            showAlert(Alert.AlertType.ERROR,
                    "Navigation Error",
                    "Unable to open " + page + ".");

            e.printStackTrace();
        }
    }
}
