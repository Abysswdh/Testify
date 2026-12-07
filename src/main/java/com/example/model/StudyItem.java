package com.example.model;

/**
 * Abstract base class representing a single study card or quiz question in a deck.
 */
public abstract class StudyItem {

    public enum Type {
        FLASH,
        MCQ,
        SHORT
    }

    private final String prompt;
    private final String answer;

    protected StudyItem(String prompt, String answer) {
        this.prompt = prompt == null ? "" : prompt.trim();
        this.answer = answer == null ? "" : answer.trim();
    }

    public String getPrompt() {
        return prompt;
    }

    public String getAnswer() {
        return answer;
    }

    public abstract Type getType();

    /**
     * Checks whether the supplied user answer matches the expected answer.
     */
    public boolean checkAnswer(String userAnswer) {
        if (userAnswer == null) {
            return false;
        }
        return answer.equalsIgnoreCase(userAnswer.trim());
    }

    public String toPreviewPrompt() {
        return getType().name() + " | " + prompt;
    }

    public String toPreviewAnswer() {
        return answer;
    }
}
