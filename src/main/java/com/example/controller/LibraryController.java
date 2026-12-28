package com.example.controller;

import com.example.App;
import com.example.model.Deck;
import com.example.model.QuizRecord;
import com.example.model.StudentUser;
import com.example.model.TeacherUser;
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
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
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
import javafx.stage.FileChooser;
import javafx.util.Duration;

/**
 * Controller for the Testify Library, Score History, and AI Prompt views.
 */
public class LibraryController {

    private static final String TOPIC_ALL = "ALL";

    @FXML private Button navLibraryBtn;
    @FXML private Button navCreateBtn;
    @FXML private Button navHistoryBtn;
    @FXML private Button navFormatBtn;
    @FXML private Button roleSwitchBtn;

    @FXML private VBox libraryTabView;
    @FXML private VBox historyTabView;
    @FXML private VBox formatTabView;

    @FXML private HBox topicFilterContainer;
    @FXML private TextField searchField;
    @FXML private GridPane deckGrid;
    @FXML private VBox historyRowsContainer;
    @FXML private Button copyPromptBtn;

    private final LibraryService libraryService = App.getLibraryService();
    private final User currentUser = App.getCurrentUser();
    private String activeTopic = TOPIC_ALL;

    @FXML
    private void initialize() {
        applyRolePermissions();
        searchField.textProperty().addListener((obs, oldVal, newVal) -> renderDeckGrid());
        setupDragAndDrop();
        refreshLibrary();
        refreshHistory();
    }

    private void applyRolePermissions() {
        boolean isTeacher = currentUser.canCreateDeck();
        boolean canStudy = currentUser.canStudy();
        boolean canFormat = currentUser.canAccessFormatTools();

        navCreateBtn.setVisible(isTeacher);
        navCreateBtn.setManaged(isTeacher);

        navHistoryBtn.setVisible(canStudy);
        navHistoryBtn.setManaged(canStudy);

        navFormatBtn.setVisible(canFormat);
        navFormatBtn.setManaged(canFormat);

        if (isTeacher) {
            roleSwitchBtn.setText("Exit Teacher");
            roleSwitchBtn.getStyleClass().setAll("role-pill-teacher");
        } else {
            roleSwitchBtn.setText("Teacher");
            roleSwitchBtn.getStyleClass().setAll("btn-subtle");
        }
    }

    public void selectTab(String tab) {
        if ("HISTORY".equalsIgnoreCase(tab) && currentUser.canStudy()) {
            showHistoryTab();
        } else if ("FORMAT".equalsIgnoreCase(tab) && currentUser.canAccessFormatTools()) {
            showFormatTab();
        } else {
            showLibraryTab();
        }
    }

    private void refreshLibrary() {
        renderTopicFilters();
        renderDeckGrid();
    }

