package com.example.parser;

import com.example.model.Deck;
import com.example.model.Flashcard;
import com.example.model.MultipleChoiceQuestion;
import com.example.model.ShortAnswerQuestion;
import com.example.model.StudyItem;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parser and serializer for osu!-inspired Testify plain-text deck files (.tfy / .txt).
 */
public class TfyDeckParser implements DeckParser {

    @Override
    public boolean supports(Path filePath) {
        if (filePath == null || filePath.getFileName() == null) {
            return false;
        }
        String name = filePath.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".tfy") || name.endsWith(".txt");
    }

    @Override
    public Deck parse(Path filePath) throws IOException, InvalidDeckFormatException {
        List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        String fileName = filePath.getFileName().toString();
        return parse(fileName, lines);
    }

    @Override
    public Deck parse(String fileName, List<String> lines) throws InvalidDeckFormatException {
        String title = stripExtension(fileName);
        String author = "Local file";
        String topic = "General";

        boolean hasCardsSection = lines.stream()
                .map(String::trim)
                .anyMatch(line -> line.equalsIgnoreCase("[Cards]"));

        boolean inCardsSection = false;
        List<StudyItem> items = new ArrayList<>();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                continue;
            }
            if (line.equalsIgnoreCase("[Metadata]")) {
                inCardsSection = false;
                continue;
            }
            if (line.equalsIgnoreCase("[Cards]")) {
                inCardsSection = true;
                continue;
            }

            if (!inCardsSection && hasCardsSection) {
                String lower = line.toLowerCase(Locale.ROOT);
                if (lower.startsWith("title:")) {
                    String value = line.substring("title:".length()).trim();
                    if (!value.isEmpty()) {
                        title = value;
                    }
                } else if (lower.startsWith("author:")) {
                    String value = line.substring("author:".length()).trim();
                    if (!value.isEmpty()) {
                        author = value;
                    }
                } else if (lower.startsWith("topic:")) {
                    String value = line.substring("topic:".length()).trim();
                    if (!value.isEmpty()) {
                        topic = value;
                    }
                }
                continue;
            }

            if (inCardsSection || !hasCardsSection) {
                StudyItem item = parseCardLine(line);
                if (item != null) {
                    items.add(item);
                }
            }
        }

        if (items.isEmpty()) {
            throw new InvalidDeckFormatException("No valid cards found in " + fileName);
        }

        return new Deck(title, author, topic, fileName, items, null);
    }

    public StudyItem parseCardLine(String line) {
        String[] parts = splitUnescapedPipes(line);
        if (parts.length < 2) {
            return null;
        }

        String firstToken = parts[0].trim().toUpperCase(Locale.ROOT);
        if (("FLASH".equals(firstToken) || "SHORT".equals(firstToken) || "MCQ".equals(firstToken))
                && parts.length >= 3) {
            String distractors = parts.length >= 4 ? parts[3] : "";
            return buildStudyItem(firstToken, parts[1], parts[2], distractors);
        }

        // Fallback for untyped "Question | Answer" lines
        return buildStudyItem("FLASH", parts[0], parts[1], "");
    }

    /**
     * Shared factory that constructs a typed {@link StudyItem} and decodes two-way locked answers.
     */
    public static StudyItem buildStudyItem(
            String typeToken,
            String rawPrompt,
            String rawAnswer,
            String rawDistractors) {
        String type = typeToken == null ? "FLASH" : typeToken.trim().toUpperCase(Locale.ROOT);
        String prompt = rawPrompt == null ? "" : rawPrompt.trim();
        String answer = AnswerCodec.decode(rawAnswer);

        if (prompt.isEmpty() || answer.isEmpty()) {
            return null;
        }

        return switch (type) {
            case "SHORT" -> new ShortAnswerQuestion(prompt, answer);
            case "MCQ" -> {
                List<String> distractors = new ArrayList<>();
                if (rawDistractors != null) {
                    for (String rawDistractor : rawDistractors.split(";")) {
                        String decoded = AnswerCodec.decode(rawDistractor);
                        if (!decoded.isEmpty()) {
                            distractors.add(decoded);
                        }
                    }
                }
                yield distractors.isEmpty()
                        ? new ShortAnswerQuestion(prompt, answer)
                        : new MultipleChoiceQuestion(prompt, answer, distractors);
            }
            default -> new Flashcard(prompt, answer);
        };
    }

    public static String serialize(Deck deck) {
        return serialize(deck, false);
    }

    public static String serializeLocked(Deck deck) {
        return serialize(deck, true);
    }

    public static String serialize(Deck deck, boolean lockAnswers) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Metadata]\n");
        sb.append("Title: ").append(deck.getTitle()).append('\n');
        sb.append("Author: ").append(deck.getAuthor()).append('\n');
        sb.append("Topic: ").append(deck.getTopic()).append("\n\n");
        sb.append("[Cards]\n");
        for (StudyItem item : deck.getItems()) {
            String prompt = escapePipes(item.getPrompt());
            String answer = lockAnswers
                    ? AnswerCodec.encodeLocked(item.getAnswer())
                    : escapePipes(item.getAnswer());
            switch (item) {
                case MultipleChoiceQuestion mcq -> {
                    String distractors = String.join(";", mcq.getDistractors().stream()
                            .map(TfyDeckParser::escapePipes)
                            .toList());
                    sb.append("MCQ | ")
                            .append(prompt)
                            .append(" | ")
                            .append(answer)
                            .append(" | ")
                            .append(distractors)
                            .append('\n');
                }
                case ShortAnswerQuestion shortQ -> sb.append("SHORT | ")
                        .append(prompt)
                        .append(" | ")
                        .append(answer)
                        .append('\n');
                default -> sb.append("FLASH | ")
                        .append(prompt)
                        .append(" | ")
                        .append(answer)
                        .append('\n');
            }
        }
        return sb.toString();
    }

    private String[] splitUnescapedPipes(String line) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length() && line.charAt(i + 1) == '|') {
                current.append('|');
                i++;
            } else if (c == '|') {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        parts.add(current.toString());
        return parts.toArray(String[]::new);
    }

    private static String escapePipes(String value) {
        return value == null ? "" : value.replace("|", "\\|");
    }

    static String stripExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
    }
}
