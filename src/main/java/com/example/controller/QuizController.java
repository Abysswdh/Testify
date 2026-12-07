package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.MultipleChoiceQuestion;
import com.example.model.StudyItem;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Controller for Graded Quiz Mode supporting MCQ and Short Answer questions.
 */
public class QuizController {

    private record MissedItem(String prompt, String userAnswer, String correctAnswer) {
    }

    @FXML
    private Label deckTitleLabel;

    @FXML
    private Label scoreBadge;

    @FXML
    private Label questionCounterLabel;

    @FXML
    private VBox quizMainBox;

    @FXML
    private Label progressPercentLabel;

    @FXML
    private ProgressBar quizProgressBar;

    @FXML
    private Label questionTypeBadge;

    @FXML
    private Label questionSourceLabel;

    @FXML
    private Label questionPromptLabel;

    @FXML
    private VBox optionsContainer;

    @FXML
    private Label feedbackLabel;

    @FXML
    private Button submitNextBtn;

    @FXML
    private ScrollPane summaryScrollPane;

    @FXML
    private Label summaryTitleLabel;

    @FXML
    private Label summaryScoreBadge;

    @FXML
    private Label summarySubtitleLabel;

    @FXML
    private VBox missedSection;

    @FXML
    private VBox missedItemsContainer;

    @FXML
    private Label footerHintLabel;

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

    public void initDeck(Deck deck) {
        this.deck = deck;
        deckTitleLabel.setText(deck.getTitle());
        questionSourceLabel.setText(deck.getSourceFile());
        startQuiz();
    }

    private void startQuiz() {
        questions = deck.getQuizItems();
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

        feedbackLabel.setText("Automatic grading enabled");
        feedbackLabel.getStyleClass().setAll("preview-heading");

        if (item instanceof MultipleChoiceQuestion mcq) {
            renderMcqOptions(mcq);
            submitNextBtn.setDisable(true);
            footerHintLabel.setText("Select an option and submit to grade");
        } else {
            renderShortAnswerInput();
            submitNextBtn.setDisable(false);
            footerHintLabel.setText("Type your answer and press Submit Answer");
        }

        submitNextBtn.setText("Submit Answer");
        updateHeaderAndProgress();
    }

    private void renderMcqOptions(MultipleChoiceQuestion mcq) {
        List<String> options = mcq.getShuffledOptions();
        for (int i = 0; i < options.size(); i++) {
            String optionText = options.get(i);
            String letter = String.valueOf((char) ('A' + i));

            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("quiz-option");

            Label textLabel = new Label(optionText);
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
            optionValues.add(optionText);
            optionsContainer.getChildren().add(row);
        }
    }

    private void renderShortAnswerInput() {
        shortAnswerField = new TextField();
        shortAnswerField.setPromptText("Type your answer here...");
        shortAnswerField.getStyleClass().add("quiz-short-input");
        shortAnswerField.setOnAction(event -> handleSubmitOrNext());
        optionsContainer.getChildren().add(shortAnswerField);
    }

    private void selectMcqOption(int selectedIndex) {
        if (currentGraded) {
            return;
        }
        selectedMcqOption = optionValues.get(selectedIndex);
        for (int i = 0; i < optionRows.size(); i++) {
            HBox row = optionRows.get(i);
            row.getStyleClass().remove("quiz-option-selected");
            if (i == selectedIndex) {
                row.getStyleClass().add("quiz-option-selected");
            }
        }
        submitNextBtn.setDisable(false);
    }

    private void updateHeaderAndProgress() {
        scoreBadge.setText("Score: " + correctCount + " / " + answeredCount);
        int total = Math.max(questions.size(), 1);
        int displayIndex = Math.min(currentIndex + 1, total);
        questionCounterLabel.setText("Question " + displayIndex + " / " + total);

        double progress = (double) displayIndex / total;
        quizProgressBar.setProgress(progress);
        progressPercentLabel.setText(Math.round(progress * 100) + "%");
    }

    @FXML
    private void handleSubmitOrNext() {
        if (currentIndex >= questions.size()) {
            return;
        }
        if (!currentGraded) {
            gradeCurrentQuestion();
        } else {
            currentIndex++;
            loadQuestion();
        }
    }

