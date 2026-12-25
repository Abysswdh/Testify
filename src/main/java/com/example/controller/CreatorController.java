package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.Flashcard;
import com.example.model.MultipleChoiceQuestion;
import com.example.model.ShortAnswerQuestion;
import com.example.model.StudyItem;
import com.example.parser.InvalidDeckFormatException;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Controller for the Teacher Mode Deck Creator tool.
 */
public class CreatorController {

    @FXML
    private TextField titleField;

    @FXML
    private TextField authorField;

    @FXML
    private TextField topicField;

    @FXML
    private ComboBox<StudyItem.Type> typeCombo;

    @FXML
    private TextArea promptArea;

    @FXML
    private TextField answerField;

    @FXML
    private VBox mcqDistractorsBox;

    @FXML
    private TextField distractor1Field;

    @FXML
    private TextField distractor2Field;

    @FXML
    private TextField distractor3Field;

    @FXML
    private Label cardCountBadge;

    @FXML
    private VBox cardsListContainer;

    private final List<StudyItem> draftItems = new ArrayList<>();

    @FXML
    private void initialize() {
        typeCombo.getItems().addAll(StudyItem.Type.FLASH, StudyItem.Type.MCQ, StudyItem.Type.SHORT);
        typeCombo.setValue(StudyItem.Type.FLASH);
        typeCombo.valueProperty().addListener((obs, oldVal, newVal) -> updateMcqVisibility(newVal));
        updateMcqVisibility(typeCombo.getValue());
        renderCards();
    }

    private void updateMcqVisibility(StudyItem.Type type) {
        boolean isMcq = type == StudyItem.Type.MCQ;
        mcqDistractorsBox.setVisible(isMcq);
        mcqDistractorsBox.setManaged(isMcq);
    }

    @FXML
    private void handleAddCard() {
        StudyItem.Type type = typeCombo.getValue() == null ? StudyItem.Type.FLASH : typeCombo.getValue();
        String prompt = promptArea.getText() == null ? "" : promptArea.getText().trim();
        String answer = answerField.getText() == null ? "" : answerField.getText().trim();

        if (prompt.isEmpty() || answer.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Missing Fields", "Please enter both a question/prompt and the correct answer.");
            return;
        }

        StudyItem item;
        if (type == StudyItem.Type.MCQ) {
            List<String> distractors = collectDistractors();
            if (distractors.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Missing Options", "Please enter at least one distractor (wrong option) for MCQ.");
                return;
            }
            item = new MultipleChoiceQuestion(prompt, answer, distractors);
        } else if (type == StudyItem.Type.SHORT) {
            item = new ShortAnswerQuestion(prompt, answer);
        } else {
            item = new Flashcard(prompt, answer);
        }

        draftItems.add(item);
        clearCardInputs();
        renderCards();
    }

    private List<String> collectDistractors() {
        List<String> distractors = new ArrayList<>();
        for (TextField field : List.of(distractor1Field, distractor2Field, distractor3Field)) {
            String value = field.getText() == null ? "" : field.getText().trim();
            if (!value.isEmpty()) {
                distractors.add(value);
            }
        }
        return distractors;
    }

    private void clearCardInputs() {
        promptArea.clear();
        answerField.clear();
        distractor1Field.clear();
        distractor2Field.clear();
        distractor3Field.clear();
        promptArea.requestFocus();
    }

    private void renderCards() {
        cardsListContainer.getChildren().clear();
        cardCountBadge.setText(draftItems.size() + (draftItems.size() == 1 ? " card" : " cards"));

        if (draftItems.isEmpty()) {
            VBox empty = new VBox(6);
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(36));
            empty.getStyleClass().add("preview-box");

            Label title = new Label("No cards added yet");
            title.getStyleClass().add("meta-value");

            Label hint = new Label("Use the form on the left to add FLASH, MCQ, or SHORT cards.");
            hint.getStyleClass().add("page-subtitle");
            hint.setWrapText(true);

            empty.getChildren().addAll(title, hint);
            cardsListContainer.getChildren().add(empty);
            return;
        }

