package com.example.parser;

import com.example.model.Deck;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Binary package codec for encrypted Testify (.tfy) decks.
 * Format: 4-byte magic {@code TFY1} + 12-byte random IV + AES-256-GCM ciphertext of GZIP UTF-8 content.
 */
public final class TfyPackageCodec {

    private static final byte[] MAGIC = new byte[]{'T', 'F', 'Y', '1'};
    private static final int IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final String KEY_MATERIAL = "Testify-Group8-TFY1-Package-Key-2026";
    private static final SecureRandom RANDOM = new SecureRandom();

    private TfyPackageCodec() {
    }

    public static boolean isEncryptedPackage(Path filePath) {
        if (filePath == null || !Files.isRegularFile(filePath)) {
            return false;
        }
        try {
            byte[] header = new byte[MAGIC.length];
            try (var in = Files.newInputStream(filePath)) {
                int read = in.read(header);
                return read == MAGIC.length && Arrays.equals(header, MAGIC);
            }
        } catch (IOException ignored) {
            return false;
        }
    }

    public static void writeEncrypted(Deck deck, Path targetFile) throws IOException {
        byte[] plainBytes = TfyDeckParser.serialize(deck).getBytes(StandardCharsets.UTF_8);
        byte[] compressed = gzip(plainBytes);

        byte[] iv = new byte[IV_LENGTH];
        RANDOM.nextBytes(iv);

        byte[] cipherBytes;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipherBytes = cipher.doFinal(compressed);
        } catch (GeneralSecurityException e) {
            throw new IOException("Failed to encrypt .tfy package: " + e.getMessage(), e);
        }

        ByteArrayOutputStream packet = new ByteArrayOutputStream(MAGIC.length + IV_LENGTH + cipherBytes.length);
        packet.write(MAGIC);
        packet.write(iv);
        packet.write(cipherBytes);

        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        Files.write(targetFile, packet.toByteArray());
    }

    public static Deck readEncrypted(Path filePath, TfyDeckParser tfyParser)
            throws IOException, InvalidDeckFormatException {
        byte[] raw = Files.readAllBytes(filePath);
        if (raw.length <= MAGIC.length + IV_LENGTH) {
            throw new InvalidDeckFormatException("Encrypted .tfy file is too short or corrupted.");
        }

        byte[] header = Arrays.copyOfRange(raw, 0, MAGIC.length);
        if (!Arrays.equals(header, MAGIC)) {
            throw new InvalidDeckFormatException("Invalid Testify .tfy package header.");
        }

        byte[] iv = Arrays.copyOfRange(raw, MAGIC.length, MAGIC.length + IV_LENGTH);
        byte[] cipherBytes = Arrays.copyOfRange(raw, MAGIC.length + IV_LENGTH, raw.length);

        byte[] compressed;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            compressed = cipher.doFinal(cipherBytes);
        } catch (GeneralSecurityException e) {
            throw new InvalidDeckFormatException("Could not decrypt .tfy package (corrupted or tampered file).");
        }

        String text;
        try {
            text = new String(gunzip(compressed), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new InvalidDeckFormatException("Could not decompress .tfy package.");
        }

        return tfyParser.parse(filePath.getFileName().toString(), Arrays.asList(text.split("\\R")));
    }

    private static SecretKeySpec deriveKey() throws NoSuchAlgorithmException {
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        byte[] keyBytes = sha256.digest(KEY_MATERIAL.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(keyBytes, "AES");
    }

    private static byte[] gzip(byte[] input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(input);
        }
        return out.toByteArray();
    }

    private static byte[] gunzip(byte[] input) throws IOException {
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(input));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            gz.transferTo(out);
            return out.toByteArray();
        }
    }
}
