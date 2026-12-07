package com.example.parser;

import com.example.model.Deck;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Contract for parsing structured study deck files into {@link Deck} models.
 */
public interface DeckParser {

    boolean supports(Path filePath);

    Deck parse(Path filePath) throws IOException, InvalidDeckFormatException;

    Deck parse(String fileName, List<String> lines) throws InvalidDeckFormatException;
}
