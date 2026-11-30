package com.bank.controller;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Helper that shows a screen in the window and sizes the window to fit it. */
final class Screens {
    private Screens() { }

    static void show(Stage stage, Parent root, double width, double height) {
        if (stage.getScene() == null) {
            stage.setScene(new Scene(root, width, height));
        } else {
            stage.getScene().setRoot(root);
            stage.setWidth(width);
            stage.setHeight(height);
        }
        stage.centerOnScreen();
    }
}
