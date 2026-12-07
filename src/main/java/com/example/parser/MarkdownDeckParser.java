package com.example.parser;

import com.example.model.Deck;
import com.example.model.StudyItem;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser for Markdown ({@code .md}) study notes from Obsidian, Notion, or GitHub.
 * Supports embedded {@code FLASH|MCQ|SHORT} lines, {@code Q:/A:}, {@code ## Heading} blocks,
 * {@code - **Term**: Definition}, and {@code Term :: Definition} syntax.
 */
public class MarkdownDeckParser implements DeckParser {

    private static final Pattern BOLD_BULLET_PATTERN =
            Pattern.compile("^[-*]\\s+\\*\\*(.+?)\\*\\*\\s*[:\\-]\\s*(.+)$");

    private final TfyDeckParser tfyHelper = new TfyDeckParser();

    @Override
    public boolean supports(Path filePath) {
        if (filePath == null || filePath.getFileName() == null) {
            return false;
        }
        return filePath.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md");
    }

    @Override
    public Deck parse(Path filePath) throws IOException, InvalidDeckFormatException {
        List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        return parse(filePath.getFileName().toString(), lines);
    }

    @Override
    public Deck parse(String fileName, List<String> lines) throws InvalidDeckFormatException {
        String title = TfyDeckParser.stripExtension(fileName);
        boolean foundTitle = false;
        List<StudyItem> items = new ArrayList<>();

        String pendingQuestion = null;
        StringBuilder pendingHeadingAnswer = new StringBuilder();
        String activeHeadingQuestion = null;
        boolean inCodeFence = false;

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.startsWith("```")) {
                inCodeFence = !inCodeFence;
                continue;
            }

            if (!inCodeFence && line.startsWith("# ") && !foundTitle) {
                String candidate = line.substring(2).trim();
                if (!candidate.isEmpty()) {
                    title = candidate;
                    foundTitle = true;
                }
                continue;
            }

            if (!inCodeFence && (line.startsWith("## ") || line.startsWith("### "))) {
                flushHeadingCard(items, activeHeadingQuestion, pendingHeadingAnswer);
                activeHeadingQuestion = line.replaceFirst("^#{2,3}\\s+", "").trim();
                pendingHeadingAnswer.setLength(0);
                pendingQuestion = null;
                continue;
            }

            if (line.isEmpty()) {
                continue;
            }

            // 1. Embedded Testify pipe syntax inside Markdown
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.startsWith("FLASH |") || upper.startsWith("MCQ |") || upper.startsWith("SHORT |")) {
                flushHeadingCard(items, activeHeadingQuestion, pendingHeadingAnswer);
                activeHeadingQuestion = null;
                StudyItem pipeItem = tfyHelper.parseCardLine(line);
                if (pipeItem != null) {
                    items.add(pipeItem);
                }
                continue;
            }

            // 2. Q: ... / A: ... pairs
            if (line.regionMatches(true, 0, "Q:", 0, 2)) {
                flushHeadingCard(items, activeHeadingQuestion, pendingHeadingAnswer);
                activeHeadingQuestion = null;
                pendingQuestion = line.substring(2).trim();
                continue;
            }
            if (line.regionMatches(true, 0, "A:", 0, 2) && pendingQuestion != null) {
                StudyItem qaItem = TfyDeckParser.buildStudyItem("FLASH", pendingQuestion, line.substring(2), "");
                if (qaItem != null) {
                    items.add(qaItem);
                }
                pendingQuestion = null;
                continue;
            }

            // 3. "- **Term**: Definition" or "Term :: Definition" (Obsidian Spaced Repetition)
            Matcher boldBullet = BOLD_BULLET_PATTERN.matcher(line);
            if (boldBullet.matches()) {
                flushHeadingCard(items, activeHeadingQuestion, pendingHeadingAnswer);
                activeHeadingQuestion = null;
                StudyItem bulletItem = TfyDeckParser.buildStudyItem(
                        "FLASH", boldBullet.group(1), boldBullet.group(2), "");
                if (bulletItem != null) {
                    items.add(bulletItem);
                }
                continue;
            }
            if (line.contains("::")) {
                String[] parts = line.split("::", 2);
                if (parts.length == 2) {
                    flushHeadingCard(items, activeHeadingQuestion, pendingHeadingAnswer);
                    activeHeadingQuestion = null;
                    StudyItem inlineItem = TfyDeckParser.buildStudyItem("FLASH", parts[0], parts[1], "");
                    if (inlineItem != null) {
                        items.add(inlineItem);
                    }
                    continue;
                }
            }

            // 4. Paragraph body under an active "## Question" heading
            if (activeHeadingQuestion != null) {
                if (pendingHeadingAnswer.length() > 0) {
                    pendingHeadingAnswer.append(' ');
                }
                pendingHeadingAnswer.append(line.replaceFirst("^[-*]\\s+", ""));
            }
        }

        flushHeadingCard(items, activeHeadingQuestion, pendingHeadingAnswer);

        if (items.isEmpty()) {
            throw new InvalidDeckFormatException("No valid cards found in " + fileName);
        }

        return new Deck(title, "Imported file", "Markdown Notes", fileName, items, null);
    }

    private void flushHeadingCard(List<StudyItem> items, String question, StringBuilder answerBuf) {
        if (question == null || answerBuf.isEmpty()) {
            return;
        }
        StudyItem item = TfyDeckParser.buildStudyItem("FLASH", question, answerBuf.toString(), "");
        if (item != null) {
            items.add(item);
        }
    }
}
