package com.example.parser;

import com.example.model.Deck;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Parser for binary AES-256-GCM encrypted Testify ({@code .tfy}) packages created in Teacher Mode.
 */
public class EncryptedTfyDeckParser implements DeckParser {

    private final TfyDeckParser tfyParser = new TfyDeckParser();

    @Override
    public boolean supports(Path filePath) {
        return TfyPackageCodec.isEncryptedPackage(filePath);
    }

    @Override
    public Deck parse(Path filePath) throws IOException, InvalidDeckFormatException {
        return TfyPackageCodec.readEncrypted(filePath, tfyParser);
    }

    @Override
    public Deck parse(String fileName, List<String> lines) throws InvalidDeckFormatException {
        throw new InvalidDeckFormatException("Encrypted .tfy packages must be parsed from binary file.");
    }
}
