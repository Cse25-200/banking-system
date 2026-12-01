package com.bank;

import com.bank.controller.LoginController;
import com.bank.dao.BankRepository;
import com.bank.dao.Database;
import com.bank.dao.SampleData;
import com.bank.model.BankAdministrator;
import javafx.application.Application;
import javafx.stage.Stage;

/** Entry point of the JavaFX application. Opens the database, then starts the login screen. */
public class BankApp extends Application {

    @Override
    public void start(Stage stage) {
        Database database = new Database();
        database.createTables();

        BankRepository repository = new BankRepository(database);
        if (repository.isEmpty()) {
            SampleData.insert(repository);   // the 10 sample customers, first run only
        }
        BankAdministrator admin = repository.loadBank();

        new LoginController(stage, admin, repository).show();
        stage.setTitle("Banking System");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}