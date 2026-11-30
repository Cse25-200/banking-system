package com.bank.controller;

import com.bank.model.BankAdministrator;
import com.bank.model.Customer;
import com.bank.view.LoginView;
import javafx.stage.Stage;

/** Checks the login details and opens the right screen for the user. */
public class LoginController {
    private final Stage stage;
    private final BankAdministrator admin;
    private final LoginView view = new LoginView();

    public LoginController(Stage stage, BankAdministrator admin) {
        this.stage = stage;
        this.admin = admin;
        view.setOnLogin(this::handleLogin);
    }

    /** Shows the login screen (also used after logging out). */
    public void show() {
        view.clear();
        Screens.show(stage, view.getRoot(), 400, 350);
    }

    private void handleLogin() {
        String username = view.getUsername();
        String password = view.getPassword();

        if (admin.login(username, password)) {
            new AdminController(stage, admin, this::show).show();
            return;
        }
        for (Customer customer : admin.getCustomers()) {
            if (customer.login(username, password)) {
                new AccountController(stage, customer, this::show).show();
                return;
            }
        }
        view.showError("Wrong username or password");
    }
}