package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.QuizRecord;
import com.example.model.User;
import com.example.parser.InvalidDeckFormatException;
import com.example.service.LibraryService;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.util.Duration;

/**
 * Controller for the Testify Library, Score History, and Deck Format views.
 */
public class LibraryController {

    private static final String TOPIC_ALL = "ALL";

    private static final String ICON_LIBRARY = "M4 19.5A2.5 2.5 0 0 1 6.5 17H20 M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z";
    private static final String ICON_HISTORY = "M3 12a9 9 0 1 0 3-6.7L3 8 M3 3v5h5 M12 7v5l3 2";
    private static final String ICON_CODE = "M16 18l6-6-6-6 M8 6l-6 6 6 6";
    private static final String ICON_FLASHCARDS = "M2 7h14v11H2z M6 4h14v11";
    private static final String ICON_QUIZ = "M9 11l3 3L22 4 M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11";
    private static final String ICON_COPY = "M9 9h11v11H9z M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1";
    private static final String ICON_LOCK = "M7 11V7a5 5 0 0 1 10 0v4 M5 11h14v10H5z";
    private static final String ICON_PLUS = "M12 5v14 M5 12h14";
    private static final String ICON_TRASH = "M3 6h18 M8 6V4h8v2 M6 6l1 14h10l1-14";

    @FXML
    private Button navLibraryBtn;

    @FXML
    private Button navCreateBtn;

    @FXML
    private Button navHistoryBtn;

    @FXML
    private Button navFormatBtn;

    @FXML
    private Button roleSwitchBtn;

    @FXML
    private VBox libraryTabView;

    @FXML
    private VBox historyTabView;

    @FXML
    private VBox formatTabView;

    @FXML
    private HBox topicFilterContainer;

    @FXML
    private TextField searchField;

    @FXML
    private GridPane deckGrid;

    @FXML
    private VBox historyRowsContainer;

    @FXML
    private Button copyPromptCardBtn;

    private final LibraryService libraryService = App.getLibraryService();
    private final User currentUser = App.getCurrentUser();
    private String activeTopic = TOPIC_ALL;

    @FXML
    private void initialize() {
        setupIcons();
        applyRolePermissions();

        searchField.textProperty().addListener((obs, oldVal, newVal) -> renderDeckGrid());
        setupDragAndDrop();

        refreshLibraryView();
        refreshHistoryView();
    }

    private void applyRolePermissions() {
        boolean isTeacher = currentUser.canCreateDeck();
        navCreateBtn.setVisible(isTeacher);
        navCreateBtn.setManaged(isTeacher);

        boolean canFormat = currentUser.canAccessFormatTools();
        navFormatBtn.setVisible(canFormat);
        navFormatBtn.setManaged(canFormat);

        roleSwitchBtn.setText(currentUser.getRoleName() + " ⇄");
        roleSwitchBtn.getStyleClass().setAll(isTeacher ? "role-pill-teacher" : "role-pill-student");
    }

    public void selectTab(String tab) {
        if ("HISTORY".equalsIgnoreCase(tab)) {
            showHistoryTab();
        } else if ("FORMAT".equalsIgnoreCase(tab) && currentUser.canAccessFormatTools()) {
            showFormatTab();
        } else {
            showLibraryTab();
        }
    }

    private void setupIcons() {
        navLibraryBtn.setGraphic(createIcon(ICON_LIBRARY, "icon-primary", 0.72));
        navCreateBtn.setGraphic(createIcon(ICON_PLUS, "icon-muted", 0.72));
        navHistoryBtn.setGraphic(createIcon(ICON_HISTORY, "icon-muted", 0.72));
        navFormatBtn.setGraphic(createIcon(ICON_CODE, "icon-muted", 0.72));
        copyPromptCardBtn.setGraphic(createIcon(ICON_COPY, "icon-white", 0.7));
    }

    private void refreshLibraryView() {
        renderTopicFilters();
        renderDeckGrid();
    }