        for (int i = 0; i < draftItems.size(); i++) {
            StudyItem item = draftItems.get(i);
            final int index = i;

            VBox row = new VBox(6);
            row.getStyleClass().add("creator-card-row");

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label badge = new Label(item.getType().name());
            badge.getStyleClass().add("topic-badge");
            Label numLabel = new Label("#" + (i + 1));
            numLabel.getStyleClass().add("deck-count-text");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button removeBtn = new Button("Remove");
            removeBtn.getStyleClass().add("btn-icon-danger");
            removeBtn.setOnAction(event -> {
                draftItems.remove(index);
                renderCards();
            });
            top.getChildren().addAll(badge, numLabel, spacer, removeBtn);

            Label promptLabel = new Label(item.getPrompt());
            promptLabel.getStyleClass().add("meta-value");
            promptLabel.setWrapText(true);

            Label answerLabel = new Label("Answer: " + item.getAnswer());
            answerLabel.getStyleClass().add("feedback-correct");
            answerLabel.setWrapText(true);

            row.getChildren().addAll(top, promptLabel, answerLabel);
            if (item instanceof MultipleChoiceQuestion mcq && !mcq.getDistractors().isEmpty()) {
                Label distLabel = new Label("Wrong options: " + String.join(" · ", mcq.getDistractors()));
                distLabel.getStyleClass().add("deck-subtitle");
                distLabel.setWrapText(true);
                row.getChildren().add(distLabel);
            }

            cardsListContainer.getChildren().add(row);
        }
    }

    private Deck buildDraftDeck() {
        String title = titleField.getText() == null ? "" : titleField.getText().trim();
        if (title.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Missing Title", "Please enter a deck title first.");
            return null;
        }
        if (draftItems.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Empty Deck", "Please add at least one card before saving or exporting.");
            return null;
        }

        String author = authorField.getText() == null || authorField.getText().trim().isEmpty()
                ? App.getCurrentUser().getDisplayName()
                : authorField.getText().trim();
        String topic = topicField.getText() == null || topicField.getText().trim().isEmpty()
                ? "General"
                : topicField.getText().trim();

        String slug = title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        String fileName = (slug.isEmpty() ? "testify_deck" : slug) + ".tfy";

        return new Deck(title, author, topic, fileName, draftItems, null);
    }

    @FXML
    private void handleSaveToLibrary() {
        Deck draft = buildDraftDeck();
        if (draft == null) {
            return;
        }
        try {
            App.getLibraryService().saveCreatedDeck(draft, true);
            App.showLibrary();
        } catch (IOException | InvalidDeckFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Save Failed", e.getMessage());
        }
    }

    @FXML
    private void handleExportPackage() {
        Deck draft = buildDraftDeck();
        if (draft == null) {
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export Encrypted .tfy Package");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Testify Encrypted Package (*.tfy)", "*.tfy"));
        fileChooser.setInitialFileName(draft.getSourceFile());

        File targetFile = fileChooser.showSaveDialog(cardsListContainer.getScene().getWindow());
        if (targetFile == null) {
            return;
        }

        try {
            App.getLibraryService().exportLockedDeck(draft, targetFile.toPath());
            showAlert(
                    Alert.AlertType.INFORMATION,
                    "Package Exported",
                    "Saved encrypted .tfy package to:\n" + targetFile.getAbsolutePath()
                            + "\n\nThis file is encrypted (TFY1 / AES-256-GCM) and can only be opened inside Testify.");
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Export Failed", e.getMessage());
        }
    }

    @FXML
    private void handleBackToLibrary() {
        try {
            App.showLibrary();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", e.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        if (cardsListContainer.getScene() != null) {
            alert.initOwner(cardsListContainer.getScene().getWindow());
        }
        alert.showAndWait();
    }
}
