package com.example.parser;

/**
 * Thrown when an imported deck file does not contain valid study cards.
 */
public class InvalidDeckFormatException extends Exception {

    public InvalidDeckFormatException(String message) {
        super(message);
    }
}
