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

/*
 * Controller of the Stalls window (stalls.fxml).
 *
 * It lets the user add, view, update, delete and search stalls (CRUD).
 * It also protects the link between stalls and horses:
 * a full stall or a stall with horses inside cannot be changed in a wrong way.
 *
 * The data itself is not stored here. It comes from the shared DataStore,
 * so it is kept when the user moves between windows and saved to file.
 */
public class StallController {

    // ===== Form components (linked to stalls.fxml by their fx:id) =====
    // @FXML connects each variable to the element with the same fx:id.

    @FXML
    private TextField numberField;      // stall number, e.g. "A-01"

    @FXML
    private TextField capacityField;    // how many horses the stall can hold

    @FXML
    private ComboBox<String> locationCombo;   // drop-down list of blocks

    @FXML
    private Button addButton;

    @FXML
    private Button updateButton;

    @FXML
    private Button deleteButton;

    @FXML
    private TextField searchField;      // live search box above the table

    @FXML
    private Label statusLabel;          // text under the table (totals)

    // ===== Table components =====
    // TableView<Stall>: every row of the table is one Stall object.
    // TableColumn<Stall, X>: a column that shows a value of type X from each Stall.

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
    private TableColumn<Stall, String> horsesCol;   // calculated: "horses / capacity"

    // ===== Shared data =====
    // We take the ONE shared DataStore (Singleton), not a new list.
    // "stalls" is the same list that DataStore saves to stalls.txt,
    // so any add / update / delete here is saved automatically.
    private final DataStore store = DataStore.getInstance();

    private final ObservableList<Stall> stalls = store.getStalls();

