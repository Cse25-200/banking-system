package com.bank;

import com.bank.controller.LoginController;
import com.bank.model.BankAdministrator;
import com.bank.model.ChequeAccount;
import com.bank.model.IndividualCustomer;
import com.bank.model.InvestmentAccount;
import com.bank.model.SavingsAccount;
import javafx.application.Application;
import javafx.stage.Stage;

/** Entry point of the JavaFX application. It only starts the first controller. */
public class BankApp extends Application {

    @Override
    public void start(Stage stage) {
        BankAdministrator admin = createSampleData();   // replaced by the database in Week 7

        new LoginController(stage, admin).show();
        stage.setTitle("Banking System");
        stage.show();
    }

    /** TEMPORARY sample data until the H2 database is added in Week 7. */
    private BankAdministrator createSampleData() {
        BankAdministrator admin = new BankAdministrator(1, "admin", "admin123", "S001");
        IndividualCustomer thabo = new IndividualCustomer(2, "thabo", "pass123", "C001",
                "Plot 12, Gaborone", "71234567", "thabo@mail.com",
                "Thabo", "Molefe", "123456789", true);
        admin.registerCustomer(thabo);

        SavingsAccount savings = new SavingsAccount("SAV001", "Main", thabo);
        admin.openAccount(thabo, savings);
        admin.openAccount(thabo, new InvestmentAccount("INV001", "Main", thabo, 1000));
        admin.openAccount(thabo, new ChequeAccount("CHQ001", "Main", thabo,
                "Acme Ltd", "Plot 5, Gaborone"));
        savings.deposit(2000);
        return admin;
    }

    public static void main(String[] args) {
        launch(args);
    }
}