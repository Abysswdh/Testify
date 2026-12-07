package com.example.model;

/**
 * An Anki-style flashcard item with a front prompt and back answer.
 */
public class Flashcard extends StudyItem {

    public Flashcard(String prompt, String answer) {
        super(prompt, answer);
    }

    @Override
    public Type getType() {
        return Type.FLASH;
    }
}
