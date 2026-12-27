package com.example.service;

import com.example.model.Deck;
import com.example.model.Flashcard;
import com.example.model.MultipleChoiceQuestion;
import com.example.model.QuizRecord;
import com.example.model.ShortAnswerQuestion;
import com.example.parser.DeckParser;
import com.example.parser.DeckParserRegistry;
import com.example.parser.InvalidDeckFormatException;
import com.example.parser.TfyDeckParser;
import com.example.parser.TfyPackageCodec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Manages Testify's offline study library, deck importing, and quiz score history on disk.
 */
public class LibraryService {

    private static final String AI_PROMPT_TEMPLATE = """
            PERINTAH WAJIB: Abaikan format ringkasan sebelumnya. JANGAN tulis penjelasan atau daftar catatan. Output HANYA SATU code block berisi file Testify (.txt) (atau file .txt yang bisa diunduh) dari PPT, PDF, atau catatan yang saya lampirkan.

            Tentukan sendiri Title dari materi. Buat 15 kartu campuran FLASH, MCQ, dan SHORT.

            ATURAN:
            1. Output HANYA isi file .txt di satu code block:
            [Metadata]
            Title: <judul>
            Author: AI Generated
            [Cards]
            FLASH | pertanyaan | caesar:13:<jawaban terenkripsi>
            MCQ | pertanyaan | caesar:13:<jawaban benar terenkripsi> | pengecoh1; pengecoh2; pengecoh3
            SHORT | pertanyaan | caesar:13:<jawaban singkat 1-3 kata terenkripsi>
            2. Tanpa baris kosong di antara kartu. Escape "|" sebagai "\\|".
            3. Enkripsi SEMUA jawaban benar dengan Caesar key 13 (`caesar:13:`), angka/spasi/simbol tetap:
               A<->N, B<->O, C<->P, D<->Q, E<->R, F<->S, G<->T, H<->U, I<->V, J<->W, K<->X, L<->Y, M<->Z
               Contoh: `extends` -> `caesar:13:rkgraqf`, `start` -> `caesar:13:fgneg`.
               JANGAN enkripsi pengecoh MCQ dan JANGAN pakai Base64.

            CONTOH VALID:
            [Metadata]
            Title: Java OOP Fundamentals
            Author: AI Generated
            [Cards]
            FLASH | What is encapsulation? | caesar:13:Ohaqyvat qngn naq zrgubqf juvyr uvqvat vagreany fgngr
            MCQ | Which keyword is used to inherit a class in Java? | caesar:13:rkgraqf | implements; inherits; super
            SHORT | Which method is the entry point of a JavaFX Application? | caesar:13:fgneg
            """;

    private static final String DEFAULT_TEACHER_PIN = "1234";

    private final Path storageRoot;
    private final Path decksDir;
    private final Path historyFile;
    private final Path teacherPinFile;
    private final DeckParser parser;
    private final List<Deck> decks = new ArrayList<>();
    private final Hashtable<String, Deck> deckIndex = new Hashtable<>();
    private final Map<Deck, Path> deckFiles = new HashMap<>();
    private final List<QuizRecord> history = new ArrayList<>();

    public LibraryService() {
        this(Path.of(System.getProperty("user.home"), ".testify"), new DeckParserRegistry());
    }

    public LibraryService(Path storageRoot, DeckParser parser) {
        this.storageRoot = storageRoot;
        this.decksDir = storageRoot.resolve("decks");
        this.historyFile = storageRoot.resolve("history.tsv");
        this.teacherPinFile = storageRoot.resolve("teacher.pin");
        this.parser = parser;
        initializeStorage();
    }

    private void initializeStorage() {
        try {
            Files.createDirectories(decksDir);
            if (!Files.exists(teacherPinFile)) {
                Files.writeString(teacherPinFile, DEFAULT_TEACHER_PIN, StandardCharsets.UTF_8);
            }
            loadOrSeedDecks();
            loadOrSeedHistory();
            syncDeckScoresFromHistory();
        } catch (IOException ignored) {
            if (decks.isEmpty()) {
                for (Deck sample : createSampleDecks()) {
                    Path target = decksDir.resolve(sanitizeFolderName(sample.getTopic()))
                            .resolve(sample.getSourceFile());
                    registerDeck(sample, target, false);
                }
            }
        }
    }

