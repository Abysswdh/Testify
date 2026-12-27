package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.StudyItem;
import com.example.model.StudyQueue;
import java.io.IOException;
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
 * Controller for Anki-style Flashcard Mode with click-to-flip and keyboard shortcuts.
 */
public class FlashcardController {

    @FXML private BorderPane rootPane;
    @FXML private Label deckTitleLabel;
    @FXML private Label goodCountBadge;
    @FXML private Label againCountBadge;
    @FXML private Label cardCounterLabel;

    @FXML private VBox studyMainBox;
    @FXML private ProgressBar sessionProgressBar;
    @FXML private Label cardTypeBadge;
    @FXML private Label cardHintLabel;
    @FXML private Label promptLabel;
    @FXML private VBox answerSection;
    @FXML private Label answerLabel;
    @FXML private Button showAnswerBtn;
    @FXML private HBox ratingButtonsBox;

    @FXML private VBox completionBox;
    @FXML private Label completionTitleLabel;
    @FXML private Label completionSummaryLabel;

    private Deck deck;
    private final StudyQueue<StudyItem> studyQueue = new StudyQueue<>();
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
        startSession();
    }

    private void startSession() {
        studyQueue.reset(deck.getFlashcardItems());
        studyMainBox.setVisible(true);
        studyMainBox.setManaged(true);
        completionBox.setVisible(false);
        completionBox.setManaged(false);
        loadNextCard();
    }

    private void loadNextCard() {
        StudyItem item = studyQueue.next();
        if (item == null) {
            showCompletion();
            return;
        }

        answerRevealed = false;
        cardTypeBadge.setText(item.getType().name());
        cardHintLabel.setText("Click card or Space to flip");
        promptLabel.setText(item.getPrompt());
        answerLabel.setText(item.getAnswer());

        answerSection.setVisible(false);
        answerSection.setManaged(false);
        showAnswerBtn.setVisible(true);
        showAnswerBtn.setManaged(true);
        ratingButtonsBox.setVisible(false);
        ratingButtonsBox.setManaged(false);

        updateProgressUI();
    }

    private void updateProgressUI() {
        int good = studyQueue.getMasteredCount();
        int again = studyQueue.getRequeueCount();
        int total = studyQueue.getTotalCount();

        goodCountBadge.setText("Good: " + good);
        againCountBadge.setText("Again: " + again);
        cardCounterLabel.setText(Math.min(good + 1, Math.max(total, 1)) + " / " + total);
        sessionProgressBar.setProgress(studyQueue.getProgress());
    }

    @FXML
    private void handleCardClick() {
        if (!answerRevealed) {
            handleShowAnswer();
        }
    }

    @FXML
    private void handleShowAnswer() {
        if (studyQueue.getCurrent() == null || answerRevealed) {
            return;
        }
        answerRevealed = true;
        cardHintLabel.setText("1: Again · 2: Good");
        answerSection.setVisible(true);
        answerSection.setManaged(true);
        showAnswerBtn.setVisible(false);
        showAnswerBtn.setManaged(false);
        ratingButtonsBox.setVisible(true);
        ratingButtonsBox.setManaged(true);
    }

    @FXML
    private void handleAgain() {
        if (studyQueue.getCurrent() == null || !answerRevealed) {
            return;
        }
        studyQueue.markAgain();
        loadNextCard();
    }

    @FXML
    private void handleGood() {
        if (studyQueue.getCurrent() == null || !answerRevealed) {
            return;
        }
        studyQueue.markGood();
        loadNextCard();
    }

    private void showCompletion() {
        int total = studyQueue.getTotalCount();
        int again = studyQueue.getRequeueCount();
        goodCountBadge.setText("Good: " + studyQueue.getMasteredCount());
        againCountBadge.setText("Again: " + again);
        cardCounterLabel.setText(total + " / " + total);
        sessionProgressBar.setProgress(1.0);

        studyMainBox.setVisible(false);
        studyMainBox.setManaged(false);
        completionBox.setVisible(true);
        completionBox.setManaged(true);

        completionTitleLabel.setText(deck.getTitle());
        completionSummaryLabel.setText(
                "Mastered " + total + (total == 1 ? " card" : " cards")
                        + (again > 0 ? " (" + again + " repeated)." : " on the first try."));
    }

    @FXML private void handleStudyAgain() { startSession(); }

    @FXML
    private void handleBackToLibrary() {
        if (attachedScene != null) {
            attachedScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyHandler);
            attachedScene = null;
        }
        try {
            App.showLibrary();
        } catch (IOException ignored) {
            // Stay on screen if navigation fails.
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
}
