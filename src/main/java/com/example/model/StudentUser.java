package com.example.model;

/**
 * Student role restricted to opening/importing decks and studying with flashcards or quizzes.
 */
public class StudentUser extends User {

    public StudentUser() {
        super("Student");
    }

    public StudentUser(String displayName) {
        super(displayName);
    }

    @Override
    public String getRoleName() {
        return "Student";
    }

    @Override
    public boolean canCreateDeck() {
        return false;
    }

    @Override
    public boolean canExportDeck() {
        return false;
    }

    @Override
    public boolean canDeleteDeck() {
        return false;
    }

    @Override
    public boolean canAccessFormatTools() {
        return true;
    }

    @Override
    public boolean canStudy() {
        return true;
    }
}