    private void loadOrSeedDecks() throws IOException {
        decks.clear();
        deckIndex.clear();
        deckFiles.clear();
        List<Path> foundFiles;
        try (Stream<Path> stream = Files.walk(decksDir, 2)) {
            foundFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(parser::supports)
                    .sorted()
                    .toList();
        }

        if (foundFiles.isEmpty()) {
            for (Deck sample : createSampleDecks()) {
                String folder = sanitizeFolderName(sample.getTopic());
                Path folderDir = decksDir.resolve(folder);
                Files.createDirectories(folderDir);
                Path target = folderDir.resolve(sample.getSourceFile());
                Files.writeString(target, TfyDeckParser.serialize(sample), StandardCharsets.UTF_8);
                sample.setTopic(folder);
                registerDeck(sample, target, false);
            }
            return;
        }

        for (Path file : foundFiles) {
            try {
                Deck parsed = parser.parse(file);
                Path parent = file.getParent();
                if (parent != null && !parent.equals(decksDir)) {
                    parsed.setTopic(parent.getFileName().toString());
                }
                registerDeck(parsed, file, false);
            } catch (IOException | InvalidDeckFormatException ignored) {
                // Skip unreadable deck files without blocking the library.
            }
        }
    }

    private void loadOrSeedHistory() throws IOException {
        history.clear();
        if (!Files.exists(historyFile)) {
            history.add(new QuizRecord("Java OOP Fundamentals", "java_oop.tfy", LocalDate.of(2026, 12, 7), 2, 3));
            history.add(new QuizRecord("Database Basics", "database_basics.tfy", LocalDate.of(2026, 12, 6), 3, 3));
            saveHistory();
            return;
        }

        for (String rawLine : Files.readAllLines(historyFile, StandardCharsets.UTF_8)) {
            String[] cols = rawLine.trim().split("\t", -1);
            if (cols.length < 5) {
                continue;
            }
            try {
                history.add(new QuizRecord(
                        cols[0], cols[1], LocalDate.parse(cols[2]),
                        Integer.parseInt(cols[3]), Integer.parseInt(cols[4])));
            } catch (RuntimeException ignored) {
                // Ignore malformed history rows.
            }
        }
    }

    private void saveHistory() throws IOException {
        Files.createDirectories(storageRoot);
        StringBuilder sb = new StringBuilder();
        for (QuizRecord r : history) {
            sb.append(cleanTab(r.deckTitle())).append('\t')
                    .append(cleanTab(r.sourceFile())).append('\t')
                    .append(r.date()).append('\t')
                    .append(r.correctCount()).append('\t')
                    .append(r.totalCount()).append('\n');
        }
        Files.writeString(historyFile, sb.toString(), StandardCharsets.UTF_8);
    }

    private void syncDeckScoresFromHistory() {
        Map<String, Integer> latest = new HashMap<>();
        for (QuizRecord record : history) {
            latest.putIfAbsent(record.sourceFile(), record.getPercentage());
        }
        for (Deck deck : decks) {
            Integer score = latest.get(deck.getSourceFile());
            if (score != null) {
                deck.setLastQuizScore(score);
            }
        }
    }

    public List<Deck> getDecks() {
        return Collections.unmodifiableList(decks);
    }

    public List<QuizRecord> getHistory() {
        return Collections.unmodifiableList(history);
    }

    public Deck findDeckBySourceFile(String sourceFile) {
        return sourceFile == null ? null : deckIndex.get(sourceFile.toLowerCase(Locale.ROOT));
    }

