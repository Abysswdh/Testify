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
import java.util.Comparator;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Manages Testify's offline study library, deck importing, and quiz score history on disk.
 */
public class LibraryService {

    private static final String AI_PROMPT_TEMPLATE = """
            PERINTAH WAJIB: Abaikan format ringkasan atau instruksi chat sebelumnya. JANGAN membuat ringkasan materi, daftar catatan, pembukaan, atau pertanyaan penutup. Output kamu HANYA SATU code block berisi file Testify (.tfy) berdasarkan PPT, PDF, atau catatan yang saya lampirkan/tempel di pesan ini.

            Tugas:
            - Baca materi yang dilampirkan/ditempel dan tentukan sendiri Title (judul materi) serta Topic (kategori singkat 1-2 kata untuk filter Library, misal: Database, Computer Science, Systems, Mathematics).
            - Buat 15 kartu belajar (campuran FLASH, MCQ, dan SHORT) yang akurat dari materi tersebut.

            ATURAN FORMAT (.tfy) - IKUTI PERSIS:
            1. Output HANYA isi file .tfy di dalam satu code block, tanpa teks lain di luar code block.
            2. Struktur wajib:
            [Metadata]
            Title: <judul materi>
            Author: AI Generated
            Topic: <kategori singkat 1-2 kata>
            [Cards]
            <satu kartu per baris, tanpa baris kosong>
            3. Tipe kartu, dipisah dengan " | " (spasi-pipe-spasi):
               FLASH | pertanyaan | caesar:13:<jawaban terenkripsi>
               MCQ | pertanyaan | caesar:13:<jawaban benar terenkripsi> | pengecoh1; pengecoh2; pengecoh3
               SHORT | pertanyaan | caesar:13:<jawaban singkat terenkripsi (1-3 kata)>
            4. Jika teks mengandung "|", tulis sebagai "\\|".
            5. Pada MCQ, hanya ada 1 jawaban benar dan 3 pengecoh yang masuk akal.
            6. Enkripsi SEMUA jawaban benar dengan Caesar Cipher 2-arah key 13 berawalan `caesar:13:` (geser huruf A-Z / a-z 13 langkah; angka, spasi, dan simbol tetap):
               A<->N, B<->O, C<->P, D<->Q, E<->R, F<->S, G<->T, H<->U, I<->V, J<->W, K<->X, L<->Y, M<->Z
               Contoh: `extends` -> `caesar:13:rkgraqf`, `start` -> `caesar:13:fgneg`.
               JANGAN mengenkripsi pengecoh MCQ dan JANGAN pakai Base64.

            CONTOH OUTPUT VALID:
            [Metadata]
            Title: Java OOP Fundamentals
            Author: Group 8
            Topic: Computer Science
            [Cards]
            FLASH | What is encapsulation? | caesar:13:Ohaqyvat qngn naq zrgubqf juvyr uvqvat vagreany fgngr
            MCQ | Which keyword is used to inherit a class in Java? | caesar:13:rkgraqf | implements; inherits; super
            SHORT | Which method is the entry point of a JavaFX Application? | caesar:13:fgneg

            Sekarang proses materi yang saya lampirkan/tempel di bawah ini dan balas HANYA dengan satu code block .tfy:
            """;

    private final Path storageRoot;
    private final Path decksDir;
    private final Path historyFile;
    private final DeckParser parser;
    private final List<Deck> decks = new ArrayList<>();
    private final Hashtable<String, Deck> deckIndex = new Hashtable<>();
    private final List<QuizRecord> history = new ArrayList<>();

    public LibraryService() {
        this(Path.of(System.getProperty("user.home"), ".testify"), new DeckParserRegistry());
    }

    public LibraryService(Path storageRoot, DeckParser parser) {
        this.storageRoot = storageRoot;
        this.decksDir = storageRoot.resolve("decks");
        this.historyFile = storageRoot.resolve("history.tsv");
        this.parser = parser;
        initializeStorage();
    }

