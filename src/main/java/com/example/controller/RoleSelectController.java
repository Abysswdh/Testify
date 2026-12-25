package com.example.controller;

import com.example.App;
import com.example.model.StudentUser;
import com.example.model.TeacherUser;
import java.io.IOException;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;

/**
 * Entry screen allowing the user to enter either Student Mode or Teacher Mode.
 */
public class RoleSelectController {

    @FXML
    private void handleStudentMode() {
        enterRole(new StudentUser());
    }

    @FXML
    private void handleTeacherMode() {
        enterRole(new TeacherUser());
    }

    private void enterRole(com.example.model.User user) {
        try {
            App.enterMode(user);
        } catch (IOException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Navigation Error");
            alert.setHeaderText(null);
            alert.setContentText("Could not open Library: " + e.getMessage());
            alert.showAndWait();
        }
    }
}
