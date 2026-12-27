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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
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

    @FXML private Label headerTitleLabel;
    @FXML private Button saveBtn;

    @FXML private TextField titleField;
    @FXML private TextField authorField;
    @FXML private ComboBox<String> folderCombo;

    @FXML private ComboBox<StudyItem.Type> typeCombo;
    @FXML private TextField promptField;
    @FXML private TextField answerField;
    @FXML private VBox mcqDistractorsBox;
    @FXML private TextField distractorsField;
    @FXML private Label formFeedbackLabel;

    @FXML private Label cardCountBadge;
    @FXML private VBox cardsListContainer;

    private final List<StudyItem> draftItems = new ArrayList<>();
    private Deck editingDeck;

    public void initDeck(Deck deck) {
        this.editingDeck = deck;
        titleField.setText(deck.getTitle());
        authorField.setText(deck.getAuthor());
        folderCombo.setValue(deck.getTopic());
        folderCombo.getEditor().setText(deck.getTopic());
        draftItems.clear();
        draftItems.addAll(deck.getItems());
        headerTitleLabel.setText("Edit Deck");
        saveBtn.setText("Save Changes");
        renderCards();
    }

    @FXML
    private void initialize() {
        typeCombo.getItems().addAll(StudyItem.Type.FLASH, StudyItem.Type.MCQ, StudyItem.Type.SHORT);
        typeCombo.setValue(StudyItem.Type.FLASH);
        folderCombo.getItems().setAll(App.getLibraryService().getFolders());
        typeCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isMcq = newVal == StudyItem.Type.MCQ;
            mcqDistractorsBox.setVisible(isMcq);
            mcqDistractorsBox.setManaged(isMcq);
            hideFeedback();
        });
        renderCards();
    }

    @FXML
    private void handleAddCard() {
        StudyItem.Type type = typeCombo.getValue() == null ? StudyItem.Type.FLASH : typeCombo.getValue();
        String prompt = promptField.getText() == null ? "" : promptField.getText().trim();
        String answer = answerField.getText() == null ? "" : answerField.getText().trim();

        if (prompt.isEmpty() || answer.isEmpty()) {
            showFeedback("Enter both a question and an answer.", true);
            return;
        }

        StudyItem item;
        if (type == StudyItem.Type.MCQ) {
            List<String> distractors = parseDistractors();
            if (distractors.isEmpty()) {
                showFeedback("Add at least one wrong option (separated by ';').", true);
                return;
            }
            item = new MultipleChoiceQuestion(prompt, answer, distractors);
        } else if (type == StudyItem.Type.SHORT) {
            item = new ShortAnswerQuestion(prompt, answer);
        } else {
            item = new Flashcard(prompt, answer);
        }

        draftItems.add(item);
        promptField.clear();
        answerField.clear();
        distractorsField.clear();
        hideFeedback();
        promptField.requestFocus();
        renderCards();
    }

    private List<String> parseDistractors() {
        String raw = distractorsField.getText();
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private void renderCards() {
        cardsListContainer.getChildren().clear();
        cardCountBadge.setText(draftItems.size() + (draftItems.size() == 1 ? " card" : " cards"));

        if (draftItems.isEmpty()) {
            VBox empty = new VBox(4);
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(32));
            empty.getStyleClass().add("soft-box");
            Label hint = new Label("Add FLASH, MCQ, or SHORT cards on the left.");
            hint.getStyleClass().add("page-subtitle");
            empty.getChildren().add(hint);
            cardsListContainer.getChildren().add(empty);
            return;
        }

        for (int i = 0; i < draftItems.size(); i++) {
            StudyItem item = draftItems.get(i);
            final int index = i;

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label badge = new Label(item.getType().name());
            badge.getStyleClass().add("badge-blue");
            Label num = new Label("#" + (i + 1));
            num.getStyleClass().add("muted-small");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button removeBtn = new Button("Remove");
            removeBtn.getStyleClass().add("btn-danger-subtle");
            removeBtn.setOnAction(event -> {
                draftItems.remove(index);
                renderCards();
            });
            top.getChildren().addAll(badge, num, spacer, removeBtn);

            Label promptLabel = new Label(item.getPrompt());
            promptLabel.getStyleClass().add("meta-value");
            promptLabel.setWrapText(true);

            // Polymorphic call: MultipleChoiceQuestion overrides formatDetails() to include wrong options.
            Label detailsLabel = new Label(item.formatDetails());
            detailsLabel.getStyleClass().add("muted-small");
            detailsLabel.setWrapText(true);

            VBox row = new VBox(5, top, promptLabel, detailsLabel);
            row.getStyleClass().add("creator-card-row");
            cardsListContainer.getChildren().add(row);
        }
    }

    private Deck buildDraftDeck() {
        String title = titleField.getText() == null ? "" : titleField.getText().trim();
        if (title.isEmpty()) {
            showFeedback("Enter a deck title first.", true);
            titleField.requestFocus();
            return null;
        }
        if (draftItems.isEmpty()) {
            showFeedback("Add at least one card before saving or exporting.", true);
            return null;
        }

        String author = authorField.getText() == null || authorField.getText().trim().isEmpty()
                ? App.getCurrentUser().getDisplayName()
                : authorField.getText().trim();
        String rawFolder = folderCombo.getEditor().getText();
        String topic = rawFolder == null || rawFolder.trim().isEmpty()
                ? "General"
                : rawFolder.trim();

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
            if (editingDeck != null) {
                App.getLibraryService().updateDeck(editingDeck, draft, true);
            } else {
                App.getLibraryService().saveCreatedDeck(draft, true);
            }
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

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Encrypted .tfy");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Testify Deck (*.tfy)", "*.tfy"));
        chooser.setInitialFileName(draft.getSourceFile());

        File target = chooser.showSaveDialog(cardsListContainer.getScene().getWindow());
        if (target == null) {
            return;
        }
        try {
            App.getLibraryService().exportLockedDeck(draft, target.toPath());
            showFeedback("Exported encrypted file: " + target.getName(), false);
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

    private void showFeedback(String message, boolean error) {
        formFeedbackLabel.setText(message);
        formFeedbackLabel.getStyleClass().setAll(error ? "feedback-wrong" : "feedback-correct");
        formFeedbackLabel.setVisible(true);
        formFeedbackLabel.setManaged(true);
    }

    private void hideFeedback() {
        formFeedbackLabel.setVisible(false);
        formFeedbackLabel.setManaged(false);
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
