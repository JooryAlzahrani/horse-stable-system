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
 * Shared data layer for the whole application (File Handling - R4).
 *
 * - Keeps ONE list of horses, owners and stalls for all windows.
 *   Before this class, every controller had its own list, and the list
 *   was reset each time the user changed the window.
 * - Saves the lists to text files (data/horses.txt, owners.txt, stalls.txt)
 *   automatically after every change, and loads them when the app starts.
 * - Gives helper methods that connect the entities by their IDs
 *   (owner name, horses in a stall, free stalls...).
 *
 * In MVC it belongs to the Model side: it works with data only
 * and knows nothing about the windows.
 */
public final class DataStore {

    // ===== Singleton =====
    // static: there is only ONE DataStore in the whole program.
    // All controllers get this same object with getInstance().
    private static final DataStore INSTANCE = new DataStore();

    // Character that separates the fields in one line of the file
    private static final String SEPARATOR = "|";

    // ===== File paths =====
    // "user.dir" = the folder the program runs from.
    // The files are: <project>/data/horses.txt, owners.txt and stalls.txt
    private final Path dataDir = Paths.get(System.getProperty("user.dir"), "data");
    private final Path horsesFile = dataDir.resolve("horses.txt");
    private final Path ownersFile = dataDir.resolve("owners.txt");
    private final Path stallsFile = dataDir.resolve("stalls.txt");

    // ===== The data itself (in memory while the program runs) =====
    // ObservableList tells others when it changes:
    // the tables update by themselves, and we can save automatically.
    private final ObservableList<Horse> horses = FXCollections.observableArrayList();
    private final ObservableList<Owner> owners = FXCollections.observableArrayList();
    private final ObservableList<Stall> stalls = FXCollections.observableArrayList();

    // true while we are reading the files, so we don't save at the same time
    private boolean loading = false;

    /*
       Private constructor: nobody outside can write "new DataStore()".
       It loads the data from the files and turns on auto-save.
     */
    private DataStore() {
        load();

        /* AUTO-SAVE (LAMBDA): a ListChangeListener that runs after every
           add / update / delete in any list, and writes the files again.
           We skip saving while loading, because loading also changes the lists.
        */
        ListChangeListener<Object> autoSave = change -> {
            if (!loading) {
                save();
            }
        };
        horses.addListener(autoSave);
        owners.addListener(autoSave);
        stalls.addListener(autoSave);
    }

    /* The only way to get the shared DataStore (Singleton). */
    public static DataStore getInstance() {
        return INSTANCE;
    }

    // ===== Getters: they return the same lists, not copies =====

    public ObservableList<Horse> getHorses() {
        return horses;
    }

    public ObservableList<Owner> getOwners() {
        return owners;
    }

    public ObservableList<Stall> getStalls() {
        return stalls;
    }

    // ===== New IDs (STREAM) =====
    // New ID = biggest existing ID + 1 (or 1 if the list is empty).
    // i didn't use a counter like nextID++ because a counter starts from 1
    // again every time the program opens, and IDs would be repeated.
    // Horse::getHorseID is a METHOD REFERENCE (short form of h -> h.getHorseID()).

    public int nextHorseId() {
        return horses.stream().mapToInt(Horse::getHorseID).max().orElse(0) + 1;
    }

    public int nextOwnerId() {
        return owners.stream().mapToInt(Owner::getOwnerId).max().orElse(0) + 1;
    }

    public int nextStallId() {
        return stalls.stream().mapToInt(Stall::getStallID).max().orElse(0) + 1;
    }

    // ===== Lookups: find an object by its ID =====
    // filter() takes a PREDICATE (a lambda that returns true / false).
    // Optional = a box that may be empty if nothing is found (avoids null errors).

    public Optional<Owner> findOwner(int ownerId) {
        return owners.stream().filter(o -> o.getOwnerId() == ownerId).findFirst();
    }

    public Optional<Stall> findStall(int stallId) {
        return stalls.stream().filter(s -> s.getStallID() == stallId).findFirst();
    }

    /* Owner name for an ID, or "—" if not found, Used to show names in tables. */
    public String ownerName(int ownerId) {
        return findOwner(ownerId).map(Owner::getName).orElse("—");
    }

    /*  Stall number (e.g. "A-01") for an ID, or "—" if not found. */
    public String stallNumber(int stallId) {
        return findStall(stallId).map(Stall::getStallNumber).orElse("—");
    }

    // ===== Relations between the entities =====

    /*
     * Number of horses currently assigned to a stall.
     * It is calculated from the horses list every time, so it is always correct
     * after adding, moving or deleting a horse.
     */
    public long horsesInStall(int stallId) {
        return horses.stream().filter(h -> h.getStallID() == stallId).count();
    }

