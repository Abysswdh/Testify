package com.example.model;

/**
 * Abstract base class representing a Testify user role and its allowed capabilities.
 */
public abstract class User {

    private final String displayName;

    protected User(String displayName) {
        this.displayName = displayName == null || displayName.isBlank() ? getRoleName() : displayName.trim();
    }

    public String getDisplayName() {
        return displayName;
    }

    public abstract String getRoleName();

    public abstract boolean canCreateDeck();

    public abstract boolean canExportDeck();

    public abstract boolean canDeleteDeck();

    public abstract boolean canAccessFormatTools();

    public abstract boolean canStudy();
}
