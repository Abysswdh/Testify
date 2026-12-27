package com.example;

import com.example.controller.CreatorController;
import com.example.controller.FlashcardController;
import com.example.controller.LibraryController;
import com.example.controller.QuizController;
import com.example.model.Deck;
import com.example.model.StudentUser;
import com.example.model.User;
import com.example.service.LibraryService;
import java.io.IOException;
import java.io.InputStream;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Stage;

/**
 * JavaFX App entry point and screen navigator for Testify.
 */
public class App extends Application {

    private static final LibraryService libraryService = new LibraryService();
    private static User currentUser = new StudentUser();
    private static Scene scene;

    @Override
    public void start(Stage stage) throws IOException {
        loadFonts();
        try (InputStream iconStream = App.class.getResourceAsStream("images/logo-icon.png")) {
            if (iconStream != null) {
                stage.getIcons().add(new Image(iconStream));
            }
        }
        scene = new Scene(loadFXML("view/library"), 1200, 760);
        scene.getStylesheets().add(App.class.getResource("styles.css").toExternalForm());
        stage.setTitle("Testify");
        stage.setMinWidth(980);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();
    }

    public static LibraryService getLibraryService() {
        return libraryService;
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentUser(User user) {
        currentUser = user == null ? new StudentUser() : user;
    }

    public static void enterMode(User user) throws IOException {
        setCurrentUser(user);
        showLibrary();
    }

    public static void openDeckCreator() throws IOException {
        scene.setRoot(loadFXML("view/creator"));
    }

    public static void openDeckEditor(Deck deck) throws IOException {
        FXMLLoader loader = createLoader("view/creator");
        Parent root = loader.load();
        CreatorController controller = loader.getController();
        controller.initDeck(deck);
        scene.setRoot(root);
    }

    public static void showLibrary() throws IOException {
        showLibraryTab("LIBRARY");
    }

    public static void showLibraryTab(String tab) throws IOException {
        FXMLLoader loader = createLoader("view/library");
        Parent root = loader.load();
        LibraryController controller = loader.getController();
        controller.selectTab(tab);
        scene.setRoot(root);
    }

    public static void openFlashcardMode(Deck deck) throws IOException {
        FXMLLoader loader = createLoader("view/flashcard");
        Parent root = loader.load();
        FlashcardController controller = loader.getController();
        controller.initDeck(deck);
        scene.setRoot(root);
    }

    public static void openQuizMode(Deck deck) throws IOException {
        FXMLLoader loader = createLoader("view/quiz");
        Parent root = loader.load();
        QuizController controller = loader.getController();
        controller.initDeck(deck);
        scene.setRoot(root);
    }

    private void loadFonts() {
        String[] fontPaths = {
            "fonts/GoogleSansFlex-Regular.ttf",
            "fonts/GoogleSansFlex-Medium.ttf",
            "fonts/GoogleSansFlex-SemiBold.ttf",
            "fonts/GoogleSansFlex-Bold.ttf"
        };
        for (String fontPath : fontPaths) {
            try (InputStream fontStream = App.class.getResourceAsStream(fontPath)) {
                if (fontStream != null) {
                    Font.loadFont(fontStream, 14);
                }
            } catch (IOException ignored) {
                // Fall back to default font if a bundled font cannot be read.
            }
        }
    }

    private static Parent loadFXML(String fxml) throws IOException {
        return createLoader(fxml).load();
    }

    private static FXMLLoader createLoader(String fxml) {
        return new FXMLLoader(App.class.getResource(fxml + ".fxml"));
    }

    public static void main(String[] args) {
        launch();
    }
}