    private void refreshHistoryView() {
        List<QuizRecord> history = libraryService.getHistory();

        historyRowsContainer.getChildren().clear();
        if (history.isEmpty()) {
            Label empty = new Label("No completed quiz sessions yet. Take a quiz from the Library to see your history.");
            empty.getStyleClass().add("page-subtitle");
            empty.setPadding(new Insets(24));
            historyRowsContainer.getChildren().add(empty);
            return;
        }

        for (QuizRecord record : history) {
            historyRowsContainer.getChildren().add(createHistoryRow(record));
        }
    }

    private HBox createHistoryRow(QuizRecord record) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("history-row");

        Label deckLabel = new Label(record.deckTitle());
        deckLabel.getStyleClass().add("history-deck-name");
        deckLabel.setMinWidth(260);
        deckLabel.setPrefWidth(310);
        HBox.setHgrow(deckLabel, Priority.ALWAYS);

        Label sourceLabel = new Label(record.sourceFile());
        sourceLabel.getStyleClass().add("history-source");
        sourceLabel.setMinWidth(180);
        sourceLabel.setPrefWidth(210);
        HBox.setHgrow(sourceLabel, Priority.SOMETIMES);

        Label dateLabel = new Label(record.getFormattedDate());
        dateLabel.getStyleClass().add("history-date");
        dateLabel.setMinWidth(140);
        dateLabel.setPrefWidth(160);

        Label resultBadge = new Label(record.getResultLabel());
        resultBadge.getStyleClass().add(record.getPercentage() >= 85 ? "result-pill-green" : "result-pill-blue");
        HBox resultBox = new HBox(resultBadge);
        resultBox.setAlignment(Pos.CENTER_LEFT);
        resultBox.setMinWidth(140);
        resultBox.setPrefWidth(160);

        Button retakeBtn = new Button("Retake Quiz");
        retakeBtn.getStyleClass().add("retake-btn");
        Deck linkedDeck = libraryService.findDeckBySourceFile(record.sourceFile());
        retakeBtn.setDisable(linkedDeck == null);
        retakeBtn.setOnAction(event -> {
            if (linkedDeck != null) {
                handleStartStudy(linkedDeck, true);
            }
        });

        HBox actionBox = new HBox(retakeBtn);
        actionBox.setAlignment(Pos.CENTER_RIGHT);
        actionBox.setMinWidth(115);
        actionBox.setPrefWidth(120);

