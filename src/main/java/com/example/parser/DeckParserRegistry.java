package com.example.parser;

import com.example.model.Deck;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Polymorphic registry that dispatches deck parsing to the matching {@link DeckParser} by file type.
 */
public class DeckParserRegistry implements DeckParser {

    private final List<DeckParser> parsers;
    private final DeckParser fallbackParser;

    public DeckParserRegistry() {
        TfyDeckParser tfyParser = new TfyDeckParser();
        this.fallbackParser = tfyParser;
        this.parsers = List.of(
                new EncryptedTfyDeckParser(),
                tfyParser,
                new CsvDeckParser(),
                new MarkdownDeckParser());
    }

    @Override
    public boolean supports(Path filePath) {
        return parsers.stream().anyMatch(parser -> parser.supports(filePath));
    }

    @Override
    public Deck parse(Path filePath) throws IOException, InvalidDeckFormatException {
        return resolveParser(filePath).parse(filePath);
    }

    @Override
    public Deck parse(String fileName, List<String> lines) throws InvalidDeckFormatException {
        Path syntheticPath = Path.of(fileName);
        return resolveParser(syntheticPath).parse(fileName, lines);
    }

    private DeckParser resolveParser(Path filePath) {
        for (DeckParser parser : parsers) {
            if (parser.supports(filePath)) {
                return parser;
            }
        }
        return fallbackParser;
    }
}