    /*
     * Runs automatically when the Stalls window opens (after stalls.fxml is loaded).
     * It prepares the window: combo box values, table columns, search,
     * sorting and the property event listeners.
     */
    @FXML
    private void initialize() {

        // Values of the Location drop-down list
        locationCombo.getItems().setAll(
                "Block A",
                "Block B",
                "Block C",
                "Block D"
        );

        // Link each column to a getter of Stall.
        // PropertyValueFactory("stallID") calls getStallID() for every row.
        idCol.setCellValueFactory(
                new PropertyValueFactory<>("stallID"));

        numberCol.setCellValueFactory(
                new PropertyValueFactory<>("stallNumber"));

        capacityCol.setCellValueFactory(
                new PropertyValueFactory<>("capacity"));

        locationCol.setCellValueFactory(
                new PropertyValueFactory<>("location"));

        // LAMBDA: the "Horses" column has no getter in Stall because the value
        // is calculated. For each row (cell) we count the horses in this stall
        // from DataStore and show it as text, e.g. "2 / 3".
        horsesCol.setCellValueFactory(cell -> new SimpleStringProperty(
                store.horsesInStall(cell.getValue().getStallID())
                + " / " + cell.getValue().getCapacity()));

        // FilteredList shows only the stalls that match a condition (Predicate).
        // "stall -> true" is a LAMBDA that means: show all stalls at the start.
        FilteredList<Stall> filteredStalls =
                new FilteredList<>(stalls, stall -> true);

        // PROPERTY EVENT 1 (live search):
        // a ChangeListener (written as a LAMBDA) on the text of the search box.
        // Every time the user types or deletes a letter, we change the
        // Predicate of the FilteredList, so the table updates immediately.
        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

            // Lower case so the search is not case sensitive ("a-01" finds "A-01")
            String keyword = newValue.trim()
                    .toLowerCase(Locale.ROOT);

            // PREDICATE (lambda): keep the stall if its number OR location
            // contains the keyword
            filteredStalls.setPredicate(stall ->
                    stall.getStallNumber().toLowerCase(Locale.ROOT)
                            .contains(keyword)
                    ||
                    stall.getLocation().toLowerCase(Locale.ROOT)
                            .contains(keyword));
        });

        // SortedList on top of the FilteredList, so search and sorting work together.
        SortedList<Stall> sortedStalls =
                new SortedList<>(filteredStalls);

        // BINDING: when the user clicks a column header, the table's sort order
        // is copied to the list automatically.
        sortedStalls.comparatorProperty()
                .bind(stallTable.comparatorProperty());

        // The chain is: stalls -> filteredStalls (search) -> sortedStalls (sort) -> table
        stallTable.setItems(sortedStalls);

        // PROPERTY EVENT 2 (selection listener, LAMBDA):
        // runs whenever the selected row changes, with the mouse
        // or with the keyboard arrow keys.
        stallTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldStall, newStall) -> {

            // Fill the form with the selected stall
            if (newStall != null) {
                showStall(newStall);
            }

            // Update and Delete are enabled only when a stall is selected
            boolean selected = newStall != null;
            updateButton.setDisable(!selected);
            deleteButton.setDisable(!selected);
        });

        // PROPERTY EVENT 3 (live input check, LAMBDA):
        // while the user types the capacity, show a red border if it is
        // not a positive whole number.
        // Regex "[1-9][0-9]*" = first digit 1-9, then any digits (so 0, -1, "ab" are wrong).
        capacityField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

            boolean valid = newValue.isEmpty()
                    || newValue.trim().matches("[1-9][0-9]*");

            // Ternary operator: (condition ? if true : if false)
            capacityField.setStyle(valid ? ""
                    : "-fx-border-color: #d9534f; -fx-border-width: 2;");
        });

        // Nothing is selected when the window opens
        updateButton.setDisable(true);
        deleteButton.setDisable(true);

        updateStatus();
    }

    /*
     * CREATE (Action event of the Add button).
     * Checks the input, builds a new Stall and adds it to the shared list.
     * The new stall is saved to the file automatically by DataStore.
     */
    @FXML
    private void handleAdd() {

        // null = we are adding a new stall (not editing one)
        if (!validateInput(null)) {
            return;
        }

        Stall stall = new Stall(
                store.nextStallId(),                               // new ID = biggest ID + 1
                numberField.getText().trim(),
                Integer.parseInt(capacityField.getText().trim()),  // text -> number
                locationCombo.getValue()
        );

        // Adding to the shared list updates the table, the Horses window
        // and the file at the same time
        stalls.add(stall);

        handleClear();

        showAlert(Alert.AlertType.INFORMATION,
                "Success", "Stall added successfully.");
    }

    /*
     * READ (Mouse event: onMouseClicked on the table).
     * When the user clicks a row, the stall's data is shown in the form.
     */
    @FXML
    private void handleRowClick() {

        Stall selected =
                stallTable.getSelectionModel().getSelectedItem();

        // selected is null if the user clicked an empty part of the table
        if (selected != null) {
            showStall(selected);
        }
    }

    /*
     * UPDATE (Action event of the Update button).
     * Replaces the selected stall with the new values from the form.
     * The capacity cannot become less than the horses already inside.
     */
    @FXML
    private void handleUpdate() {

        Stall selected =
                stallTable.getSelectionModel().getSelectedItem();

        if (selected == null) {

            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Please select a stall first.");

            return;
        }

        // We pass the selected stall so the duplicate check ignores it
        if (!validateInput(selected)) {
            return;
        }

        int newCapacity = Integer.parseInt(capacityField.getText().trim());
        long assigned = store.horsesInStall(selected.getStallID());

        // Relation rule: capacity cannot be less than the horses already inside
        if (newCapacity < assigned) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "This stall already has " + assigned
                    + " horse(s). Capacity cannot be less than that.");

            return;
        }

        // Keep the SAME ID, because horses are linked to the stall by its ID
        Stall updatedStall = new Stall(
                selected.getStallID(),
                numberField.getText().trim(),
                newCapacity,
                locationCombo.getValue()
        );

        // Replace the old stall in the same position of the list
        int index = stalls.indexOf(selected);

        stalls.set(index, updatedStall);

        handleClear();

        showAlert(Alert.AlertType.INFORMATION,
                "Success", "Stall updated successfully.");
    }

    /*
     * DELETE (Action event of the Delete button).
     * Removes the selected stall after a confirmation dialog.
     * A stall that still has horses cannot be deleted.
     */
    @FXML
    private void handleDelete() {

        Stall selected =
                stallTable.getSelectionModel().getSelectedItem();

        if (selected == null) {

            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Please select a stall first.");

            return;
        }

        // Relation rule: horses must not point to a stall that does not exist
        long assigned = store.horsesInStall(selected.getStallID());
        if (assigned > 0) {

            showAlert(Alert.AlertType.WARNING,
                    "Cannot Delete",
                    "Stall " + selected.getStallNumber() + " has "
                    + assigned + " horse(s). Move them to another stall first.");

            return;
        }

        // Ask the user to confirm (OK / Cancel)
        Alert confirmation =
                new Alert(Alert.AlertType.CONFIRMATION);

        confirmation.setTitle("Confirm Delete");
        confirmation.setHeaderText(null);

        confirmation.setContentText(
                "Are you sure you want to delete stall "
                + selected.getStallNumber() + "?");

        // showAndWait() waits for the user's answer.
        // If the window is closed with X, we treat it as Cancel.
        if (confirmation.showAndWait()
                .orElse(ButtonType.CANCEL) == ButtonType.OK) {

            stalls.remove(selected);

            handleClear();

            showAlert(Alert.AlertType.INFORMATION,
                    "Success", "Stall deleted successfully.");
        }
    }

    /*
     * Action event of the Clear button (also used after add / update / delete).
     * Empties the form, removes the selection and refreshes the table.
     */
    @FXML
    private void handleClear() {

        numberField.clear();
        capacityField.clear();
        locationCombo.setValue(null);

        stallTable.getSelectionModel().clearSelection();

        // refresh() recalculates the "Horses" column, because it is a calculated value
        stallTable.refresh();

        updateStatus();
    }

    /*
     * Fills the form with the data of one stall.
     * Used by the selection listener and by handleRowClick (no duplicated code).
     */
    private void showStall(Stall stall) {

        numberField.setText(stall.getStallNumber());
        capacityField.setText(String.valueOf(stall.getCapacity()));   // number -> text
        locationCombo.setValue(stall.getLocation());
    }

    /*
     * VALIDATION (R6): checks the form before saving.
     * Returns true if everything is correct, otherwise shows a warning and returns false.
     *
     * @param current the stall being edited, or null when adding a new stall
     */
    private boolean validateInput(Stall current) {

        String number = numberField.getText().trim();

        // 1) The stall number must not be empty
        if (number.isEmpty()) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "Please enter the stall number.");

            return false;
        }

        // 2) The stall number must be unique (STREAM + LAMBDA)
        // filter: skip the stall we are editing (otherwise it would find itself)
        // anyMatch: true if ANY other stall already has the same number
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

        // 3) The capacity must be a whole number of at least 1.
        // try/catch: parseInt throws NumberFormatException for text like "abc",
        // so we catch it and show a message instead of crashing.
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

        // 4) A location must be selected
        if (locationCombo.getValue() == null) {

            showAlert(Alert.AlertType.WARNING,
                    "Validation Error",
                    "Please select a location.");

            return false;
        }

        return true;
    }

    /*
     * Updates the text under the table: total stalls and stalls that still have space.
     */
    private void updateStatus() {

        statusLabel.setText(
                "Total stalls: " + stalls.size()
                + "   |   Free stalls: " + store.freeStallCount());
    }

    /*
     * Reusable method to show a message dialog (information, warning or error),
     * so i don't repeat the same Alert code everywhere.
     */
    private void showAlert(Alert.AlertType type,
                           String title, String message) {

        Alert alert = new Alert(type);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // ===== Navigation (Action events of the side menu buttons) =====
    // Each button calls navigateTo() with the name of the FXML file to open.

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
        // Already on the Stalls page, nothing to do
    }

    @FXML
    private void goReports() {
        navigateTo("reports");
    }

    @FXML
    private void logout() {
        navigateTo("login");
    }

    /*
     * Opens another window by loading its FXML file into the same stage.
     * If the file cannot be loaded, an error message is shown instead of crashing.
     */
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
