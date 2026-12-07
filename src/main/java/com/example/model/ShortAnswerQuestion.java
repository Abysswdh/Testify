package com.example.model;

/**
 * A short-answer quiz question checked via case-insensitive exact match.
 */
public class ShortAnswerQuestion extends StudyItem {

    public ShortAnswerQuestion(String prompt, String answer) {
        super(prompt, answer);
    }

    @Override
    public Type getType() {
        return Type.SHORT;
    }
}
