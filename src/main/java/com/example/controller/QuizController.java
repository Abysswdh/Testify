package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.MultipleChoiceQuestion;
import com.example.model.StudyItem;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Controller for Graded Quiz Mode supporting MCQ, Short Answer, keyboard shortcuts, and Retry Missed.
 */
public class QuizController {

    private record MissedItem(StudyItem item, String userAnswer) {
    }

    @FXML private BorderPane rootPane;
    @FXML private Label deckTitleLabel;
    @FXML private Label scoreBadge;
    @FXML private Label questionCounterLabel;

    @FXML private VBox quizMainBox;
    @FXML private ProgressBar quizProgressBar;
    @FXML private Label questionTypeBadge;
    @FXML private Label shortcutHintLabel;
    @FXML private Label questionPromptLabel;
    @FXML private VBox optionsContainer;
    @FXML private Label feedbackLabel;
    @FXML private Button submitNextBtn;

    @FXML private ScrollPane summaryScrollPane;
    @FXML private Label summaryTitleLabel;
    @FXML private Label summaryScoreBadge;
    @FXML private VBox missedSection;
    @FXML private VBox missedItemsContainer;
    @FXML private Button retryMissedBtn;

    private Deck deck;
    private List<StudyItem> questions = List.of();
    private final List<MissedItem> missedItems = new ArrayList<>();
    private final List<HBox> optionRows = new ArrayList<>();
    private final List<String> optionValues = new ArrayList<>();

    private int currentIndex;
    private int answeredCount;
    private int correctCount;
    private boolean currentGraded;
    private String selectedMcqOption;
    private TextField shortAnswerField;

    private final EventHandler<KeyEvent> keyHandler = this::handleKeyPressed;
    private Scene attachedScene;