    private void refreshHistory() {
        List<QuizRecord> history = libraryService.getHistory();
        historyRowsContainer.getChildren().clear();

        if (history.isEmpty()) {
            Label empty = new Label("No completed quizzes yet.");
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
        deckLabel.getStyleClass().add("meta-value");
        deckLabel.setMinWidth(240);
        HBox.setHgrow(deckLabel, Priority.ALWAYS);

        Label fileLabel = new Label(record.sourceFile());
        fileLabel.getStyleClass().add("mono-muted");
        fileLabel.setMinWidth(180);
        fileLabel.setPrefWidth(210);

        Label dateLabel = new Label(record.getFormattedDate());
        dateLabel.getStyleClass().add("muted-text");
        dateLabel.setMinWidth(130);
        dateLabel.setPrefWidth(140);

        Label resultBadge = new Label(record.getResultLabel());
        resultBadge.getStyleClass().add(record.getPercentage() >= 85 ? "badge-green" : "badge-blue");
        HBox resultBox = new HBox(resultBadge);
        resultBox.setAlignment(Pos.CENTER_LEFT);
        resultBox.setMinWidth(140);
        resultBox.setPrefWidth(150);

        Button retakeBtn = new Button("Retake");
        retakeBtn.getStyleClass().add("btn-primary-sm");
        Deck linkedDeck = libraryService.findDeckBySourceFile(record.sourceFile());
        retakeBtn.setDisable(linkedDeck == null);
        retakeBtn.setOnAction(event -> startStudy(linkedDeck, true));

        HBox actionBox = new HBox(retakeBtn);
        actionBox.setAlignment(Pos.CENTER_RIGHT);
        actionBox.setMinWidth(105);
        actionBox.setPrefWidth(110);

        row.getChildren().addAll(deckLabel, fileLabel, dateLabel, resultBox, actionBox);
        return row;
    }

    private void renderTopicFilters() {
        topicFilterContainer.getChildren().clear();
        List<Deck> decks = libraryService.getDecks();
        Map<String, Integer> topics = new LinkedHashMap<>();
        for (Deck deck : decks) {
            topics.merge(deck.getTopic(), 1, Integer::sum);
        }
        if (!TOPIC_ALL.equals(activeTopic) && !topics.containsKey(activeTopic)) {
            activeTopic = TOPIC_ALL;
        }

        topicFilterContainer.getChildren().add(createFilterPill("All (" + decks.size() + ")", TOPIC_ALL));
        for (String topic : topics.keySet()) {
            topicFilterContainer.getChildren().add(createFilterPill(topic, topic));
        }
    }

    private Button createFilterPill(String label, String key) {
        Button btn = new Button(label);
        btn.getStyleClass().add(key.equals(activeTopic) ? "filter-pill-active" : "filter-pill");
        btn.setOnAction(event -> {
            activeTopic = key;
            renderTopicFilters();
            renderDeckGrid();
        });
        return btn;
    }

    private void renderDeckGrid() {
        deckGrid.getChildren().clear();
        List<Deck> filtered = getFilteredDecks();

        if (filtered.isEmpty()) {
            boolean noDecksAtAll = libraryService.getDecks().isEmpty();
            VBox empty = new VBox(6);
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(64, 24, 64, 24));
            Label title = new Label(noDecksAtAll ? "No decks yet" : "No matching decks");
            title.getStyleClass().add("deck-title");
            Label hint = new Label(noDecksAtAll
                    ? "Click + Import, drag a .txt or .tfy file here, or open Create to make one with AI."
                    : "Try another search or folder filter.");
            hint.getStyleClass().add("page-subtitle");
            empty.getChildren().addAll(title, hint);
            deckGrid.add(empty, 0, 0, 3, 1);
            return;
        }

        for (int i = 0; i < filtered.size(); i++) {
            VBox card = createDeckCard(filtered.get(i));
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

    private VBox createDeckCard(Deck deck) {
        VBox card = new VBox(12);
        card.getStyleClass().add("deck-card");

        // Row 1: Folder badge (click to move), optional score badge, card count
        HBox topRow = new HBox(8);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Button folderBtn = new Button(deck.getTopic() + " ▾");
        folderBtn.getStyleClass().add("badge-folder-btn");
        folderBtn.setTooltip(new Tooltip("Move to another folder"));
        folderBtn.setOnAction(event -> handleMoveDeck(deck));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        topRow.getChildren().addAll(folderBtn, spacer);

        if (currentUser.canStudy() && deck.getLastQuizScore() != null) {
            Label scoreBadge = new Label(deck.getLastQuizScore() + "%");
            scoreBadge.getStyleClass().add("badge-green");
            topRow.getChildren().add(scoreBadge);
        }
        Label countLabel = new Label(deck.getCardCount() + (deck.getCardCount() == 1 ? " card" : " cards"));
        countLabel.getStyleClass().add("muted-small");
        topRow.getChildren().add(countLabel);

        // Row 2: Title and compact subtitle
        int quizCount = deck.getMcqCount() + deck.getShortCount();
        Label titleLabel = new Label(deck.getTitle());
        titleLabel.getStyleClass().add("deck-title");
        titleLabel.setWrapText(true);
        Label subtitleLabel = new Label(
                deck.getAuthor() + " · " + deck.getFlashCount() + " Flash · " + quizCount + " Quiz");
        subtitleLabel.getStyleClass().add("muted-small");
        VBox titleBox = new VBox(4, titleLabel, subtitleLabel);

        card.getChildren().addAll(topRow, titleBox);

        if (currentUser.canStudy()) {
            // Student Mode: Flashcards & Quiz
            Button flashcardsBtn = new Button("Flashcards");
            flashcardsBtn.getStyleClass().add("btn-outline");
            flashcardsBtn.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(flashcardsBtn, Priority.ALWAYS);
            flashcardsBtn.setOnAction(event -> startStudy(deck, false));

            Button quizBtn = new Button("Quiz");
            quizBtn.getStyleClass().add("btn-primary");
            quizBtn.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(quizBtn, Priority.ALWAYS);
            quizBtn.setOnAction(event -> startStudy(deck, true));

            card.getChildren().add(new HBox(8, flashcardsBtn, quizBtn));
        } else {
            // Teacher Mode: Preview & Edit, Export .tfy, and Delete
            Button editBtn = new Button("Preview & Edit");
            editBtn.getStyleClass().add("btn-outline");
            editBtn.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(editBtn, Priority.ALWAYS);
            editBtn.setOnAction(event -> openDeckEditor(deck));

            Button exportBtn = new Button("Export .tfy");
            exportBtn.getStyleClass().add("btn-primary");
            exportBtn.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(exportBtn, Priority.ALWAYS);
            exportBtn.setOnAction(event -> exportLockedDeck(deck, exportBtn));

            card.getChildren().add(new HBox(8, editBtn, exportBtn));

            Region rowSpacer = new Region();
            HBox.setHgrow(rowSpacer, Priority.ALWAYS);
            Button deleteBtn = new Button("Delete");
            deleteBtn.getStyleClass().add("btn-danger-subtle");
            deleteBtn.setOnAction(event -> confirmDeleteDeck(deck));
            HBox teacherRow = new HBox(8, rowSpacer, deleteBtn);
            teacherRow.setAlignment(Pos.CENTER_RIGHT);
            card.getChildren().add(teacherRow);
        }

        return card;
    }

    private void confirmDeleteDeck(Deck deck) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete \"" + deck.getTitle() + "\" from the library?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Delete Deck");
        confirm.setHeaderText(null);
        if (deckGrid.getScene() != null) {
            confirm.initOwner(deckGrid.getScene().getWindow());
        }
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            try {
                libraryService.deleteDeck(deck);
                refreshLibrary();
            } catch (IOException e) {
                showAlert(Alert.AlertType.ERROR, "Delete Failed", e.getMessage());
            }
        }
    }

    private void setupDragAndDrop() {
        libraryTabView.setOnDragOver(event -> {
            Dragboard db = event.getDragboard();
            if (db.hasFiles() && db.getFiles().stream().anyMatch(this::isSupportedFile)) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });

        libraryTabView.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            boolean success = false;
            if (db.hasFiles()) {
                for (File file : db.getFiles()) {
                    if (isSupportedFile(file)) {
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

    private boolean isSupportedFile(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return file.isFile() && (name.endsWith(".tfy") || name.endsWith(".txt")
                || name.endsWith(".csv") || name.endsWith(".tsv") || name.endsWith(".md"));
    }

    @FXML
    private void handleImportDeck() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Study Deck");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Study Decks (*.tfy, *.txt, *.csv, *.tsv, *.md)",
                        "*.tfy", "*.txt", "*.csv", "*.tsv", "*.md"),
                new FileChooser.ExtensionFilter("All Files (*.*)", "*.*"));
        File file = chooser.showOpenDialog(deckGrid.getScene().getWindow());
        if (file != null) {
            importDeckFile(file);
        }
    }

    private void importDeckFile(File file) {
        try {
            Deck preview = libraryService.previewImport(file.toPath());
            String suggested = (preview.getTopic() != null && !"General".equalsIgnoreCase(preview.getTopic()))
                    ? preview.getTopic()
                    : (!TOPIC_ALL.equals(activeTopic) ? activeTopic : "General");
            Optional<String> chosen = promptFolder(
                    "Import Deck",
                    "Choose a folder for \"" + preview.getTitle() + "\":",
                    suggested);
            if (chosen.isEmpty()) {
                return;
            }
            libraryService.importDeck(file.toPath(), chosen.get());
            activeTopic = TOPIC_ALL;
            searchField.clear();
            showLibraryTab();
            refreshLibrary();
        } catch (IOException | InvalidDeckFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Import Failed", e.getMessage());
        }
    }

    private void handleMoveDeck(Deck deck) {
        Optional<String> chosen = promptFolder(
                "Move Deck",
                "Move \"" + deck.getTitle() + "\" to folder:",
                deck.getTopic());
        if (chosen.isEmpty()) {
            return;
        }
        try {
            libraryService.moveDeck(deck, chosen.get());
            refreshLibrary();
        } catch (IOException | InvalidDeckFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Move Failed", e.getMessage());
        }
    }

    private Optional<String> promptFolder(String title, String header, String defaultFolder) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        if (deckGrid.getScene() != null) {
            dialog.initOwner(deckGrid.getScene().getWindow());
        }

        ButtonType saveType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        ComboBox<String> combo = new ComboBox<>();
        combo.setEditable(true);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.getStyleClass().add("form-field");
        List<String> folders = libraryService.getFolders();
        combo.getItems().addAll(folders);
        if (defaultFolder != null && !defaultFolder.isBlank()
                && folders.stream().noneMatch(f -> f.equalsIgnoreCase(defaultFolder))) {
            combo.getItems().add(defaultFolder);
        }
        String initial = (defaultFolder == null || defaultFolder.isBlank()) ? "General" : defaultFolder;
        combo.setValue(initial);
        combo.getEditor().setText(initial);

        Label hint = new Label("Pick an existing folder or type a new name.");
        hint.getStyleClass().add("muted-small");

        VBox content = new VBox(8, combo, hint);
        content.setPadding(new Insets(8, 0, 0, 0));
        content.setPrefWidth(320);
        dialog.getDialogPane().setContent(content);

        Platform.runLater(() -> {
            combo.getEditor().requestFocus();
            combo.getEditor().selectAll();
        });
        dialog.setResultConverter(btn -> {
            if (btn != saveType) {
                return null;
            }
            String typed = combo.getEditor().getText();
            return (typed == null || typed.isBlank()) ? "General" : typed.trim();
        });
        return dialog.showAndWait();
    }

    private void exportLockedDeck(Deck deck, Button exportBtn) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Encrypted .tfy Deck");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Testify Deck (*.tfy)", "*.tfy"));

        String name = deck.getSourceFile();
        int dot = name.lastIndexOf('.');
        chooser.setInitialFileName((dot > 0 ? name.substring(0, dot) : name) + "_locked.tfy");

        File target = chooser.showSaveDialog(deckGrid.getScene().getWindow());
        if (target == null) {
            return;
        }
        try {
            libraryService.exportLockedDeck(deck, target.toPath());
            flashButtonText(exportBtn, "Exported!", "Export .tfy");
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Export Failed", e.getMessage());
        }
    }

    @FXML
    private void handleCopyAiPrompt() {
        ClipboardContent content = new ClipboardContent();
        content.putString(libraryService.getAiPromptTemplate());
        Clipboard.getSystemClipboard().setContent(content);
        flashButtonText(copyPromptBtn, "Copied!", "Copy AI Prompt");
    }

    @FXML
    private void openDeckCreator() {
        try {
            App.openDeckCreator();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", e.getMessage());
        }
    }

    private void openDeckEditor(Deck deck) {
        try {
            App.openDeckEditor(deck);
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", e.getMessage());
        }
    }

    @FXML
    private void handleSwitchMode() {
        try {
            if (currentUser.canCreateDeck()) {
                App.enterMode(new StudentUser());
                return;
            }
            Optional<String> entered = promptTeacherPin();
            if (entered.isEmpty()) {
                return;
            }
            if (libraryService.verifyTeacherPin(entered.get())) {
                App.enterMode(new TeacherUser());
            } else {
                showAlert(Alert.AlertType.ERROR, "Access Denied", "Incorrect Teacher PIN.");
            }
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", e.getMessage());
        }
    }

    private Optional<String> promptTeacherPin() {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Teacher Access");
        dialog.setHeaderText("Enter Teacher PIN to unlock Teacher Mode.");
        if (deckGrid.getScene() != null) {
            dialog.initOwner(deckGrid.getScene().getWindow());
        }

        ButtonType unlockType = new ButtonType("Unlock", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(unlockType, ButtonType.CANCEL);

        PasswordField pinField = new PasswordField();
        pinField.setPromptText("PIN");
        pinField.getStyleClass().add("form-field");
        VBox content = new VBox(8, pinField);
        content.setPadding(new Insets(8, 0, 0, 0));
        dialog.getDialogPane().setContent(content);

        Platform.runLater(pinField::requestFocus);
        dialog.setResultConverter(btn -> btn == unlockType ? pinField.getText() : null);
        return dialog.showAndWait();
    }

    private void startStudy(Deck deck, boolean quizMode) {
        try {
            if (quizMode) {
                App.openQuizMode(deck);
            } else {
                App.openFlashcardMode(deck);
            }
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", e.getMessage());
        }
    }

    @FXML private void showLibraryTab() { switchTab(libraryTabView, navLibraryBtn); }
    @FXML private void showHistoryTab() { refreshHistory(); switchTab(historyTabView, navHistoryBtn); }
    @FXML private void showFormatTab() { switchTab(formatTabView, navFormatBtn); }

    private void switchTab(VBox target, Button activeBtn) {
        for (VBox view : List.of(libraryTabView, historyTabView, formatTabView)) {
            boolean show = view == target;
            view.setVisible(show);
            view.setManaged(show);
        }
        for (Button btn : List.of(navLibraryBtn, navHistoryBtn, navFormatBtn)) {
            btn.getStyleClass().remove("nav-tab-active");
        }
        if (!activeBtn.getStyleClass().contains("nav-tab-active")) {
            activeBtn.getStyleClass().add("nav-tab-active");
        }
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
}
