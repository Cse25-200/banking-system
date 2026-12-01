package com.bank.controller;

import com.bank.dao.BankRepository;
import com.bank.dao.DataAccessException;
import com.bank.model.Account;
import com.bank.model.Customer;
import com.bank.model.SavingsAccount;
import com.bank.view.AccountView;

import javafx.stage.Stage;

/** Handles everything a customer does on the account screen. */
public class AccountController {
    private final Stage stage;
    private final Customer customer;
    private final BankRepository repository;
    private final Runnable onLogout;
    private final AccountView view = new AccountView();

    public AccountController(Stage stage, Customer customer, BankRepository repository,
                             Runnable onLogout) {
        this.stage = stage;
        this.customer = customer;
        this.repository = repository;
        this.onLogout = onLogout;

        view.setWelcome("Welcome, " + customer.getDisplayName());
        view.setAccounts(customer.getAccounts());
        view.showAccount(view.getSelectedAccount());

        view.setOnAccountSelected(this::handleAccountSelected);
        view.setOnDeposit(() -> handleMoney(true));
        view.setOnWithdraw(() -> handleMoney(false));
        view.setOnLogout(this::handleLogout);
    }

    public void show() {
        Screens.show(stage, view.getRoot(), 820, 560);
    }

    private void handleAccountSelected() {
        view.showAccount(view.getSelectedAccount());
        view.showMessage("", false);
    }

    private void handleMoney(boolean isDeposit) {
        Account account = view.getSelectedAccount();
        if (account == null) {
            view.showMessage("Choose an account first", true);
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(view.getAmountText().trim());
        } catch (NumberFormatException e) {
            view.showMessage("Enter a valid amount, e.g. 250.50", true);
            return;
        }

        boolean ok = isDeposit ? account.deposit(amount) : account.withdraw(amount);
        if (ok) {
            try {
                repository.updateAccount(account);   // save to the database
                view.showMessage((isDeposit ? "Deposit" : "Withdrawal") + " successful", false);
                view.clearAmount();
            } catch (DataAccessException e) {
                view.showMessage("Done on screen but NOT saved to the database: "
                        + e.getMessage(), true);
            }
        } else if (isDeposit) {
            view.showMessage("Deposit must be greater than zero", true);
        } else if (account instanceof SavingsAccount) {
            view.showMessage("Savings accounts do not allow withdrawals", true);
        } else {
            view.showMessage("Withdrawal failed: invalid amount or insufficient funds", true);
        }
        view.showAccount(account);
    }

    private void handleLogout() {
        customer.logout();
        onLogout.run();
    }
}