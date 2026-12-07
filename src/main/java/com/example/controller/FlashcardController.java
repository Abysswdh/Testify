package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.StudyItem;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Controller for Anki-style Flashcard Mode with answer reveal and Again/Good re-queueing.
 */
public class FlashcardController {

    @FXML
    private BorderPane rootPane;

    @FXML
    private Label deckTitleLabel;

    @FXML
    private Label goodCountBadge;

    @FXML
    private Label againCountBadge;

    @FXML
    private Label cardCounterLabel;

    @FXML
    private VBox studyMainBox;

    @FXML
    private Label progressPercentLabel;

    @FXML
    private ProgressBar sessionProgressBar;

    @FXML
    private Label cardTypeBadge;

    @FXML
    private Label cardSideLabel;

    @FXML
    private Label promptLabel;

    @FXML
    private VBox answerSection;

    @FXML
    private Label answerLabel;

    @FXML
    private Label cardSourceLabel;

    @FXML
    private Button showAnswerBtn;

    @FXML
    private HBox ratingButtonsBox;

    @FXML
    private VBox completionBox;

    @FXML
    private Label completionTitleLabel;

    @FXML
    private Label completionSummaryLabel;

    @FXML
    private Label footerHintLabel;

    private Deck deck;
    private final Deque<StudyItem> queue = new ArrayDeque<>();
    private StudyItem currentItem;
    private int totalCards;
    private int goodCount;
    private int againCount;
    private boolean answerRevealed;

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
        cardSourceLabel.setText(deck.getSourceFile());
        startSession();
    }

    private void startSession() {
        queue.clear();
        List<StudyItem> items = deck.getFlashcardItems();
        queue.addAll(items);
        totalCards = items.size();
        goodCount = 0;
        againCount = 0;

        studyMainBox.setVisible(true);
        studyMainBox.setManaged(true);
        completionBox.setVisible(false);
        completionBox.setManaged(false);

        loadNextCard();
    }

    private void loadNextCard() {
        currentItem = queue.pollFirst();
        if (currentItem == null) {
            showCompletion();
            return;
        }

        answerRevealed = false;
        cardTypeBadge.setText(currentItem.getType().name());
        cardSideLabel.setText("Prompt");
        promptLabel.setText(currentItem.getPrompt());
        answerLabel.setText(currentItem.getAnswer());

        answerSection.setVisible(false);
        answerSection.setManaged(false);
        showAnswerBtn.setVisible(true);
        showAnswerBtn.setManaged(true);
        ratingButtonsBox.setVisible(false);
        ratingButtonsBox.setManaged(false);

        footerHintLabel.setText("Active recall · Press Show Answer to reveal");
        updateProgressUI();
    }

    private void updateProgressUI() {
        goodCountBadge.setText("Good: " + goodCount);
        againCountBadge.setText("Again: " + againCount);

        int currentPosition = Math.min(goodCount + 1, Math.max(totalCards, 1));
        cardCounterLabel.setText("Card " + currentPosition + " / " + totalCards);

        double progress = totalCards == 0 ? 1.0 : Math.min(1.0, (double) currentPosition / totalCards);
        sessionProgressBar.setProgress(progress);
        progressPercentLabel.setText(Math.round(progress * 100) + "%");
    }

    @FXML
    private void handleShowAnswer() {
        if (currentItem == null || answerRevealed) {
            return;
        }
        answerRevealed = true;
        cardSideLabel.setText("Answer");
        answerSection.setVisible(true);
        answerSection.setManaged(true);
        showAnswerBtn.setVisible(false);
        showAnswerBtn.setManaged(false);
        ratingButtonsBox.setVisible(true);
        ratingButtonsBox.setManaged(true);
        footerHintLabel.setText("Rate recall · 1: Again (re-queue) or 2: Good");
    }

    @FXML
    private void handleAgain() {
        if (currentItem == null || !answerRevealed) {
            return;
        }
        againCount++;
        queue.addLast(currentItem);
        loadNextCard();
    }

    @FXML
    private void handleGood() {
        if (currentItem == null || !answerRevealed) {
            return;
        }
        goodCount++;
        loadNextCard();
    }

    private void showCompletion() {
        goodCountBadge.setText("Good: " + goodCount);
        againCountBadge.setText("Again: " + againCount);
        cardCounterLabel.setText("Done (" + totalCards + " / " + totalCards + ")");
        sessionProgressBar.setProgress(1.0);
        progressPercentLabel.setText("100%");

        studyMainBox.setVisible(false);
        studyMainBox.setManaged(false);
        completionBox.setVisible(true);
        completionBox.setManaged(true);

        completionTitleLabel.setText(deck.getTitle() + " Complete");
        completionSummaryLabel.setText(
                "You mastered all " + totalCards + (totalCards == 1 ? " card" : " cards")
                        + " with " + againCount + (againCount == 1 ? " re-queued review." : " re-queued reviews."));
        footerHintLabel.setText("Session complete · All cards reviewed");
    }

    @FXML
    private void handleStudyAgain() {
        startSession();
    }

    @FXML
    private void handleBackToLibrary() {
        cleanupKeyFilter();
        try {
            App.showLibrary();
        } catch (IOException ignored) {
            // Stay on current screen if view loading fails unexpectedly.
        }
    }

    private void handleKeyPressed(KeyEvent event) {
        if (!studyMainBox.isVisible()) {
            return;
        }
        if (event.getCode() == KeyCode.SPACE && !answerRevealed) {
            event.consume();
            handleShowAnswer();
        } else if (event.getCode() == KeyCode.DIGIT1 && answerRevealed) {
            event.consume();
            handleAgain();
        } else if (event.getCode() == KeyCode.DIGIT2 && answerRevealed) {
            event.consume();
            handleGood();
        }
    }

    private void cleanupKeyFilter() {
        if (attachedScene != null) {
            attachedScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyHandler);
            attachedScene = null;
        }
    }
}