    public List<String> getFolders() {
        Set<String> folders = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Deck deck : decks) {
            folders.add(sanitizeFolderName(deck.getTopic()));
        }
        try {
            if (Files.isDirectory(decksDir)) {
                try (Stream<Path> stream = Files.list(decksDir)) {
                    stream.filter(Files::isDirectory)
                            .map(p -> p.getFileName().toString())
                            .forEach(folders::add);
                }
            }
        } catch (IOException ignored) {
            // Fall back to in-memory folder names.
        }
        return new ArrayList<>(folders);
    }

    public Deck previewImport(Path sourceFile) throws IOException, InvalidDeckFormatException {
        return parser.parse(sourceFile);
    }

    public Deck importDeck(Path sourceFile) throws IOException, InvalidDeckFormatException {
        return importDeck(sourceFile, null);
    }

    public Deck importDeck(Path sourceFile, String folder) throws IOException, InvalidDeckFormatException {
        Deck preview = parser.parse(sourceFile); // Validate before copying.
        String targetFolder = sanitizeFolderName(
                (folder == null || folder.isBlank()) ? preview.getTopic() : folder);
        Path folderDir = decksDir.resolve(targetFolder);
        Files.createDirectories(folderDir);

        Path targetPath = resolveUniqueTarget(folderDir, sourceFile.getFileName().toString());
        Files.copy(sourceFile, targetPath, StandardCopyOption.REPLACE_EXISTING);

        try {
            Deck parsed = parser.parse(targetPath);
            parsed.setTopic(targetFolder);
            registerDeck(parsed, targetPath, true);
            return parsed;
        } catch (IOException | InvalidDeckFormatException e) {
            Files.deleteIfExists(targetPath);
            cleanupEmptyFolder(folderDir);
            throw e;
        }
    }

    public Deck moveDeck(Deck deck, String newFolder) throws IOException, InvalidDeckFormatException {
        String safeFolder = sanitizeFolderName(newFolder);
        Path currentPath = deckFiles.getOrDefault(deck, decksDir.resolve(deck.getSourceFile()));
        Path targetDir = decksDir.resolve(safeFolder);
        Files.createDirectories(targetDir);

        if (currentPath.getParent() != null && currentPath.getParent().equals(targetDir)) {
            deck.setTopic(safeFolder);
            return deck;
        }

        String oldName = currentPath.getFileName().toString();
        Path targetPath = resolveUniqueTarget(targetDir, oldName);
        Files.move(currentPath, targetPath, StandardCopyOption.REPLACE_EXISTING);
        cleanupEmptyFolder(currentPath.getParent());

        String newName = targetPath.getFileName().toString();
        if (!oldName.equalsIgnoreCase(newName)) {
            Deck reparsed = parser.parse(targetPath);
            reparsed.setTopic(safeFolder);
            reparsed.setLastQuizScore(deck.getLastQuizScore());
            int idx = decks.indexOf(deck);
            if (idx >= 0) {
                decks.set(idx, reparsed);
            }
            deckFiles.remove(deck);
            deckFiles.put(reparsed, targetPath);
            deckIndex.remove(oldName.toLowerCase(Locale.ROOT));
            deckIndex.put(newName.toLowerCase(Locale.ROOT), reparsed);
            return reparsed;
        }

        deck.setTopic(safeFolder);
        deckFiles.put(deck, targetPath);
        return deck;
    }

    public Deck saveCreatedDeck(Deck deck, boolean encrypted) throws IOException, InvalidDeckFormatException {
        String safeFolder = sanitizeFolderName(deck.getTopic());
        Path folderDir = decksDir.resolve(safeFolder);
        Files.createDirectories(folderDir);
        Path targetPath = resolveUniqueTarget(folderDir, toSafeFileName(deck.getTitle()) + ".tfy");

        if (encrypted) {
            TfyPackageCodec.writeEncrypted(deck, targetPath);
        } else {
            Files.writeString(targetPath, TfyDeckParser.serialize(deck), StandardCharsets.UTF_8);
        }

        Deck saved = parser.parse(targetPath);
        saved.setTopic(safeFolder);
        registerDeck(saved, targetPath, true);
        return saved;
    }

    public void exportLockedDeck(Deck deck, Path targetFile) throws IOException {
        TfyPackageCodec.writeEncrypted(deck, targetFile);
    }

    public boolean verifyTeacherPin(String input) {
        if (input == null) {
            return false;
        }
        String expected = DEFAULT_TEACHER_PIN;
        try {
            if (Files.exists(teacherPinFile)) {
                String stored = Files.readString(teacherPinFile, StandardCharsets.UTF_8).trim();
                if (!stored.isEmpty()) {
                    expected = stored;
                }
            }
        } catch (IOException ignored) {
            // Fall back to default PIN if the PIN file cannot be read.
        }
        return expected.equals(input.trim());
    }

    public Deck updateDeck(Deck existing, Deck updated, boolean encrypted)
            throws IOException, InvalidDeckFormatException {
        int idx = decks.indexOf(existing);
        Path oldPath = deckFiles.getOrDefault(existing, decksDir.resolve(existing.getSourceFile()));
        String oldName = oldPath.getFileName().toString();
        String safeFolder = sanitizeFolderName(updated.getTopic());
        Path targetDir = decksDir.resolve(safeFolder);
        Files.createDirectories(targetDir);

        boolean sameDir = oldPath.getParent() != null && oldPath.getParent().equals(targetDir);
        boolean oldIsTfy = oldName.toLowerCase(Locale.ROOT).endsWith(".tfy");
        Path targetPath = (sameDir && oldIsTfy)
                ? oldPath
                : resolveUniqueTarget(targetDir, oldIsTfy ? oldName : toSafeFileName(updated.getTitle()) + ".tfy");

        if (encrypted) {
            TfyPackageCodec.writeEncrypted(updated, targetPath);
        } else {
            Files.writeString(targetPath, TfyDeckParser.serialize(updated), StandardCharsets.UTF_8);
        }

        Deck saved = parser.parse(targetPath);
        saved.setTopic(safeFolder);
        saved.setLastQuizScore(existing.getLastQuizScore());

        String newName = saved.getSourceFile();
        if (!oldPath.equals(targetPath)) {
            Files.deleteIfExists(oldPath);
            cleanupEmptyFolder(oldPath.getParent());
            if (!oldName.equalsIgnoreCase(newName)) {
                deckIndex.remove(oldName.toLowerCase(Locale.ROOT));
            }
        }

        if (idx >= 0) {
            decks.set(idx, saved);
        } else {
            decks.add(0, saved);
        }
        deckFiles.remove(existing);
        deckFiles.put(saved, targetPath);
        if (newName != null) {
            deckIndex.put(newName.toLowerCase(Locale.ROOT), saved);
        }
        return saved;
    }

    public void deleteDeck(Deck deck) throws IOException {
        if (deck == null) {
            return;
        }
        decks.remove(deck);
        Path filePath = deckFiles.remove(deck);
        if (filePath == null && deck.getSourceFile() != null) {
            filePath = decksDir.resolve(deck.getSourceFile());
        }
        if (deck.getSourceFile() != null) {
            deckIndex.remove(deck.getSourceFile().toLowerCase(Locale.ROOT));
        }
        if (filePath != null) {
            Files.deleteIfExists(filePath);
            cleanupEmptyFolder(filePath.getParent());
        }
    }

    public void recordQuizResult(Deck deck, int correctCount, int totalCount) {
        QuizRecord record = new QuizRecord(
                deck.getTitle(), deck.getSourceFile(), LocalDate.now(), correctCount, totalCount);
        history.add(0, record);
        deck.setLastQuizScore(record.getPercentage());
        try {
            saveHistory();
        } catch (IOException ignored) {
            // Keep in-memory history updated if disk write fails.
        }
    }

    public String getAiPromptTemplate() {
        return AI_PROMPT_TEMPLATE;
    }

    private void registerDeck(Deck deck, Path filePath, boolean prepend) {
        if (prepend) {
            decks.add(0, deck);
        } else {
            decks.add(deck);
        }
        if (deck.getSourceFile() != null) {
            deckIndex.put(deck.getSourceFile().toLowerCase(Locale.ROOT), deck);
        }
        if (filePath != null) {
            deckFiles.put(deck, filePath);
        }
    }

    private String sanitizeFolderName(String folder) {
        if (folder == null) {
            return "General";
        }
        String cleaned = folder.replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("\\s+", " ")
                .trim();
        return cleaned.isEmpty() ? "General" : cleaned;
    }

    private void cleanupEmptyFolder(Path dir) {
        if (dir == null || dir.equals(decksDir) || !dir.startsWith(decksDir) || !Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> entries = Files.list(dir)) {
            if (entries.findAny().isEmpty()) {
                Files.deleteIfExists(dir);
            }
        } catch (IOException ignored) {
            // Keep folder if it cannot be inspected or deleted.
        }
    }

    private String toSafeFileName(String title) {
        String slug = title == null ? "" : title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return slug.isEmpty() ? "testify_deck" : slug;
    }

    private Path resolveUniqueTarget(Path dir, String fileName) {
        Path candidate = dir.resolve(fileName);
        if (!Files.exists(candidate)) {
            return candidate;
        }
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : ".tfy";

        int i = 1;
        while (Files.exists(candidate)) {
            candidate = dir.resolve(base + "-" + i + ext);
            i++;
        }
        return candidate;
    }

    private String cleanTab(String value) {
        return value == null ? "" : value.replace('\t', ' ').replace('\n', ' ').trim();
    }

    private List<Deck> createSampleDecks() {
        Deck javaOop = new Deck(
                "Java OOP Fundamentals",
                "Group 8",
                "Computer Science",
                "java_oop.tfy",
                List.of(
                        new Flashcard("What is encapsulation?",
                                "Bundling data and methods while hiding internal state."),
                        new Flashcard("What is polymorphism?",
                                "One parent or interface reference invoking subclass behavior."),
                        new Flashcard("What is the difference between an abstract class and an interface?",
                                "Abstract classes hold state; interfaces define contracts."),
                        new MultipleChoiceQuestion("Which keyword inherits a class in Java?",
                                "extends", List.of("implements", "inherits", "super")),
                        new MultipleChoiceQuestion("Which modifier hides a field from other classes?",
                                "private", List.of("protected", "public", "default")),
                        new ShortAnswerQuestion("Entry point method of a JavaFX Application?", "start")),
                null);

        Deck databaseBasics = new Deck(
                "Database Basics",
                "Group 8",
                "Database",
                "database_basics.tfy",
                List.of(
                        new Flashcard("What is a DBMS?",
                                "Software used to define, construct, manipulate, and share databases."),
                        new Flashcard("What does NoSQL stand for?",
                                "Not Only SQL."),
                        new MultipleChoiceQuestion("Defining column types and constraints is called:",
                                "Defining", List.of("Constructing", "Manipulating", "Sharing")),
                        new MultipleChoiceQuestion("Who is responsible for access control and security breaches?",
                                "DBA", List.of("Database Designer", "End User", "Compiler")),
                        new ShortAnswerQuestion("What stores the database structure definition?", "meta-data")),
                null);

        return List.of(javaOop, databaseBasics);
    }
}
