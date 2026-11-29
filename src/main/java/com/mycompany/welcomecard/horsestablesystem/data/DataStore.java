package com.mycompany.welcomecard.horsestablesystem.data;

import com.mycompany.welcomecard.horsestablesystem.model.Horse;
import com.mycompany.welcomecard.horsestablesystem.model.Owner;
import com.mycompany.welcomecard.horsestablesystem.model.Stall;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;

/**
 * Shared data layer for the whole application.
 *
 * All controllers read and write the same ObservableLists, so data is kept
 * while moving between screens. Every change to a list is saved to text
 * files automatically, and the files are loaded again when the app starts.
 */
public final class DataStore {

    private static final DataStore INSTANCE = new DataStore();

    private static final String SEPARATOR = "|";

    private final Path dataDir = Paths.get(System.getProperty("user.dir"), "data");
    private final Path horsesFile = dataDir.resolve("horses.txt");
    private final Path ownersFile = dataDir.resolve("owners.txt");
    private final Path stallsFile = dataDir.resolve("stalls.txt");

    private final ObservableList<Horse> horses = FXCollections.observableArrayList();
    private final ObservableList<Owner> owners = FXCollections.observableArrayList();
    private final ObservableList<Stall> stalls = FXCollections.observableArrayList();

    private boolean loading = false;

    private DataStore() {
        load();

        // Auto-save whenever any list changes
        ListChangeListener<Object> autoSave = change -> {
            if (!loading) {
                save();
            }
        };
        horses.addListener(autoSave);
        owners.addListener(autoSave);
        stalls.addListener(autoSave);
    }

    public static DataStore getInstance() {
        return INSTANCE;
    }

    public ObservableList<Horse> getHorses() {
        return horses;
    }

    public ObservableList<Owner> getOwners() {
        return owners;
    }

    public ObservableList<Stall> getStalls() {
        return stalls;
    }

    // ---------- IDs ----------

    public int nextHorseId() {
        return horses.stream().mapToInt(Horse::getHorseID).max().orElse(0) + 1;
    }

    public int nextOwnerId() {
        return owners.stream().mapToInt(Owner::getOwnerId).max().orElse(0) + 1;
    }

    public int nextStallId() {
        return stalls.stream().mapToInt(Stall::getStallID).max().orElse(0) + 1;
    }

    // ---------- Lookups ----------

    public Optional<Owner> findOwner(int ownerId) {
        return owners.stream().filter(o -> o.getOwnerId() == ownerId).findFirst();
    }

    public Optional<Stall> findStall(int stallId) {
        return stalls.stream().filter(s -> s.getStallID() == stallId).findFirst();
    }

    public String ownerName(int ownerId) {
        return findOwner(ownerId).map(Owner::getName).orElse("—");
    }

    public String stallNumber(int stallId) {
        return findStall(stallId).map(Stall::getStallNumber).orElse("—");
    }

    /** Number of horses currently assigned to a stall. */
    public long horsesInStall(int stallId) {
        return horses.stream().filter(h -> h.getStallID() == stallId).count();
    }

    /** Number of horses that belong to an owner. */
    public long horsesOfOwner(int ownerId) {
        return horses.stream().filter(h -> h.getOwnerID() == ownerId).count();
    }

    /** A stall is free when it still has room for at least one more horse. */
    public boolean hasFreeSpace(Stall stall) {
        return horsesInStall(stall.getStallID()) < stall.getCapacity();
    }

    public long freeStallCount() {
        return stalls.stream().filter(this::hasFreeSpace).count();
    }

    // ---------- File handling ----------

    public final void load() {
        loading = true;
        try {
            boolean firstRun = !Files.exists(dataDir);

            owners.setAll(readLines(ownersFile, f -> new Owner(
                    Integer.parseInt(f[0]), f[1], f[2], f[3], f[4])));

            stalls.setAll(readLines(stallsFile, f -> new Stall(
                    Integer.parseInt(f[0]), f[1], Integer.parseInt(f[2]), f[3])));

            horses.setAll(readLines(horsesFile, f -> new Horse(
                    Integer.parseInt(f[0]), f[1], f[2], Integer.parseInt(f[3]),
                    f[4], Integer.parseInt(f[5]), Integer.parseInt(f[6]))));

            if (firstRun) {
                addSampleData();
            }
        } finally {
            loading = false;
        }
        if (!Files.exists(dataDir)) {
            save();
        }
    }

    public void save() {
        try {
            Files.createDirectories(dataDir);

            Files.write(ownersFile, owners.stream()
                    .map(o -> join(String.valueOf(o.getOwnerId()), o.getName(),
                            o.getPhone(), o.getEmail(), o.getAddress()))
                    .collect(Collectors.toList()), StandardCharsets.UTF_8);

            Files.write(stallsFile, stalls.stream()
                    .map(s -> join(String.valueOf(s.getStallID()), s.getStallNumber(),
                            String.valueOf(s.getCapacity()), s.getLocation()))
                    .collect(Collectors.toList()), StandardCharsets.UTF_8);

            Files.write(horsesFile, horses.stream()
                    .map(h -> join(String.valueOf(h.getHorseID()), h.getName(),
                            h.getBreed(), String.valueOf(h.getAge()), h.getGender(),
                            String.valueOf(h.getOwnerID()), String.valueOf(h.getStallID())))
                    .collect(Collectors.toList()), StandardCharsets.UTF_8);

        } catch (IOException e) {
            System.err.println("Could not save data: " + e.getMessage());
        }
    }

    public Path getDataDir() {
        return dataDir;
    }

    private <T> List<T> readLines(Path file, Function<String[], T> mapper) {
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                    .filter(line -> !line.isBlank())
                    .map(DataStore::split)
                    .map(fields -> {
                        try {
                            return mapper.apply(fields);
                        } catch (RuntimeException e) {
                            System.err.println("Skipping bad line in " + file.getFileName());
                            return null;
                        }
                    })
                    .filter(item -> item != null)
                    .collect(Collectors.toList());
        } catch (IOException e) {
            System.err.println("Could not read " + file + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    // Values are escaped so that '|' and new lines inside text are safe
    private static String join(String... values) {
        List<String> escaped = new ArrayList<>();
        for (String v : values) {
            String s = v == null ? "" : v;
            escaped.add(s.replace("\\", "\\\\")
                    .replace(SEPARATOR, "\\p")
                    .replace("\r", "")
                    .replace("\n", "\\n"));
        }
        return String.join(SEPARATOR, escaped);
    }

    private static String[] split(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                char next = line.charAt(++i);
                if (next == 'p') {
                    current.append('|');
                } else if (next == 'n') {
                    current.append('\n');
                } else {
                    current.append(next);
                }
            } else if (c == '|') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields.toArray(new String[0]);
    }

    // A few records so the app is not empty on the very first run
    private void addSampleData() {
        owners.setAll(
                new Owner(1, "Ahmed Alharbi", "0551234567", "ahmed@example.com", "Riyadh"),
                new Owner(2, "Sara Alqahtani", "0559876543", "sara@example.com", "Jeddah"));

        stalls.setAll(
                new Stall(1, "A-01", 2, "Block A"),
                new Stall(2, "A-02", 1, "Block A"),
                new Stall(3, "B-01", 3, "Block B"));

        horses.setAll(
                new Horse(1, "Najm", "Arabian", 5, "Male", 1, 1),
                new Horse(2, "Reem", "Friesian", 4, "Female", 2, 3),
                new Horse(3, "Barq", "Thoroughbred", 7, "Male", 1, 3));
    }
}
