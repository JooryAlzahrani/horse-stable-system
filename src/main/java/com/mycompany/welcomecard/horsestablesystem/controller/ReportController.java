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

public class ReportController {

    private static final String HORSES_PER_OWNER = "Horses per owner";
    private static final String HORSES_PER_BREED = "Horses per breed";
    private static final String STALL_OCCUPANCY = "Stall occupancy";
    private static final String AGE_STATISTICS = "Age statistics by breed";
    private static final String GENDER_SUMMARY = "Horses by gender";
    private static final String SUMMARY = "Full summary";

    @FXML
    private ComboBox<String> reportCombo;

    @FXML
    private TextArea reportArea;

    private final DataStore store = DataStore.getInstance();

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

        // Property Event: generate the report as soon as one is chosen
        reportCombo.valueProperty().addListener(
                (observable, oldValue, newValue) -> {
            if (newValue != null) {
                reportArea.setText(buildReport(newValue));
            }
        });

        reportCombo.setValue(SUMMARY);
    }

    @FXML
    private void handleGenerate() {

        if (reportCombo.getValue() == null) {
            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Please choose a report first.");
            return;
        }

        reportArea.setText(buildReport(reportCombo.getValue()));
    }

    // File Handling: save the current report as a text file
    @FXML
    private void handleExport() {

        if (reportArea.getText().isBlank()) {
            showAlert(Alert.AlertType.WARNING,
                    "Warning", "Generate a report first.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Report");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Text files", "*.txt"));
        chooser.setInitialFileName(
                reportCombo.getValue().replace(' ', '_') + ".txt");

        File file = chooser.showSaveDialog(
                reportArea.getScene().getWindow());

        if (file == null) {
            return; // user cancelled
        }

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

    private String buildReport(String type) {

        StringBuilder sb = new StringBuilder();

        sb.append("ROYAL STABLE - ").append(type.toUpperCase()).append('\n');
        sb.append("Generated: ").append(LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append('\n');
        sb.append("=".repeat(50)).append("\n\n");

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

    private String summary() {

        List<Horse> horses = store.getHorses();

        double averageAge = horses.stream()
                .mapToInt(Horse::getAge)
                .average()
                .orElse(0);

        String oldest = horses.stream()
                .max(Comparator.comparingInt(Horse::getAge))
                .map(h -> h.getName() + " (" + h.getAge() + " years)")
                .orElse("—");

        String youngest = horses.stream()
                .min(Comparator.comparingInt(Horse::getAge))
                .map(h -> h.getName() + " (" + h.getAge() + " years)")
                .orElse("—");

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

    private String horsesPerOwner() {

        // ownerID -> list of horse names
        Map<Integer, List<String>> byOwner = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getOwnerID,
                        TreeMap::new,
                        Collectors.mapping(Horse::getName, Collectors.toList())));

        if (store.getOwners().isEmpty()) {
            return "No owners yet.\n";
        }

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

    private String horsesPerBreed() {

        Map<String, Long> byBreed = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getBreed,
                        TreeMap::new,
                        Collectors.counting()));

        if (byBreed.isEmpty()) {
            return "No horses yet.\n";
        }

        long total = store.getHorses().size();

        return byBreed.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> String.format("%-18s %3d   (%.0f%%)",
                        e.getKey(), e.getValue(), e.getValue() * 100.0 / total))
                .collect(Collectors.joining("\n")) + '\n';
    }

    private String stallOccupancy() {

        if (store.getStalls().isEmpty()) {
            return "No stalls yet.\n";
        }

        // stallID -> names of horses inside
        Map<Integer, String> horsesByStall = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getStallID,
                        Collectors.mapping(Horse::getName,
                                Collectors.joining(", "))));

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

        // Stalls grouped by location
        Map<String, Long> perLocation = store.getStalls().stream()
                .collect(Collectors.groupingBy(
                        Stall::getLocation, TreeMap::new, Collectors.counting()));

        String locations = perLocation.entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue() + " stall(s)")
                .collect(Collectors.joining("\n"));

        return table + "\n\nBy location:\n" + locations + '\n';
    }

    private String ageStatistics() {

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

        // Young (under 5) vs adult horses
        Map<Boolean, Long> young = store.getHorses().stream()
                .collect(Collectors.partitioningBy(
                        h -> h.getAge() < 5, Collectors.counting()));

        return averages + "\n\n"
                + "Young horses (under 5): " + young.get(true) + '\n'
                + "Adult horses (5+):      " + young.get(false) + '\n';
    }

    private String genderSummary() {

        Map<String, List<String>> byGender = store.getHorses().stream()
                .collect(Collectors.groupingBy(
                        Horse::getGender,
                        TreeMap::new,
                        Collectors.mapping(Horse::getName, Collectors.toList())));

        if (byGender.isEmpty()) {
            return "No horses yet.\n";
        }

        return byGender.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue().size() + "): "
                        + String.join(", ", e.getValue()))
                .collect(Collectors.joining("\n")) + '\n';
    }

    // ---------- Helpers ----------

    private void showAlert(Alert.AlertType type, String title, String message) {

        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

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
