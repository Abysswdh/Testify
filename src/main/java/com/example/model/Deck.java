package com.example.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Represents a structured study deck containing metadata and study items.
 */
public class Deck {

    /**
     * Lightweight preview of a card line shown in the Deck Inspector.
     */
    public record CardPreview(String promptLine, String answerLine) {
    }

    private final String title;
    private final String author;
    private final String topic;
    private final String sourceFile;
    private final List<StudyItem> items;
    private Integer lastQuizScore;

    public Deck(
            String title,
            String author,
            String topic,
            String sourceFile,
            List<StudyItem> items,
            Integer lastQuizScore) {
        this.title = title;
        this.author = author;
        this.topic = topic;
        this.sourceFile = sourceFile;
        this.items = items == null ? List.of() : List.copyOf(items);
        this.lastQuizScore = lastQuizScore;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public String getTopic() {
        return topic;
    }

    public String getSourceFile() {
        return sourceFile;
    }

    public List<StudyItem> getItems() {
        return items;
    }

    public int getFlashCount() {
        return countByType(StudyItem.Type.FLASH);
    }

    public int getMcqCount() {
        return countByType(StudyItem.Type.MCQ);
    }

    public int getShortCount() {
        return countByType(StudyItem.Type.SHORT);
    }

    public int getCardCount() {
        return items.size();
    }

    public Integer getLastQuizScore() {
        return lastQuizScore;
    }

    public void setLastQuizScore(Integer lastQuizScore) {
        this.lastQuizScore = lastQuizScore;
    }

    /**
     * Returns FLASH items for flashcard mode, falling back to all items if no FLASH cards exist.
     */
    public List<StudyItem> getFlashcardItems() {
        List<StudyItem> flashItems = items.stream()
                .filter(item -> item.getType() == StudyItem.Type.FLASH)
                .toList();
        return flashItems.isEmpty() ? items : flashItems;
    }

    /**
     * Returns MCQ and SHORT items for graded quiz mode, falling back to all items if none exist.
     */
    public List<StudyItem> getQuizItems() {
        List<StudyItem> quizItems = items.stream()
                .filter(item -> item.getType() == StudyItem.Type.MCQ || item.getType() == StudyItem.Type.SHORT)
                .toList();
        return quizItems.isEmpty() ? items : quizItems;
    }

    /**
     * Selects up to 3 sample previews, preferring one of each card type (FLASH, MCQ, SHORT) when available.
     */
    public List<CardPreview> getSampleCards() {
        Map<StudyItem.Type, StudyItem> firstByType = new EnumMap<>(StudyItem.Type.class);
        for (StudyItem item : items) {
            firstByType.putIfAbsent(item.getType(), item);
        }

        List<StudyItem> chosen = new ArrayList<>();
        for (StudyItem.Type type : StudyItem.Type.values()) {
            StudyItem match = firstByType.get(type);
            if (match != null) {
                chosen.add(match);
            }
        }
        for (StudyItem item : items) {
            if (chosen.size() >= 3) {
                break;
            }
            if (!chosen.contains(item)) {
                chosen.add(item);
            }
        }

        return chosen.stream()
                .limit(3)
                .map(item -> new CardPreview(item.toPreviewPrompt(), item.toPreviewAnswer()))
                .toList();
    }

    public String getFileExtension() {
        if (sourceFile == null) {
            return ".tfy";
        }
        int dotIndex = sourceFile.lastIndexOf('.');
        if (dotIndex >= 0 && dotIndex < sourceFile.length() - 1) {
            return sourceFile.substring(dotIndex).toLowerCase(Locale.ROOT);
        }
        return ".tfy";
    }

    private int countByType(StudyItem.Type type) {
        int count = 0;
        for (StudyItem item : items) {
            if (item.getType() == type) {
                count++;
            }
        }
        return count;
    }
}