    private void gradeCurrentQuestion() {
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
                feedbackLabel.setText("Please type an answer before submitting.");
                feedbackLabel.getStyleClass().setAll("feedback-wrong");
                return;
            }
            shortAnswerField.setDisable(true);
        }

        currentGraded = true;
        answeredCount++;
        boolean isCorrect = item.checkAnswer(userAnswer);

        if (isCorrect) {
            correctCount++;
            feedbackLabel.setText("Correct!");
            feedbackLabel.getStyleClass().setAll("feedback-correct");
        } else {
            missedItems.add(new MissedItem(item.getPrompt(), userAnswer, item.getAnswer()));
            feedbackLabel.setText("Incorrect — Correct answer: " + item.getAnswer());
            feedbackLabel.getStyleClass().setAll("feedback-wrong");
        }

        if (item instanceof MultipleChoiceQuestion) {
            highlightMcqResults(item);
        }

        scoreBadge.setText("Score: " + correctCount + " / " + answeredCount);
        submitNextBtn.setText(currentIndex == questions.size() - 1 ? "Finish Quiz" : "Next Question");
        footerHintLabel.setText(currentIndex == questions.size() - 1
                ? "Click Finish Quiz to view your summary"
                : "Click Next Question to continue");
    }

    private void highlightMcqResults(StudyItem item) {
        for (int i = 0; i < optionRows.size(); i++) {
            HBox row = optionRows.get(i);
            String value = optionValues.get(i);
            row.getStyleClass().remove("quiz-option-selected");
            if (item.checkAnswer(value)) {
                row.getStyleClass().add("quiz-option-correct");
            } else if (value.equals(selectedMcqOption)) {
                row.getStyleClass().add("quiz-option-wrong");
            }
        }
    }

    private void showSummary() {
        int total = questions.size();
        App.getLibraryService().recordQuizResult(deck, correctCount, total);

        int pct = total == 0 ? 0 : (int) Math.round((correctCount * 100.0) / total);
        scoreBadge.setText("Score: " + correctCount + " / " + total);
        questionCounterLabel.setText("Done (" + total + " / " + total + ")");

        quizMainBox.setVisible(false);
        quizMainBox.setManaged(false);
        summaryScrollPane.setVisible(true);
        summaryScrollPane.setManaged(true);

        summaryTitleLabel.setText(deck.getTitle() + " Complete");
        summaryScoreBadge.setText(pct + "% (" + correctCount + "/" + total + ")");
        summaryScoreBadge.getStyleClass().setAll(pct >= 85 ? "result-pill-green" : "result-pill-blue");
        summarySubtitleLabel.setText(
                "Saved to local Score History (" + deck.getSourceFile() + ").");

        missedItemsContainer.getChildren().clear();
        if (missedItems.isEmpty()) {
            missedSection.setVisible(false);
            missedSection.setManaged(false);
        } else {
            missedSection.setVisible(true);
            missedSection.setManaged(true);
            for (MissedItem missed : missedItems) {
                VBox box = new VBox(4);
                box.getStyleClass().add("preview-box");

                Label prompt = new Label(missed.prompt());
                prompt.getStyleClass().add("meta-value");
                prompt.setWrapText(true);

                Label yours = new Label("Your answer: " + missed.userAnswer());
                yours.getStyleClass().add("feedback-wrong");
                yours.setWrapText(true);

                Label correct = new Label("Correct answer: " + missed.correctAnswer());
                correct.getStyleClass().add("feedback-correct");
                correct.setWrapText(true);

                box.getChildren().addAll(prompt, yours, correct);
                missedItemsContainer.getChildren().add(box);
            }
        }

        footerHintLabel.setText("Quiz saved · Review missed questions or retake anytime");
    }

    @FXML
    private void handleRetakeQuiz() {
        startQuiz();
    }

    @FXML
    private void handleViewHistory() {
        try {
            App.showLibraryTab("HISTORY");
        } catch (IOException ignored) {
            // Stay on summary if navigation fails unexpectedly.
        }
    }

    @FXML
    private void handleBackToLibrary() {
        try {
            App.showLibrary();
        } catch (IOException ignored) {
            // Stay on current screen if navigation fails unexpectedly.
        }
    }
}