        row.getChildren().addAll(deckLabel, sourceLabel, dateLabel, resultBox, actionBox);
        return row;
    }

    private void renderTopicFilters() {
        topicFilterContainer.getChildren().clear();

        List<Deck> decks = libraryService.getDecks();
        Map<String, Integer> topicCounts = new LinkedHashMap<>();
        for (Deck deck : decks) {
            topicCounts.merge(deck.getTopic(), 1, Integer::sum);
        }
        if (!TOPIC_ALL.equals(activeTopic) && !topicCounts.containsKey(activeTopic)) {
            activeTopic = TOPIC_ALL;
        }

        topicFilterContainer.getChildren().add(createFilterPill("All Decks (" + decks.size() + ")", TOPIC_ALL));
        for (String topic : topicCounts.keySet()) {
            topicFilterContainer.getChildren().add(createFilterPill(topic, topic));
        }
    }

    private Button createFilterPill(String label, String topicKey) {
        Button button = new Button(label);
        boolean isActive = topicKey.equals(activeTopic);
        button.getStyleClass().add(isActive ? "filter-pill-active" : "filter-pill");
        button.setOnAction(event -> {
            activeTopic = topicKey;
            renderTopicFilters();
            renderDeckGrid();
        });
        return button;
    }

    private void renderDeckGrid() {
        deckGrid.getChildren().clear();
        List<Deck> filtered = getFilteredDecks();

        if (filtered.isEmpty()) {
            VBox emptyCard = createEmptyStateCard();
            deckGrid.add(emptyCard, 0, 0, 3, 1);
            return;
        }

        for (int i = 0; i < filtered.size(); i++) {
            Deck deck = filtered.get(i);
            VBox card = createDeckCard(deck);
            GridPane.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);
            deckGrid.add(card, i % 3, i / 3);
        }
    }

    private List<Deck> getFilteredDecks() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        List<Deck> result = new ArrayList<>();
        for (Deck deck : libraryService.getDecks()) {
            boolean matchesTopic = TOPIC_ALL.equals(activeTopic) || deck.getTopic().equals(activeTopic);
            boolean matchesQuery = query.isEmpty()
                    || deck.getTitle().toLowerCase(Locale.ROOT).contains(query)
                    || deck.getAuthor().toLowerCase(Locale.ROOT).contains(query)
                    || deck.getTopic().toLowerCase(Locale.ROOT).contains(query)
                    || deck.getSourceFile().toLowerCase(Locale.ROOT).contains(query);
            if (matchesTopic && matchesQuery) {
                result.add(deck);
            }
        }
        return result;
    }

    private VBox createEmptyStateCard() {
        VBox emptyCard = new VBox(8);
        emptyCard.setAlignment(Pos.CENTER);
        emptyCard.setPadding(new Insets(36));
        emptyCard.getStyleClass().add("deck-card");

        Label title = new Label("No matching decks found");
        title.getStyleClass().add("deck-title");

        Label subtitle = new Label("Try another search term, switch topic filters, or import a .tfy / .txt file.");
        subtitle.getStyleClass().add("page-subtitle");
        subtitle.setWrapText(true);

        emptyCard.getChildren().addAll(title, subtitle);
        return emptyCard;
    }

    private VBox createDeckCard(Deck deck) {
        VBox card = new VBox(12);
        card.getStyleClass().add("deck-card");

        HBox topRow = new HBox(8);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label topicBadge = new Label(deck.getTopic());
        topicBadge.getStyleClass().add("topic-badge");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        topRow.getChildren().addAll(topicBadge, spacer);

        if (deck.getLastQuizScore() != null) {
            Label scoreBadge = new Label(deck.getLastQuizScore() + "% Quiz");
            scoreBadge.getStyleClass().add("score-badge");
            scoreBadge.setMinWidth(Region.USE_PREF_SIZE);
            topRow.getChildren().add(scoreBadge);
        }

        Label countLabel = new Label(deck.getCardCount() + (deck.getCardCount() == 1 ? " card" : " cards"));
        countLabel.getStyleClass().add("deck-count-text");
        countLabel.setMinWidth(Region.USE_PREF_SIZE);
        topRow.getChildren().add(countLabel);

        VBox titleBlock = new VBox(4);
        Label titleLabel = new Label(deck.getTitle());
        titleLabel.getStyleClass().add("deck-title");
        titleLabel.setWrapText(true);

        Label authorLabel = new Label("By " + deck.getAuthor() + " · " + deck.getSourceFile());
        authorLabel.getStyleClass().add("deck-subtitle");
        titleBlock.getChildren().addAll(titleLabel, authorLabel);

        HBox chipRow = new HBox(6);
        chipRow.setAlignment(Pos.CENTER_LEFT);
        chipRow.getChildren().addAll(
                createTypeChip(deck.getFlashCount() + " FLASH"),
                createTypeChip(deck.getMcqCount() + " MCQ"),
                createTypeChip(deck.getShortCount() + " SHORT"));

        HBox actionRow = new HBox(8);
        actionRow.setAlignment(Pos.CENTER);

        Button flashcardsBtn = new Button("Flashcards");
        flashcardsBtn.getStyleClass().add("btn-outline");
        flashcardsBtn.setGraphic(createIcon(ICON_FLASHCARDS, "icon-dark", 0.65));
        flashcardsBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(flashcardsBtn, Priority.ALWAYS);
        flashcardsBtn.setOnAction(event -> handleStartStudy(deck, false));

        Button quizBtn = new Button("Quiz");
        quizBtn.getStyleClass().add("btn-primary");
        quizBtn.setGraphic(createIcon(ICON_QUIZ, "icon-white", 0.65));
        quizBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(quizBtn, Priority.ALWAYS);
        quizBtn.setOnAction(event -> handleStartStudy(deck, true));

        actionRow.getChildren().addAll(flashcardsBtn, quizBtn);

        if (currentUser.canExportDeck()) {
            Button exportBtn = new Button();
            exportBtn.getStyleClass().add("btn-icon");
            exportBtn.setGraphic(createIcon(ICON_LOCK, "icon-dark", 0.65));
            exportBtn.setTooltip(new Tooltip("Export Encrypted .tfy"));
            exportBtn.setOnAction(event -> exportLockedDeck(deck, exportBtn));
            actionRow.getChildren().add(exportBtn);
        }

        if (currentUser.canDeleteDeck()) {
            Button deleteBtn = new Button();
            deleteBtn.getStyleClass().add("btn-icon-danger");
            deleteBtn.setGraphic(createIcon(ICON_TRASH, "icon-danger", 0.65));
            deleteBtn.setTooltip(new Tooltip("Delete Deck"));
            deleteBtn.setOnAction(event -> confirmDeleteDeck(deck));
            actionRow.getChildren().add(deleteBtn);
        }

        card.getChildren().addAll(topRow, titleBlock, chipRow, actionRow);
        return card;
    }

    private void confirmDeleteDeck(Deck deck) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Deck");
        confirm.setHeaderText(null);
        confirm.setContentText("Delete \"" + deck.getTitle() + "\" from the local library?");
        if (deckGrid.getScene() != null) {
            confirm.initOwner(deckGrid.getScene().getWindow());
        }
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                libraryService.deleteDeck(deck);
                refreshLibraryView();
            } catch (IOException e) {
                showAlert(Alert.AlertType.ERROR, "Delete Failed", e.getMessage());
            }
        }
    }

    @FXML
    private void openDeckCreator() {
        try {
            App.openDeckCreator();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Could not open Deck Creator: " + e.getMessage());
        }
    }

    @FXML
    private void handleSwitchMode() {
        try {
            App.showRoleSelect();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Could not switch mode: " + e.getMessage());
        }
    }

    private Label createTypeChip(String text) {
        Label chip = new Label(text);
        chip.getStyleClass().add("type-chip");
        return chip;
    }

    private void setupDragAndDrop() {
        libraryTabView.setOnDragOver(event -> {
            Dragboard db = event.getDragboard();
            if (db.hasFiles() && hasSupportedDeckFile(db.getFiles())) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });

        libraryTabView.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            boolean success = false;
            if (db.hasFiles()) {
                for (File file : db.getFiles()) {
                    if (isSupportedDeckFile(file)) {
                        importDeckFile(file);
                        success = true;
                        break;
                    }
                }
            }
            event.setDropCompleted(success);
            event.consume();
        });
    }

    private boolean hasSupportedDeckFile(List<File> files) {
        return files.stream().anyMatch(this::isSupportedDeckFile);
    }

    private boolean isSupportedDeckFile(File file) {
        String lower = file.getName().toLowerCase(Locale.ROOT);
        return file.isFile() && (lower.endsWith(".tfy")
                || lower.endsWith(".txt")
                || lower.endsWith(".csv")
                || lower.endsWith(".tsv")
                || lower.endsWith(".md"));
    }

    @FXML
    private void handleImportDeck() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Import Study Deck");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(
                        "Supported Study Decks (*.tfy, *.txt, *.csv, *.tsv, *.md)",
                        "*.tfy", "*.txt", "*.csv", "*.tsv", "*.md"),
                new FileChooser.ExtensionFilter("Testify Decks (*.tfy, *.txt)", "*.tfy", "*.txt"),
                new FileChooser.ExtensionFilter("CSV / TSV Decks (*.csv, *.tsv)", "*.csv", "*.tsv"),
                new FileChooser.ExtensionFilter("Markdown Notes (*.md)", "*.md"),
                new FileChooser.ExtensionFilter("All Files (*.*)", "*.*"));

        File selectedFile = fileChooser.showOpenDialog(deckGrid.getScene().getWindow());
        if (selectedFile != null) {
            importDeckFile(selectedFile);
        }
    }

    private void exportLockedDeck(Deck deck, Button exportBtn) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export Locked .tfy Deck");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Testify Locked Deck (*.tfy)", "*.tfy"));

        String baseName = deck.getSourceFile();
        int dotIndex = baseName.lastIndexOf('.');
        String stem = dotIndex > 0 ? baseName.substring(0, dotIndex) : baseName;
        fileChooser.setInitialFileName(stem + "_locked.tfy");

        File targetFile = fileChooser.showSaveDialog(deckGrid.getScene().getWindow());
        if (targetFile == null) {
            return;
        }

        try {
            libraryService.exportLockedDeck(deck, targetFile.toPath());
            if (!exportBtn.getStyleClass().contains("btn-icon-done")) {
                exportBtn.getStyleClass().add("btn-icon-done");
            }
            PauseTransition reset = new PauseTransition(Duration.seconds(2));
            reset.setOnFinished(event -> exportBtn.getStyleClass().remove("btn-icon-done"));
            reset.play();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Export Failed", e.getMessage());
        }
    }

    private void importDeckFile(File file) {
        try {
            libraryService.importDeck(file.toPath());
            activeTopic = TOPIC_ALL;
            searchField.clear();
            showLibraryTab();
            refreshLibraryView();
        } catch (IOException | InvalidDeckFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Import Failed", e.getMessage());
        }
    }

    @FXML
    private void handleCopyAiPrompt() {
        ClipboardContent content = new ClipboardContent();
        content.putString(libraryService.getAiPromptTemplate());
        Clipboard.getSystemClipboard().setContent(content);
        flashButtonText(copyPromptCardBtn, "Copied!", "Copy AI Prompt");
    }

    private void handleStartStudy(Deck deck, boolean quizMode) {
        try {
            if (quizMode) {
                App.openQuizMode(deck);
            } else {
                App.openFlashcardMode(deck);
            }
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Could not open study view: " + e.getMessage());
        }
    }

    @FXML
    private void showLibraryTab() {
        switchTab(libraryTabView, navLibraryBtn);
    }

    @FXML
    private void showHistoryTab() {
        refreshHistoryView();
        switchTab(historyTabView, navHistoryBtn);
    }

    @FXML
    private void showFormatTab() {
        switchTab(formatTabView, navFormatBtn);
    }

    private void flashButtonText(Button button, String tempText, String originalText) {
        button.setText(tempText);
        PauseTransition reset = new PauseTransition(Duration.seconds(2));
        reset.setOnFinished(event -> button.setText(originalText));
        reset.play();
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        if (deckGrid.getScene() != null) {
            alert.initOwner(deckGrid.getScene().getWindow());
        }
        alert.showAndWait();
    }

    private void switchTab(VBox targetView, Button activeButton) {
        List<VBox> views = List.of(libraryTabView, historyTabView, formatTabView);
        for (VBox view : views) {
            boolean show = view == targetView;
            view.setVisible(show);
            view.setManaged(show);
        }

        List<Button> navButtons = List.of(navLibraryBtn, navHistoryBtn, navFormatBtn);
        for (Button btn : navButtons) {
            btn.getStyleClass().remove("nav-tab-active");
            if (btn.getGraphic() instanceof SVGPath icon) {
                icon.getStyleClass().setAll(btn == activeButton ? "icon-primary" : "icon-muted");
            }
        }
        if (!activeButton.getStyleClass().contains("nav-tab-active")) {
            activeButton.getStyleClass().add("nav-tab-active");
        }
    }

    private SVGPath createIcon(String content, String styleClass, double scale) {
        SVGPath icon = new SVGPath();
        icon.setContent(content);
        icon.setScaleX(scale);
        icon.setScaleY(scale);
        icon.getStyleClass().add(styleClass);
        return icon;
    }
}
