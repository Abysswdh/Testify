package com.example.model;

import java.util.List;

/**
 * Represents a structured study deck containing metadata and study items.
 */
public class Deck {

    private final String title;
    private final String author;
    private String topic;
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

    public void setTopic(String topic) {
        this.topic = (topic == null || topic.isBlank()) ? "General" : topic.trim();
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

    public List<StudyItem> getFlashcardItems() {
        List<StudyItem> flashItems = items.stream()
                .filter(item -> item.getType() == StudyItem.Type.FLASH)
                .toList();
        return flashItems.isEmpty() ? items : flashItems;
    }

    public List<StudyItem> getQuizItems() {
        List<StudyItem> quizItems = items.stream()
                .filter(item -> item.getType() == StudyItem.Type.MCQ || item.getType() == StudyItem.Type.SHORT)
                .toList();
        return quizItems.isEmpty() ? items : quizItems;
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
