package com.example.parser;

import com.example.model.Deck;
import com.example.model.StudyItem;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Parser for Quizlet/Anki/Spreadsheet {@code .csv} and {@code .tsv} study files.
 */
public class CsvDeckParser implements DeckParser {

    private static final Set<String> HEADER_FIRST_COLS = Set.of("question", "term", "front", "prompt", "type");
    private static final Set<String> HEADER_SECOND_COLS = Set.of("answer", "definition", "back", "question");

    @Override
    public boolean supports(Path filePath) {
        if (filePath == null || filePath.getFileName() == null) {
            return false;
        }
        String name = filePath.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".csv") || name.endsWith(".tsv");
    }

    @Override
    public Deck parse(Path filePath) throws IOException, InvalidDeckFormatException {
        List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        return parse(filePath.getFileName().toString(), lines);
    }

    @Override
    public Deck parse(String fileName, List<String> lines) throws InvalidDeckFormatException {
        boolean isTsv = fileName.toLowerCase(Locale.ROOT).endsWith(".tsv");
        char delimiter = isTsv ? '\t' : ',';
        List<StudyItem> items = new ArrayList<>();
        boolean checkedHeader = false;

        for (String rawLine : lines) {
            if (rawLine == null || rawLine.trim().isEmpty()) {
                continue;
            }
            List<String> cols = parseDelimitedRow(rawLine, delimiter);
            if (cols.size() < 2) {
                continue;
            }

            if (!checkedHeader) {
                checkedHeader = true;
                if (isHeaderRow(cols)) {
                    continue;
                }
            }

            StudyItem item = buildItemFromColumns(cols);
            if (item != null) {
                items.add(item);
            }
        }

        if (items.isEmpty()) {
            throw new InvalidDeckFormatException("No valid cards found in " + fileName);
        }

        String title = TfyDeckParser.stripExtension(fileName);
        String topic = isTsv ? "Imported TSV" : "Imported CSV";
        return new Deck(title, "Imported file", topic, fileName, items, null);
    }

    private StudyItem buildItemFromColumns(List<String> cols) {
        String first = cols.get(0).trim().toUpperCase(Locale.ROOT);
        if (("FLASH".equals(first) || "MCQ".equals(first) || "SHORT".equals(first)) && cols.size() >= 3) {
            String distractors = cols.size() >= 4 ? cols.get(3) : "";
            return TfyDeckParser.buildStudyItem(first, cols.get(1), cols.get(2), distractors);
        }
        return TfyDeckParser.buildStudyItem("FLASH", cols.get(0), cols.get(1), "");
    }

    private boolean isHeaderRow(List<String> cols) {
        String first = cols.get(0).trim().toLowerCase(Locale.ROOT);
        String second = cols.get(1).trim().toLowerCase(Locale.ROOT);
        return HEADER_FIRST_COLS.contains(first) && HEADER_SECOND_COLS.contains(second);
    }

    private List<String> parseDelimitedRow(String line, char delimiter) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == delimiter && !inQuotes) {
                fields.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString().trim());
        return fields;
    }
}