    /* Number of horses that belong to an owner (used to block deleting the owner). */
    public long horsesOfOwner(int ownerId) {
        return horses.stream().filter(h -> h.getOwnerID() == ownerId).count();
    }

    /* A stall is free when it still has room for at least one more horse. */
    public boolean hasFreeSpace(Stall stall) {
        return horsesInStall(stall.getStallID()) < stall.getCapacity();
    }

    /* How many stalls still have room (shown on the Dashboard). */
    public long freeStallCount() {
        return stalls.stream().filter(this::hasFreeSpace).count();
    }

    // ===== File handling (R4) =====

    /*
     * LOAD: reads the three text files and fills the lists.
     * Called once when the program starts.
     * On the very first run (no data folder yet) it adds sample data.
     */
    public final void load() {
        loading = true;   // do not auto-save while reading
        try {
            boolean firstRun = !Files.exists(dataDir);

            // Each LAMBDA (a FUNCTION) tells readLines how to build one object
            // from the fields of one line: f[0] = first field, f[1] = second...
            // The order of the fields must match the constructor.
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
            // finally always runs, even after an error, so "loading" never stays true
            loading = false;
        }
        // First run: create the folder and the files with the sample data
        if (!Files.exists(dataDir)) {
            save();
        }
    }

    /*
        SAVE: writes the three lists to the text files, one record per line.
        Called automatically after every change (auto-save) and when the app closes.
     */
    public void save() {
        try {
            Files.createDirectories(dataDir);   // create "data" folder if missing

            /* 
               STREAM: map() turns every object into one text line,
               collect(Collectors.toList()) puts the lines in a list,
               Files.write() writes the list to the file (UTF-8 text). 
            */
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
            // Error handling R6 : print the problem instead of crashing the program
            System.err.println("Could not save data: " + e.getMessage());
        }
    }

    /* Path of the data folder. */
    public Path getDataDir() {
        return dataDir;
    }

    /*
     * Reads one file and turns every line into an object.
     *
     * GENERIC method: <T> can be Horse, Owner or Stall, so we write the reading
     * code only once and use it for the three files.
     * FUNCTIONAL INTERFACE: Function<String[], T> takes the fields of a line
     * and returns the object (the lambdas are written in load()).
     */
    private <T> List<T> readLines(Path file, Function<String[], T> mapper) {
        // No file yet, return an empty list (no error)
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        try {
            // STREAM over the lines of the file
            return Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                    .filter(line -> !line.isBlank())     // skip empty lines
                    .map(DataStore::split)               // line -> array of fields
                    .map(fields -> {
                        try {
                            return mapper.apply(fields); // fields -> object
                        } catch (RuntimeException e) {
                            // A damaged line (e.g. text instead of a number):
                            // skip it instead of crashing the program
                            System.err.println("Skipping bad line in " + file.getFileName());
                            return null;
                        }
                    })
                    .filter(item -> item != null)        // remove the skipped lines
                    .collect(Collectors.toList());
        } catch (IOException e) {
            System.err.println("Could not read " + file + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /*
     * Joins the fields into one line separated by '|'.
     * Special characters are changed first so they do not break the file:
     *   \ -> \\     | -> \p     new line -> \n
     * (for example, an owner address written on two lines).
     * String... means the method accepts any number of fields.
     */
    private static String join(String... values) {
        List<String> escaped = new ArrayList<>();
        for (String v : values) {
            String s = v == null ? "" : v;      // null becomes empty text
            escaped.add(s.replace("\\", "\\\\")
                    .replace(SEPARATOR, "\\p")
                    .replace("\r", "")
                    .replace("\n", "\\n"));
        }
        return String.join(SEPARATOR, escaped);
    }

    /*
     * The opposite of join(), splits one line into fields,
     * reading it character by character and turning \p, \n and \\ back
     * into |, new line and \.
     */
    private static String[] split(String line) {
        List<String> fields = new ArrayList<>();          // finished fields
        StringBuilder current = new StringBuilder();      // the field we are building now
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                // Escaped character: read the next character and restore it
                char next = line.charAt(++i);
                if (next == 'p') {
                    current.append('|');
                } else if (next == 'n') {
                    current.append('\n');
                } else {
                    current.append(next);
                }
            } else if (c == '|') {
                // Real separator: the current field is finished
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());   // the last field has no '|' after it
        return fields.toArray(new String[0]);
    }

    /*
     * Sample records so the app is not empty on the very first run.
     * The last two numbers of each horse are its owner ID and stall ID
     * this is how the entities are linked
     */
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
