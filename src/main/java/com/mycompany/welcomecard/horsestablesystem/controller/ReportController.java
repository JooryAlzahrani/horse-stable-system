package com.mycompany.welcomecard.horsestablesystem.controller;

import com.mycompany.welcomecard.horsestablesystem.App;
import com.mycompany.welcomecard.horsestablesystem.data.DataStore;
import com.mycompany.welcomecard.horsestablesystem.model.Horse;
import com.mycompany.welcomecard.horsestablesystem.model.Owner;
import com.mycompany.welcomecard.horsestablesystem.model.Stall;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;

/*
 * Controller for the Reports window (reports.fxml).
 *
 * The user chooses a report from the ComboBox and the result is shown
 * as text in the TextArea. The report can also be saved as a .txt file.
 *
 * All the reports are calculated from the shared DataStore using
 * Stream API, Lambda expressions and Collectors (R3).
 * Nothing is stored here: every report is built again from the current data,
 * so it is always up to date.
 */
public class ReportController {

    // ===== Report names =====
    // Constants (static final) so the same text is used in the ComboBox
    // and in the switch of buildReport(). If we change a name, we change it once.
    private static final String HORSES_PER_OWNER = "Horses per owner";
    private static final String HORSES_PER_BREED = "Horses per breed";
    private static final String STALL_OCCUPANCY = "Stall occupancy";
    private static final String AGE_STATISTICS = "Age statistics by breed";
    private static final String GENDER_SUMMARY = "Horses by gender";
    private static final String SUMMARY = "Full summary";

    // ===== Components from reports.fxml (linked by fx:id) =====

    // List of the available reports
    @FXML
    private ComboBox<String> reportCombo;

    // Where the report text is shown
    @FXML
    private TextArea reportArea;

    // Shared data (same horses, owners and stalls as the other windows)
    private final DataStore store = DataStore.getInstance();

    /*
     * Runs automatically when the window opens.
     * Fills the ComboBox and shows the full summary by default.
     */
    @FXML
    private void initialize() {

        reportCombo.getItems().setAll(
                SUMMARY,
                HORSES_PER_OWNER,
                HORSES_PER_BREED,
                STALL_OCCUPANCY,
                AGE_STATISTICS,
                GENDER_SUMMARY
        );

        // PROPERTY EVENT (LAMBDA): a ChangeListener on the ComboBox value.
        // When the user chooses another report, this lambda runs and
        // builds the report at once (no need to press the Generate button).
        // newValue = the report the user just chose.
        reportCombo.valueProperty().addListener(
                (observable, oldValue, newValue) -> {
            if (newValue != null) {
                reportArea.setText(buildReport(newValue));
            }
        });

        // Choosing a value here also fires the listener above,
        // so the summary appears as soon as the window opens
        reportCombo.setValue(SUMMARY);
    }

    /*
     * ACTION EVENT: "Generate" button.
     * Builds the chosen report again (useful to refresh it).
     */
    @FXML
    private void handleGenerate() {

        // VALIDATION (R6): no report chosen -> show a warning and stop
        if (reportCombo.getValue() == null) {
            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Please choose a report first.");
            return;
        }

        reportArea.setText(buildReport(reportCombo.getValue()));
    }

