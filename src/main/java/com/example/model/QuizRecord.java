package com.example.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Represents a completed graded quiz session stored in local history.
 */
public record QuizRecord(
        String deckTitle,
        String sourceFile,
        LocalDate date,
        int correctCount,
        int totalCount) {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);

    public int getPercentage() {
        if (totalCount <= 0) {
            return 0;
        }
        return (int) Math.round((correctCount * 100.0) / totalCount);
    }

    public String getFormattedDate() {
        return date == null ? "-" : date.format(DATE_FORMATTER);
    }

    public String getResultLabel() {
        return getPercentage() + "% (" + correctCount + "/" + totalCount + ")";
    }
}