    private void initializeStorage() {
        try {
            Files.createDirectories(decksDir);
            loadOrSeedDecks();
            loadOrSeedHistory();
            syncDeckScoresFromHistory();
        } catch (IOException ignored) {
            if (decks.isEmpty()) {
                for (Deck sample : createSampleDecks()) {
                    registerDeck(sample, false);
                }
            }
        }
    }

    private void loadOrSeedDecks() throws IOException {
        decks.clear();
        deckIndex.clear();
        List<Path> deckFiles;
        try (Stream<Path> stream = Files.list(decksDir)) {
            deckFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(parser::supports)
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        }

        if (deckFiles.isEmpty()) {
            for (Deck sample : createSampleDecks()) {
                Path target = decksDir.resolve(sample.getSourceFile());
                Files.writeString(target, TfyDeckParser.serialize(sample), StandardCharsets.UTF_8);
                registerDeck(sample, false);
            }
            return;
        }

        for (Path file : deckFiles) {
            try {
                registerDeck(parser.parse(file), false);
            } catch (IOException | InvalidDeckFormatException ignored) {
                // Skip corrupted or empty files without blocking the rest of the library.
            }
        }
    }

    private void loadOrSeedHistory() throws IOException {
        history.clear();
        if (!Files.exists(historyFile)) {
            history.add(new QuizRecord("Java OOP Fundamentals", "java_oop.tfy", LocalDate.of(2026, 12, 7), 11, 12));
            history.add(new QuizRecord("Discrete Math & Logic Proofs", "discrete_logic.tfy", LocalDate.of(2026, 12, 6), 18, 19));
            history.add(new QuizRecord("Data Structures & Graphs", "graphs_trees.tfy", LocalDate.of(2026, 12, 5), 7, 8));
            history.add(new QuizRecord("Operating Systems: Concurrency", "os_threads.txt", LocalDate.of(2026, 12, 4), 13, 16));
            saveHistory();
            return;
        }

        for (String rawLine : Files.readAllLines(historyFile, StandardCharsets.UTF_8)) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] cols = line.split("\t", -1);
            if (cols.length < 5) {
                continue;
            }
            try {
                LocalDate date = LocalDate.parse(cols[2]);
                int correct = Integer.parseInt(cols[3]);
                int total = Integer.parseInt(cols[4]);
                history.add(new QuizRecord(cols[0], cols[1], date, correct, total));
            } catch (RuntimeException ignored) {
                // Ignore malformed history rows.
            }
        }
    }

    private void saveHistory() throws IOException {
        Files.createDirectories(storageRoot);
        StringBuilder sb = new StringBuilder();
        for (QuizRecord record : history) {
            sb.append(sanitizeTab(record.deckTitle())).append('\t')
                    .append(sanitizeTab(record.sourceFile())).append('\t')
                    .append(record.date()).append('\t')
                    .append(record.correctCount()).append('\t')
                    .append(record.totalCount()).append('\n');
        }
        Files.writeString(historyFile, sb.toString(), StandardCharsets.UTF_8);
    }

    private void syncDeckScoresFromHistory() {
        Map<String, Integer> latestScores = new HashMap<>();
        for (QuizRecord record : history) {
            latestScores.putIfAbsent(record.sourceFile(), record.getPercentage());
        }
        for (Deck deck : decks) {
            Integer score = latestScores.get(deck.getSourceFile());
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

    public int getAverageAccuracy() {
        if (history.isEmpty()) {
            return 0;
        }
        double avg = history.stream()
                .mapToInt(QuizRecord::getPercentage)
                .average()
                .orElse(0.0);
        return (int) Math.round(avg);
    }

    public Deck findDeckBySourceFile(String sourceFile) {
        if (sourceFile == null) {
            return null;
        }
        return deckIndex.get(sourceFile.toLowerCase(Locale.ROOT));
    }

    public Deck importDeck(Path sourceFile) throws IOException, InvalidDeckFormatException {
        // Validate format first (works for both binary encrypted .tfy packages and plain-text files).
        parser.parse(sourceFile);

        Path targetPath = resolveUniqueDeckTarget(sourceFile.getFileName().toString());
        Files.createDirectories(decksDir);
        Files.copy(sourceFile, targetPath, StandardCopyOption.REPLACE_EXISTING);

        Deck parsedDeck;
        try {
            parsedDeck = parser.parse(targetPath);
        } catch (IOException | InvalidDeckFormatException e) {
            Files.deleteIfExists(targetPath);
            throw e;
        }
        registerDeck(parsedDeck, true);
        return parsedDeck;
    }

    public Deck saveCreatedDeck(Deck deck, boolean encrypted) throws IOException, InvalidDeckFormatException {
        String desiredFileName = toSafeFileName(deck.getTitle()) + ".tfy";
        Path targetPath = resolveUniqueDeckTarget(desiredFileName);
        Files.createDirectories(decksDir);

        if (encrypted) {
            TfyPackageCodec.writeEncrypted(deck, targetPath);
        } else {
            Files.writeString(targetPath, TfyDeckParser.serialize(deck), StandardCharsets.UTF_8);
        }

        Deck savedDeck = parser.parse(targetPath);
        registerDeck(savedDeck, true);
        return savedDeck;
    }

    public void deleteDeck(Deck deck) throws IOException {
        if (deck == null) {
            return;
        }
        decks.remove(deck);
        if (deck.getSourceFile() != null) {
            deckIndex.remove(deck.getSourceFile().toLowerCase(Locale.ROOT));
            Files.deleteIfExists(decksDir.resolve(deck.getSourceFile()));
        }
    }

    private void registerDeck(Deck deck, boolean prepend) {
        if (prepend) {
            decks.add(0, deck);
        } else {
            decks.add(deck);
        }
        if (deck.getSourceFile() != null) {
            deckIndex.put(deck.getSourceFile().toLowerCase(Locale.ROOT), deck);
        }
    }

    public void recordQuizResult(Deck deck, int correctCount, int totalCount) {
        QuizRecord record = new QuizRecord(
                deck.getTitle(),
                deck.getSourceFile(),
                LocalDate.now(),
                correctCount,
                totalCount);
        history.add(0, record);
        deck.setLastQuizScore(record.getPercentage());
        try {
            saveHistory();
        } catch (IOException ignored) {
            // Keep in-memory history updated even if disk write fails.
        }
    }

    public String getAiPromptTemplate() {
        return AI_PROMPT_TEMPLATE;
    }

    public void exportLockedDeck(Deck deck, Path targetFile) throws IOException {
        TfyPackageCodec.writeEncrypted(deck, targetFile);
    }

    private String toSafeFileName(String title) {
        String slug = title == null ? "" : title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return slug.isEmpty() ? "testify_deck" : slug;
    }

    private Path resolveUniqueDeckTarget(String originalFileName) {
        Path candidate = decksDir.resolve(originalFileName);
        if (!Files.exists(candidate)) {
            return candidate;
        }

        int dotIndex = originalFileName.lastIndexOf('.');
        String base = dotIndex > 0 ? originalFileName.substring(0, dotIndex) : originalFileName;
        String ext = dotIndex > 0 ? originalFileName.substring(dotIndex) : ".tfy";

        int suffix = 1;
        while (Files.exists(candidate)) {
            candidate = decksDir.resolve(base + "-" + suffix + ext);
            suffix++;
        }
        return candidate;
    }

    private String sanitizeTab(String value) {
        return value == null ? "" : value.replace('\t', ' ').replace('\n', ' ').trim();
    }

    private List<Deck> createSampleDecks() {
        Deck javaOop = new Deck(
                "Java OOP Fundamentals",
                "Group8",
                "Computer Science",
                "java_oop.tfy",
                List.of(
                        new Flashcard(
                                "What is encapsulation in Object-Oriented Programming?",
                                "Bundling data and methods inside a class while hiding internal state behind controlled accessors."),
                        new Flashcard(
                                "What is polymorphism in Java?",
                                "The ability of a single superclass or interface reference to invoke overridden behavior on different subclass objects."),
                        new Flashcard(
                                "What is the difference between an abstract class and an interface?",
                                "Abstract classes can hold instance state and constructors, while interfaces define pure contracts plus default or static methods."),
                        new Flashcard(
                                "Why are @FXML fields paired with fx:id in JavaFX?",
                                "FXMLLoader injects the UI control from FXML into the matching controller field by fx:id."),
                        new Flashcard(
                                "Why does JavaFX use Platform.runLater() for background work?",
                                "JavaFX UI nodes may only be modified on the JavaFX Application Thread."),
                        new MultipleChoiceQuestion(
                                "Which keyword is used to inherit a class in Java?",
                                "extends",
                                List.of("implements", "inherits", "super")),
                        new MultipleChoiceQuestion(
                                "Which access modifier hides a field from all other classes?",
                                "private",
                                List.of("protected", "public", "default")),
                        new MultipleChoiceQuestion(
                                "Which collection preserves insertion order and allows duplicate elements?",
                                "ArrayList",
                                List.of("HashSet", "TreeSet", "HashMap")),
                        new ShortAnswerQuestion(
                                "Which method is the entry point of a JavaFX Application?",
                                "start")),
                null);

        Deck graphsTrees = new Deck(
                "Data Structures & Graphs",
                "Clifford",
                "Computer Science",
                "graphs_trees.tfy",
                List.of(
                        new Flashcard(
                                "What is the time complexity of Breadth-First Search?",
                                "O(V + E) when represented with an adjacency list."),
                        new Flashcard(
                                "What property defines a Binary Search Tree?",
                                "For every node, keys in the left subtree are smaller and keys in the right subtree are larger."),
                        new MultipleChoiceQuestion(
                                "Which graph traversal algorithm uses a FIFO queue?",
                                "Breadth-First Search",
                                List.of("Depth-First Search", "Preorder Traversal", "Topological Sort")),
                        new MultipleChoiceQuestion(
                                "Which shortest-path algorithm works on graphs with non-negative edge weights?",
                                "Dijkstra's algorithm",
                                List.of("Kruskal's algorithm", "Prim's algorithm", "Floyd-Warshall only")),
                        new ShortAnswerQuestion(
                                "Which linear data structure follows Last-In, First-Out (LIFO) order?",
                                "Stack")),
                null);

        Deck osThreads = new Deck(
                "Operating Systems: Concurrency",
                "Eoghan",
                "Systems",
                "os_threads.txt",
                List.of(
                        new Flashcard(
                                "What is a deadlock?",
                                "A state where two or more threads wait indefinitely for resources held by each other."),
                        new Flashcard(
                                "What is context switching?",
                                "Saving the state of a running process or thread and restoring the state of another so the CPU can share time."),
                        new MultipleChoiceQuestion(
                                "Which synchronization primitive allows only one thread into a critical section at a time?",
                                "Mutex",
                                List.of("Counting Semaphore(5)", "Barrier", "Pipe")),
                        new MultipleChoiceQuestion(
                                "Which deadlock condition is broken by imposing a global lock acquisition order?",
                                "Circular wait",
                                List.of("Mutual exclusion", "Hold and wait", "No preemption")),
                        new ShortAnswerQuestion(
                                "What condition occurs when two threads access shared mutable state concurrently without synchronization?",
                                "Race condition")),
                null);

        Deck discreteMath = new Deck(
                "Discrete Math & Logic Proofs",
                "Putra",
                "Mathematics",
                "discrete_logic.tfy",
                List.of(
                        new Flashcard(
                                "What is the contrapositive of P -> Q?",
                                "!Q -> !P, which is logically equivalent to the original implication."),
                        new Flashcard(
                                "What does De Morgan's Law state for !(P && Q)?",
                                "!(P && Q) is logically equivalent to (!P || !Q)."),
                        new MultipleChoiceQuestion(
                                "Which logical connective is true only when both operands are true?",
                                "Conjunction",
                                List.of("Disjunction", "Implication", "Exclusive OR")),
                        new MultipleChoiceQuestion(
                                "A compound proposition that is always true for every truth assignment is called a:",
                                "Tautology",
                                List.of("Contradiction", "Contingency", "Predicate")),
                        new ShortAnswerQuestion(
                                "What proof technique shows P(0) holds and that P(k) implies P(k + 1)?",
                                "Mathematical induction")),
                null);

        return List.of(javaOop, graphsTrees, osThreads, discreteMath);
    }
}
