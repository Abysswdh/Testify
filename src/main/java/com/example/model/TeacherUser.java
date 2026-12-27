package com.example.model;

/**
 * Teacher role with permission to create, manage, and export encrypted .tfy decks.
 */
public class TeacherUser extends User {

    public TeacherUser() {
        super("Teacher");
    }

    public TeacherUser(String displayName) {
        super(displayName);
    }

    @Override
    public String getRoleName() {
        return "Teacher";
    }

    @Override
    public boolean canCreateDeck() {
        return true;
    }

    @Override
    public boolean canExportDeck() {
        return true;
    }

    @Override
    public boolean canDeleteDeck() {
        return true;
    }

    @Override
    public boolean canAccessFormatTools() {
        return true;
    }

    @Override
    public boolean canStudy() {
        return false;
    }
}