    @FXML
    private void initialize() {
        rootPane.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyHandler);
            }
            attachedScene = newScene;
            if (newScene != null) {
                newScene.addEventFilter(KeyEvent.KEY_PRESSED, keyHandler);
            }
        });
    }

    public void initDeck(Deck deck) {
        this.deck = deck;
        deckTitleLabel.setText(deck.getTitle());
        startQuiz(deck.getQuizItems());
    }

    private void startQuiz(List<StudyItem> items) {
        questions = items;
        missedItems.clear();
        currentIndex = 0;
        answeredCount = 0;
        correctCount = 0;

        quizMainBox.setVisible(true);
        quizMainBox.setManaged(true);
        summaryScrollPane.setVisible(false);
        summaryScrollPane.setManaged(false);
        loadQuestion();
    }

    private void loadQuestion() {
        if (currentIndex >= questions.size()) {
            showSummary();
            return;
        }

        currentGraded = false;
        selectedMcqOption = null;
        shortAnswerField = null;
        optionRows.clear();
        optionValues.clear();
        optionsContainer.getChildren().clear();

        StudyItem item = questions.get(currentIndex);
        questionTypeBadge.setText(item.getType().name());
        questionPromptLabel.setText(item.getPrompt());
        feedbackLabel.setText("");
        feedbackLabel.getStyleClass().setAll("muted-small");

        if (item instanceof MultipleChoiceQuestion mcq) {
            renderMcqOptions(mcq);
            submitNextBtn.setDisable(true);
            shortcutHintLabel.setText("1-4 / A-D · Enter");
        } else {
            renderShortAnswerInput();
            submitNextBtn.setDisable(false);
            shortcutHintLabel.setText("Enter to submit");
        }

        submitNextBtn.setText("Submit");
        updateProgress();
    }

    private void renderMcqOptions(MultipleChoiceQuestion mcq) {
        List<String> options = mcq.getShuffledOptions();
        for (int i = 0; i < options.size(); i++) {
            String value = options.get(i);
            String letter = String.valueOf((char) ('A' + i));

            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("quiz-option");

            Label textLabel = new Label(value);
            textLabel.getStyleClass().add("quiz-option-text");
            textLabel.setWrapText(true);
            HBox.setHgrow(textLabel, Priority.ALWAYS);

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Label letterLabel = new Label(letter);
            letterLabel.getStyleClass().add("quiz-option-letter");

            row.getChildren().addAll(textLabel, spacer, letterLabel);
            final int index = i;
            row.setOnMouseClicked(event -> selectMcqOption(index));

            optionRows.add(row);
            optionValues.add(value);
            optionsContainer.getChildren().add(row);
        }
    }

    private void renderShortAnswerInput() {
        shortAnswerField = new TextField();
        shortAnswerField.setPromptText("Type your answer...");
        shortAnswerField.getStyleClass().add("quiz-short-input");
        shortAnswerField.setOnAction(event -> handleSubmitOrNext());
        optionsContainer.getChildren().add(shortAnswerField);
        Platform.runLater(shortAnswerField::requestFocus);
    }

    private void selectMcqOption(int index) {
        if (currentGraded || index < 0 || index >= optionRows.size()) {
            return;
        }
        selectedMcqOption = optionValues.get(index);
        for (int i = 0; i < optionRows.size(); i++) {
            optionRows.get(i).getStyleClass().remove("quiz-option-selected");
            if (i == index) {
                optionRows.get(i).getStyleClass().add("quiz-option-selected");
            }
        }
        submitNextBtn.setDisable(false);
    }

    private void updateProgress() {
        scoreBadge.setText("Score: " + correctCount + " / " + answeredCount);
        int total = Math.max(questions.size(), 1);
        int display = Math.min(currentIndex + 1, total);
        questionCounterLabel.setText(display + " / " + total);
        quizProgressBar.setProgress((double) display / total);
    }

    @FXML
    private void handleSubmitOrNext() {
        if (currentIndex >= questions.size()) {
            return;
        }
        if (!currentGraded) {
            gradeCurrent();
        } else {
            currentIndex++;
            loadQuestion();
        }
    }

    private void gradeCurrent() {
        StudyItem item = questions.get(currentIndex);
        String userAnswer;

        if (item instanceof MultipleChoiceQuestion) {
            if (selectedMcqOption == null) {
                return;
            }
            userAnswer = selectedMcqOption;
        } else {
            userAnswer = shortAnswerField == null ? "" : shortAnswerField.getText().trim();
            if (userAnswer.isEmpty()) {
                feedbackLabel.setText("Type an answer first.");
                feedbackLabel.getStyleClass().setAll("feedback-wrong");
                return;
            }
            shortAnswerField.setDisable(true);
        }

        currentGraded = true;
        answeredCount++;
        if (item.checkAnswer(userAnswer)) {
            correctCount++;
            feedbackLabel.setText("Correct!");
            feedbackLabel.getStyleClass().setAll("feedback-correct");
        } else {
            missedItems.add(new MissedItem(item, userAnswer));
            feedbackLabel.setText("Correct answer: " + item.getAnswer());
            feedbackLabel.getStyleClass().setAll("feedback-wrong");
        }

        if (item instanceof MultipleChoiceQuestion) {
            for (int i = 0; i < optionRows.size(); i++) {
                HBox row = optionRows.get(i);
                String val = optionValues.get(i);
                row.getStyleClass().remove("quiz-option-selected");
                if (item.checkAnswer(val)) {
                    row.getStyleClass().add("quiz-option-correct");
                } else if (val.equals(selectedMcqOption)) {
                    row.getStyleClass().add("quiz-option-wrong");
                }
            }
        }

        scoreBadge.setText("Score: " + correctCount + " / " + answeredCount);
        submitNextBtn.setText(currentIndex == questions.size() - 1 ? "Finish" : "Next");
    }

    private void showSummary() {
        int total = questions.size();
        App.getLibraryService().recordQuizResult(deck, correctCount, total);

        int pct = total == 0 ? 0 : (int) Math.round((correctCount * 100.0) / total);
        scoreBadge.setText("Score: " + correctCount + " / " + total);
        questionCounterLabel.setText(total + " / " + total);

        quizMainBox.setVisible(false);
        quizMainBox.setManaged(false);
        summaryScrollPane.setVisible(true);
        summaryScrollPane.setManaged(true);

        summaryTitleLabel.setText(deck.getTitle());
        summaryScoreBadge.setText(pct + "% (" + correctCount + "/" + total + ")");
        summaryScoreBadge.getStyleClass().setAll(pct >= 85 ? "badge-green" : "badge-blue");

        boolean hasMissed = !missedItems.isEmpty();
        missedSection.setVisible(hasMissed);
        missedSection.setManaged(hasMissed);
        retryMissedBtn.setVisible(hasMissed);
        retryMissedBtn.setManaged(hasMissed);

        missedItemsContainer.getChildren().clear();
        for (MissedItem missed : missedItems) {
            VBox box = new VBox(4);
            box.getStyleClass().add("soft-box");
            Label prompt = new Label(missed.item().getPrompt());
            prompt.getStyleClass().add("meta-value");
            prompt.setWrapText(true);
            Label yours = new Label("You: " + missed.userAnswer());
            yours.getStyleClass().add("feedback-wrong");
            yours.setWrapText(true);
            Label correct = new Label("Answer: " + missed.item().getAnswer());
            correct.getStyleClass().add("feedback-correct");
            correct.setWrapText(true);
            box.getChildren().addAll(prompt, yours, correct);
            missedItemsContainer.getChildren().add(box);
        }
    }

    private void handleKeyPressed(KeyEvent event) {
        if (!quizMainBox.isVisible()) {
            return;
        }
        KeyCode code = event.getCode();
        if (code == KeyCode.ENTER && !submitNextBtn.isDisabled()) {
            event.consume();
            handleSubmitOrNext();
            return;
        }
        if (currentGraded || shortAnswerField != null) {
            return;
        }
        int optionIdx = switch (code) {
            case DIGIT1, A -> 0;
            case DIGIT2, B -> 1;
            case DIGIT3, C -> 2;
            case DIGIT4, D -> 3;
            default -> -1;
        };
        if (optionIdx >= 0 && optionIdx < optionRows.size()) {
            event.consume();
            selectMcqOption(optionIdx);
        }
    }

    private void cleanupKeyFilter() {
        if (attachedScene != null) {
            attachedScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyHandler);
            attachedScene = null;
        }
    }

    @FXML private void handleRetakeQuiz() { startQuiz(deck.getQuizItems()); }

    @FXML
    private void handleRetryMissed() {
        List<StudyItem> retryItems = missedItems.stream().map(MissedItem::item).toList();
        if (!retryItems.isEmpty()) {
            startQuiz(retryItems);
        }
    }

    @FXML
    private void handleViewHistory() {
        cleanupKeyFilter();
        try {
            App.showLibraryTab("HISTORY");
        } catch (IOException ignored) {
            // Stay on summary if navigation fails.
        }
    }

    @FXML
    private void handleBackToLibrary() {
        cleanupKeyFilter();
        try {
            App.showLibrary();
        } catch (IOException ignored) {
            // Stay on screen if navigation fails.
        }
    }
}