    /*
     * ACTION EVENT: "Export" button.
     * FILE HANDLING (R4): saves the report shown on the screen as a .txt file
     * in a place the user chooses.
     */
    @FXML
    private void handleExport() {

        // VALIDATION (R6): nothing to save
        if (reportArea.getText().isBlank()) {
            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Generate a report first.");
            return;
        }

        // FileChooser = the normal Windows "Save As" dialog
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Report");
        // Show / save text files only
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Text files", "*.txt"));
        // Suggested file name, e.g. "Horses_per_owner.txt"
        chooser.setInitialFileName(
                reportCombo.getValue().replace(' ', '_') + ".txt");

        // Open the dialog over the current window and wait for the user
        File file = chooser.showSaveDialog(
                reportArea.getScene().getWindow());

        if (file == null) {
            return; // user cancelled
        }

        // try/catch: writing a file can fail (no permission, file is open...),
        // so we catch the error and show a message instead of crashing
        try {
            Files.writeString(file.toPath(), reportArea.getText(),
                    StandardCharsets.UTF_8);

            showAlert(Alert.AlertType.INFORMATION,
                    "Success", "Report saved to:\n" + file.getAbsolutePath());

        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR,
                    "Error", "Could not save the file: " + e.getMessage());
        }
    }

    // ---------- Reports (Stream API, Lambda and Collectors) ----------

    /*
     * Builds the full text of one report:
     * a header (title + date and time) and then the report body.
     * StringBuilder is used because we add many pieces of text together.
     */
    private String buildReport(String type) {

        StringBuilder sb = new StringBuilder();

        // Header: report title, current date/time and a line of "="
        sb.append("ROYAL STABLE - ").append(type.toUpperCase()).append('\n');
        sb.append("Generated: ").append(LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append('\n');
        sb.append("=".repeat(50)).append("\n\n");

        // switch: call the method of the chosen report
        switch (type) {
            case HORSES_PER_OWNER:
                sb.append(horsesPerOwner());
                break;
            case HORSES_PER_BREED:
                sb.append(horsesPerBreed());
                break;
            case STALL_OCCUPANCY:
                sb.append(stallOccupancy());
                break;
            case AGE_STATISTICS:
                sb.append(ageStatistics());
                break;
            case GENDER_SUMMARY:
                sb.append(genderSummary());
                break;
            default:
                sb.append(summary());
        }

        return sb.toString();
    }

    /**
     * REPORT 1 - Full summary: totals, capacity, average / oldest / youngest age.
     */
    private String summary() {

        List<Horse> horses = store.getHorses();

        // STREAM: average age of all horses
        // (orElse(0) = if there are no horses, the average is 0)
        double averageAge = horses.stream()
                .mapToInt(Horse::getAge)
                .average()
                .orElse(0);

        // STREAM + LAMBDA: the oldest horse.
        // max() with a Comparator by age, then map() turns the horse into text.
        String oldest = horses.stream()
                .max(Comparator.comparingInt(Horse::getAge))
                .map(h -> h.getName() + " (" + h.getAge() + " years)")
                .orElse("—");

        // Same idea with min(): the youngest horse
        String youngest = horses.stream()
                .min(Comparator.comparingInt(Horse::getAge))
                .map(h -> h.getName() + " (" + h.getAge() + " years)")
                .orElse("—");

        // STREAM: sum of the capacity of all stalls = how many horses the stable can hold
        int totalCapacity = store.getStalls().stream()
                .mapToInt(Stall::getCapacity)
                .sum();

        return "Total horses:      " + horses.size() + '\n'
                + "Total owners:      " + store.getOwners().size() + '\n'
                + "Total stalls:      " + store.getStalls().size() + '\n'
                + "Free stalls:       " + store.freeStallCount() + '\n'
                + "Stable capacity:   " + horses.size() + " / " + totalCapacity + '\n'
                + '\n'
                + String.format("Average age:       %.1f years%n", averageAge)
                + "Oldest horse:      " + oldest + '\n'
                + "Youngest horse:    " + youngest + '\n';
    }

    /*
     * REPORT 2 - Horses per owner: every owner with the number and names of their horses.
     */
    private String horsesPerOwner() {

        // COLLECTORS: groupingBy puts the horses in groups by owner ID.
        // mapping + toList keeps only the horse names in each group.
        // TreeMap::new keeps the keys sorted.
        // Result example: {1=[Najm, Barq], 2=[Reem]}
        Map<Integer, List<String>> byOwner = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getOwnerID,
                        TreeMap::new,
                        Collectors.mapping(Horse::getName, Collectors.toList())));

        if (store.getOwners().isEmpty()) {
            return "No owners yet.\n";
        }

        // STREAM over the owners (not the horses), so an owner with
        // no horses is still shown with 0.
        // sorted() = alphabetical by owner name.
        // LAMBDA in map(): builds one line of text for each owner.
        // getOrDefault = empty list if the owner has no horses.
        // %-25s = text in 25 spaces (to make columns), %2d = number.
        // joining("\n") puts all the lines together, one per line.
        return store.getOwners().stream()
                .sorted(Comparator.comparing(Owner::getName))
                .map(owner -> {
                    List<String> names = byOwner.getOrDefault(
                            owner.getOwnerId(), List.of());
                    return String.format("%-25s %2d horse(s)%s",
                            owner.getName(),
                            names.size(),
                            names.isEmpty() ? "" : "  ->  " + String.join(", ", names));
                })
                .collect(Collectors.joining("\n")) + '\n';
    }

    /*
     * REPORT 3 - Horses per breed: how many horses of each breed, and the percentage.
     */
    private String horsesPerBreed() {

        // COLLECTORS: groupingBy breed + counting() = number of horses in each breed.
        // Result example: {Arabian=2, Friesian=1}
        Map<String, Long> byBreed = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getBreed,
                        TreeMap::new,
                        Collectors.counting()));

        if (byBreed.isEmpty()) {
            return "No horses yet.\n";
        }

        long total = store.getHorses().size();

        // STREAM over the map entries (key = breed, value = count).
        // sorted(... reversed()) = the biggest breed first.
        // LAMBDA in map(): one line with the breed, count and percent (%.0f%%).
        return byBreed.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> String.format("%-18s %3d   (%.0f%%)",
                        e.getKey(), e.getValue(), e.getValue() * 100.0 / total))
                .collect(Collectors.joining("\n")) + '\n';
    }

    /*
     * REPORT 4 - Stall occupancy: for every stall, how many horses are inside,
     * its state (EMPTY / AVAILABLE / FULL) and the horse names.
     * Then the number of stalls in each location.
     */
    private String stallOccupancy() {

        if (store.getStalls().isEmpty()) {
            return "No stalls yet.\n";
        }

        // COLLECTORS: groupingBy stall ID + mapping/joining
        // = the names of the horses in each stall in one text.
        // Result example: {1="Najm", 3="Reem, Barq"}
        Map<Integer, String> horsesByStall = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getStallID,
                        Collectors.mapping(Horse::getName,
                                Collectors.joining(", "))));

        // STREAM + LAMBDA: one line for every stall, sorted by stall number.
        // The nested ternary (? :) decides the state:
        //   0 horses -> EMPTY, horses >= capacity -> FULL, otherwise AVAILABLE.
        String table = store.getStalls().stream()
                .sorted(Comparator.comparing(Stall::getStallNumber))
                .map(s -> {
                    long used = store.horsesInStall(s.getStallID());
                    String state = used == 0 ? "EMPTY"
                            : used >= s.getCapacity() ? "FULL" : "AVAILABLE";
                    return String.format("%-8s %-9s %d/%d  %-10s %s",
                            s.getStallNumber(), s.getLocation(),
                            used, s.getCapacity(), state,
                            horsesByStall.getOrDefault(s.getStallID(), ""));
                })
                .collect(Collectors.joining("\n"));

        // COLLECTORS: groupingBy location + counting = number of stalls in each block
        Map<String, Long> perLocation = store.getStalls().stream()
                .collect(Collectors.groupingBy(
                        Stall::getLocation, TreeMap::new, Collectors.counting()));

        // Turn the map into lines like "Block A: 2 stall(s)"
        String locations = perLocation.entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue() + " stall(s)")
                .collect(Collectors.joining("\n"));

        return table + "\n\nBy location:\n" + locations + '\n';
    }

    /*
     * REPORT 5 - Age statistics: average age of every breed,
     * and how many horses are young (under 5) or adult (5+).
     */
    private String ageStatistics() {

        // COLLECTORS: groupingBy breed + averagingInt(age) = average age per breed
        Map<String, Double> averageByBreed = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getBreed,
                        TreeMap::new,
                        Collectors.averagingInt(Horse::getAge)));

        if (averageByBreed.isEmpty()) {
            return "No horses yet.\n";
        }

        String averages = averageByBreed.entrySet().stream()
                .map(e -> String.format("%-18s average age %.1f", e.getKey(), e.getValue()))
                .collect(Collectors.joining("\n"));

        // COLLECTORS: partitioningBy splits the horses into TWO groups
        // using a PREDICATE lambda (age < 5):
        //   true  -> young horses,  false -> adult horses
        // counting() gives the number in each group.
        Map<Boolean, Long> young = store.getHorses().stream()
                .collect(Collectors.partitioningBy(
                        h -> h.getAge() < 5, Collectors.counting()));

        return averages + "\n\n"
                + "Young horses (under 5): " + young.get(true) + '\n'
                + "Adult horses (5+):      " + young.get(false) + '\n';
    }

    /*
     * REPORT 6 - Horses by gender: number and names of male and female horses.
     */
    private String genderSummary() {

        // COLLECTORS: groupingBy gender + mapping names to a list
        // Result example: {Female=[Reem], Male=[Najm, Barq]}
        Map<String, List<String>> byGender = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getGender,
                        TreeMap::new,
                        Collectors.mapping(Horse::getName, Collectors.toList())));

        if (byGender.isEmpty()) {
            return "No horses yet.\n";
        }

        // One line per gender, e.g. "Male (2): Najm, Barq"
        return byGender.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue().size() + "): "
                        + String.join(", ", e.getValue()))
                .collect(Collectors.joining("\n")) + '\n';
    }

    // ---------- Helpers ----------

    /*
     * ERROR HANDLING (R6): shows a message box (warning, error or information).
     * One method used everywhere in this class, so we do not repeat the same code.
     */
    private void showAlert(Alert.AlertType type, String title, String message) {

        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // ===== Navigation (side menu buttons) =====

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
        // Already on the Reports page
    }

    @FXML
    private void logout() {
        navigateTo("login");
    }

    /**
     * Opens another window by its FXML name (App.setRoot).
     * If the FXML file cannot be loaded, show an error instead of crashing.
     */
    private void navigateTo(String page) {

        try {
            App.setRoot(page);

        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR,
                    "Navigation Error", "Unable to open " + page + ".");
            e.printStackTrace();
        }
    }
}
